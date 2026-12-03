# -*- coding: utf-8 -*-
import hashlib


class FakeCursor:
    def __init__(self, conn):
        self._conn = conn
        self._result = None
        self._results = None

    def execute(self, sql, params=()):
        conn = self._conn
        normalized = " ".join(sql.split())

        if normalized.startswith("SELECT embedding, dim, model_version FROM image_embeddings"):
            if conn.raise_on_embeddings_select:
                raise RuntimeError(
                    'simulated: relation "image_embeddings" does not exist'
                )
            (url,) = params
            self._result = conn._embeddings.get(url)

        elif normalized.startswith("INSERT INTO image_embeddings"):
            assert "ON CONFLICT (url) DO UPDATE" in normalized, (
                "insert_cache must use Postgres ON CONFLICT upsert syntax, "
                "not SQLite's INSERT OR REPLACE"
            )
            url, embedding, dim, model_version, computed_at = params
            raw = embedding.adapted if hasattr(embedding, "adapted") else embedding
            conn._embeddings[url] = (bytes(raw), dim, model_version)
            self._result = None

        elif normalized.startswith("SELECT url, imagen_url, categoria FROM productos"):
            if conn.raise_on_productos_select:
                raise RuntimeError('simulated: relation "productos" does not exist')
            conn.productos_selects.append((normalized, tuple(params)))
            rubro = params[0] if "AND rubro = %s" in normalized else None
            self._results = [
                (url, row.get("imagen_url"), row.get("categoria"))
                for url, row in conn._productos.items()
                if row.get("activo", 1) == 1 and row.get("imagen_url")
                and (rubro is None or row.get("rubro") == rubro)
            ]
            if "ORDER BY md5(url), url" in normalized:
                self._results.sort(key=lambda r: (hashlib.md5(r[0].encode()).hexdigest(), r[0]))

        elif normalized.startswith("UPDATE productos SET fit"):
            fit, estampado, escote, color, url = params
            row = conn._productos.setdefault(url, {})
            row["fit"] = fit or row.get("fit", "")
            row["estampado"] = estampado or row.get("estampado", "")
            row["escote"] = escote or row.get("escote", "")
            if color is not None:
                row["color_dominante"] = color
            self._result = None

        else:
            raise AssertionError(f"unexpected SQL issued against fake cursor: {normalized!r}")

    def fetchone(self):
        return self._result

    def fetchall(self):
        return self._results if self._results is not None else []

    def close(self):
        pass


class FakeConnection:
    def __init__(
        self,
        productos=None,
        raise_on_embeddings_select=False,
        raise_on_productos_select=False,
    ):
        self._embeddings = {}
        self._productos = productos if productos is not None else {}
        self.commit_count = 0
        self.productos_selects = []
        self.closed = False
        self.raise_on_embeddings_select = raise_on_embeddings_select
        self.raise_on_productos_select = raise_on_productos_select

    def cursor(self):
        return FakeCursor(self)

    def commit(self):
        self.commit_count += 1

    def close(self):
        self.closed = True


def seed_embedding(conn, url, blob, dim, model_version):
    conn._embeddings[url] = (bytes(blob), dim, model_version)

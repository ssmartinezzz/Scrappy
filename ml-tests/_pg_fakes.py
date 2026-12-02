# -*- coding: utf-8 -*-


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

        elif normalized.startswith("SELECT url, imagen_url FROM productos"):
            if conn.raise_on_productos_select:
                raise RuntimeError('simulated: relation "productos" does not exist')
            self._results = [
                (url, row.get("imagen_url"))
                for url, row in conn._productos.items()
                if row.get("activo", 1) == 1 and row.get("imagen_url")
            ]

        elif normalized.startswith("UPDATE productos SET fit"):
            fit, estampado, escote, color, url = params
            row = conn._productos.setdefault(url, {})
            row["fit"] = fit
            row["estampado"] = estampado
            row["escote"] = escote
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

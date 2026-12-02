# -*- coding: utf-8 -*-
import numpy as np
import pytest

from datetime import datetime

import ml_embeddings



class _FakeCursor:
    def __init__(self, store):
        self._store = store
        self._result = None
        self.last_computed_at = None

    def execute(self, sql, params=()):
        normalized = " ".join(sql.split())
        if normalized.startswith("SELECT embedding, dim, model_version FROM image_embeddings"):
            (url,) = params
            self._result = self._store.get(url)
        elif normalized.startswith("INSERT INTO image_embeddings"):
            assert "ON CONFLICT (url) DO UPDATE" in normalized, (
                "insert_cache must use Postgres ON CONFLICT upsert syntax, "
                "not SQLite's INSERT OR REPLACE"
            )
            url, embedding, dim, model_version, computed_at = params
            raw = embedding.adapted if hasattr(embedding, "adapted") else embedding
            self._store[url] = (bytes(raw), dim, model_version)
            self.last_computed_at = computed_at
            self._result = None
        else:
            raise AssertionError(f"unexpected SQL issued against fake cursor: {normalized!r}")

    def fetchone(self):
        return self._result

    def close(self):
        pass


class _FakeConnection:
    def __init__(self):
        self._store = {}
        self.commit_count = 0

    def cursor(self):
        self.last_cursor = _FakeCursor(self._store)
        return self.last_cursor

    def commit(self):
        self.commit_count += 1

    def close(self):
        pass



def test_insert_then_get_cached_round_trip_bytea():
    conn = _FakeConnection()
    embedding = np.array([0.1, 0.2, 0.3], dtype=np.float32)

    ml_embeddings.insert_cache(conn, "http://x/a.jpg", embedding, 3, "v1")
    result = ml_embeddings.get_cached(conn, "http://x/a.jpg", "v1")

    assert result is not None
    np.testing.assert_array_almost_equal(result, embedding)
    assert conn.commit_count == 1


def test_get_cached_returns_none_on_miss():
    conn = _FakeConnection()
    result = ml_embeddings.get_cached(conn, "http://x/missing.jpg", "v1")
    assert result is None


def test_get_cached_returns_none_on_model_version_mismatch():
    conn = _FakeConnection()
    ml_embeddings.insert_cache(conn, "http://x/a.jpg", np.array([1.0, 2.0], dtype=np.float32), 2, "old-version")

    result = ml_embeddings.get_cached(conn, "http://x/a.jpg", "new-version")

    assert result is None


def test_insert_cache_overwrites_on_conflict_same_url():
    conn = _FakeConnection()
    first = np.array([1.0, 1.0], dtype=np.float32)
    second = np.array([9.0, 9.0, 9.0], dtype=np.float32)

    ml_embeddings.insert_cache(conn, "http://x/a.jpg", first, 2, "v1")
    ml_embeddings.insert_cache(conn, "http://x/a.jpg", second, 3, "v2")

    result = ml_embeddings.get_cached(conn, "http://x/a.jpg", "v2")
    np.testing.assert_array_almost_equal(result, second)


def test_corrupted_cache_row_is_treated_as_a_miss():
    conn = _FakeConnection()
    conn._store["http://x/corrupted.jpg"] = (b"\x00\x01\x02", 999, ml_embeddings.MODEL_VERSION)

    result = ml_embeddings.get_cached(conn, "http://x/corrupted.jpg", ml_embeddings.MODEL_VERSION)

    assert result is None



def test_psycopg2_binary_is_importable():
    import psycopg2

    assert psycopg2.__version__


def test_get_connection_raises_when_database_url_unset(monkeypatch):
    monkeypatch.delenv("DATABASE_URL", raising=False)

    with pytest.raises(RuntimeError):
        ml_embeddings._get_connection()



def test_insert_cache_binds_computed_at_as_an_aware_datetime():
    conn = _FakeConnection()
    embedding = np.array([0.1, 0.2, 0.3], dtype=np.float32)

    ml_embeddings.insert_cache(conn, "http://x/ts.jpg", embedding, 3, "v1")

    computed_at = conn.last_cursor.last_computed_at
    assert isinstance(computed_at, datetime), (
        f"computed_at must be a datetime, got {type(computed_at).__name__}"
    )
    assert computed_at.tzinfo is not None, "computed_at must be timezone-aware"

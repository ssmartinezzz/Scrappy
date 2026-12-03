# -*- coding: utf-8 -*-
import hashlib
import threading
import time

import numpy as np
import pytest

import ml_embeddings
from _pg_fakes import FakeConnection


@pytest.fixture(autouse=True)
def _reset_singletons():
    ml_embeddings._model = None
    ml_embeddings._preprocess = None
    ml_embeddings._model_load_attempted = False
    yield
    ml_embeddings._model = None
    ml_embeddings._preprocess = None
    ml_embeddings._model_load_attempted = False


_ATTRS = {
    "categoria": "Remera", "fit": "oversize", "estampado": "liso",
    "escote": "en v", "genero": "hombre", "genImgConf": 0.9, "catMLConf": 0.9,
}


def _hash_order(productos):
    return [productos[u]["imagen_url"] for u in sorted(productos, key=lambda u: (hashlib.md5(u.encode()).hexdigest(), u))]


def _productos(n, rubro_of=lambda i: "indumentaria"):
    return {
        f"http://x/p{i:03d}": {
            "imagen_url": f"http://x/p{i:03d}.jpg", "activo": 1, "rubro": rubro_of(i),
            "fit": "", "estampado": "", "escote": "", "color_dominante": "",
        }
        for i in range(n)
    }


def _stub_pipeline(monkeypatch, conn, embedding_for=None):
    monkeypatch.setattr(ml_embeddings, "_get_connection", lambda: conn)
    embedding_for = embedding_for or (lambda url: np.array([1.0, 0.0], dtype="float32"))
    monkeypatch.setattr(
        ml_embeddings, "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {u: embedding_for(u) for u in urls},
    )
    monkeypatch.setattr(ml_embeddings, "classify", lambda embedding, categoria=None: _ATTRS)
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda image: image)


def _persisted(conn):
    return {
        url: (r["fit"], r["estampado"], r["escote"], r["color_dominante"])
        for url, r in conn._productos.items()
    }


def test_rubro_filter_is_a_bound_parameter_in_the_pending_select(monkeypatch):
    conn = FakeConnection(productos=_productos(6, lambda i: "indumentaria" if i % 2 == 0 else "hogar"))
    _stub_pipeline(monkeypatch, conn)
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda url: "azul")

    ml_embeddings.backfill(force=True, use_gpu=True, rubro="indumentaria")

    sql, params = conn.productos_selects[0]
    assert "AND rubro = %s" in sql
    assert params == ("indumentaria",)
    assert "indumentaria" not in sql
    filled = {u for u, v in _persisted(conn).items() if v[3] == "azul"}
    assert filled == {"http://x/p000", "http://x/p002", "http://x/p004"}


def test_no_rubro_leaves_the_select_unparameterized(monkeypatch):
    conn = FakeConnection(productos=_productos(2))
    _stub_pipeline(monkeypatch, conn)
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda url: "azul")

    ml_embeddings.backfill(force=True, use_gpu=True)

    sql, params = conn.productos_selects[0]
    assert "rubro" not in sql
    assert params == ()


@pytest.mark.parametrize("force", [True, False])
def test_limit_caps_pending_and_takes_the_first_urls_in_hash_order(monkeypatch, force):
    conn = FakeConnection(productos=_productos(10))
    _stub_pipeline(monkeypatch, conn)
    downloaded = []
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda url: downloaded.append(url) or "azul")

    ml_embeddings.backfill(force=force, use_gpu=True, limit=3, workers=1)

    assert downloaded == _hash_order(conn._productos)[:3]
    assert "ORDER BY md5(url), url" in conn.productos_selects[0][0]


def test_limit_counts_pending_not_already_cached_products(monkeypatch):
    conn = FakeConnection(productos=_productos(6))
    order = _hash_order(conn._productos)
    for image_url in order[:2]:
        conn._embeddings[image_url] = (
            np.array([1.0, 0.0], dtype="<f4").tobytes(), 2, ml_embeddings.MODEL_VERSION,
        )
    _stub_pipeline(monkeypatch, conn)
    downloaded = []
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda url: downloaded.append(url) or "azul")

    ml_embeddings.backfill(force=False, use_gpu=True, limit=2, workers=1)

    assert downloaded == order[2:4]


def test_workers_download_concurrently_with_same_results_as_sequential(monkeypatch):
    results = {}
    peaks = {}
    for workers in (1, 4):
        conn = FakeConnection(productos=_productos(12))
        _stub_pipeline(monkeypatch, conn)
        state = {"live": 0, "peak": 0}
        lock = threading.Lock()

        def download(url, state=state, lock=lock):
            with lock:
                state["live"] += 1
                state["peak"] = max(state["peak"], state["live"])
            time.sleep(0.02)
            with lock:
                state["live"] -= 1
            if url.endswith("p005.jpg"):
                raise IOError("boom")
            return "azul"

        monkeypatch.setattr(ml_embeddings, "_download_image", download)
        ml_embeddings.backfill(force=True, use_gpu=True, workers=workers, batch=12)
        results[workers] = _persisted(conn)
        peaks[workers] = state["peak"]

    assert results[1] == results[4]
    assert peaks[1] == 1
    assert 1 < peaks[4] <= 4


def test_failed_download_is_counted_in_the_progress_message(monkeypatch, capsys):
    conn = FakeConnection(productos=_productos(3))
    _stub_pipeline(monkeypatch, conn)

    def download(url):
        if url.endswith("p001.jpg"):
            raise IOError("boom")
        return "azul"

    monkeypatch.setattr(ml_embeddings, "_download_image", download)

    ml_embeddings.backfill(force=True, use_gpu=True, workers=2)

    last = capsys.readouterr().out.strip().splitlines()[-2]
    assert "img/s" in last
    assert "1 fallos de descarga" in last


def test_batched_inference_persists_the_same_attributes_as_the_single_path(monkeypatch):
    def vec(url):
        return np.array([1.0, float(len(url))], dtype="float32")

    model = object()
    monkeypatch.setattr(ml_embeddings, "_load_model", lambda: (model, lambda image: image))
    monkeypatch.setattr(
        ml_embeddings, "_encode_batch",
        lambda m, preprocess, images: [vec(image) for image in images],
    )
    monkeypatch.setattr(
        ml_embeddings, "_compute_embedding", lambda m, preprocess, image: vec(image)
    )
    monkeypatch.setattr(
        ml_embeddings, "classify",
        lambda embedding, categoria=None: dict(_ATTRS, fit="oversize" if embedding[1] > 12 else "regular"),
    )
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda image: "azul")
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda url: url)

    batched = FakeConnection(productos=_productos(7))
    monkeypatch.setattr(ml_embeddings, "_get_connection", lambda: batched)
    ml_embeddings.backfill(force=False, use_gpu=True, batch=3)

    single = FakeConnection(productos=_productos(7))
    monkeypatch.setattr(ml_embeddings, "_get_connection", lambda: single)
    monkeypatch.setattr(
        ml_embeddings, "_encode_batch",
        lambda m, preprocess, images: (_ for _ in ()).throw(RuntimeError("batch unavailable")),
    )
    ml_embeddings.backfill(force=False, use_gpu=True, batch=3)

    assert _persisted(batched) == _persisted(single)
    assert len({v[0] for v in _persisted(batched).values()}) == 1
    assert set(batched._embeddings) == set(single._embeddings)
    for url, (blob, dim, version) in batched._embeddings.items():
        assert blob == single._embeddings[url][0]


def test_batched_inference_runs_one_encode_call_per_chunk_with_only_downloaded_images(monkeypatch):
    sizes = []
    monkeypatch.setattr(ml_embeddings, "_load_model", lambda: (object(), lambda image: image))

    def encode(m, preprocess, images):
        sizes.append(len(images))
        return [np.array([1.0, 0.0], dtype="float32") for _ in images]

    monkeypatch.setattr(ml_embeddings, "_encode_batch", encode)
    conn = FakeConnection(productos=_productos(9))
    _stub_pipeline(monkeypatch, conn)
    order = _hash_order(conn._productos)
    failing = {order[1], order[7]}

    def download(url):
        if url in failing:
            raise IOError("boom")
        return "azul"

    monkeypatch.setattr(ml_embeddings, "_download_image", download)

    ml_embeddings.backfill(force=False, use_gpu=True, batch=5)

    assert sizes == [4, 3]


@pytest.mark.parametrize("flag,value", [
    ("--limit", "0"), ("--limit", "-3"), ("--limit", "abc"),
    ("--batch", "0"), ("--batch", "x"), ("--workers", "0"), ("--workers", "-1"),
])
def test_invalid_numeric_flags_are_rejected(flag, value):
    with pytest.raises(SystemExit) as exc:
        ml_embeddings._parse_backfill_args([flag, value])
    assert exc.value.code == 2


def test_cli_parsing_keeps_the_flags_java_passes_and_defaults():
    args = ml_embeddings._parse_backfill_args(["--force", "--no-gpu"])
    assert args.force and args.no_gpu
    assert args.rubro is None and args.limit is None
    assert args.workers == ml_embeddings._BACKFILL_WORKERS
    assert args.batch == ml_embeddings._BACKFILL_CHUNK_SIZE
    args = ml_embeddings._parse_backfill_args(["--rubro", "indumentaria", "--limit", "500", "--workers", "4", "--batch", "32"])
    assert (args.rubro, args.limit, args.workers, args.batch) == ("indumentaria", 500, 4, 32)

# -*- coding: utf-8 -*-
import json

import numpy as np
import pytest

import ml_embeddings
from _pg_fakes import FakeConnection, seed_embedding



@pytest.fixture(autouse=True)
def _reset_singletons():
    ml_embeddings._model = None
    ml_embeddings._preprocess = None
    ml_embeddings._model_load_attempted = False
    ml_embeddings._prompt_embeddings = None
    ml_embeddings._prompt_embeddings_attempted = False
    yield
    ml_embeddings._model = None
    ml_embeddings._preprocess = None
    ml_embeddings._model_load_attempted = False
    ml_embeddings._prompt_embeddings = None
    ml_embeddings._prompt_embeddings_attempted = False


@pytest.fixture
def fake_conn():
    return FakeConnection(
        productos={
            "http://x/p1": {"imagen_url": "http://x/p1.jpg", "activo": 1,
                             "fit": "", "estampado": "", "escote": "", "color_dominante": ""},
            "http://x/p2": {"imagen_url": "http://x/p2.jpg", "activo": 1,
                             "fit": "", "estampado": "", "escote": "", "color_dominante": ""},
        }
    )


def _use_fake_conn(monkeypatch, conn):
    monkeypatch.setattr(ml_embeddings, "_get_connection", lambda: conn)


def _row(conn, url):
    r = conn._productos[url]
    return (r.get("fit", ""), r.get("estampado", ""), r.get("escote", ""), r.get("color_dominante", ""))


_FAKE_ATTRS = {
    "categoria": "Remera",
    "fit": "oversize",
    "estampado": "estampado",
    "escote": "cuello redondo",
    "genero": "hombre",
    "genImgConf": 0.9,
    "catMLConf": 0.9,
}

_DEGRADED_ATTRS = {
    "categoria": "", "fit": "", "estampado": "", "escote": "", "genero": "unisex",
    "genImgConf": 0.0, "catMLConf": 0.0,
}



def test_backfill_skips_urls_with_a_valid_cached_embedding_unless_forced(monkeypatch, fake_conn):
    seed_embedding(
        fake_conn, "http://x/p1.jpg",
        np.array([1.0, 0.0], dtype="<f4").tobytes(), 2, ml_embeddings.MODEL_VERSION,
    )
    _use_fake_conn(monkeypatch, fake_conn)

    seen_urls = []

    def _fake_embed_images(urls, model_version=None, preloaded_images=None):
        seen_urls.extend(urls)
        return {u: None for u in urls}

    monkeypatch.setattr(ml_embeddings, "embed_images", _fake_embed_images)
    monkeypatch.setattr(
        ml_embeddings, "_download_image", lambda _url: (_ for _ in ()).throw(IOError("skip"))
    )

    ml_embeddings.backfill(force=False, use_gpu=True)

    assert seen_urls == ["http://x/p2.jpg"]


def test_backfill_force_reprocesses_every_url_even_if_cached(monkeypatch, fake_conn):
    seed_embedding(
        fake_conn, "http://x/p1.jpg",
        np.array([1.0, 0.0], dtype="<f4").tobytes(), 2, ml_embeddings.MODEL_VERSION,
    )
    _use_fake_conn(monkeypatch, fake_conn)

    seen_urls = []

    def _fake_embed_images(urls, model_version=None, preloaded_images=None):
        seen_urls.extend(urls)
        return {u: None for u in urls}

    monkeypatch.setattr(ml_embeddings, "embed_images", _fake_embed_images)
    monkeypatch.setattr(
        ml_embeddings, "_download_image", lambda _url: (_ for _ in ()).throw(IOError("skip"))
    )

    ml_embeddings.backfill(force=True, use_gpu=True)

    assert sorted(seen_urls) == ["http://x/p1.jpg", "http://x/p2.jpg"]



def test_backfill_degrades_to_text_only_when_model_unavailable_no_crash(monkeypatch, fake_conn, capsys):
    _use_fake_conn(monkeypatch, fake_conn)
    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {u: None for u in urls},
    )
    monkeypatch.setattr(
        ml_embeddings, "_download_image", lambda _url: (_ for _ in ()).throw(IOError("no model, no image"))
    )

    ml_embeddings.backfill(force=False, use_gpu=True)

    assert _row(fake_conn, "http://x/p1") == ("", "", "", "")
    assert _row(fake_conn, "http://x/p2") == ("", "", "", "")

    out = capsys.readouterr().out
    progress = [json.loads(line) for line in out.strip().splitlines() if line.strip()]
    assert progress[-1] == {"phase": "embedding", "pct": 100, "msg": "backfill completo"}


def test_backfill_persists_additive_columns_only_never_genero_or_categoria(monkeypatch, fake_conn):
    _use_fake_conn(monkeypatch, fake_conn)
    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {
            u: np.array([1.0, 0.0], dtype="float32") for u in urls
        },
    )
    monkeypatch.setattr(ml_embeddings, "classify", lambda embedding, categoria=None: _FAKE_ATTRS)
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda _image: "azul")
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda _url: "fake-pil-image")

    ml_embeddings.backfill(force=True, use_gpu=True)

    assert _row(fake_conn, "http://x/p1") == ("oversize", "estampado", "cuello redondo", "azul")
    assert set(fake_conn._productos["http://x/p1"].keys()) == {
        "imagen_url", "activo", "fit", "estampado", "escote", "color_dominante"
    }


def test_backfill_force_with_model_down_does_not_wipe_existing_attrs(monkeypatch, fake_conn):
    fake_conn._productos["http://x/p1"].update(
        fit="oversize", estampado="estampado", escote="cuello redondo", color_dominante="azul"
    )
    _use_fake_conn(monkeypatch, fake_conn)

    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {
            u: np.array([1.0, 0.0], dtype="float32") for u in urls
        },
    )
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda _url: "fake-pil-image")
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda _image: "verde")

    ml_embeddings.backfill(force=True, use_gpu=True)

    assert _row(fake_conn, "http://x/p1") == ("oversize", "estampado", "cuello redondo", "azul")


def test_backfill_force_preserves_color_when_image_download_fails_but_embedding_is_cached(monkeypatch, fake_conn):
    fake_conn._productos["http://x/p1"].update(
        fit="regular", estampado="liso", escote="con cuello", color_dominante="rojo"
    )
    _use_fake_conn(monkeypatch, fake_conn)

    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {
            u: np.array([1.0, 0.0], dtype="float32") for u in urls
        },
    )
    monkeypatch.setattr(
        ml_embeddings,
        "_download_image",
        lambda _url: (_ for _ in ()).throw(IOError("simulated: transient network failure")),
    )
    monkeypatch.setattr(ml_embeddings, "classify", lambda embedding, categoria=None: _FAKE_ATTRS)

    ml_embeddings.backfill(force=True, use_gpu=True)

    row = _row(fake_conn, "http://x/p1")
    assert row[:3] == ("oversize", "estampado", "cuello redondo")
    assert row[3] == "rojo"


def test_backfill_dedups_shared_imagen_url_across_products(monkeypatch):
    shared_url = "http://x/shared.jpg"
    conn = FakeConnection(
        productos={
            "http://x/p1": {"imagen_url": shared_url, "activo": 1,
                             "fit": "", "estampado": "", "escote": "", "color_dominante": ""},
            "http://x/p2": {"imagen_url": shared_url, "activo": 1,
                             "fit": "", "estampado": "", "escote": "", "color_dominante": ""},
        }
    )
    _use_fake_conn(monkeypatch, conn)

    download_calls = []
    embed_images_calls = []

    def _tracking_download(url):
        download_calls.append(url)
        return "fake-pil-image"

    def _fake_embed_images(urls, model_version=None, preloaded_images=None):
        embed_images_calls.append(list(urls))
        return {u: np.array([1.0, 0.0], dtype="float32") for u in urls}

    monkeypatch.setattr(ml_embeddings, "_download_image", _tracking_download)
    monkeypatch.setattr(ml_embeddings, "embed_images", _fake_embed_images)
    monkeypatch.setattr(ml_embeddings, "classify", lambda embedding, categoria=None: _FAKE_ATTRS)
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda _image: "azul")

    ml_embeddings.backfill(force=False, use_gpu=True)

    assert download_calls == [shared_url]
    assert embed_images_calls == [[shared_url]]

    assert _row(conn, "http://x/p1") == ("oversize", "estampado", "cuello redondo", "azul")
    assert _row(conn, "http://x/p2") == ("oversize", "estampado", "cuello redondo", "azul")


def test_backfill_no_pending_products_emits_single_completion_progress(monkeypatch, capsys):
    conn = FakeConnection(productos={})
    _use_fake_conn(monkeypatch, conn)

    ml_embeddings.backfill(force=False, use_gpu=True)

    out = capsys.readouterr().out
    progress = [json.loads(line) for line in out.strip().splitlines() if line.strip()]
    assert progress == [{"phase": "embedding", "pct": 100, "msg": "sin productos pendientes"}]


def test_backfill_db_connect_failure_degrades_without_raising(monkeypatch, capsys):
    def _boom_connect():
        raise RuntimeError("simulated: could not connect to server")

    monkeypatch.setattr(ml_embeddings, "_get_connection", _boom_connect)

    ml_embeddings.backfill(force=False, use_gpu=True)

    out = capsys.readouterr().out
    progress = [json.loads(line) for line in out.strip().splitlines() if line.strip()]
    assert progress == [
        {"phase": "embedding", "pct": 0, "msg": "error: no se pudo conectar a la base de datos"}
    ]


def test_backfill_use_gpu_false_forces_cpu_only_via_env_var(monkeypatch, fake_conn):
    _use_fake_conn(monkeypatch, fake_conn)
    monkeypatch.delenv("CUDA_VISIBLE_DEVICES", raising=False)
    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {u: None for u in urls},
    )
    monkeypatch.setattr(
        ml_embeddings, "_download_image", lambda _url: (_ for _ in ()).throw(IOError("skip"))
    )

    ml_embeddings.backfill(force=True, use_gpu=False)

    assert ml_embeddings.os.environ.get("CUDA_VISIBLE_DEVICES") == "-1"


def test_backfill_use_gpu_true_does_not_touch_cuda_env_var(monkeypatch, fake_conn):
    _use_fake_conn(monkeypatch, fake_conn)
    monkeypatch.delenv("CUDA_VISIBLE_DEVICES", raising=False)
    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {u: None for u in urls},
    )
    monkeypatch.setattr(
        ml_embeddings, "_download_image", lambda _url: (_ for _ in ()).throw(IOError("skip"))
    )

    ml_embeddings.backfill(force=True, use_gpu=True)

    assert "CUDA_VISIBLE_DEVICES" not in ml_embeddings.os.environ



def test_backfill_batches_embed_images_calls_and_downloads_each_image_once(monkeypatch):
    chunk_size = ml_embeddings._BACKFILL_CHUNK_SIZE
    n = chunk_size * 2 + 5
    productos = {
        f"http://x/p{i}": {"imagen_url": f"http://x/p{i}.jpg", "activo": 1,
                            "fit": "", "estampado": "", "escote": "", "color_dominante": ""}
        for i in range(n)
    }
    conn = FakeConnection(productos=productos)
    monkeypatch.setattr(ml_embeddings, "_get_connection", lambda: conn)

    embed_images_call_sizes = []
    download_counts = {}

    def _fake_embed_images(urls, model_version=None, preloaded_images=None):
        embed_images_call_sizes.append(len(urls))
        return {u: np.array([1.0, 0.0], dtype="float32") for u in urls}

    def _fake_download(url):
        download_counts[url] = download_counts.get(url, 0) + 1
        return "fake-pil-image"

    monkeypatch.setattr(ml_embeddings, "embed_images", _fake_embed_images)
    monkeypatch.setattr(ml_embeddings, "_download_image", _fake_download)
    monkeypatch.setattr(ml_embeddings, "classify", lambda embedding, categoria=None: _DEGRADED_ATTRS)
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda _image: "azul")

    ml_embeddings.backfill(force=False, use_gpu=True)

    assert embed_images_call_sizes == [chunk_size, chunk_size, 5]
    assert len(download_counts) == n
    assert all(count == 1 for count in download_counts.values())


def test_emit_progress_degrades_silently_on_broken_pipe(monkeypatch):
    def _boom_print(*_a, **_kw):
        raise BrokenPipeError("reader closed")

    monkeypatch.setattr("builtins.print", _boom_print)

    ml_embeddings._emit_progress(50, "should not raise")



def test_backfill_passes_text_categoria_to_classify(monkeypatch, fake_conn):
    fake_conn._productos["http://x/p1"]["categoria"] = "Remera"
    fake_conn._productos["http://x/p2"]["categoria"] = None
    _use_fake_conn(monkeypatch, fake_conn)
    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {
            u: np.array([1.0, 0.0], dtype="float32") for u in urls
        },
    )
    seen = []

    def spy(embedding, categoria=None):
        seen.append(categoria)
        return _FAKE_ATTRS

    monkeypatch.setattr(ml_embeddings, "classify", spy)
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda _image: "azul")
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda _url: "fake-pil-image")

    ml_embeddings.backfill(force=True, use_gpu=True)

    assert sorted(seen) == ["", "Remera"]


def test_backfill_abstention_does_not_erase_existing_values(monkeypatch, fake_conn):
    fake_conn._productos["http://x/p1"].update(fit="oversize", estampado="liso", escote="en v")
    _use_fake_conn(monkeypatch, fake_conn)
    monkeypatch.setattr(
        ml_embeddings,
        "embed_images",
        lambda urls, model_version=None, preloaded_images=None: {
            u: np.array([1.0, 0.0], dtype="float32") for u in urls
        },
    )
    abstaining = dict(_FAKE_ATTRS, fit="", estampado="", escote="")
    monkeypatch.setattr(ml_embeddings, "classify", lambda embedding, categoria=None: abstaining)
    monkeypatch.setattr(ml_embeddings, "dominant_color", lambda _image: "azul")
    monkeypatch.setattr(ml_embeddings, "_download_image", lambda _url: "fake-pil-image")

    ml_embeddings.backfill(force=True, use_gpu=True)

    assert _row(fake_conn, "http://x/p1") == ("oversize", "liso", "en v", "azul")
    assert _row(fake_conn, "http://x/p2") == ("", "", "", "azul")


def test_persist_visual_attrs_sql_keeps_existing_value_on_empty():
    import inspect

    source = inspect.getsource(ml_embeddings._persist_visual_attrs)
    for column in ("fit_id", "estampado_id", "escote_id", "color_id"):
        assert f"{column} = COALESCE(EXCLUDED.{column}, producto_visual.{column})" in source

# -*- coding: utf-8 -*-
import json
import sys
import types

import numpy as np
import pytest

import ml_pipeline


class _FakeImage:
    pass


def _install_fake_ml_embeddings(monkeypatch):
    fake = types.ModuleType("ml_embeddings")
    fake.MODEL_VERSION = "fake-v1-e2e"

    fake.calls = {"download": [], "embed_images": [], "classify": [], "dominant_color": []}

    def _download_image(url):
        fake.calls["download"].append(url)
        if "brokenimg" in url:
            raise IOError("simulated broken image download")
        return _FakeImage()

    def embed_images(urls, db_path="scraper.db", model_version=None, preloaded_images=None):
        fake.calls["embed_images"].append(list(urls))
        results = {}
        for url in urls:
            preloaded = (preloaded_images or {}).get(url)
            results[url] = None if preloaded is None else np.ones(4, dtype="float32")
        return results

    def classify(embedding, db_path="scraper.db", categoria=None):
        fake.calls["classify"].append(embedding is not None)
        if embedding is None:
            return {
                "categoria": "", "fit": "", "estampado": "", "escote": "",
                "genero": "", "genImgConf": 0.0, "catMLConf": 0.0,
            }
        return {
            "categoria": "Buzo",
            "fit": "oversize",
            "estampado": "liso",
            "escote": "cuello redondo",
            "genero": "hombre",
            "genImgConf": 0.91,
            "catMLConf": 0.88,
        }

    def dominant_color(image):
        fake.calls["dominant_color"].append(image is not None)
        return "azul"

    fake._download_image = _download_image
    fake.embed_images = embed_images
    fake.classify = classify
    fake.dominant_color = dominant_color

    monkeypatch.setitem(sys.modules, "ml_embeddings", fake)
    return fake


def _fake_predict_category(nombre_to_result):
    def _fake(text_model, le, nombre, confianza_min=0.70):
        for needle, result in nombre_to_result.items():
            if needle in nombre:
                return result
        return None, 0.0

    return _fake


@pytest.fixture
def sample_productos():
    return [
        {
            "url": "https://site.test/remera-nike",
            "nombre": "Remera Nike Negra",
            "precio": 20000,
            "categoria": "Remera",
            "genero": "hombre",
            "img": "https://cdn.test/remera.jpg",
        },
        {
            "url": "https://site.test/buzo-adidas",
            "nombre": "Buzo Adidas Azul",
            "precio": 35000,
            "categoria": "Buzo",
            "genero": "hombre",
            "img": "https://cdn.test/buzo.jpg",
        },
        {
            "url": "https://site.test/gorra-puma",
            "nombre": "Gorra Puma Deportiva",
            "precio": 8000,
            "categoria": "Indumentaria",
            "genero": "mujer",
            "img": "https://cdn.test/gorra.jpg",
        },
        {
            "url": "https://site.test/pantalon-cargo",
            "nombre": "Pantalon Cargo Beige",
            "precio": 27000,
            "categoria": "Pantalón",
            "genero": "",
            "img": "https://cdn.test/pantalon.jpg",
        },
    ]


def test_stage1b_gates_visual_attrs_and_leaks_zero_english(
    tmp_path, monkeypatch, sample_productos
):
    fake_ml_embeddings = _install_fake_ml_embeddings(monkeypatch)

    fake_predict = _fake_predict_category({
        "remera":   ("Remera", 0.95),
        "buzo":     ("Buzo", 0.30),
        "gorra":    ("Indumentaria", 0.95),
        "pantalon": ("Pantalón", 0.95),
    })
    monkeypatch.setattr(ml_pipeline, "predict_category", fake_predict)

    prod_path = tmp_path / "ml_productos.json"
    out_path = tmp_path / "ml_output.json"
    prod_path.write_text(json.dumps(sample_productos), encoding="utf-8")

    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_pipeline.py", str(prod_path), str(out_path)])

    ml_pipeline.main()

    assert out_path.exists()
    output = json.loads(out_path.read_text(encoding="utf-8"))
    scores = output["scores"]

    remera_score = scores["https://site.test/remera-nike"]
    buzo_score = scores["https://site.test/buzo-adidas"]
    gorra_score = scores["https://site.test/gorra-puma"]
    pantalon_score = scores["https://site.test/pantalon-cargo"]

    assert remera_score["fit"] == ""
    assert remera_score["print"] == ""
    assert remera_score["neckline"] == ""
    assert remera_score["color"] == ""
    assert remera_score["generoML"] == ""
    assert remera_score["genImgConf"] == 0.0

    for gated_score in (buzo_score, gorra_score, pantalon_score):
        assert gated_score["fit"] == "oversize"
        assert gated_score["print"] == "liso"
        assert gated_score["neckline"] == "cuello redondo"
        assert gated_score["color"] == "azul"
        assert gated_score["generoML"] == "hombre"
        assert gated_score["genImgConf"] == pytest.approx(0.91)

    for pid, s in scores.items():
        for key in ("fit", "print", "neckline", "color", "generoML", "genImgConf"):
            assert key in s, f"scores[{pid!r}] missing new visual-attr key {key!r}"

    dumped = json.dumps(output, ensure_ascii=False).lower()
    assert "photo of" not in dumped
    assert "a photo" not in dumped

    assert fake_ml_embeddings.calls["download"], "expected at least one image download"
    downloaded_urls = set(fake_ml_embeddings.calls["download"])
    assert "https://cdn.test/remera.jpg" not in downloaded_urls
    assert "https://cdn.test/buzo.jpg" in downloaded_urls
    assert "https://cdn.test/gorra.jpg" in downloaded_urls
    assert "https://cdn.test/pantalon.jpg" in downloaded_urls


def test_stage1b_survives_broken_image_download_without_crashing(
    tmp_path, monkeypatch, sample_productos
):
    _install_fake_ml_embeddings(monkeypatch)

    broken = dict(sample_productos[1])
    broken["img"] = "https://cdn.test/brokenimg.jpg"
    productos = [sample_productos[0], broken]

    fake_predict = _fake_predict_category({
        "remera": ("Remera", 0.95),
        "buzo":   ("Buzo", 0.30),
    })
    monkeypatch.setattr(ml_pipeline, "predict_category", fake_predict)

    prod_path = tmp_path / "ml_productos.json"
    out_path = tmp_path / "ml_output.json"
    prod_path.write_text(json.dumps(productos), encoding="utf-8")
    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_pipeline.py", str(prod_path), str(out_path)])

    ml_pipeline.main()

    output = json.loads(out_path.read_text(encoding="utf-8"))
    buzo_score = output["scores"]["https://site.test/buzo-adidas"]
    assert buzo_score["fit"] == ""
    assert buzo_score["color"] == ""
    assert buzo_score["generoML"] == ""


def test_stage1b_blank_gender_only_trigger_never_overwrites_confident_specific_categoria(
    tmp_path, monkeypatch
):
    fake_ml_embeddings = _install_fake_ml_embeddings(monkeypatch)

    def _classify_different_category(embedding, db_path="scraper.db", categoria=None):
        fake_ml_embeddings.calls["classify"].append(embedding is not None)
        if embedding is None:
            return {
                "categoria": "", "fit": "", "estampado": "", "escote": "",
                "genero": "", "genImgConf": 0.0, "catMLConf": 0.0,
            }
        return {
            "categoria": "Campera",
            "fit": "oversize",
            "estampado": "liso",
            "escote": "cuello redondo",
            "genero": "hombre",
            "genImgConf": 0.91,
            "catMLConf": 0.95,
        }

    fake_ml_embeddings.classify = _classify_different_category

    productos = [
        {
            "url": "https://site.test/remera-confident",
            "nombre": "Remera Nike Negra",
            "precio": 20000,
            "categoria": "Remera",
            "genero": "",
            "img": "https://cdn.test/remera.jpg",
        },
    ]

    fake_predict = _fake_predict_category({
        "remera": ("Remera", 0.90),
    })
    monkeypatch.setattr(ml_pipeline, "predict_category", fake_predict)

    prod_path = tmp_path / "ml_productos.json"
    out_path = tmp_path / "ml_output.json"
    prod_path.write_text(json.dumps(productos), encoding="utf-8")
    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_pipeline.py", str(prod_path), str(out_path)])

    ml_pipeline.main()

    output = json.loads(out_path.read_text(encoding="utf-8"))
    score = output["scores"]["https://site.test/remera-confident"]

    top_prods = output["tendencias"]["topProductos"]
    remera_top = next(
        t for t in top_prods if t["url"] == "https://site.test/remera-confident"
    )
    assert remera_top["categoria"] == "Remera"

    assert score["generoML"] == "hombre"
    assert score["genImgConf"] == pytest.approx(0.91)


def test_stage1b_embed_images_call_site_failure_degrades_to_text_only(
    tmp_path, monkeypatch, sample_productos
):
    fake_ml_embeddings = _install_fake_ml_embeddings(monkeypatch)

    def _raising_embed_images(*args, **kwargs):
        raise RuntimeError("simulated embed_images() failure")

    fake_ml_embeddings.embed_images = _raising_embed_images

    fake_predict = _fake_predict_category({
        "gorra": ("Indumentaria", 0.95),
    })
    monkeypatch.setattr(ml_pipeline, "predict_category", fake_predict)

    prod_path = tmp_path / "ml_productos.json"
    out_path = tmp_path / "ml_output.json"
    prod_path.write_text(json.dumps([sample_productos[2]]), encoding="utf-8")
    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_pipeline.py", str(prod_path), str(out_path)])

    ml_pipeline.main()

    output = json.loads(out_path.read_text(encoding="utf-8"))
    score = output["scores"]["https://site.test/gorra-puma"]
    assert score["fit"] == ""
    assert score["generoML"] == ""
    assert score["color"] == "azul"


def test_stage1b_import_guard_catches_non_import_error(
    tmp_path, monkeypatch, sample_productos
):
    import builtins

    real_import = builtins.__import__

    def _fake_import(name, *args, **kwargs):
        if name == "ml_embeddings":
            raise SyntaxError("simulated corrupt ml_embeddings.py")
        return real_import(name, *args, **kwargs)

    monkeypatch.setattr(builtins, "__import__", _fake_import)

    fake_predict = _fake_predict_category({
        "gorra": ("Indumentaria", 0.95),
    })
    monkeypatch.setattr(ml_pipeline, "predict_category", fake_predict)

    prod_path = tmp_path / "ml_productos.json"
    out_path = tmp_path / "ml_output.json"
    prod_path.write_text(json.dumps([sample_productos[2]]), encoding="utf-8")
    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_pipeline.py", str(prod_path), str(out_path)])

    ml_pipeline.main()

    output = json.loads(out_path.read_text(encoding="utf-8"))
    score = output["scores"]["https://site.test/gorra-puma"]
    assert score["fit"] == ""
    assert score["color"] == ""


def test_stage1b_text_model_still_corrects_a_non_generic_categoria_when_image_did_not_win(
    tmp_path, monkeypatch
):
    _install_fake_ml_embeddings(monkeypatch)

    productos = [
        {
            "url": "https://site.test/remera-text-correct",
            "nombre": "Musculosa Deportiva Negra",
            "precio": 15000,
            "categoria": "Remera",
            "genero": "hombre",
            "img": "https://cdn.test/musculosa.jpg",
        },
    ]

    fake_predict = _fake_predict_category({
        "musculosa": ("Musculosa", 0.95),
    })
    monkeypatch.setattr(ml_pipeline, "predict_category", fake_predict)

    prod_path = tmp_path / "ml_productos.json"
    out_path = tmp_path / "ml_output.json"
    prod_path.write_text(json.dumps(productos), encoding="utf-8")
    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_pipeline.py", str(prod_path), str(out_path)])

    ml_pipeline.main()

    output = json.loads(out_path.read_text(encoding="utf-8"))
    top_prods = output["tendencias"]["topProductos"]
    corrected_top = next(
        t for t in top_prods if t["url"] == "https://site.test/remera-text-correct"
    )
    assert corrected_top["categoria"] == "Musculosa"


def test_stage1b_download_executor_survives_one_failed_url_among_several(
    tmp_path, monkeypatch
):
    fake_ml_embeddings = _install_fake_ml_embeddings(monkeypatch)

    productos = [
        {
            "url": "https://site.test/buzo-ok",
            "nombre": "Buzo Adidas Azul",
            "precio": 35000,
            "categoria": "Buzo",
            "genero": "hombre",
            "img": "https://cdn.test/buzo.jpg",
        },
        {
            "url": "https://site.test/pantalon-broken",
            "nombre": "Pantalon Cargo Beige",
            "precio": 27000,
            "categoria": "Pantalón",
            "genero": "",
            "img": "https://cdn.test/brokenimg.jpg",
        },
        {
            "url": "https://site.test/gorra-ok",
            "nombre": "Gorra Puma Deportiva",
            "precio": 8000,
            "categoria": "Indumentaria",
            "genero": "mujer",
            "img": "https://cdn.test/gorra.jpg",
        },
    ]

    fake_predict = _fake_predict_category({
        "buzo":     ("Buzo", 0.30),
        "pantalon": ("Pantalón", 0.95),
        "gorra":    ("Indumentaria", 0.95),
    })
    monkeypatch.setattr(ml_pipeline, "predict_category", fake_predict)

    prod_path = tmp_path / "ml_productos.json"
    out_path = tmp_path / "ml_output.json"
    prod_path.write_text(json.dumps(productos), encoding="utf-8")
    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_pipeline.py", str(prod_path), str(out_path)])

    ml_pipeline.main()

    output = json.loads(out_path.read_text(encoding="utf-8"))
    scores = output["scores"]

    broken_score = scores["https://site.test/pantalon-broken"]
    assert broken_score["fit"] == ""
    assert broken_score["color"] == ""
    assert broken_score["generoML"] == ""

    for ok_url in (
        "https://site.test/buzo-ok",
        "https://site.test/gorra-ok",
    ):
        ok_score = scores[ok_url]
        assert ok_score["fit"] == "oversize"
        assert ok_score["color"] == "azul"
        assert ok_score["generoML"] == "hombre"

    downloaded_urls = set(fake_ml_embeddings.calls["download"])
    assert downloaded_urls == {
        "https://cdn.test/buzo.jpg",
        "https://cdn.test/brokenimg.jpg",
        "https://cdn.test/gorra.jpg",
    }

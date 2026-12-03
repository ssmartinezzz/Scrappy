# -*- coding: utf-8 -*-
import numpy as np
import pytest

import ml_embeddings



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


def _all_spanish_labels():
    labels = {}
    for signal, entries in ml_embeddings.PROMPTS.items():
        allowed = {label for _english, label in entries}
        allowed.add("")
        labels[signal] = allowed
    labels["genero"].add("unisex")
    return labels


def _one_hot_prompt_embeddings():
    dim = max(len(entries) for entries in ml_embeddings.PROMPTS.values())
    fake = {}
    for signal, entries in ml_embeddings.PROMPTS.items():
        vectors = []
        for i, (_english, label) in enumerate(entries):
            v = np.zeros(dim, dtype="float32")
            v[i] = 1.0
            vectors.append((label, v))
        fake[signal] = vectors
    return fake, dim



def test_prompts_visual_attr_labels_match_pr1_visualattrs_vocabulary():
    visual_attrs_vocabulary = {
        "fit": {"oversize", "entallado", "regular"},
        "estampado": {"estampado", "liso"},
        "escote": {"cuello redondo", "en v", "capucha", "con cuello"},
    }
    for signal, allowed_labels in visual_attrs_vocabulary.items():
        actual_labels = {label for _english, label in ml_embeddings.PROMPTS[signal]}
        assert actual_labels == allowed_labels, (
            f"PROMPTS[{signal!r}] labels {actual_labels} must exactly match "
            f"Product.VisualAttrs' javadoc vocabulary {allowed_labels}"
        )
    escote_labels = dict(ml_embeddings.PROMPTS["escote"])
    v_neck_english = "a photo of a garment with a v-shaped neckline"
    assert escote_labels[v_neck_english] == "en v"



def _categoria_vocabulary_from_java_category_classifier():
    return {
        "Zapatilla Running", "Zapatilla Entrenamiento", "Zapatilla Skate", "Zapatilla Trekking",
        "Zapatilla Urbana", "Sneaker", "Zapatilla",
        "Botines", "Borcego", "Pantufla", "Zapato", "Mocasin", "Sandalia",
        "Ojotas", "Botas",
        "Calzoncillos", "Bombacha", "Corpino", "Malla",
        "Puffer", "Piloto", "Traje", "Saco", "Chaleco", "Campera",
        "Sweater", "Buzo", "Casaca", "Chomba", "Musculosa", "Camisa",
        "Remera",
        "Calza", "Baggy", "Jean", "Jogging", "Bermuda", "Short", "Vestido",
        "Enterito", "Pollera", "Pantalón",
        "Billetera", "Riñonera", "Mochila", "Bolso", "Cinturón", "Bufanda",
        "Guantes", "Lentes", "Gorro", "Gorra", "Medias",
    }


def test_prompts_categoria_labels_match_category_classifier_fine_vocabulary():
    expected = _categoria_vocabulary_from_java_category_classifier()
    actual = {label for _english, label in ml_embeddings.PROMPTS["categoria"]}
    assert actual == expected, (
        f"PROMPTS['categoria'] labels drifted from the CategoryClassifier.java "
        f"pin.\nMissing: {expected - actual}\nUnexpected: {actual - expected}"
    )


def test_prompts_categoria_has_no_duplicate_spanish_labels_or_english_prompts():
    entries = ml_embeddings.PROMPTS["categoria"]
    spanish_labels = [label for _english, label in entries]
    english_prompts = [english for english, _label in entries]
    assert len(spanish_labels) == len(set(spanish_labels)), "duplicate Spanish categoria label"
    assert len(english_prompts) == len(set(english_prompts)), "duplicate English categoria prompt"


def test_prompts_categoria_english_prompts_never_equal_a_spanish_label():
    entries = ml_embeddings.PROMPTS["categoria"]
    spanish_labels = {label for _english, label in entries}
    for english, _label in entries:
        assert english not in spanish_labels
        assert english.startswith("a photo of")



def test_classify_above_threshold_uses_only_closed_spanish_labels(monkeypatch):
    fake_prompts, dim = _one_hot_prompt_embeddings()
    monkeypatch.setattr(ml_embeddings, "_get_prompt_embeddings", lambda db_path="scraper.db": fake_prompts)

    aligned = np.zeros(dim, dtype="float32")
    aligned[0] = 1.0

    result = ml_embeddings.classify(aligned)

    allowed = _all_spanish_labels()
    english_texts = {e for entries in ml_embeddings.PROMPTS.values() for e, _label in entries}
    for signal in ("categoria", "fit", "estampado", "escote", "genero"):
        expected = "" if signal == "fit" else ml_embeddings.PROMPTS[signal][0][1]
        assert result[signal] == expected
        assert result[signal] in allowed[signal]
        assert result[signal] not in english_texts
    assert result["catMLConf"] == pytest.approx(1.0)
    assert result["genImgConf"] == pytest.approx(1.0)


def test_classify_below_threshold_abstains_to_empty_and_genero_to_unisex(monkeypatch):
    fake_prompts, dim = _one_hot_prompt_embeddings()
    monkeypatch.setattr(ml_embeddings, "_get_prompt_embeddings", lambda db_path="scraper.db": fake_prompts)

    flat = np.zeros(dim, dtype="float32")

    result = ml_embeddings.classify(flat)

    allowed = _all_spanish_labels()
    assert result["categoria"] == ""
    assert result["fit"] == ""
    assert result["estampado"] == ""
    assert result["escote"] == ""
    assert result["genero"] == "unisex"
    assert result["catMLConf"] == 0.0
    for signal in ("categoria", "fit", "estampado", "escote", "genero"):
        assert result[signal] in allowed[signal]


def test_classify_catMLConf_reflects_score_even_when_categoria_abstains(monkeypatch):
    fake_prompts, dim = _one_hot_prompt_embeddings()
    monkeypatch.setattr(ml_embeddings, "_get_prompt_embeddings", lambda db_path="scraper.db": fake_prompts)

    weak = np.zeros(dim, dtype="float32")
    weak[0] = 0.1

    result = ml_embeddings.classify(weak)

    assert result["categoria"] == ""
    assert result["catMLConf"] == pytest.approx(0.1)
    assert result["catMLConf"] != 0.0



def test_classify_degrades_to_all_empty_when_embedding_is_none():
    def _boom(*_a, **_kw):
        raise AssertionError("prompt embeddings should never be computed without an image embedding")

    import ml_embeddings as m

    orig = m._get_prompt_embeddings
    m._get_prompt_embeddings = _boom
    try:
        result = ml_embeddings.classify(None)
    finally:
        m._get_prompt_embeddings = orig

    assert result == {
        "categoria": "",
        "fit": "",
        "estampado": "",
        "escote": "",
        "genero": "",
        "genImgConf": 0.0,
        "catMLConf": 0.0,
    }


def test_classify_degrades_to_all_empty_when_prompt_embeddings_unavailable(monkeypatch):
    monkeypatch.setattr(ml_embeddings, "_get_prompt_embeddings", lambda db_path="scraper.db": None)

    result = ml_embeddings.classify(np.array([1.0, 0.0, 0.0], dtype="float32"))

    assert result == {
        "categoria": "",
        "fit": "",
        "estampado": "",
        "escote": "",
        "genero": "",
        "genImgConf": 0.0,
        "catMLConf": 0.0,
    }


def test_classify_catches_unexpected_failure_and_degrades_to_empty(monkeypatch):
    def _boom_prompts(db_path="scraper.db"):
        return {"categoria": "not-a-list-of-tuples"}

    monkeypatch.setattr(ml_embeddings, "_get_prompt_embeddings", _boom_prompts)

    result = ml_embeddings.classify(np.array([1.0, 0.0], dtype="float32"))

    assert result["categoria"] == ""
    assert result["genero"] == ""



class _FakeImage:
    def __init__(self, colors):
        self._colors = colors

    def convert(self, _mode):
        return self

    def resize(self, _size):
        return self

    def getcolors(self, _maxcolors):
        return self._colors


def test_dominant_color_returns_value_from_fixed_spanish_palette():
    image = _FakeImage([(5, (250, 250, 250)), (50, (10, 10, 10))])

    color = ml_embeddings.dominant_color(image)

    assert color in ml_embeddings.COLOR_PALETTE
    assert color == "negro"


def test_dominant_color_never_calls_the_vision_language_model(monkeypatch):
    def _boom_load(*_a, **_kw):
        raise AssertionError("dominant_color must never touch the SigLIP model")

    monkeypatch.setattr(ml_embeddings, "_load_model", _boom_load)
    monkeypatch.setattr(ml_embeddings, "_get_prompt_embeddings", _boom_load)

    image = _FakeImage([(10, (30, 80, 180))])

    assert ml_embeddings.dominant_color(image) == "azul"


def test_dominant_color_degrades_to_empty_on_broken_image():
    class _BrokenImage:
        def convert(self, _mode):
            raise IOError("simulated: corrupted image data")

    assert ml_embeddings.dominant_color(_BrokenImage()) == ""


def test_dominant_color_degrades_to_empty_when_no_pixel_data():
    assert ml_embeddings.dominant_color(_FakeImage([])) == ""



def _scaled_vector(dim, index, strength):
    v = np.zeros(dim, dtype="float32")
    v[index] = strength
    return v


def _install_prompts(monkeypatch, scale=91.86):
    fake_prompts, dim = _one_hot_prompt_embeddings()
    monkeypatch.setattr(ml_embeddings, "_get_prompt_embeddings", lambda db_path="scraper.db": fake_prompts)
    monkeypatch.setattr(ml_embeddings, "_logit_scale", scale)
    return dim


def test_estampado_and_escote_assigned_when_softmax_prob_reaches_threshold(monkeypatch):
    dim = _install_prompts(monkeypatch)
    result = ml_embeddings.classify(_scaled_vector(dim, 0, 0.05))
    assert result["estampado"] == "estampado"
    assert result["escote"] == "cuello redondo"


def test_estampado_and_escote_abstain_below_threshold(monkeypatch):
    dim = _install_prompts(monkeypatch)
    weak = np.zeros(dim, dtype="float32")
    weak[0] = 0.003
    result = ml_embeddings.classify(weak)
    assert result["estampado"] == ""
    assert result["escote"] == ""


def test_softmax_threshold_boundary_on_estampado(monkeypatch):
    import math

    dim = _install_prompts(monkeypatch)
    need = math.log(0.80 / 0.20) / 91.86
    above = ml_embeddings.classify(_scaled_vector(dim, 0, need * 1.05))
    below = ml_embeddings.classify(_scaled_vector(dim, 0, need * 0.95))
    assert above["estampado"] == "estampado"
    assert below["estampado"] == ""


def test_fit_is_never_assigned_even_with_dominant_score(monkeypatch):
    dim = _install_prompts(monkeypatch)
    assert ml_embeddings.THRESHOLDS["fit"]["min_prob"] is None
    for index in range(3):
        result = ml_embeddings.classify(_scaled_vector(dim, index, 1.0))
        assert result["fit"] == ""


def test_categoria_and_genero_keep_raw_cosine_behaviour(monkeypatch):
    dim = _install_prompts(monkeypatch)
    strong = ml_embeddings.classify(_scaled_vector(dim, 0, 0.3))
    assert strong["categoria"] == ml_embeddings.PROMPTS["categoria"][0][1]
    assert strong["catMLConf"] == pytest.approx(0.3)
    assert strong["genero"] == "hombre"
    assert strong["genImgConf"] == pytest.approx(0.3)
    weak = ml_embeddings.classify(_scaled_vector(dim, 0, 0.1))
    assert weak["categoria"] == ""
    assert weak["catMLConf"] == pytest.approx(0.1)
    assert weak["genero"] == "unisex"


@pytest.mark.parametrize("categoria,estampado,escote", [
    ("Remera", "estampado", "cuello redondo"),
    ("Zapatilla", "", ""),
    ("Medias", "", ""),
    ("Otros", "", ""),
    ("", "", ""),
    ("Pantalón", "estampado", ""),
    ("Traje Deportivo", "estampado", ""),
    ("Top Deportivo", "estampado", "cuello redondo"),
    (None, "estampado", "cuello redondo"),
])
def test_categoria_gating_of_estampado_and_escote(monkeypatch, categoria, estampado, escote):
    dim = _install_prompts(monkeypatch)
    result = ml_embeddings.classify(_scaled_vector(dim, 0, 0.3), categoria=categoria)
    assert result["estampado"] == estampado
    assert result["escote"] == escote
    assert result["fit"] == ""


def test_gating_does_not_touch_categoria_or_genero(monkeypatch):
    dim = _install_prompts(monkeypatch)
    embedding = _scaled_vector(dim, 0, 0.3)
    gated = ml_embeddings.classify(embedding, categoria="Zapatilla")
    ungated = ml_embeddings.classify(embedding)
    for key in ("categoria", "genero", "genImgConf", "catMLConf"):
        assert gated[key] == ungated[key]

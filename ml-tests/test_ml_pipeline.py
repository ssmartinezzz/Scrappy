# -*- coding: utf-8 -*-
import numpy as np

import ml_pipeline



def test_gate_fires_on_low_text_confidence():
    assert ml_pipeline.needs_image_fallback(0.50, "Remera", "hombre") is True


def test_gate_fires_on_generic_category_even_with_high_confidence():
    assert ml_pipeline.needs_image_fallback(0.99, "Indumentaria", "hombre") is True
    assert ml_pipeline.needs_image_fallback(0.99, "Ropa", "mujer") is True
    assert ml_pipeline.needs_image_fallback(0.99, "General", "hombre") is True
    assert ml_pipeline.needs_image_fallback(0.99, "", "hombre") is True


def test_gate_fires_on_blank_gender_even_when_text_is_confident_and_specific():
    assert ml_pipeline.needs_image_fallback(0.95, "Remera", "") is True
    assert ml_pipeline.needs_image_fallback(0.95, "Remera", "   ") is True


def test_gate_bypasses_when_text_confident_specific_and_gender_present():
    assert ml_pipeline.needs_image_fallback(0.90, "Remera", "hombre") is False
    assert ml_pipeline.needs_image_fallback(0.75, "Zapatilla Running", "mujer") is False


def test_gate_boundary_at_exactly_0_75_bypasses():
    assert ml_pipeline.needs_image_fallback(0.75, "Remera", "hombre") is False


def test_gate_uses_module_level_genericas_by_default():
    assert "indumentaria" in ml_pipeline.GENERICAS
    assert "general" in ml_pipeline.GENERICAS
    assert "ropa" in ml_pipeline.GENERICAS
    assert "pc & tech" in ml_pipeline.GENERICAS
    assert "tecnologia" in ml_pipeline.GENERICAS
    assert "" in ml_pipeline.GENERICAS


def test_gate_accepts_explicit_genericas_override():
    custom = frozenset({"custom-generic"})
    assert ml_pipeline.needs_image_fallback(0.99, "custom-generic", "hombre", genericas=custom) is True
    assert ml_pipeline.needs_image_fallback(0.99, "indumentaria", "hombre", genericas=custom) is False



def _pts(*precios):
    return [{'fecha': '2026-10-%02d' % (i + 1), 'precio': p} for i, p in enumerate(precios)]


def test_flat_history_is_not_a_historical_low():
    hist = ml_pipeline.HistoricalAnalysis(_pts(5000, 5000, 5000, 5000))
    assert hist.is_historical_low(5000) is False


def test_price_that_dropped_below_an_earlier_price_is_a_historical_low():
    hist = ml_pipeline.HistoricalAnalysis(_pts(8000, 8000, 5000))
    assert hist.is_historical_low(5000) is True


def test_historical_low_is_scale_invariant():
    for factor in (0.01, 1, 1000):
        flat = ml_pipeline.HistoricalAnalysis(_pts(*[p * factor for p in (5, 5, 5)]))
        moved = ml_pipeline.HistoricalAnalysis(_pts(*[p * factor for p in (8, 8, 5)]))
        assert flat.is_historical_low(5 * factor) is False
        assert moved.is_historical_low(5 * factor) is True



def _badges(**over):
    args = dict(hist=False, comp=10, mz=-2.0, cheap=True, alta=False, trend='estable',
                exp=False, ratio=0.0, desc_pct=0.0, es_oferta_real=False)
    args.update(over)
    return ml_pipeline.assign_badges(**args)


def test_below_market_alone_is_not_enough():
    assert 'below_market' not in _badges()


def test_below_market_is_kept_when_the_price_is_a_historical_low():
    assert 'below_market' in _badges(hist=True)


def test_below_market_is_kept_with_a_verified_deal():
    assert 'below_market' in _badges(es_oferta_real=True)


def test_below_market_is_kept_when_the_price_is_dropping():
    assert 'below_market' in _badges(trend='bajando')


def test_dropping_corroboration_needs_the_price_dropping_condition_itself():
    assert 'below_market' not in _badges(trend='bajando', comp=45, cheap=True)


def test_corroboration_does_not_create_below_market_on_its_own():
    assert 'below_market' not in _badges(hist=True, cheap=False, comp=30, mz=0.0)


def test_below_market_corroboration_is_scale_invariant():
    st_precios = [100, 120, 150, 180, 200, 260, 300, 400, 900]
    for factor in (0.01, 1, 1000):
        st = ml_pipeline.PriceStats([p * factor for p in st_precios])
        x = 100 * factor
        got = ml_pipeline.assign_badges(
            hist=True, comp=st.composite_score(x), mz=st.z_score_modified(x),
            cheap=st.is_cheap_outlier(x), alta=False, trend='estable',
            exp=st.is_expensive_outlier(x), ratio=0.0, desc_pct=0.0, es_oferta_real=False)
        assert ('below_market' in got) == ('below_market' in _scaled_reference(st_precios))


def _scaled_reference(precios):
    st = ml_pipeline.PriceStats(precios)
    x = precios[0]
    return ml_pipeline.assign_badges(
        hist=True, comp=st.composite_score(x), mz=st.z_score_modified(x),
        cheap=st.is_cheap_outlier(x), alta=False, trend='estable',
        exp=st.is_expensive_outlier(x), ratio=0.0, desc_pct=0.0, es_oferta_real=False)


class _ModeloConUnaClase:
    def __init__(self, etiqueta):
        self.classes_ = [etiqueta]

    def predict_proba(self, _nombres):
        return np.array([[1.0]])


def test_a_model_trained_before_the_rename_predicts_networking():
    modelo = _ModeloConUnaClase('Red')
    assert ml_pipeline.predict_category(modelo, modelo, 'Router Tp-Link Archer C6') == ('Networking', 1.0)


def test_models_trained_before_the_pad_merge_predict_mousepad_y_mat():
    for etiqueta in ('Mousepad', 'Mat Escritorio'):
        modelo = _ModeloConUnaClase(etiqueta)
        assert ml_pipeline.predict_category(modelo, modelo, 'Mouse Pad Fantech MP64') == ('Mousepad y Mat', 1.0)


def test_other_labels_pass_through():
    modelo = _ModeloConUnaClase('Cable')
    assert ml_pipeline.predict_category(modelo, modelo, 'Cable HDMI 2 m') == ('Cable', 1.0)

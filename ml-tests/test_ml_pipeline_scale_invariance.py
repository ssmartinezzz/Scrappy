# -*- coding: utf-8 -*-
import ml_pipeline
import pytest

SILLAS = [260990, 399900, 489990, 589990, 599000, 799000, 799000,
          999990, 999990, 1259990, 2999000]
ESCRITORIOS = [399000, 449100, 499000, 599000, 799000, 999000,
               1099990, 1199990, 1999990, 2099990, 2399000]

FACTORES = [0.01, 10, 100, 1000]


def _evaluar(precios, x, hist=False, trend=None, es_oferta_real=False):
    st = ml_pipeline.PriceStats(precios)
    comp = st.composite_score(x)
    mz = st.z_score_modified(x)
    badges = ml_pipeline.assign_badges(
        hist=hist, comp=comp, mz=mz,
        cheap=st.is_cheap_outlier(x), alta=False, trend=trend,
        exp=st.is_expensive_outlier(x), ratio=0.0, desc_pct=0.0,
        es_oferta_real=es_oferta_real)
    return comp, badges, st.price_segment(x)


@pytest.mark.parametrize("factor", FACTORES)
@pytest.mark.parametrize("precios", [SILLAS, ESCRITORIOS], ids=["sillas", "escritorios"])
def test_badges_no_cambian_al_escalar_la_distribucion(precios, factor):
    escalada = [v * factor for v in precios]
    for p in precios:
        assert _evaluar(precios, p) == _evaluar(escalada, p * factor), (
            "el producto de $%s cambia de badge al escalar la distribucion x%s "
            "-> hay un threshold denominado en pesos" % (p, factor))


CORROBORACIONES = {
    "minimo_historico": dict(hist=True),
    "oferta_real": dict(es_oferta_real=True),
    "bajando": dict(trend="bajando"),
}


@pytest.mark.parametrize("factor", FACTORES)
@pytest.mark.parametrize("corroboracion", list(CORROBORACIONES))
def test_badges_corroborados_no_cambian_al_escalar_y_below_market_aparece(corroboracion, factor):
    kw = CORROBORACIONES[corroboracion]
    con_below_market = 0
    for precios in (SILLAS, ESCRITORIOS):
        escalada = [v * factor for v in precios]
        for p in precios:
            base = _evaluar(precios, p, **kw)
            esc = _evaluar(escalada, p * factor, **kw)
            assert base == esc, (
                "el producto de $%s cambia de badge al escalar la distribucion x%s "
                "-> hay un threshold denominado en pesos" % (p, factor))
            con_below_market += "below_market" in esc[1]
    assert con_below_market > 0, (
        "ningun producto escalado x%s recibe below_market con %s: el barrido no cubre el badge"
        % (factor, corroboracion))


def test_el_segmento_de_precio_tampoco_tiene_escala():
    for factor in FACTORES:
        st1 = ml_pipeline.PriceStats(SILLAS)
        st2 = ml_pipeline.PriceStats([v * factor for v in SILLAS])
        for p in SILLAS:
            assert st1.price_segment(p) == st2.price_segment(p * factor)


def test_la_moda_es_la_unica_excepcion_y_esta_fuera_del_scoring():
    st = ml_pipeline.PriceStats(SILLAS)
    achicada = ml_pipeline.PriceStats([v * 0.001 for v in SILLAS])

    assert achicada.mode * 1000 != pytest.approx(st.mode, rel=1e-9), (
        "si la moda escalara, el piso de bin_size en _calc_mode ya no estaria")

    for p in SILLAS:
        assert _evaluar(SILLAS, p) == _evaluar([v * 0.001 for v in SILLAS], p * 0.001)


def test_los_extremos_reales_reciben_el_badge_correcto():
    _, badges_barato, seg_barato = _evaluar(SILLAS, 260990, hist=True)
    _, badges_caro, seg_caro = _evaluar(SILLAS, 2999000)

    assert "below_market" in badges_barato
    assert "above_market" not in badges_barato
    assert seg_barato == "budget"

    assert "above_market" in badges_caro
    assert "below_market" not in badges_caro
    assert seg_caro == "luxury"


def test_una_categoria_por_debajo_del_minimo_de_muestra_se_abstiene():
    minusculo = [p for p in SILLAS if p <= 300_000]
    assert len(minusculo) < ml_pipeline.PriceStats.MIN_SAMPLE

    st = ml_pipeline.PriceStats(minusculo)
    assert st.is_cheap_outlier(minusculo[0]) is False
    assert st.is_expensive_outlier(minusculo[0]) is False
    assert st.price_segment(minusculo[0]) == "standard"

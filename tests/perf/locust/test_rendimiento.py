from __future__ import annotations

import pytest

from carga import PRESUPUESTO, BaselineUser, CatalogoUser, LoginUser


def dentro_de_presupuesto(medicion) -> None:
    fallas = []

    assert medicion.requests > 0, "cero requests: el test no llegó a correr"
    assert medicion.tasa_de_error <= 0.01, (
        f"{medicion.fallos} fallos en {medicion.requests} requests "
        f"({medicion.tasa_de_error:.1%})\n{medicion.tabla()}"
    )

    for nombre, techo in PRESUPUESTO.items():
        p95 = medicion.p95(nombre)
        if p95 is not None and p95 > techo:
            fallas.append(f"  {nombre}: p95 {p95:.0f} ms > presupuesto {techo} ms")

    assert not fallas, "presupuesto de latencia excedido:\n" + "\n".join(fallas)


def test_baseline(correr_carga):
    medicion = correr_carga(BaselineUser, usuarios=1, spawn_rate=1, segundos=30)

    sin_muestras = [n for n in PRESUPUESTO if n != "login" and medicion.p95(n) is None]
    assert not sin_muestras, f"sin una sola muestra, no hay baseline: {sin_muestras}"
    dentro_de_presupuesto(medicion)


def test_login_bajo_concurrencia(correr_carga):
    medicion = correr_carga(LoginUser, usuarios=10, spawn_rate=2, segundos=60)

    p95 = medicion.p95("login")
    assert p95 is not None, "el login no registró ni una muestra"
    assert p95 <= PRESUPUESTO["login"], (
        f"login: p95 {p95:.0f} ms > presupuesto {PRESUPUESTO['login']} ms"
    )


@pytest.mark.lento
def test_carga_esperada(correr_carga):
    medicion = correr_carga(CatalogoUser, usuarios=20, spawn_rate=2, segundos=180)
    dentro_de_presupuesto(medicion)


@pytest.mark.lento
def test_stress(correr_carga):
    medicion = correr_carga(CatalogoUser, usuarios=200, spawn_rate=1, segundos=300)

    assert medicion.requests > 0, "cero requests: el test no llegó a correr"
    print(f"tasa de error bajo 200 usuarios: {medicion.tasa_de_error:.1%}")


@pytest.mark.lento
def test_spike(correr_carga):
    medicion = correr_carga(CatalogoUser, usuarios=150, spawn_rate=150, segundos=120)

    assert medicion.requests > 0, "cero requests: el test no llegó a correr"
    assert medicion.tasa_de_error <= 0.05, (
        f"el pico produjo {medicion.tasa_de_error:.1%} de errores "
        f"({medicion.fallos}/{medicion.requests})\n{medicion.tabla()}"
    )

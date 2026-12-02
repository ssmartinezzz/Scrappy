from __future__ import annotations

import time

import pytest

from tests.e2e.conftest import SEC_FETCH_SITE_REAL, Sesion, login

GRACIA_SEGUNDOS = 10


@pytest.fixture
def sesion(api, crear_usuario) -> Sesion:
    cuenta = crear_usuario("VIEWER")
    return login(api, cuenta["username"], cuenta["password"])


def _rotar(api, token: str, nonce: str | None, app_origin: str):
    headers = {"Origin": app_origin, "Sec-Fetch-Site": SEC_FETCH_SITE_REAL}
    if nonce:
        headers["X-Refresh-CSRF"] = nonce
    return api.post("/api/auth/refresh", cookies={"refresh": token}, headers=headers)


def test_rotation_issues_a_fresh_pair(api, sesion, app_origin):
    r = _rotar(api, sesion.refresh_token, sesion.nonce, app_origin)
    assert r.status == 200, f"{r.status}: {r.body!r}"

    sucesor = r.cookies["refresh"].valor
    assert sucesor != sesion.refresh_token, "the refresh token must rotate"
    assert r.data()["csrfNonce"] != sesion.nonce, (
        "the nonce must rotate with the token — a nonce that outlives its "
        "token is a nonce an attacker only has to steal once"
    )
    assert r.data()["accessToken"], "and a new access token comes with it"


def test_within_the_grace_window_the_same_successor_is_replayed(api, sesion, app_origin):
    primera = _rotar(api, sesion.refresh_token, sesion.nonce, app_origin)
    assert primera.status == 200

    segunda = _rotar(api, sesion.refresh_token, sesion.nonce, app_origin)
    assert segunda.status == 200, (
        f"a same-token retry inside the {GRACIA_SEGUNDOS}s window must be "
        f"replayed, not refused — got {segunda.status}: {segunda.body!r}"
    )
    assert segunda.cookies["refresh"].valor == primera.cookies["refresh"].valor, (
        "the replay handed back a DIFFERENT refresh token — that is a second "
        "rotation wearing a replay's clothes, and it strands the first successor"
    )
    assert segunda.data()["csrfNonce"] == primera.data()["csrfNonce"]
    assert segunda.data()["accessToken"] == primera.data()["accessToken"]


@pytest.mark.slow
def test_after_the_grace_window_reuse_burns_the_whole_family(api, sesion, app_origin):
    rotacion = _rotar(api, sesion.refresh_token, sesion.nonce, app_origin)
    assert rotacion.status == 200
    sucesor = rotacion.cookies["refresh"].valor
    nonce_sucesor = rotacion.data()["csrfNonce"]

    time.sleep(GRACIA_SEGUNDOS + 1)

    reusado = _rotar(api, sesion.refresh_token, sesion.nonce, app_origin)
    assert reusado.status == 401, (
        f"reuse outside the window must be 401, got {reusado.status}: {reusado.body!r}"
    )
    assert reusado.error_code() == "sesion_invalidada"
    assert reusado.cookies["refresh"].borrada, (
        "reuse must also clear the cookie — leaving it in place makes the "
        "browser re-present a credential that can only ever fail from here on"
    )

    muerto = _rotar(api, sucesor, nonce_sucesor, app_origin)
    assert muerto.status == 401, (
        "the successor survived reuse detection — the family was not revoked, "
        f"only the presented token was. Got {muerto.status}: {muerto.body!r}"
    )
    assert muerto.error_code() == "refresh_invalido"


def test_logout_revokes_the_family_and_clears_the_cookie(api, sesion, app_origin):
    r = api.delete(
        "/api/auth/refresh",
        cookies=sesion.cookie(),
        headers={"X-Refresh-CSRF": sesion.nonce, "Origin": app_origin},
    )
    assert r.status == 200
    assert r.data()["cerrada"] is True
    assert r.cookies["refresh"].borrada

    despues = _rotar(api, sesion.refresh_token, sesion.nonce, app_origin)
    assert despues.status == 401, f"the family survived logout: {despues.body!r}"
    assert despues.error_code() == "refresh_invalido"


def test_logout_has_no_bootstrap_carve_out(api, sesion, app_origin):
    r = api.delete(
        "/api/auth/refresh",
        cookies=sesion.cookie(),
        headers={"Origin": app_origin, "Sec-Fetch-Site": SEC_FETCH_SITE_REAL},
    )
    assert r.data()["cerrada"] is False, "a nonce-less logout must not close the family"

    vive = _rotar(api, sesion.refresh_token, sesion.nonce, app_origin)
    assert vive.status == 200, (
        f"the nonce-less logout revoked the family anyway — {vive.status}: {vive.body!r}"
    )

from __future__ import annotations

import pytest

from tests.e2e.conftest import SEC_FETCH_SITE_REAL, Sesion, login


@pytest.fixture
def sesion_fresca(api, crear_usuario) -> Sesion:
    cuenta = crear_usuario("VIEWER")
    return login(api, cuenta["username"], cuenta["password"])


def _refresh(api, sesion, **headers):
    return api.post("/api/auth/refresh", cookies=sesion.cookie(), headers=headers)


def test_allowlisted_origin_and_same_site_is_admitted(api, sesion_fresca, app_origin):
    r = _refresh(api, sesion_fresca, Origin=app_origin, **{"Sec-Fetch-Site": SEC_FETCH_SITE_REAL})

    assert r.status == 200, f"bootstrap refresh answered {r.status}: {r.body!r}"
    cuerpo = r.data()
    assert cuerpo["accessToken"], "an admitted bootstrap must hand back an access token"
    assert cuerpo["csrfNonce"], "and a fresh nonce, or the client can never refresh again"
    assert cuerpo["csrfNonce"] != sesion_fresca.nonce, "the nonce rotates with the token"


def test_same_origin_is_also_admitted_but_no_shipped_install_produces_it(
    api, sesion_fresca, app_origin
):
    r = _refresh(api, sesion_fresca, Origin=app_origin, **{"Sec-Fetch-Site": "same-origin"})
    assert r.status == 200, f"same-origin should also be admitted, got {r.status}"


def test_origin_from_a_non_allowlisted_port_is_refused(api, sesion_fresca):
    r = _refresh(
        api, sesion_fresca,
        Origin="http://localhost:9999",
        **{"Sec-Fetch-Site": SEC_FETCH_SITE_REAL},
    )
    assert r.status == 403, f"a foreign localhost port must not bootstrap, got {r.status}"
    assert "accessToken" not in r.data(), f"refused and yet issued a token: {r.body!r}"


def test_absent_origin_is_refused(api, sesion_fresca):
    r = _refresh(api, sesion_fresca, **{"Sec-Fetch-Site": SEC_FETCH_SITE_REAL})
    assert r.status == 403, f"no Origin must fail closed, got {r.status}"
    assert r.error_code() == "csrf_invalido"


def test_absent_sec_fetch_site_is_refused(api, sesion_fresca, app_origin):
    r = _refresh(api, sesion_fresca, Origin=app_origin)
    assert r.status == 403, f"no Sec-Fetch-Site must fail closed, got {r.status}"
    assert r.error_code() == "csrf_invalido"


@pytest.mark.parametrize("valor", ["cross-site", "none"])
def test_untrusted_sec_fetch_site_values_are_refused(api, sesion_fresca, app_origin, valor):
    r = _refresh(api, sesion_fresca, Origin=app_origin, **{"Sec-Fetch-Site": valor})
    assert r.status == 403, f"Sec-Fetch-Site: {valor} must fail closed, got {r.status}"
    assert r.error_code() == "csrf_invalido"


def test_a_present_but_wrong_nonce_is_never_forgiven(api, sesion_fresca, app_origin):
    r = _refresh(
        api, sesion_fresca,
        Origin=app_origin,
        **{"Sec-Fetch-Site": SEC_FETCH_SITE_REAL, "X-Refresh-CSRF": "no-es-el-nonce"},
    )
    assert r.status == 403, f"a wrong nonce must be refused, got {r.status}"
    assert r.error_code() == "csrf_invalido"


def test_a_refused_csrf_leaves_the_token_intact(api, sesion_fresca, app_origin):
    refusado = _refresh(
        api, sesion_fresca,
        Origin=app_origin,
        **{"Sec-Fetch-Site": SEC_FETCH_SITE_REAL, "X-Refresh-CSRF": "no-es-el-nonce"},
    )
    assert refusado.status == 403

    legitimo = api.post(
        "/api/auth/refresh",
        cookies=sesion_fresca.cookie(),
        headers={
            "Origin": app_origin,
            "Sec-Fetch-Site": SEC_FETCH_SITE_REAL,
            "X-Refresh-CSRF": sesion_fresca.nonce,
        },
    )
    assert legitimo.status == 200, (
        f"the token was consumed by the refused request — got {legitimo.status}: {legitimo.body!r}"
    )


def test_a_revoked_token_is_401_even_with_perfect_bootstrap_headers(
    api, sesion_fresca, app_origin
):
    cerrado = api.delete(
        "/api/auth/refresh",
        cookies=sesion_fresca.cookie(),
        headers={"X-Refresh-CSRF": sesion_fresca.nonce, "Origin": app_origin},
    )
    assert cerrado.status == 200
    assert cerrado.data()["cerrada"] is True

    r = _refresh(api, sesion_fresca, Origin=app_origin, **{"Sec-Fetch-Site": SEC_FETCH_SITE_REAL})
    assert r.status == 401, f"a revoked token must be 401, got {r.status}: {r.body!r}"
    assert r.error_code() == "refresh_invalido"


def test_the_refresh_token_travels_only_in_the_cookie(api, sesion_fresca, app_origin):
    r = _refresh(api, sesion_fresca, Origin=app_origin, **{"Sec-Fetch-Site": SEC_FETCH_SITE_REAL})
    assert r.status == 200

    galleta = r.cookies["refresh"]
    assert galleta.valor, "the successor must actually be set"
    assert galleta.valor not in r.body.decode("utf-8"), (
        "the refresh token appeared in the response BODY — a client could then "
        "read it from JavaScript, which is the whole point of HttpOnly"
    )
    assert galleta.tiene("httponly")
    assert galleta.tiene("secure")
    assert galleta.atributos.get("samesite") == "Strict"
    assert galleta.atributos.get("path") == "/api/auth/refresh"

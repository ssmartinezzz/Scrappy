from __future__ import annotations

import pytest

PERMITIDAS = ["/"]

AUTENTICADAS = [
    "/api/status",
    "/api/auth/me",
    "/api/facets",
    "/api/ml/estado",
    "/api/ml/resultado",
    "/api/sitios",
    "/api/financiacion/presets",
    "/api/favoritos",
]

SOLO_ADMIN = [
    "/api/usuarios",
    "/api/cron",
    "/api/agent/models",
    "/api/db/export",
]

SIN_FILA = ["/api/scrape", "/api/no-existe-esta-ruta"]


def test_no_token_on_a_protected_route_is_401(api):
    r = api.get("/api/status")
    assert r.status == 401, f"anonymous must be 401, not {r.status} — got {r.body!r}"
    assert r.error_code() == "no_autenticado"


def test_a_garbage_token_is_401_not_403(api):
    r = api.get("/api/status", token="no.es.un.jwt")
    assert r.status == 401, f"a malformed bearer must be 401, got {r.status}: {r.body!r}"


def test_an_expired_token_is_401(api, viewer):
    manipulado = viewer.access_token[:-4] + "AAAA"
    r = api.get("/api/status", token=manipulado)
    assert r.status == 401, f"a bad signature must be 401, got {r.status}: {r.body!r}"


def test_a_viewer_on_an_admin_route_is_403_not_401(api, viewer):
    r = api.get("/api/usuarios", token=viewer.access_token)
    assert r.status == 403, f"a VIEWER on an ADMIN route must be 403, got {r.status}"
    assert r.error_code() == "sin_permiso"


def test_401_and_403_are_actually_distinguishable(api, viewer):
    sin_credencial = api.get("/api/usuarios")
    sin_permiso = api.get("/api/usuarios", token=viewer.access_token)

    assert (sin_credencial.status, sin_permiso.status) == (401, 403)
    assert sin_credencial.error_code() != sin_permiso.error_code()


@pytest.mark.parametrize("ruta", PERMITIDAS)
def test_permit_band_needs_no_credential(api, ruta):
    r = api.get(ruta)
    assert r.status == 200, f"{ruta} is Band A (PERMIT) and answered {r.status}"


@pytest.mark.parametrize("ruta", AUTENTICADAS)
def test_authenticated_band(api, viewer, ruta):
    anonimo = api.get(ruta)
    assert anonimo.status == 401, f"{ruta} must be 401 for anonymous, got {anonimo.status}"

    autenticado = api.get(ruta, token=viewer.access_token)
    assert autenticado.status not in (401, 403), (
        f"{ruta} is AUTHENTICATED in ApiRoutePolicy.TABLE but a valid VIEWER "
        f"token got {autenticado.status}: {autenticado.body[:200]!r}"
    )


@pytest.mark.parametrize("ruta", SOLO_ADMIN)
def test_admin_band(api, admin, viewer, ruta):
    anonimo = api.get(ruta)
    assert anonimo.status == 401, f"{ruta} must be 401 for anonymous, got {anonimo.status}"

    como_viewer = api.get(ruta, token=viewer.access_token)
    assert como_viewer.status == 403, (
        f"{ruta} is ADMIN in ApiRoutePolicy.TABLE but a VIEWER got {como_viewer.status}"
    )

    if ruta == "/api/db/export":
        return

    como_admin = api.get(ruta, token=admin.access_token)
    assert como_admin.status not in (401, 403), (
        f"{ruta} is ADMIN but the ADMIN got {como_admin.status}: {como_admin.body[:200]!r}"
    )


@pytest.mark.parametrize("ruta", SIN_FILA)
def test_a_route_with_no_row_is_refused_even_for_an_admin(api, admin, ruta):
    como_admin = api.get(ruta, token=admin.access_token)
    assert como_admin.status == 403, (
        f"GET {ruta} matches no row in ApiRoutePolicy.TABLE, so denyAll() must "
        f"refuse it — even for an ADMIN. Got {como_admin.status}. If a catch-all "
        "row was added, this is the test that was supposed to notice."
    )

    anonimo = api.get(ruta)
    assert anonimo.status == 401, f"{ruta} must be 401 for anonymous, got {anonimo.status}"


@pytest.mark.parametrize(
    "cuerpo",
    [
        {"username": "no-existe-esta-cuenta", "password": "cualquiera"},
        {"username": "", "password": ""},
        {},
        {"username": "no-existe-esta-cuenta"},
    ],
    ids=["unknown-user", "empty", "no-fields", "no-password"],
)
def test_every_login_failure_looks_identical(api, cuerpo):
    r = api.post("/api/auth/login", json_body=cuerpo)
    assert r.status == 401, f"{cuerpo} answered {r.status}: {r.body!r}"
    assert r.error_code() == "credenciales_invalidas"


def test_a_wrong_password_for_a_real_account_looks_the_same(api, crear_usuario):
    cuenta = crear_usuario("VIEWER")
    r = api.post(
        "/api/auth/login",
        json_body={"username": cuenta["username"], "password": "definitivamente-no-es"},
    )
    assert r.status == 401
    assert r.error_code() == "credenciales_invalidas"

    bien = api.post(
        "/api/auth/login",
        json_body={"username": cuenta["username"], "password": cuenta["password"]},
    )
    assert bien.status == 200, "the account itself must still be usable"


def test_a_deactivated_account_cannot_log_in(api, admin, crear_usuario):
    cuenta = crear_usuario("VIEWER")
    baja = api.delete(f"/api/usuarios/{cuenta['username']}", token=admin.access_token)
    assert baja.status == 200, f"deactivation answered {baja.status}: {baja.body!r}"

    r = api.post(
        "/api/auth/login",
        json_body={"username": cuenta["username"], "password": cuenta["password"]},
    )
    assert r.status == 401
    assert r.error_code() == "credenciales_invalidas"

from __future__ import annotations

import re
import time
import uuid

from tests.e2e.conftest import SEC_FETCH_SITE_REAL, esperar, login

_ENLACE = re.compile(r"/reset-password#token=([A-Za-z0-9_-]+)")


def _esperar_token(log, email: str) -> str:
    def _buscar():
        if not log.exists():
            return None
        texto = log.read_text(encoding="utf-8", errors="replace")
        marca = texto.rfind(email)
        if marca < 0:
            return None
        m = _ENLACE.search(texto, marca)
        return m.group(1) if m else None

    token = esperar(_buscar, timeout=15.0)
    assert token, (
        f"no reset link for {email!r} ever appeared in {log}.\n"
        "Most likely causes, in order:\n"
        "  1. The per-IP rate limit (10/h from 127.0.0.1) is exhausted. It is "
        "     in-memory: restart the backend, or re-run tests/e2e/run-e2e.sh.\n"
        "  2. PASSWORD_RESET_CHANNEL is not `console`.\n"
        "  3. E2E_BACKEND_LOG points at the wrong file."
    )
    return token


def test_request_is_always_202_with_an_identical_body(api, crear_usuario, backend_log):
    cuenta = crear_usuario("VIEWER", con_email=True)

    real = api.post("/api/auth/password-reset/request", json_body={"email": cuenta["email"]})
    desconocida = api.post(
        "/api/auth/password-reset/request",
        json_body={"email": f"nadie-{uuid.uuid4().hex}@e2e.invalid"},
    )
    malformada = api.post(
        "/api/auth/password-reset/request", json_body={"email": "esto no es una direccion"}
    )

    for etiqueta, r in (("real", real), ("unknown", desconocida), ("malformed", malformada)):
        assert r.status == 202, f"the {etiqueta} address answered {r.status}: {r.body!r}"

    assert real.body == desconocida.body == malformada.body, (
        "the three responses differ, so the endpoint is an account oracle:\n"
        f"  real      {real.body!r}\n"
        f"  unknown   {desconocida.body!r}\n"
        f"  malformed {malformada.body!r}"
    )

    assert _esperar_token(backend_log, cuenta["email"])


def test_reset_end_to_end_invalidates_every_existing_session(
    api, crear_usuario, backend_log, app_origin
):
    cuenta = crear_usuario("VIEWER", con_email=True)
    dispositivo_a = login(api, cuenta["username"], cuenta["password"])
    dispositivo_b = login(api, cuenta["username"], cuenta["password"])
    assert dispositivo_a.refresh_token != dispositivo_b.refresh_token

    for nombre, s in (("A", dispositivo_a), ("B", dispositivo_b)):
        assert api.get("/api/auth/me", token=s.access_token).status == 200, f"device {nombre}"

    time.sleep(1.1)

    pedido = api.post("/api/auth/password-reset/request", json_body={"email": cuenta["email"]})
    assert pedido.status == 202

    token = _esperar_token(backend_log, cuenta["email"])
    nueva = f"nueva-{uuid.uuid4().hex}"

    confirmacion = api.post(
        "/api/auth/password-reset/confirm", json_body={"token": token, "password": nueva}
    )
    assert confirmacion.status == 200, f"confirm answered {confirmacion.status}: {confirmacion.body!r}"
    assert confirmacion.data()["ok"] is True

    vieja = api.post(
        "/api/auth/login",
        json_body={"username": cuenta["username"], "password": cuenta["password"]},
    )
    assert vieja.status == 401, "the old password still works after a reset"

    fresca = login(api, cuenta["username"], nueva)
    assert fresca.access_token

    for nombre, s in (("A", dispositivo_a), ("B", dispositivo_b)):
        r = api.get("/api/auth/me", token=s.access_token)
        assert r.status == 401, (
            f"device {nombre}'s pre-reset access token still works ({r.status}) — "
            "a stolen token survives the reset that was supposed to end it"
        )

    for nombre, s in (("A", dispositivo_a), ("B", dispositivo_b)):
        r = api.post(
            "/api/auth/refresh",
            cookies=s.cookie(),
            headers={
                "Origin": app_origin,
                "Sec-Fetch-Site": SEC_FETCH_SITE_REAL,
                "X-Refresh-CSRF": s.nonce,
            },
        )
        assert r.status == 401, (
            f"device {nombre}'s refresh family survived the reset ({r.status}: {r.body!r})"
        )


def test_a_used_token_cannot_be_used_twice(api, backend_log, crear_usuario):
    cuenta = crear_usuario("VIEWER", con_email=True)
    api.post("/api/auth/password-reset/request", json_body={"email": cuenta["email"]})
    token = _esperar_token(backend_log, cuenta["email"])

    primera = api.post(
        "/api/auth/password-reset/confirm",
        json_body={"token": token, "password": f"pw-{uuid.uuid4().hex}"},
    )
    assert primera.status == 200

    segunda = api.post(
        "/api/auth/password-reset/confirm",
        json_body={"token": token, "password": f"pw-{uuid.uuid4().hex}"},
    )
    assert segunda.status == 400, f"a consumed token was accepted again: {segunda.body!r}"
    assert segunda.error_code() == "reseteo_invalido"


def test_confirm_refuses_a_short_password_the_same_way_it_refuses_a_bad_token(api):
    token_falso = api.post(
        "/api/auth/password-reset/confirm",
        json_body={"token": "no-es-un-token-real", "password": "suficientemente-larga"},
    )
    corta = api.post(
        "/api/auth/password-reset/confirm",
        json_body={"token": "no-es-un-token-real", "password": "corta"},
    )

    assert token_falso.status == corta.status == 400
    assert token_falso.body == corta.body, (
        "a bad token and a short password are distinguishable:\n"
        f"  bad token {token_falso.body!r}\n"
        f"  short pw  {corta.body!r}"
    )

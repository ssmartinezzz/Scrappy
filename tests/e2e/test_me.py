from __future__ import annotations


def test_me_returns_the_seeded_role_for_an_admin(api, admin):
    r = api.get("/api/auth/me", token=admin.access_token)
    assert r.status == 200, f"{r.status}: {r.body!r}"

    cuerpo = r.data()
    assert cuerpo["username"] == admin.username
    assert "ADMIN" in cuerpo["roles"]
    assert isinstance(cuerpo["roles"], list), (
        "roles must be an array, never a scalar — usuario_rol is a join table "
        "that admits more than one, and collapsing it here would bake in an "
        "assumption the schema does not make"
    )


def test_me_returns_the_seeded_role_for_a_viewer(api, viewer):
    r = api.get("/api/auth/me", token=viewer.access_token)
    assert r.status == 200, f"{r.status}: {r.body!r}"

    cuerpo = r.data()
    assert cuerpo["username"] == viewer.username
    assert cuerpo["roles"] == ["VIEWER"], (
        f"a freshly created VIEWER answered roles={cuerpo['roles']}"
    )


def test_me_is_401_for_an_anonymous_caller_and_leaks_no_identity(api):
    r = api.get("/api/auth/me")
    assert r.status == 401, f"anonymous /me must be 401, got {r.status}"

    cuerpo = r.json()
    assert "data" not in cuerpo, f"an anonymous caller was told an identity: {r.body!r}"
    assert r.error_code() == "no_autenticado"


def test_the_role_is_not_in_the_token(api, viewer, admin):
    antes = api.get("/api/auth/me", token=viewer.access_token)
    assert antes.data()["roles"] == ["VIEWER"]

    promocion = api.put(
        f"/api/usuarios/{viewer.username}/rol",
        json_body={"role": "ADMIN"},
        token=admin.access_token,
    )
    assert promocion.status == 200, f"role change answered {promocion.status}: {promocion.body!r}"

    despues = api.get("/api/auth/me", token=viewer.access_token)
    assert despues.status == 200
    assert despues.data()["roles"] == ["ADMIN"], (
        "the same token still reports the old role — the role is being read "
        f"from the token instead of the database. Got {despues.data()['roles']}"
    )

    admin_route = api.get("/api/usuarios", token=viewer.access_token)
    assert admin_route.status == 200, (
        f"promoted to ADMIN but still refused from an ADMIN route: {admin_route.status}"
    )


def test_the_access_token_carries_no_role_claim(viewer):
    import base64
    import json

    payload_b64 = viewer.access_token.split(".")[1]
    payload_b64 += "=" * (-len(payload_b64) % 4)
    claims = json.loads(base64.urlsafe_b64decode(payload_b64))

    prohibidas = {"role", "roles", "rol", "authorities", "scope", "scopes"}
    presentes = prohibidas & set(claims)
    assert not presentes, (
        f"the access token carries {sorted(presentes)}. The whole role model "
        "assumes the token does not: it is re-read from the database on every "
        "request so a demotion takes effect immediately, and a claim here "
        "invites a client to trust a stale copy."
    )
    assert claims["sub"], "it does carry a subject, which is the part that is used"

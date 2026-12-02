from __future__ import annotations

import os
import sys
import time
import uuid
from dataclasses import dataclass
from pathlib import Path

import pytest

_REPO_ROOT = Path(__file__).resolve().parents[2]
if str(_REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(_REPO_ROOT))

from tests.e2e._http import ApiClient, Respuesta  # noqa: E402

SEC_FETCH_SITE_REAL = "same-site"


def pytest_configure(config):
    config.addinivalue_line(
        "markers",
        "slow: takes seconds of real wall clock because the behaviour under test "
        "is itself timed (the refresh grace window). Not skippable — the branch "
        "it reaches has no other honest route.",
    )


@pytest.fixture(scope="session")
def api_base_url() -> str:
    return os.environ.get("E2E_API_BASE_URL", "http://localhost:3000")


@pytest.fixture(scope="session")
def app_origin() -> str:
    return os.environ.get("E2E_APP_ORIGIN", "http://localhost:5173")


@pytest.fixture(scope="session")
def backend_log() -> Path:
    ruta = os.environ.get("E2E_BACKEND_LOG")
    if ruta:
        return Path(ruta)
    return _REPO_ROOT / "scraper" / "logs" / "scraper.log"


@pytest.fixture(scope="session")
def bootstrap_headers(app_origin: str) -> dict[str, str]:
    return {"Origin": app_origin, "Sec-Fetch-Site": SEC_FETCH_SITE_REAL}


@pytest.fixture(scope="session", autouse=True)
def _topologia_cruzada(api_base_url: str, app_origin: str) -> None:
    if api_base_url.rstrip("/") == app_origin.rstrip("/"):
        pytest.fail(
            "SAME-ORIGIN TOPOLOGY DETECTED — this suite refuses to run.\n"
            f"  E2E_API_BASE_URL = {api_base_url}\n"
            f"  E2E_APP_ORIGIN   = {app_origin}\n"
            "These two must be different origins. Every installation this "
            "project ships is cross-origin (:5173 or :8080 -> :3000); only "
            "`vite dev`, with its /api proxy, is same-origin. A same-origin "
            "run cannot exercise Origin checking, SameSite, or the bootstrap "
            "admission path at all, so a green result here would mean nothing.",
            pytrace=False,
        )


@pytest.fixture(scope="session")
def api(api_base_url: str) -> ApiClient:
    cliente = ApiClient(api_base_url)
    try:
        vivo = cliente.get("/")
    except OSError as e:
        pytest.fail(
            f"no backend at {api_base_url} ({e}). Start one with "
            "tests/e2e/run-e2e.sh, or point E2E_API_BASE_URL at a running one.",
            pytrace=False,
        )
    assert vivo.status == 200, f"GET / answered {vivo.status}, expected the liveness 200"
    return cliente


@dataclass
class Sesion:
    username: str
    password: str
    access_token: str
    nonce: str | None
    refresh_token: str | None

    def cookie(self) -> dict[str, str]:
        assert self.refresh_token, f"{self.username} has no refresh cookie (service account?)"
        return {"refresh": self.refresh_token}


def login(api: ApiClient, username: str, password: str) -> Sesion:
    r = api.post("/api/auth/login", json_body={"username": username, "password": password})
    assert r.status == 200, f"login as {username!r} answered {r.status}: {r.body!r}"
    cuerpo = r.data()
    galleta = r.cookies.get("refresh")
    return Sesion(
        username=username,
        password=password,
        access_token=cuerpo["accessToken"],
        nonce=cuerpo.get("csrfNonce"),
        refresh_token=galleta.valor if galleta else None,
    )


@pytest.fixture(scope="session")
def admin(api: ApiClient) -> Sesion:
    usuario = os.environ.get("E2E_ADMIN_USERNAME")
    password = os.environ.get("E2E_ADMIN_PASSWORD")
    if not usuario or not password:
        pytest.fail(
            "E2E_ADMIN_USERNAME / E2E_ADMIN_PASSWORD are unset. "
            "tests/e2e/run-e2e.sh exports both from its generated "
            "tests/e2e/.e2e-secrets.env; export them yourself to run pytest "
            "directly. They are deliberately not defaulted: a default would "
            "be a committed password.",
            pytrace=False,
        )
    sesion = login(api, usuario, password)
    yo = api.get("/api/auth/me", token=sesion.access_token)
    assert yo.status == 200, f"GET /api/auth/me as the admin answered {yo.status}"
    assert "ADMIN" in yo.data()["roles"], (
        f"{usuario!r} is not an ADMIN — it answered roles={yo.data()['roles']}. "
        "The runner seeds e2e-admin via ADMIN_BOOTSTRAP_USERNAME; if that "
        "username already existed with another role, AdminSeeder left it alone."
    )
    return sesion


def _sufijo() -> str:
    return uuid.uuid4().hex[:10]


@pytest.fixture
def crear_usuario(api: ApiClient, admin: Sesion):
    creados: list[str] = []

    def _crear(rol: str = "VIEWER", *, con_email: bool = False, password: str | None = None):
        username = f"e2e-{rol.lower()}-{_sufijo()}"
        password = password or f"pw-{uuid.uuid4().hex}"
        cuerpo = {"username": username, "password": password, "role": rol}
        if con_email:
            cuerpo["email"] = f"{username}@e2e.invalid"
        r = api.post("/api/usuarios", json_body=cuerpo, token=admin.access_token)
        assert r.status == 201, f"POST /api/usuarios answered {r.status}: {r.body!r}"
        creados.append(username)
        return {"username": username, "password": password, "email": cuerpo.get("email")}

    yield _crear

    for username in creados:
        api.delete(f"/api/usuarios/{username}", token=admin.access_token)


@pytest.fixture
def viewer(api: ApiClient, crear_usuario) -> Sesion:
    cuenta = crear_usuario("VIEWER")
    return login(api, cuenta["username"], cuenta["password"])


def esperar(condicion, *, timeout: float = 5.0, intervalo: float = 0.1):
    limite = time.monotonic() + timeout
    while time.monotonic() < limite:
        valor = condicion()
        if valor:
            return valor
        time.sleep(intervalo)
    return None


def cuerpo_de_error(r: Respuesta) -> str:
    return r.error_code()

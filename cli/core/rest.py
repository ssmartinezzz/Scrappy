from __future__ import annotations

import json
import logging
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass, field
from typing import Any, Callable, Optional, Sequence

from cli.core.errors import RestError

logger = logging.getLogger(__name__)

DEFAULT_TIMEOUT = 30.0

LOGIN_PATH = "/api/auth/login"
BACKEND_UNREACHABLE_ACTION = "Confirm the backend is running on the configured port."

_EXPIRY_SKEW_SECONDS = 30.0


@dataclass
class TokenHolder:
    access_token: Optional[str] = None
    expires_at: float = 0.0

    def set(self, access_token: str, expires_in: float, now: float) -> None:
        self.access_token = access_token
        self.expires_at = now + float(expires_in)

    def clear(self) -> None:
        self.access_token = None
        self.expires_at = 0.0

    def is_valid(self, now: float) -> bool:
        return bool(self.access_token) and now < self.expires_at - _EXPIRY_SKEW_SECONDS


def _data(body: Any) -> Any:
    if isinstance(body, dict) and "data" in body:
        return body["data"]
    return body


def _error_suffix(exc: "urllib.error.HTTPError") -> str:
    try:
        error = json.loads(exc.read() or b"{}").get("error") or {}
    except (ValueError, AttributeError, OSError):
        return ""
    if not isinstance(error, dict) or not error:
        return ""
    return f" [{error.get('code', '')}] {error.get('message', '')}".rstrip()


def _urlencode(params: dict[str, Any]) -> str:
    clean: list[tuple[str, str]] = []
    for key, value in params.items():
        if value is None:
            continue
        if isinstance(value, bool):
            clean.append((key, str(value).lower()))
        elif isinstance(value, (list, tuple, set)):
            clean.extend((key, str(item)) for item in value)
        else:
            clean.append((key, str(value)))
    return urllib.parse.urlencode(clean)


@dataclass(frozen=True)
class RestClient:
    base_url: str
    timeout: float = DEFAULT_TIMEOUT
    opener: Any = field(default=None)

    username: Optional[str] = None
    password: Optional[str] = None

    now: Callable[[], float] = field(default=time.time)
    tokens: TokenHolder = field(default_factory=TokenHolder)

    @property
    def _autentica(self) -> bool:
        return bool(self.username and self.password)

    def _open(self, request: "urllib.request.Request"):
        urlopen = self.opener or urllib.request.urlopen
        return urlopen(request, timeout=self.timeout)

    def _login(self) -> None:
        url = self.base_url.rstrip("/") + LOGIN_PATH
        body = json.dumps({"username": self.username, "password": self.password}).encode("utf-8")
        request = urllib.request.Request(
            url, data=body, headers={"Content-Type": "application/json"}, method="POST"
        )
        try:
            with self._open(request) as response:
                payload = _data(json.loads(response.read() or b"{}"))
        except urllib.error.HTTPError as exc:
            raise RestError(
                f"El login de la cuenta de servicio '{self.username}' fue rechazado "
                f"(HTTP {exc.code}{_error_suffix(exc)}).",
                action=(
                    "Revisá CLI_SERVICE_ACCOUNT_USERNAME/CLI_SERVICE_ACCOUNT_PASSWORD en .env "
                    "y que la cuenta siga activa en la base."
                ),
            ) from exc
        except urllib.error.URLError as exc:
            raise RestError(
                f"POST {url} failed: {exc}",
                action=BACKEND_UNREACHABLE_ACTION,
            ) from exc

        token = payload.get("accessToken")
        if not token:
            raise RestError(
                f"El backend aceptó el login de '{self.username}' pero no devolvió un accessToken.",
                action="Revisá la versión del backend: POST /api/auth/login debe devolver accessToken.",
            )
        self.tokens.set(token, payload.get("expiresIn", 0), self.now())
        logger.debug("Access token obtenido para '%s' (%ss)", self.username, payload.get("expiresIn"))

    def _request(
        self,
        method: str,
        path: str,
        *,
        params: Optional[dict[str, Any]] = None,
        json_body: Optional[dict[str, Any]] = None,
    ) -> dict:
        url = self.base_url.rstrip("/") + path
        if params:
            query = _urlencode(params)
            if query:
                url = f"{url}?{query}"

        data = None
        headers: dict[str, str] = {}
        if json_body is not None:
            data = json.dumps(json_body).encode("utf-8")
            headers["Content-Type"] = "application/json"

        if self._autentica and not self.tokens.is_valid(self.now()):
            self._login()

        raw = self._enviar(method, url, data, headers)

        if not raw:
            return {}
        try:
            return _data(json.loads(raw))
        except json.JSONDecodeError:
            return {}

    def _enviar(self, method: str, url: str, data, headers: dict[str, str], stream: bool = False):
        for reintento in (False, True):
            enviados = dict(headers)
            if self._autentica and self.tokens.access_token:
                enviados["Authorization"] = f"Bearer {self.tokens.access_token}"
            request = urllib.request.Request(url, data=data, headers=enviados, method=method)
            try:
                if stream:
                    return self._open(request)
                with self._open(request) as response:
                    return response.read()
            except urllib.error.HTTPError as exc:
                if exc.code == 401 and self._autentica and not reintento:
                    self.tokens.clear()
                    self._login()
                    continue
                if exc.code == 401 and not self._autentica:
                    raise RestError(
                        f"{method} {url} devolvió 401 y este cliente no tiene credenciales.",
                        action=(
                            "El backend ahora exige autenticación. Corré el paso de env del CLI "
                            "para que tu .env gane CLI_SERVICE_ACCOUNT_USERNAME/"
                            "CLI_SERVICE_ACCOUNT_PASSWORD, o completalas a mano."
                        ),
                    ) from exc
                if exc.code == 401 and self._autentica:
                    raise RestError(
                        f"{method} {url} sigue devolviendo 401 después de reautenticar como "
                        f"'{self.username}'.",
                        action=(
                            "La credencial de servicio no sirve o la cuenta está desactivada — "
                            "revisá .env y la tabla usuario."
                        ),
                    ) from exc
                raise RestError(
                    f"{method} {url} failed: {exc}{_error_suffix(exc)}",
                    action=BACKEND_UNREACHABLE_ACTION,
                ) from exc
            except urllib.error.URLError as exc:
                raise RestError(
                    f"{method} {url} failed: {exc}",
                    action=BACKEND_UNREACHABLE_ACTION,
                ) from exc
        raise AssertionError("unreachable: el loop siempre retorna o levanta")

    def open_stream(self, path: str):
        if self._autentica and not self.tokens.is_valid(self.now()):
            self._login()
        url = self.base_url.rstrip("/") + path
        return self._enviar("GET", url, None, {"Accept": "text/event-stream"}, stream=True)

    def status(self) -> dict:
        return self._request("GET", "/api/status")

    def scrape(
        self,
        precio_min: Optional[float] = None,
        precio_max: Optional[float] = None,
        sitios: Optional[Sequence[str]] = None,
        force_retrain: Optional[bool] = None,
    ) -> dict:
        params = {
            "precioMin": precio_min,
            "precioMax": precio_max,
            "sitios": sitios,
            "forceRetrain": force_retrain,
        }
        return self._request("POST", "/api/scrape", params=params)

    def entrenar(self) -> dict:
        return self._request("POST", "/api/ml/entrenar")

    def listar_sitios(self) -> dict:
        return self._request("GET", "/api/sitios")

    def crear_sitio(self, nombre: str, url: str, plataforma: str = "tiendanube") -> dict:
        body = {"nombre": nombre, "url": url, "plataforma": plataforma}
        return self._request("POST", "/api/sitios", json_body=body)

    def eliminar_sitio(self, nombre: str) -> dict:
        encoded = urllib.parse.quote(nombre, safe="")
        return self._request("DELETE", f"/api/sitios/{encoded}")

    def correo_prueba(self, destino: Optional[str] = None) -> dict:
        return self._request("POST", "/api/notificaciones/correo-prueba",
                             json_body={"destino": destino} if destino else {})


def build_rest_client(cfg) -> RestClient:
    from cli.core.env_file import parse_env

    env = parse_env(cfg.repo_root / ".env")
    return RestClient(
        base_url=f"http://localhost:{cfg.ports.backend}",
        username=env.get("CLI_SERVICE_ACCOUNT_USERNAME") or None,
        password=env.get("CLI_SERVICE_ACCOUNT_PASSWORD") or None,
    )

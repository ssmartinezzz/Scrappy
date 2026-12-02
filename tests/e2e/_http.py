from __future__ import annotations

import http.client
import json as jsonlib
import urllib.parse
from dataclasses import dataclass, field


@dataclass(frozen=True)
class Cookie:
    nombre: str
    valor: str
    atributos: dict[str, str] = field(default_factory=dict)

    def tiene(self, flag: str) -> bool:
        return flag.lower() in self.atributos

    @property
    def borrada(self) -> bool:
        return self.valor == "" or self.atributos.get("max-age") == "0"


class Respuesta:
    def __init__(self, status: int, headers: list[tuple[str, str]], body: bytes) -> None:
        self.status = status
        self.headers = headers
        self.body = body

    def header(self, nombre: str) -> str | None:
        for k, v in self.headers:
            if k.lower() == nombre.lower():
                return v
        return None

    def json(self) -> dict:
        if not self.body:
            return {}
        try:
            parsed = jsonlib.loads(self.body.decode("utf-8"))
        except (ValueError, UnicodeDecodeError):
            return {}
        return parsed if isinstance(parsed, dict) else {"_lista": parsed}

    def data(self) -> dict:
        return self.json().get("data") or {}

    def error_code(self) -> str:
        error = self.json().get("error")
        return error.get("code", "") if isinstance(error, dict) else ""

    def lista(self) -> list:
        parsed = jsonlib.loads(self.body.decode("utf-8"))
        assert isinstance(parsed, list), f"esperaba un array JSON, llegó {parsed!r}"
        return parsed

    @property
    def cookies(self) -> dict[str, Cookie]:
        salida: dict[str, Cookie] = {}
        for k, v in self.headers:
            if k.lower() != "set-cookie":
                continue
            partes = [p.strip() for p in v.split(";")]
            nombre, _, valor = partes[0].partition("=")
            atributos = {}
            for p in partes[1:]:
                ak, _, av = p.partition("=")
                atributos[ak.strip().lower()] = av.strip()
            salida[nombre.strip()] = Cookie(nombre.strip(), valor, atributos)
        return salida

    def __repr__(self) -> str:  # pragma: no cover
        cuerpo = self.body[:300].decode("utf-8", "replace")
        return f"<Respuesta {self.status} {cuerpo!r}>"


class ApiClient:
    def __init__(self, base_url: str) -> None:
        partes = urllib.parse.urlsplit(base_url)
        assert partes.scheme in ("http", "https"), f"base_url rara: {base_url!r}"
        self.origin = f"{partes.scheme}://{partes.netloc}"
        self._scheme = partes.scheme
        self._host = partes.hostname
        self._port = partes.port or (443 if partes.scheme == "https" else 80)

    def request(
        self,
        metodo: str,
        path: str,
        *,
        json_body=None,
        raw_body: bytes | None = None,
        token: str | None = None,
        cookies: dict[str, str] | None = None,
        headers: dict[str, str] | None = None,
    ) -> Respuesta:
        cabeceras: dict[str, str] = dict(headers or {})
        cuerpo = raw_body
        if json_body is not None:
            cuerpo = jsonlib.dumps(json_body).encode("utf-8")
            cabeceras.setdefault("Content-Type", "application/json")
        if token:
            cabeceras["Authorization"] = f"Bearer {token}"
        if cookies:
            cabeceras["Cookie"] = "; ".join(f"{k}={v}" for k, v in cookies.items())

        conexion_cls = (
            http.client.HTTPSConnection if self._scheme == "https" else http.client.HTTPConnection
        )
        conexion = conexion_cls(self._host, self._port, timeout=30)
        try:
            conexion.request(metodo, path, body=cuerpo, headers=cabeceras)
            respuesta = conexion.getresponse()
            return Respuesta(respuesta.status, respuesta.getheaders(), respuesta.read())
        finally:
            conexion.close()

    def get(self, path, **kw) -> Respuesta:
        return self.request("GET", path, **kw)

    def post(self, path, **kw) -> Respuesta:
        return self.request("POST", path, **kw)

    def put(self, path, **kw) -> Respuesta:
        return self.request("PUT", path, **kw)

    def delete(self, path, **kw) -> Respuesta:
        return self.request("DELETE", path, **kw)

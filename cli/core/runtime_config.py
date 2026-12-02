from __future__ import annotations

from dataclasses import dataclass
import os
from pathlib import Path
from typing import TYPE_CHECKING, Optional

from cli.core.config import Config

if TYPE_CHECKING:
    from cli.core.lan_proxy import CaUrls

LOCAL = "local"
LAN = "lan"

MODES: dict[str, str] = {
    LOCAL: "loopback — el default; el navegador y los servicios en esta máquina",
    LAN: "otro dispositivo de la red; deriva el origen de la IP detectada, o "
    "SCRAPPY_FRONTEND_ORIGIN/SCRAPPY_BACKEND_ORIGIN para pisarlo (túnel, deploy)",
}


class UnknownMode(ValueError):
    pass


@dataclass(frozen=True)
class Origins:
    frontend: str
    backend: str


@dataclass(frozen=True)
class Startup:
    mode: str
    origins: Origins
    ca: Optional["CaUrls"]


def resolve_origins(mode: str, cfg: Config) -> Origins:
    if mode not in MODES:
        conocidos = ", ".join(sorted(MODES))
        raise UnknownMode(f"modo desconocido: {mode!r}. Modos válidos: {conocidos}")

    if mode == LOCAL:
        return Origins(
            frontend=f"http://localhost:{cfg.ports.frontend}",
            backend=f"http://localhost:{cfg.ports.backend}",
        )

    frontend = os.environ.get("SCRAPPY_FRONTEND_ORIGIN", "").strip()
    backend = os.environ.get("SCRAPPY_BACKEND_ORIGIN", "").strip()
    if not frontend or not backend:
        from cli.core import lan_proxy

        ip = lan_proxy.detect_lan_ip()
        frontend = frontend or f"https://{ip}:{lan_proxy.TLS_FRONTEND_PORT}"
        backend = backend or f"https://{ip}:{lan_proxy.TLS_BACKEND_PORT}"
    return Origins(frontend=frontend, backend=backend)


def apply_mode(cfg: Config, mode: str, env: dict, *, proxy=None) -> Startup:
    origins = resolve_origins(mode, cfg)
    ca = None
    if mode == LAN:
        from cli.core import lan_proxy as _lan_proxy

        active_proxy = proxy or _lan_proxy
        ip = active_proxy.detect_lan_ip()
        bundle = active_proxy.ensure_cert(cfg, ip)
        active_proxy.start_proxy(cfg, ip)
        ca = _lan_proxy.ca_urls(ip) if bundle.trusted else None
    write_runtime_config(cfg, origins.backend)
    env["APP_OPEN_URL"] = origins.frontend
    env["APP_CORS_ALLOWED_ORIGINS"] = _allow(
        env.get("APP_CORS_ALLOWED_ORIGINS", ""), origins.frontend
    )
    return Startup(mode=mode, origins=origins, ca=ca)


def preflight(mode: str, *, proxy=None) -> None:
    if mode != LAN:
        return
    from cli.core import lan_proxy as _lan_proxy

    (proxy or _lan_proxy).preflight()


def _allow(actuales: str, origen: str) -> str:
    lista = [o.strip() for o in actuales.split(",") if o.strip()]
    if origen not in lista:
        lista.append(origen)
    return ",".join(lista)


def write_runtime_config(cfg: Config, backend_origin: str) -> Optional[Path]:
    dist = cfg.repo_root / "frontend" / "dist"
    if not dist.is_dir():
        return None

    escaped = backend_origin.replace("\\", "\\\\").replace("'", "\\'")
    path = dist / "config.js"
    path.write_text(
        "// Generado por cli/core/runtime_config.py en cada arranque.\n"
        f"window.__API_BASE__ = '{escaped}';\n",
        encoding="utf-8",
    )
    return path

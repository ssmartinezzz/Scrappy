from __future__ import annotations

import socket
from dataclasses import dataclass
from typing import Callable, Optional

from cli.core.config import Config

ConnectFn = Callable[[str, int, float], bool]

DEFAULT_CONNECT_TIMEOUT = 0.35


@dataclass(frozen=True)
class Check:
    name: str
    ok: bool
    detail: str
    short: str = ""


def _default_connect(host: str, port: int, timeout: float) -> bool:
    try:
        with socket.create_connection((host, port), timeout=timeout):
            return True
    except OSError:
        return False


def port_open(
    host: str,
    port: int,
    timeout: float = DEFAULT_CONNECT_TIMEOUT,
    connect: Optional[ConnectFn] = None,
) -> bool:
    return (connect or _default_connect)(host, port, timeout)


def build_checks(cfg: Config) -> list[Check]:
    root = cfg.repo_root
    specs = [
        (".env", "env", root / ".env", "generado", "falta — corré `build`"),
        ("frontend/.env", "fe-env", root / "frontend" / ".env", "generado", "falta"),
        ("backend jar", "jar", root / "scraper" / "scraper.jar", "compilado", "sin compilar"),
        ("frontend build", "dist", root / "frontend" / "dist", "compilado", "sin compilar"),
    ]
    return [
        Check(name, path.exists(), ok_detail if path.exists() else bad_detail, short=short)
        for (name, short, path, ok_detail, bad_detail) in specs
    ]


def service_checks(cfg: Config, connect: Optional[ConnectFn] = None) -> list[Check]:
    p = cfg.ports
    services = [
        ("Postgres", "pg", p.postgres),
        ("Backend", "api", p.backend),
        ("Frontend", "web", p.frontend),
    ]
    return [
        Check(name, port_open("localhost", port, connect=connect), f":{port}", short=short)
        for (name, short, port) in services
    ]


def health_report(cfg: Config, connect: Optional[ConnectFn] = None) -> list[Check]:
    return build_checks(cfg) + service_checks(cfg, connect=connect)

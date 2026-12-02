from __future__ import annotations

import subprocess
from dataclasses import dataclass
from pathlib import Path
from typing import Callable, Optional, Sequence

from cli.core.config import Config

Runner = Callable[..., object]

DEFAULT_PORT = "3001"
_THIS_MACHINE = ("", "0.0.0.0", "127.0.0.1", "localhost")


@dataclass(frozen=True)
class GrafanaInfo:
    url: Optional[str]
    user: str
    password: str
    bind_host: str = ""


def owned_marker(cfg: Config) -> Path:
    return cfg.repo_root / "_tools" / "grafana.owned"


def _env_path(cfg: Config) -> Path:
    return cfg.repo_root / "observability" / "grafana.env"


def _parse(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, _, value = line.partition("=")
        values[key.strip()] = value.strip()
    return values


def read_info(cfg: Config) -> Optional[GrafanaInfo]:
    path = _env_path(cfg)
    if not path.is_file():
        return None
    env = _parse(path)
    host = env.get("GRAFANA_BIND_HOST", "")
    port = env.get("GRAFANA_PORT") or DEFAULT_PORT
    return GrafanaInfo(
        url=f"http://localhost:{port}" if host in _THIS_MACHINE else None,
        user="admin",
        password=env.get("GRAFANA_ADMIN_PASSWORD", ""),
        bind_host=host,
    )


def describe(info: Optional[GrafanaInfo]) -> str:
    if info is None:
        return "Grafana no está activado: corré scripts/observability.sh up una vez"
    donde = info.url or f"atado a {info.bind_host} (GRAFANA_BIND_HOST en observability/grafana.env)"
    return f"Grafana: {donde}  usuario: {info.user}  clave: {info.password}"


def _run_command(argv: Sequence[str], **kwargs) -> str:
    return subprocess.run(
        list(argv), check=True, capture_output=True, text=True, **kwargs
    ).stdout


def stop_grafana(cfg: Config, *, runner: Optional[Runner] = None) -> None:
    marker = owned_marker(cfg)
    if not marker.is_file():
        return
    runner = runner or _run_command
    try:
        runner(["bash", str(cfg.repo_root / "scripts" / "observability.sh"), "down"])
    except Exception:
        pass
    finally:
        marker.unlink(missing_ok=True)


class GrafanaService:
    def __init__(self, runner: Optional[Runner] = None) -> None:
        self._runner = runner

    def info(self, cfg: Config) -> Optional[GrafanaInfo]:
        return read_info(cfg)

    def stop_grafana(self, cfg: Config) -> None:
        stop_grafana(cfg, runner=self._runner)

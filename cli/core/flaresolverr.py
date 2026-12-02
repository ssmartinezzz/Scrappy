from __future__ import annotations

import subprocess
from pathlib import Path
from typing import Callable, Optional, Sequence

from cli.core.config import Config

CONTAINER = "fashion-scraper-flaresolverr"

Runner = Callable[..., object]


def owned_marker(cfg: Config) -> Path:
    return cfg.repo_root / "_tools" / "flaresolverr.owned"


def _run_docker(argv: Sequence[str], **kwargs) -> str:
    return subprocess.run(
        list(argv), check=True, capture_output=True, text=True, **kwargs
    ).stdout


def stop_flaresolverr(cfg: Config, *, runner: Optional[Runner] = None) -> None:
    marker = owned_marker(cfg)
    if not marker.is_file():
        return
    runner = runner or _run_docker
    try:
        runner(["docker", "stop", CONTAINER])
    except Exception:
        pass
    finally:
        marker.unlink(missing_ok=True)


def ensure_flaresolverr(cfg: Config, *, runner: Optional[Runner] = None) -> Optional[str]:
    runner = runner or _run_docker
    try:
        running = str(runner(["docker", "inspect", "-f", "{{.State.Running}}", CONTAINER])).strip()
    except Exception:
        return None
    if running != "false":
        return None
    try:
        runner(["docker", "start", CONTAINER])
    except Exception as exc:
        return f"FlareSolverr no arrancó ({exc}): fullh4rd va a fallar por Cloudflare"
    marker = owned_marker(cfg)
    marker.parent.mkdir(parents=True, exist_ok=True)
    marker.touch()
    return "FlareSolverr arrancado en localhost:8191 (Cloudflare de fullh4rd)"


class FlareSolverrService:
    def __init__(self, runner: Optional[Runner] = None) -> None:
        self._runner = runner

    def stop_flaresolverr(self, cfg: Config) -> None:
        stop_flaresolverr(cfg, runner=self._runner)

    def ensure_flaresolverr(self, cfg: Config) -> Optional[str]:
        return ensure_flaresolverr(cfg, runner=self._runner)

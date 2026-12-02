from __future__ import annotations

import logging
import re
from pathlib import Path
from typing import Optional

from cli.core.config import Config

logger = logging.getLogger(__name__)

SERVICES: tuple[str, ...] = ("backend", "frontend")

DEFAULT_TAIL_LINES = 40

MAX_LOG_BYTES = 8 * 1024 * 1024

_TAIL_BLOCK = 16 * 1024

_ANSI = re.compile(
    r"""
    \x1b\[ [0-?]* [ -/]* [@-~]          # CSI  — colour, cursor moves, ESC[2J
  | \x1b\] .*? (?: \x07 | \x1b\\ )      # OSC  — window title, hyperlinks
  | \x1b [@-Z\\-_]                      # two-character escapes
  | \x1b                                # a lone, truncated introducer
    """,
    re.VERBOSE | re.DOTALL,
)

_CONTROL = re.compile(r"[\x00-\x08\x0b-\x1f\x7f-\x9f]")


def scrub(text: str) -> str:
    return _CONTROL.sub("", _ANSI.sub("", text))


def log_dir(cfg: Config) -> Path:
    return cfg.repo_root / "scraper" / "logs"


def service_log_path(cfg: Config, service: str) -> Path:
    if service not in SERVICES:
        raise ValueError(f"unknown service {service!r} (known: {', '.join(SERVICES)})")
    return log_dir(cfg) / f"{service}.log"


def roll_if_large(path: Path) -> None:
    try:
        if path.is_file() and path.stat().st_size > MAX_LOG_BYTES:
            path.replace(path.with_suffix(".log.1"))
    except OSError:
        logger.warning("Could not roll %s; continuing with the existing file", path)


def open_log(cfg: Config, service: str):
    path = service_log_path(cfg, service)
    path.parent.mkdir(parents=True, exist_ok=True)
    roll_if_large(path)
    return path.open("ab")


def tail(path: Path, lines: int = DEFAULT_TAIL_LINES) -> list[str]:
    if lines <= 0:
        return []
    try:
        size = path.stat().st_size
    except OSError:
        return []

    want = min(size, _TAIL_BLOCK)
    try:
        with path.open("rb") as fh:
            if want < size:
                fh.seek(size - want)
            raw = fh.read(want)
    except OSError:
        return []

    text = raw.decode("utf-8", errors="replace")
    if want < size and "\n" in text:
        _, _, text = text.partition("\n")
    return [scrub(line) for line in text.splitlines()[-lines:]]


def tail_service(cfg: Config, service: str, lines: int = DEFAULT_TAIL_LINES) -> list[str]:
    return tail(service_log_path(cfg, service), lines=lines)


def resolve_service(name: Optional[str]) -> str:
    if not name:
        return "backend"
    lowered = name.strip().lower()
    aliases = {"api": "backend", "back": "backend", "web": "frontend", "front": "frontend"}
    resolved = aliases.get(lowered, lowered)
    if resolved not in SERVICES:
        raise ValueError(f"unknown service {name!r} (known: {', '.join(SERVICES)})")
    return resolved

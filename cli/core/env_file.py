from __future__ import annotations

import logging
import os
import secrets
import stat
import tempfile
from dataclasses import dataclass
from pathlib import Path
from typing import Union

from cli.core.config import Config
from cli.core.errors import EnvGenError

logger = logging.getLogger(__name__)

SECRET_KEYS = frozenset({
    "DATABASE_PASSWORD",
    "AUTH_JWT_SECRET",
    "ADMIN_BOOTSTRAP_PASSWORD",
    "CLI_SERVICE_ACCOUNT_PASSWORD",
    "SMTP_PASSWORD",
})

GENERATED_KEYS = frozenset({"AUTH_JWT_SECRET", "CLI_SERVICE_ACCOUNT_PASSWORD"})

_SECRET_BYTES = 48


def generate_secret() -> str:
    return secrets.token_urlsafe(_SECRET_BYTES)


@dataclass(frozen=True)
class _CommentLine:
    text: str


@dataclass(frozen=True)
class _KeyLine:
    key: str
    default: str


_SchemaLine = Union[_CommentLine, _KeyLine]


def parse_keys(example_path: Path) -> list[_SchemaLine]:
    if not example_path.is_file():
        raise EnvGenError(
            f"Template file not found: {example_path}",
            action="Ensure .env.example exists at the repo root before running the env step.",
        )
    lines: list[_SchemaLine] = []
    for raw in example_path.read_text(encoding="utf-8").splitlines():
        stripped = raw.strip()
        if not stripped or stripped.startswith("#") or "=" not in raw:
            lines.append(_CommentLine(raw))
            continue
        key, _, value = raw.partition("=")
        lines.append(_KeyLine(key.strip(), value.strip()))
    return lines


def parse_env(env_path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    if not env_path.is_file():
        return values
    for raw in env_path.read_text(encoding="utf-8").splitlines():
        stripped = raw.strip()
        if not stripped or stripped.startswith("#") or "=" not in raw:
            continue
        key, _, value = raw.partition("=")
        values[key.strip()] = value.strip()
    return values


def compute_defaults(cfg: Config) -> dict[str, str]:
    models_root = cfg.repo_root / "scraper" / "_models"
    frontend = os.environ.get(
        "SCRAPPY_FRONTEND_ORIGIN", f"http://localhost:{cfg.ports.frontend}"
    ).strip()
    backend = os.environ.get(
        "SCRAPPY_BACKEND_ORIGIN", f"http://localhost:{cfg.ports.backend}"
    ).strip()
    return {
        "DATABASE_URL": f"jdbc:postgresql://localhost:{cfg.ports.postgres}/scraper",
        "DATABASE_USERNAME": "postgres",
        "DATABASE_PASSWORD": "",
        "SCRAPER_MODELS_ROOT": str(models_root),
        "APP_CORS_ALLOWED_ORIGINS": frontend,
        "VITE_API_BASE_URL": backend,
        "APP_OPEN_URL": frontend.split(",")[0].strip(),
    }


def _resolve(key: str, default: str, computed: dict[str, str]) -> str:
    if key in computed:
        return computed[key]
    if key in GENERATED_KEYS:
        return generate_secret()
    return default


def generate_env(
    example_path: Path,
    env_path: Path,
    computed: dict[str, str],
    force: bool = False,
) -> None:
    if env_path.resolve().parent != example_path.resolve().parent:
        raise ValueError(f"{env_path} is not next to its template {example_path}")
    schema = parse_keys(example_path)

    if force or not env_path.is_file():
        ya_emitidos = {
            key: value
            for key, value in parse_env(env_path).items()
            if key in GENERATED_KEYS and value
        }
        out_lines: list[str] = []
        touched_keys: list[str] = []
        for line in schema:
            if isinstance(line, _CommentLine):
                out_lines.append(line.text)
                continue
            value = ya_emitidos.get(line.key) or _resolve(line.key, line.default, computed)
            out_lines.append(f"{line.key}={value}")
            touched_keys.append(line.key)
        env_path.write_text("\n".join(out_lines) + "\n", encoding="utf-8")
        logger.info(
            "Generated %s from %s (force=%s, %d keys): %s",
            env_path, example_path, force, len(touched_keys), ", ".join(touched_keys),
        )
        return

    existing_text = env_path.read_text(encoding="utf-8")
    existing_keys = parse_env(env_path)
    appended: list[str] = []
    for line in schema:
        if isinstance(line, _KeyLine) and line.key not in existing_keys:
            value = _resolve(line.key, line.default, computed)
            appended.append(f"{line.key}={value}")

    if not appended:
        logger.info("No missing keys to reconcile in %s", env_path)
        return

    if existing_text and not existing_text.endswith("\n"):
        existing_text += "\n"
    env_path.write_text(existing_text + "\n".join(appended) + "\n", encoding="utf-8")
    logger.info(
        "Reconciled %s: appended %d missing key(s): %s",
        env_path, len(appended), ", ".join(entry.split("=", 1)[0] for entry in appended),
    )


def update_env(env_path: Path, values: dict[str, str]) -> None:
    for key, value in values.items():
        if any(c in value for c in "\r\n\x00"):
            raise ValueError(f"{key}: el valor no puede contener saltos de línea ni NUL")

    original = env_path.read_text(encoding="utf-8") if env_path.is_file() else ""
    pending = dict(values)
    out: list[str] = []
    for raw in original.splitlines():
        stripped = raw.strip()
        key, sep, _ = raw.partition("=")
        if sep and stripped and not stripped.startswith("#") and key.strip() in values:
            out.append(f"{key.strip()}={values[key.strip()]}")
            pending.pop(key.strip(), None)
        else:
            out.append(raw)
    out.extend(f"{key}={value}" for key, value in pending.items())
    text = "\n".join(out) + "\n"

    mode = stat.S_IMODE(env_path.stat().st_mode) if env_path.is_file() else 0o600
    if SECRET_KEYS.intersection(values):
        mode = (mode & 0o700) | 0o600
    fd, tmp_name = tempfile.mkstemp(dir=str(env_path.parent), prefix=".env.", suffix=".tmp")
    tmp = Path(tmp_name)
    try:
        with os.fdopen(fd, "w", encoding="utf-8", newline="") as handle:
            handle.write(text)
        os.chmod(tmp, mode)
        os.replace(tmp, env_path)
    except BaseException:
        tmp.unlink(missing_ok=True)
        raise

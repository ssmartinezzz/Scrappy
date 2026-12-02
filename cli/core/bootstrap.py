from __future__ import annotations

import secrets
from typing import Optional

from cli.core.config import Config
from cli.core.env_file import compute_defaults, generate_env, update_env
from cli.core.errors import EnvGenError

MIN_PASSWORD_LENGTH = 12

_EXACT_PLACEHOLDERS = frozenset({
    "cambiame-por-una-password-real",
    "replace-me-with-random-too",
    "replace-me-with-at-least-32-bytes-of-random",
})
_PLACEHOLDER_MARKERS = ("cambiame", "replace-me")


def is_placeholder(value: str) -> bool:
    lowered = value.strip().lower()
    if not lowered:
        return False
    return lowered in _EXACT_PLACEHOLDERS or any(m in lowered for m in _PLACEHOLDER_MARKERS)


def init_env(cfg: Config) -> None:
    generate_env(cfg.repo_root / ".env.example", cfg.repo_root / ".env", compute_defaults(cfg))


def set_admin(cfg: Config, username: str, password: Optional[str]) -> bool:
    username = username.strip()
    if not username or any(c.isspace() for c in username):
        raise EnvGenError("usuario admin inválido", "Usá un nombre sin espacios, ej: admin")

    generated = not password
    if generated:
        password = secrets.token_urlsafe(18)
    elif is_placeholder(password):
        raise EnvGenError(
            "esa password es un valor de ejemplo público",
            "El backend se niega a sembrarla; elegí otra.",
        )
    elif len(password) < MIN_PASSWORD_LENGTH:
        raise EnvGenError(f"la password debe tener al menos {MIN_PASSWORD_LENGTH} caracteres")

    init_env(cfg)
    update_env(cfg.repo_root / ".env", {
        "ADMIN_BOOTSTRAP_USERNAME": username,
        "ADMIN_BOOTSTRAP_PASSWORD": password,
    })
    return generated

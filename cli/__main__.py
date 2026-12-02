from __future__ import annotations

import argparse
import os
import platform
import sys
from typing import Callable, Optional, Sequence

from cli.core.config import Config, load_config


def is_legacy_cmd_without_ansi(
    system: Optional[str] = None,
    environ: Optional[dict] = None,
) -> bool:
    system = system if system is not None else platform.system()
    environ = environ if environ is not None else os.environ
    if system != "Windows":
        return False
    if environ.get("WT_SESSION") or environ.get("TERM_PROGRAM"):
        return False
    if environ.get("ANSICON") or environ.get("ConEmuANSI") == "ON":
        return False
    return True


def detect_interactive(
    argv: Sequence[str],
    environ: dict,
    stdout_isatty: bool,
    stdin_isatty: bool,
    system: Optional[str] = None,
) -> bool:
    if "--plain" in argv:
        return False
    if environ.get("NO_COLOR"):
        return False
    if environ.get("TERM") == "dumb":
        return False
    if not stdout_isatty or not stdin_isatty:
        return False
    if is_legacy_cmd_without_ansi(system=system, environ=environ):
        return False
    return True


def parse_args(argv: Sequence[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        prog="cli", description="Fashion Scraper native CLI (build + orchestrate + REST client)"
    )
    parser.add_argument(
        "--plain",
        action="store_true",
        help="Force the non-interactive plain-text runner, bypassing capability detection.",
    )
    parser.add_argument(
        "--regenerate",
        "--force",
        dest="force_env",
        action="store_true",
        help=(
            "Overwrite .env from computed defaults, bypassing create-if-absent/"
            "additive-reconcile (task 1.3.7 / spec: env-file-generation, "
            "'Explicit Force Regenerate Flag')."
        ),
    )
    parser.add_argument(
        "--init-env",
        action="store_true",
        help="Create .env (or append missing keys) and exit. Non-interactive.",
    )
    parser.add_argument(
        "--set-admin",
        metavar="USER",
        help=(
            "Write the bootstrap admin into .env and exit. The password is read as one "
            "line from stdin; an empty line generates one. It is never printed."
        ),
    )
    return parser.parse_args(list(argv))


_ADMIN_FIRST_BOOT_ONLY = (
    "Sólo vale para el primer arranque: si el backend ya creó ese usuario, "
    "esto no cambia su password."
)


def _run_setup(args: argparse.Namespace, cfg: Config) -> int:
    from cli.core.bootstrap import init_env, set_admin
    from cli.core.errors import CliError

    try:
        if args.set_admin is not None:
            line = sys.stdin.readline() if not sys.stdin.isatty() else ""
            generated = set_admin(cfg, args.set_admin, line.rstrip("\r\n") or None)
            origen = "generada" if generated else "la indicada"
            print(f"ADMIN_BOOTSTRAP_USERNAME={args.set_admin.strip()} y ADMIN_BOOTSTRAP_PASSWORD "
                  f"({origen}) escritas en .env. {_ADMIN_FIRST_BOOT_ONLY}")
        else:
            init_env(cfg)
            print(f".env listo en {cfg.repo_root / '.env'}")
    except CliError as exc:
        print(f"Error: {exc}", file=sys.stderr)
        return 2
    return 0


def _load_tui_run() -> Optional[Callable[..., int]]:
    try:
        from cli.tui.app import run as tui_run
    except ImportError:
        return None
    return tui_run


def main(
    argv: Optional[Sequence[str]] = None,
    cfg: Optional[Config] = None,
    environ: Optional[dict] = None,
    stdout_isatty: Optional[Callable[[], bool]] = None,
    stdin_isatty: Optional[Callable[[], bool]] = None,
) -> int:
    argv = list(argv if argv is not None else sys.argv[1:])
    args = parse_args(argv)
    cfg = cfg if cfg is not None else load_config()
    if args.init_env or args.set_admin is not None:
        return _run_setup(args, cfg)
    environ = environ if environ is not None else os.environ
    stdout_isatty = stdout_isatty or sys.stdout.isatty
    stdin_isatty = stdin_isatty or sys.stdin.isatty

    interactive = detect_interactive(
        argv=argv,
        environ=environ,
        stdout_isatty=stdout_isatty(),
        stdin_isatty=stdin_isatty(),
    )

    if interactive:
        tui_run = _load_tui_run()
        if tui_run is not None:
            return tui_run(cfg, force_env=args.force_env)

    from cli.plain.runner import run as plain_run

    return plain_run(cfg, force_env=args.force_env)


if __name__ == "__main__":
    raise SystemExit(main())

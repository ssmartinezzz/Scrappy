from __future__ import annotations

import logging
import os
import platform
import shutil
import subprocess
from pathlib import Path
from typing import Callable, Optional, Sequence

from cli.core.config import Config
from cli.core.env_file import compute_defaults, generate_env, parse_env
from cli.core.errors import BuildError

logger = logging.getLogger(__name__)

JAR_NAME = "fashion-scraper-1.1.0.jar"

Runner = Callable[..., object]


def _default_runner(cmd: Sequence[str], *, cwd: Path, env: dict) -> "subprocess.CompletedProcess":
    return subprocess.run(list(cmd), cwd=str(cwd), env=env, check=True)


def _mtime(path: Path) -> Optional[float]:
    try:
        return os.stat(path).st_mtime
    except OSError:
        return None


def _newer_than(stamp: float, files: Sequence[Path], trees: Sequence[Path]) -> bool:
    for path in files:
        mtime = _mtime(path)
        if mtime is not None and mtime > stamp:
            return True
    for tree in trees:
        for folder, _dirs, names in os.walk(tree):
            for name in names:
                mtime = _mtime(Path(folder) / name)
                if mtime is not None and mtime > stamp:
                    return True
    return False


def is_built(cfg: Config) -> bool:
    root = cfg.repo_root
    jar = root / "scraper" / "scraper.jar"
    dist = root / "frontend" / "dist"
    if not jar.is_file() or not dist.is_dir():
        return False

    jar_stamp = _mtime(jar)
    if jar_stamp is not None and _newer_than(
        jar_stamp, [root / "scraper" / "pom.xml"], [root / "scraper" / "src" / "main"]
    ):
        return False

    bundle_stamp = _mtime(dist / "index.html")
    if bundle_stamp is None:
        bundle_stamp = _mtime(dist)
    frontend = root / "frontend"
    return not (
        bundle_stamp is not None
        and _newer_than(
            bundle_stamp,
            [frontend / "package.json", frontend / "index.html"],
            [frontend / "src"],
        )
    )


def _npm_cmd(cfg: Config) -> str:
    if platform.system() == "Windows":
        exe = "npm.cmd"
        vendored = cfg.tools.node / exe
    else:
        exe = "npm"
        vendored = cfg.tools.node / "bin" / "npm"
    return str(vendored) if vendored.is_file() else exe


def _mvn_cmd(cfg: Config) -> str:
    exe = "mvn.cmd" if platform.system() == "Windows" else "mvn"
    vendored = cfg.tools.maven / "bin" / exe
    return str(vendored) if vendored.is_file() else exe


def build_project(
    cfg: Config,
    example_path: Optional[Path] = None,
    env_path: Optional[Path] = None,
    frontend_example_path: Optional[Path] = None,
    frontend_env_path: Optional[Path] = None,
    force_env: bool = False,
    runner: Runner = _default_runner,
) -> None:
    example_path = example_path or (cfg.repo_root / ".env.example")
    env_path = env_path or (cfg.repo_root / ".env")
    frontend_example_path = frontend_example_path or (cfg.repo_root / "frontend" / ".env.example")
    frontend_env_path = frontend_env_path or (cfg.repo_root / "frontend" / ".env")

    computed = compute_defaults(cfg)
    generate_env(example_path, env_path, computed, force=force_env)
    generate_env(frontend_example_path, frontend_env_path, computed, force=force_env)
    env_values = parse_env(env_path)
    frontend_env_values = parse_env(frontend_env_path)
    child_env = {**os.environ, **env_values, **frontend_env_values}

    frontend_dir = cfg.repo_root / "frontend"
    scraper_dir = cfg.repo_root / "scraper"

    try:
        runner([_npm_cmd(cfg), "install"], cwd=frontend_dir, env=child_env)
        runner([_npm_cmd(cfg), "run", "build"], cwd=frontend_dir, env=child_env)
        runner(
            [_mvn_cmd(cfg), "clean", "package", "-DskipTests"],
            cwd=scraper_dir,
            env=child_env,
        )
    except BuildError:
        raise
    except Exception as exc:  # noqa: BLE001
        raise BuildError(
            f"Build step failed: {exc}",
            action="Check the vendored toolchain under _tools/ and rerun the build.",
        ) from exc

    jar_src = scraper_dir / "target" / JAR_NAME
    jar_dst = scraper_dir / "scraper.jar"
    if not jar_src.is_file():
        raise BuildError(
            f"Expected build artifact not found: {jar_src}",
            action="Confirm `mvn clean package -DskipTests` completed and produced the fat jar.",
        )
    shutil.copyfile(jar_src, jar_dst)
    logger.info("Build complete: %s -> %s", jar_src, jar_dst)

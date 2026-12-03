from __future__ import annotations

import logging
import os
import platform
import re
import signal
import subprocess
from dataclasses import dataclass, field
from pathlib import Path
from typing import IO, Callable, Optional

from cli.core.config import Config
from cli.core.errors import ProcessError
from cli.core.logs import log_dir, open_log, service_log_path

logger = logging.getLogger(__name__)

PopenFactory = Callable[..., "subprocess.Popen"]
TaskkillFn = Callable[[int], None]
KillpgFn = Callable[[int, int], None]


@dataclass
class ManagedProcess:
    name: str
    popen: "subprocess.Popen"
    log_path: Optional[Path] = None
    log_file: Optional[IO[bytes]] = None


def _default_popen(cmd, *, cwd, **kwargs) -> "subprocess.Popen":
    return subprocess.Popen(cmd, cwd=str(cwd), **kwargs)


def _java_exe(cfg: Config) -> str:
    exe = "java.exe" if platform.system() == "Windows" else "java"
    vendored = cfg.tools.jdk21 / "bin" / exe
    return str(vendored) if vendored.is_file() else "java"


DEFAULT_MAX_HEAP = "2304m"
_HEAP_RE = re.compile(r"\d+[mMgG]")


def _max_heap(child_env: dict) -> str:
    value = (child_env.get("SCRAPER_MAX_HEAP") or "").strip()
    if not value:
        return DEFAULT_MAX_HEAP
    if not _HEAP_RE.fullmatch(value):
        raise ProcessError(
            f"SCRAPER_MAX_HEAP={value!r} no es un tamaño de heap válido.",
            action="Usá un entero con sufijo m o g (por ejemplo 2g o 3072m) en .env, "
            "o borrá la variable para usar el default.",
        )
    return value


def _npm_cmd(cfg: Config) -> str:
    if platform.system() == "Windows":
        vendored = cfg.tools.node / "npm.cmd"
    else:
        vendored = cfg.tools.node / "bin" / "npm"
    return str(vendored) if vendored.is_file() else "npm"


@dataclass
class ProcessManager:
    is_windows: bool = field(default_factory=lambda: platform.system() == "Windows")
    popen_factory: PopenFactory = _default_popen
    _procs: list[ManagedProcess] = field(default_factory=list)

    def launch_backend(
        self,
        cfg: Config,
        database_password: str,
        env: Optional[dict] = None,
        python_exe: Optional[str] = None,
        python_dir: Optional[str] = None,
    ) -> ManagedProcess:
        scraper_dir = cfg.repo_root / "scraper"
        jar = scraper_dir / "scraper.jar"
        if not jar.is_file():
            raise ProcessError(
                "scraper/scraper.jar todavía no existe — el backend no se puede lanzar.",
                action="Corré `build` primero.",
            )
        log_path = service_log_path(cfg, "backend")

        child_env = {**os.environ, **(env or {})}

        cmd = [
            _java_exe(cfg),
            f"-Xmx{_max_heap(child_env)}",
            "-XX:+HeapDumpOnOutOfMemoryError",
            f"-XX:HeapDumpPath={log_dir(cfg)}",
            "-Dfile.encoding=UTF-8",
            f"-DDATABASE_PASSWORD={database_password}",
        ]
        if python_exe:
            cmd.append(f"-DPYTHON_EXE={python_exe}")
        if python_dir:
            cmd.append(f"-DPYTHON_DIR={python_dir}")
        cmd += ["-jar", "scraper.jar"]

        log_file = self._open_service_log(cfg, "backend")
        try:
            popen = self.popen_factory(
                cmd,
                cwd=scraper_dir,
                env=child_env,
                **self._stdio_kwargs(log_file),
                **self._spawn_kwargs(),
            )
        except Exception as exc:
            log_file.close()
            raise ProcessError(
                f"Failed to launch backend: {exc}",
                action=f"Check {log_path} and confirm the vendored JDK + scraper.jar exist.",
            ) from exc

        managed = ManagedProcess(
            name="backend", popen=popen, log_path=log_path, log_file=log_file
        )
        self._procs.append(managed)
        return managed

    def launch_frontend(self, cfg: Config, env: Optional[dict] = None) -> ManagedProcess:
        frontend_dir = cfg.repo_root / "frontend"
        if not (frontend_dir / "dist").is_dir():
            raise ProcessError(
                "frontend/dist todavía no existe — el frontend no está buildeado.",
                action="Corré `build` primero; `npm run preview` sirve dist/.",
            )
        cmd = [
            _npm_cmd(cfg),
            "run",
            "preview",
            "--",
            "--port",
            str(cfg.ports.frontend),
            "--strictPort",
            "--clearScreen",
            "false",
        ]
        child_env = {**os.environ, **(env or {})}
        log_path = service_log_path(cfg, "frontend")
        log_file = self._open_service_log(cfg, "frontend")
        try:
            popen = self.popen_factory(
                cmd,
                cwd=frontend_dir,
                env=child_env,
                **self._stdio_kwargs(log_file),
                **self._spawn_kwargs(),
            )
        except Exception as exc:
            log_file.close()
            raise ProcessError(
                f"Failed to launch frontend: {exc}",
                action="Confirm the vendored Node + `npm run build` (frontend/dist) exist.",
            ) from exc

        managed = ManagedProcess(
            name="frontend", popen=popen, log_path=log_path, log_file=log_file
        )
        self._procs.append(managed)
        return managed

    @staticmethod
    def _open_service_log(cfg: Config, service: str) -> IO[bytes]:
        try:
            return open_log(cfg, service)
        except OSError as exc:
            raise ProcessError(
                f"No se pudo abrir el log de {service}: {exc}",
                action=f"Verificá permisos y espacio en {log_dir(cfg)}.",
            ) from exc

    @staticmethod
    def _stdio_kwargs(log_file: IO[bytes]) -> dict:
        return {
            "stdout": log_file,
            "stderr": subprocess.STDOUT,
            "stdin": subprocess.DEVNULL,
        }

    def _spawn_kwargs(self) -> dict:
        if self.is_windows:
            return {"creationflags": getattr(subprocess, "CREATE_NEW_PROCESS_GROUP", 0)}
        return {"start_new_session": True}

    def shutdown_all(
        self,
        timeout: float = 5.0,
        taskkill: Optional[TaskkillFn] = None,
        killpg: Optional[KillpgFn] = None,
    ) -> None:
        for managed in list(self._procs):
            pid = managed.popen.pid
            try:
                if self.is_windows:
                    self._teardown_windows(pid, taskkill)
                else:
                    self._teardown_posix(managed.popen, pid, timeout, killpg)
            except ProcessLookupError:
                pass
            except Exception:  # noqa: BLE001
                logger.warning(
                    "Teardown of %s (pid=%s) hit a non-fatal error",
                    managed.name, pid, exc_info=True,
                )
            finally:
                if managed.log_file is not None:
                    try:
                        managed.log_file.close()
                    except Exception:  # noqa: BLE001
                        pass
        self._procs.clear()

    def alive(self) -> list[str]:
        names = []
        for managed in self._procs:
            poll = getattr(managed.popen, "poll", None)
            if poll is None or poll() is None:
                names.append(managed.name)
        return names

    def _teardown_windows(self, pid: int, taskkill: Optional[TaskkillFn]) -> None:
        kill = taskkill or (
            lambda p: subprocess.run(["taskkill", "/PID", str(p), "/T", "/F"], check=False)
        )
        kill(pid)

    def _teardown_posix(
        self,
        popen: "subprocess.Popen",
        pid: int,
        timeout: float,
        killpg: Optional[KillpgFn],
    ) -> None:
        kill = killpg or (lambda p, sig: os.killpg(os.getpgid(p), sig))
        kill(pid, signal.SIGTERM)
        try:
            popen.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            kill(pid, signal.SIGKILL)

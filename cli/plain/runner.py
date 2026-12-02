from __future__ import annotations

import getpass
import sys
import time
import webbrowser
from datetime import datetime, timezone
from typing import Callable, Optional, TextIO

from cli.core import lan_report, logs, smtp_setup
from cli.core.builder import build_project, is_built
from cli.core.commands import find, menu_text
from cli.core.config import Config
from cli.core.env_file import compute_defaults, generate_env, parse_env
from cli.core.flaresolverr import FlareSolverrService
from cli.core.grafana import GrafanaService, describe as describe_grafana
from cli.core.lan_proxy import LanProxyService
from cli.core.notices import CloudflareNotices
from cli.core.runtime_config import LOCAL, Origins, apply_mode, preflight
from cli.core.errors import CliError
from cli.core.processes import ProcessManager
from cli.core.progress import ChangeLog, ScrapeView, render_lines
from cli.core.rest import RestClient, build_rest_client
from cli.core.sse import EventFollower

STARTUP_GRACE_SECONDS = 1.5

MENU = (
    "Fashion Scraper -- plain mode (non-interactive terminal detected)\n"
    + menu_text()
)


MAX_RECHAZOS_SEGUIDOS = smtp_setup.MAX_RECHAZOS_SEGUIDOS


def _default_secret_reader(in_: TextIO) -> Callable[[str], Optional[str]]:
    def read(prompt: str) -> Optional[str]:
        if in_ is sys.stdin and in_.isatty():
            return getpass.getpass(prompt)
        line = in_.readline()
        return None if line == "" else line.rstrip("\n")

    return read


def _utcnow() -> datetime:
    return datetime.now(timezone.utc)


def _payload_text(payload: object) -> str:
    return str(payload)


def cmd_status(rest: RestClient) -> str:
    return _payload_text(rest.status())


def cmd_scrape(rest: RestClient) -> str:
    return _payload_text(rest.scrape())


def cmd_retrain(rest: RestClient) -> str:
    return _payload_text(rest.entrenar())


def cmd_list_sitios(rest: RestClient) -> str:
    return _payload_text(rest.listar_sitios())


def cmd_add_sitio(rest: RestClient, nombre: str, url: str, plataforma: str = "tiendanube") -> str:
    return _payload_text(rest.crear_sitio(nombre, url, plataforma))


def cmd_del_sitio(rest: RestClient, nombre: str) -> str:
    return _payload_text(rest.eliminar_sitio(nombre))


def cmd_logs(cfg: Config, service: Optional[str] = None, count: Optional[str] = None) -> str:
    resolved = logs.resolve_service(service)
    lines = logs.tail(
        logs.service_log_path(cfg, resolved),
        lines=int(count) if count and count.isdigit() else logs.DEFAULT_TAIL_LINES,
    )
    if not lines:
        return f"sin log todavía para {resolved}"
    return "\n".join(lines)


def cmd_open_dashboard(
    cfg: Config,
    open_url: Optional[str] = None,
    opener: Callable[[str], object] = webbrowser.open,
) -> str:
    url = open_url or f"http://localhost:{cfg.ports.frontend}"
    opener(url)
    return f"Opened {url}"


class PlainRunner:
    def __init__(
        self,
        cfg: Config,
        rest: Optional[RestClient] = None,
        processes: Optional[ProcessManager] = None,
        out: TextIO = sys.stdout,
        in_: TextIO = sys.stdin,
        opener: Callable[[str], object] = webbrowser.open,
        follower_factory: Callable[[RestClient], EventFollower] = EventFollower,
        lan_proxy: Optional[LanProxyService] = None,
        flaresolverr: Optional[FlareSolverrService] = None,
        grafana: Optional[GrafanaService] = None,
        notice_follower_factory: Optional[Callable[[RestClient], EventFollower]] = None,
        secret_reader: Optional[Callable[[str], Optional[str]]] = None,
    ) -> None:
        self.cfg = cfg
        self.follower_factory = follower_factory
        self.rest = rest or build_rest_client(cfg)
        self.notices = CloudflareNotices(
            self.rest,
            notice_follower_factory or follower_factory,
            lambda _level, line: self._print(line),
        )
        self.processes = processes or ProcessManager()
        self.lan_proxy = lan_proxy or LanProxyService()
        self.flaresolverr = flaresolverr or FlareSolverrService()
        self.grafana = grafana or GrafanaService()
        self.out = out
        self.in_ = in_
        self.secret_reader = secret_reader or _default_secret_reader(in_)
        self.opener = opener
        self.active_origins: Optional[Origins] = None

    def _print(self, text: str) -> None:
        print(text, file=self.out)

    def _watch(self) -> None:
        view = ScrapeView()
        view.apply("status", self.rest.status())
        if not view.running:
            self._print(f"No hay un scrape en curso (estado: {view.status or 'desconocido'}).")
            return
        changes = ChangeLog()
        for line in changes.lines(view, _utcnow()) or [view.mensaje or view.status]:
            self._print(line)
        follower = self.follower_factory(self.rest)
        try:
            for event in follower.events():
                if event.name == "reconnecting":
                    self._print(f"reconectando (intento {event.data['attempt']})…")
                    continue
                view.apply(event.name, event.data)
                for line in changes.lines(view, _utcnow()):
                    self._print(line)
                if not view.running:
                    break
        except KeyboardInterrupt:
            self._print("watch detenido (el scrape sigue corriendo).")
            return
        finally:
            follower.close()
        self._print(f"Scrape terminó: {view.status} — {view.mensaje}".rstrip(" —"))
        for line in render_lines(view, _utcnow()):
            self._print(line)

    def _mail_setup(self) -> None:
        wizard = smtp_setup.new_wizard(self.cfg.repo_root)
        self._print(f"Configurar mail (SMTP). Escribí `{smtp_setup.CANCEL_WORD}` para salir.")
        rechazos = 0
        while not wizard.done:
            answer = self._mail_answer(wizard.current())
            error = None if answer is None else wizard.answer(answer)
            rechazos = rechazos + 1 if error else 0
            if error:
                self._print(error)
            if answer is None or rechazos >= MAX_RECHAZOS_SEGUIDOS:
                self._print("Configuración cancelada: .env no se tocó.")
                return
        smtp_setup.save(self.cfg.repo_root, wizard)
        for line in wizard.summary():
            self._print(f"  {line}")
        self._print(smtp_setup.RESTART_NOTE)

    def _mail_answer(self, question) -> Optional[str]:
        self._print(question.text + (f" [{question.default}]" if question.default else ""))
        if question.secret:
            return self.secret_reader(f"{question.text}: ")
        line = self.in_.readline()
        if line == "" or line.strip().lower() == smtp_setup.CANCEL_WORD:
            return None
        return line.rstrip("\n")

    def _mail(self, args: list[str]) -> None:
        sub = args[0] if args else "setup"
        if sub == "setup" and len(args) <= 1:
            self._mail_setup()
        elif sub == "test" and len(args) <= 2:
            self._print(smtp_setup.send_test_mail(self.rest, self.cfg.repo_root, args[1] if len(args) > 1 else None))
        else:
            self._print(f"Usage: {find('mail').usage}")

    def _env(self) -> dict:
        return parse_env(self.cfg.repo_root / ".env")

    def dispatch(self, line: str) -> bool:
        command = line.strip()
        if not command:
            return True

        parts = command.split()
        verb, args = parts[0], parts[1:]
        cmd = find(verb)
        if cmd is None:
            self._print(f"Unknown command: {command!r}. Type 'help' or 'q' to quit.")
            return True
        if cmd.name == "quit":
            return False

        try:
            name = cmd.name
            if name == "build":
                build_project(self.cfg)
                self._print("Build complete.")
            elif name == "start":
                mode = args[0] if args else LOCAL
                preflight(mode, proxy=self.lan_proxy)
                if not is_built(self.cfg):
                    self._print("jar/frontend ausente o desactualizado — compilando primero…")
                    build_project(self.cfg)
                env = self._env()
                startup = apply_mode(self.cfg, mode, env, proxy=self.lan_proxy)
                self.active_origins = startup.origins
                self._print(f"modo {mode} — API en {startup.origins.backend}")
                report = lan_report.render(startup)
                if report:
                    self._print(report)
                solver = self.flaresolverr.ensure_flaresolverr(self.cfg)
                if solver:
                    self._print(solver)
                self.processes.launch_backend(
                    self.cfg, database_password=env.get("DATABASE_PASSWORD", ""), env=env
                )
                self.processes.launch_frontend(self.cfg, env=env)
                self.notices.start()
                time.sleep(STARTUP_GRACE_SECONDS)
                dead = [n for n in ("backend", "frontend") if n not in self.processes.alive()]
                if dead:
                    self._print(
                        f"{' and '.join(dead)} died on startup — run "
                        f"`logs {dead[0]}` to see why."
                    )
                else:
                    self._print("Backend + frontend started. Su salida va a `logs`.")
            elif name == "stop":
                self.notices.stop()
                self.processes.shutdown_all()
                self.lan_proxy.stop_proxy(self.cfg)
                self.active_origins = None
                self._print("Backend + frontend stopped.")
            elif name == "scrape":
                self._print(cmd_scrape(self.rest))
                if "--watch" in args:
                    self._watch()
            elif name == "watch":
                self._watch()
            elif name == "retrain":
                self._print(cmd_retrain(self.rest))
            elif name == "status":
                self._print(cmd_status(self.rest))
            elif name == "sites":
                self._print(cmd_list_sitios(self.rest))
            elif name == "logs":
                self._print(cmd_logs(self.cfg, *args[:2]))
            elif name == "mail":
                self._mail(args)
            elif name == "grafana":
                self._print(describe_grafana(self.grafana.info(self.cfg)))
            elif name == "open":
                url = self.active_origins.frontend if self.active_origins else None
                self._print(cmd_open_dashboard(self.cfg, url, self.opener))
            elif name == "help":
                self._print(MENU)
            elif name == "clear":
                self._print("-" * 60)
            elif name == "add-site":
                if len(args) < 2:
                    self._print(f"Usage: {cmd.usage}")
                else:
                    plataforma = args[2] if len(args) > 2 else "tiendanube"
                    self._print(cmd_add_sitio(self.rest, args[0], args[1], plataforma))
            elif name == "del-site":
                if not args:
                    self._print(f"Usage: {cmd.usage}")
                else:
                    self._print(cmd_del_sitio(self.rest, args[0]))
        except CliError as exc:
            self._print(f"Error: {exc.message}")
        except Exception as exc:  # noqa: BLE001
            self._print(f"Error: {exc}")
        return True

    def run(self) -> int:
        self._print(MENU)
        try:
            while True:
                line = self.in_.readline()
                if line == "":
                    break
                if not self.dispatch(line):
                    break
        finally:
            self.notices.stop()
            self.processes.shutdown_all()
            self.flaresolverr.stop_flaresolverr(self.cfg)
            self.grafana.stop_grafana(self.cfg)
        return 0


def run(cfg: Config, force_env: bool = False, **kwargs) -> int:
    if force_env:
        generate_env(
            cfg.repo_root / ".env.example",
            cfg.repo_root / ".env",
            compute_defaults(cfg),
            force=True,
        )
    runner = PlainRunner(cfg, **kwargs)
    return runner.run()

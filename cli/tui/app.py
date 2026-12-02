from __future__ import annotations

import time
import webbrowser
from datetime import datetime, timezone
from typing import Callable, Optional

from textual import work
from textual.app import App, ComposeResult
from textual.binding import Binding
from textual.containers import Horizontal
from textual.widgets import Input, Static

from cli.core import health, lan_report, logs, smtp_setup
from cli.core.commands import find, help_lines
from cli.core.config import Config
from cli.core.env_file import compute_defaults, generate_env
from cli.core.errors import CliError
from cli.core.flaresolverr import FlareSolverrService
from cli.core.grafana import GrafanaService, describe as describe_grafana
from cli.core.health import ConnectFn
from cli.core.processes import ProcessManager
from cli.core.lan_proxy import LanProxyService
from cli.core.notices import CloudflareNotices
from cli.core.progress import ScrapeView, render_lines
from cli.core.rest import RestClient, build_rest_client
from cli.core.sse import EventFollower
from cli.core.runtime_config import LOCAL, apply_mode, preflight
from cli.tui.widgets import (
    CommandSuggester,
    Console,
    HintBar,
    LiveScrape,
    StatusBar,
    format_payload,
    verb_completion,
)

HEALTH_REFRESH_SECONDS = 2.0

STARTUP_GRACE_SECONDS = 1.5

BANNER = "scrappy · consola nativa — `help` lista todo"
PROMPT = "#prompt"


class Prompt(Input):
    BINDINGS = [
        Binding("tab", "complete", "Completar", show=False),
        Binding("up", "history_prev", "Anterior", show=False),
        Binding("down", "history_next", "Siguiente", show=False),
    ]

    def action_complete(self) -> None:
        completed = verb_completion(self.value)
        if completed:
            self.value = completed
            self.cursor_position = len(self.value)

    def action_history_prev(self) -> None:
        self.app.recall_history(-1)

    def action_history_next(self) -> None:
        self.app.recall_history(1)


class ScrappyConsole(App):
    TITLE = "scrappy"

    CSS = """
    $bg:        #0b0f14;
    $bg-raised: #0e141b;
    $bg-strip:  #111820;
    $fg:        #d7e3ea;
    $fg-muted:  #9aa7b0;
    $fg-faint:  #4a5a66;
    $fg-ghost:  #3d4a55;
    $accent:    #4ade80;
    $rule:      #1e2a35;

    Screen {
        background: $bg;
        color: $fg;
        layout: vertical;
    }

    /* -- one-line health strip -------------------------------------- */
    #statusbar {
        height: 1;
        width: 100%;
        padding: 0 1;
        background: $bg-strip;
        color: $fg-muted;
    }

    /* -- live scrape view: only shown while following a run ---------- */
    #live {
        height: auto;
        max-height: 14;
        width: 100%;
        padding: 0 1;
        background: $bg-raised;
        color: $fg;
        overflow-y: auto;
    }

    /* -- the console: the only thing that grows --------------------- */
    #console {
        height: 1fr;
        width: 100%;
        padding: 0 1;
        background: $bg;
        scrollbar-size-vertical: 1;
        scrollbar-background: $bg;
        scrollbar-color: $rule;
    }

    /* -- prompt row -------------------------------------------------- */
    #promptrow {
        height: 1;
        width: 100%;
        background: $bg-raised;
    }
    #sigil {
        width: 2;
        height: 1;
        color: $accent;
        text-style: bold;
        background: $bg-raised;
    }
    #prompt {
        height: 1;
        width: 1fr;
        border: none;
        padding: 0;
        background: $bg-raised;
        color: $fg;
    }
    #prompt > .input--placeholder, #prompt > .input--suggestion {
        color: $fg-ghost;
    }
    #prompt > .input--cursor {
        background: $accent;
        color: $bg;
    }

    /* -- one-line contextual hint ------------------------------------ */
    #hint {
        height: 1;
        width: 100%;
        padding: 0 1;
        background: $bg;
        color: $fg-faint;
    }
    """

    BINDINGS = [
        Binding("ctrl+c", "quit_app", "Salir", priority=True, show=False),
        Binding("ctrl+l", "wipe_console", "Limpiar", priority=True, show=False),
    ]

    def __init__(
        self,
        cfg: Config,
        rest: Optional[RestClient] = None,
        processes: Optional[ProcessManager] = None,
        open_url: Optional[str] = None,
        opener: Callable[[str], object] = webbrowser.open,
        connect: Optional[ConnectFn] = None,
        follower_factory: Callable[[RestClient], EventFollower] = EventFollower,
        lan_proxy: Optional[LanProxyService] = None,
        flaresolverr: Optional[FlareSolverrService] = None,
        grafana: Optional[GrafanaService] = None,
        notice_follower_factory: Optional[Callable[[RestClient], EventFollower]] = None,
    ) -> None:
        super().__init__()
        self.follower_factory = follower_factory
        self._follower: Optional[EventFollower] = None
        self.cfg = cfg
        self.rest = rest or build_rest_client(cfg)
        self.notices = CloudflareNotices(
            self.rest,
            notice_follower_factory or follower_factory,
            lambda level, line: self._ui(self._emit, level, line),
        )
        self.processes = processes or ProcessManager()
        self.lan_proxy = lan_proxy or LanProxyService()
        self.flaresolverr = flaresolverr or FlareSolverrService()
        self.grafana = grafana or GrafanaService()
        self.open_url = open_url
        self.active_origins = None
        self.opener = opener
        self.connect = connect
        self.history: list[str] = []
        self._history_pos = 0
        self._wizard: Optional[smtp_setup.SmtpWizard] = None
        self._wizard_rechazos = 0
        self._prompt_suggester = None

    def compose(self) -> ComposeResult:
        yield StatusBar(id="statusbar")
        yield LiveScrape(id="live")
        yield Console(id="console")
        with Horizontal(id="promptrow"):
            yield Static("❯ ", id="sigil")
            yield Prompt(
                placeholder="comando…",
                suggester=CommandSuggester(),
                id="prompt",
            )
        yield HintBar(id="hint")

    def on_mount(self) -> None:
        self._emit("info", BANNER)
        self.query_one(PROMPT, Prompt).focus()
        self._refresh_health()
        self.set_interval(HEALTH_REFRESH_SECONDS, self._refresh_health)

    @work(thread=True, exclusive=True, group="health")
    def _refresh_health(self) -> None:
        report = health.health_report(self.cfg, connect=self.connect)
        self.call_from_thread(self._apply_health, report)

    def _apply_health(self, report) -> None:
        try:
            self.query_one("#statusbar", StatusBar).update_health(report)
        except Exception:  # noqa: BLE001
            pass

    def _emit(self, kind: str, text: object) -> None:
        try:
            self.query_one("#console", Console).emit(kind, format_payload(text))
        except Exception:  # noqa: BLE001
            pass

    def _emit_error(self, exc: CliError) -> None:
        self._emit("err", exc.message)
        if exc.action:
            self._emit("info", exc.action)

    def on_input_changed(self, event: Input.Changed) -> None:
        if self._wizard is not None:
            return
        verb = event.value.strip().split(" ")[0]
        cmd = find(verb) if verb else None
        try:
            self.query_one("#hint", HintBar).show(
                f"{cmd.usage}   —   {cmd.help}" if cmd else None
            )
        except Exception:  # noqa: BLE001
            pass

    def on_input_submitted(self, event: Input.Submitted) -> None:
        line = event.value.strip()
        event.input.value = ""
        self._history_pos = len(self.history)
        if self._wizard is not None:
            self._wizard_answer(line)
            return
        if not line:
            return
        self._remember(line)
        self._emit("cmd", line)
        self.dispatch(line)

    def _remember(self, line: str) -> None:
        if not self.history or self.history[-1] != line:
            self.history.append(line)
        self._history_pos = len(self.history)

    def recall_history(self, delta: int) -> None:
        if not self.history:
            return
        self._history_pos = max(0, min(len(self.history), self._history_pos + delta))
        prompt = self.query_one(PROMPT, Prompt)
        prompt.value = (
            "" if self._history_pos >= len(self.history) else self.history[self._history_pos]
        )
        prompt.cursor_position = len(prompt.value)

    def dispatch(self, line: str) -> None:
        parts = line.split()
        verb, args = parts[0], parts[1:]
        cmd = find(verb)
        if cmd is None:
            self._emit("err", f"comando desconocido: {verb}")
            self._emit("info", "escribí `help` para ver los disponibles")
            return

        try:
            handler = getattr(self, f"_cmd_{cmd.name.replace('-', '_')}")
            handler(args)
        except AttributeError:
            self._emit("err", f"comando sin implementar: {cmd.name}")
        except CliError as exc:  # noqa: BLE001
            self._emit_error(exc)
        except Exception as exc:  # noqa: BLE001
            self._emit("err", str(exc))

    @work(thread=True, exclusive=False)
    def _run_core(self, label: str, fn: Callable[[], object]) -> None:
        try:
            result = fn()
        except CliError as exc:
            self.call_from_thread(self._emit_error, exc)
            return
        except Exception as exc:  # noqa: BLE001
            self.call_from_thread(self._emit, "err", f"{label}: {exc}")
            return
        self.call_from_thread(self._emit, "out", result)
        if label in ("build", "start", "stop"):
            self.call_from_thread(self._refresh_health)

    def _usage(self, name: str) -> None:
        cmd = find(name)
        self._emit("err", "faltan argumentos")
        if cmd:
            self._emit("info", cmd.usage)

    def _cmd_build(self, args: list[str]) -> None:
        from cli.core.builder import build_project

        self._emit("info", "compilando (npm + mvn) — puede tardar unos minutos…")
        self._run_core("build", lambda: (build_project(self.cfg), "build listo")[1])

    def _cmd_start(self, args: list[str]) -> None:
        mode = args[0] if args else LOCAL
        self._run_core("start", lambda: self._start_services(mode))

    def _start_services(self, mode: str = LOCAL) -> str:
        from cli.core import builder
        from cli.core.env_file import parse_env

        preflight(mode, proxy=self.lan_proxy)
        if not builder.is_built(self.cfg):
            self.call_from_thread(
                self._emit, "info", "jar/dist ausente o desactualizado — compilando primero…"
            )
            builder.build_project(self.cfg)
            self.call_from_thread(self._refresh_health)

        env = parse_env(self.cfg.repo_root / ".env")
        startup = apply_mode(self.cfg, mode, env, proxy=self.lan_proxy)
        self.active_origins = startup.origins
        self.call_from_thread(self._emit, "info", f"modo {mode} — API en {startup.origins.backend}")
        report = lan_report.render(startup)
        if report:
            self.call_from_thread(self._emit, "info", report)
        solver = self.flaresolverr.ensure_flaresolverr(self.cfg)
        if solver:
            self.call_from_thread(self._emit, "info", solver)
        self.processes.launch_backend(
            self.cfg, database_password=env.get("DATABASE_PASSWORD", ""), env=env
        )
        self.processes.launch_frontend(self.cfg, env=env)
        self.notices.start()

        time.sleep(STARTUP_GRACE_SECONDS)
        dead = [name for name in ("backend", "frontend") if name not in self.processes.alive()]
        if dead:
            return (
                f"{' y '.join(dead)} murió al arrancar — corré `logs {dead[0]}` "
                f"para ver por qué"
            )
        return "backend + frontend arriba — su salida va a `logs` (no a esta consola)"

    def _cmd_stop(self, args: list[str]) -> None:
        def _stop() -> str:
            self.notices.stop()
            self.processes.shutdown_all()
            self.lan_proxy.stop_proxy(self.cfg)
            self.active_origins = None
            return "servicios bajados"

        self._run_core("stop", _stop)

    def _cmd_scrape(self, args: list[str]) -> None:
        if "--watch" in args:
            self._follow_scrape(trigger=True)
        else:
            self._run_core("scrape", self.rest.scrape)

    def _cmd_watch(self, args: list[str]) -> None:
        self._follow_scrape(trigger=False)

    @work(thread=True, exclusive=False, group="watch")
    def _follow_scrape(self, trigger: bool) -> None:
        self._stop_follower()
        follower = None
        view = ScrapeView()
        try:
            if trigger:
                self._ui(self._emit, "out", self.rest.scrape())
            view.apply("status", self.rest.status())
            if not view.running:
                self._ui(self._emit, "info", f"No hay un scrape en curso (estado: {view.status or 'desconocido'}).")
                return
            follower = self._follower = self.follower_factory(self.rest)
            self._ui(self._paint_live, render_lines(view, _utcnow()))
            for event in follower.events():
                if event.name == "reconnecting":
                    notice = [f"reconectando (intento {event.data['attempt']})…"]
                    self._ui(self._paint_live, render_lines(view, _utcnow()) + notice)
                    continue
                view.apply(event.name, event.data)
                self._ui(self._paint_live, render_lines(view, _utcnow()))
                if not view.running:
                    break
        except CliError as exc:
            self._ui(self._emit_error, exc)
        except Exception as exc:  # noqa: BLE001
            self._ui(self._emit, "err", f"watch: {exc}")
        finally:
            if follower is not None:
                follower.close()
                if self._follower is follower:
                    self._follower = None
            self._ui(self._finish_live, view)

    def _ui(self, fn: Callable, *args) -> None:
        try:
            self.call_from_thread(fn, *args)
        except Exception:  # noqa: BLE001
            pass

    def _paint_live(self, lines: list[str]) -> None:
        self.query_one("#live", LiveScrape).show(lines)

    def _finish_live(self, view: ScrapeView) -> None:
        try:
            self.query_one("#live", LiveScrape).hide()
        except Exception:  # noqa: BLE001
            return
        if view.progreso is not None and not view.running:
            self._emit("info", f"Scrape terminó: {view.status} — {view.mensaje}".rstrip(" —"))
            for line in render_lines(view, _utcnow()):
                self._emit("raw", line)

    def _stop_follower(self) -> None:
        follower, self._follower = self._follower, None
        if follower is not None:
            follower.close()

    def _cmd_retrain(self, args: list[str]) -> None:
        self._run_core("retrain", self.rest.entrenar)

    def _cmd_status(self, args: list[str]) -> None:
        self._run_core("status", self.rest.status)

    def _cmd_sites(self, args: list[str]) -> None:
        self._run_core("sites", self.rest.listar_sitios)

    def _cmd_add_site(self, args: list[str]) -> None:
        if len(args) < 2:
            self._usage("add-site")
            return
        nombre, url = args[0], args[1]
        plataforma = args[2] if len(args) > 2 else "tiendanube"
        self._run_core("add-site", lambda: self.rest.crear_sitio(nombre, url, plataforma))

    def _cmd_del_site(self, args: list[str]) -> None:
        if not args:
            self._usage("del-site")
            return
        nombre = args[0]
        self._run_core("del-site", lambda: self.rest.eliminar_sitio(nombre))

    def _cmd_logs(self, args: list[str]) -> None:
        try:
            service = logs.resolve_service(args[0] if args else None)
        except ValueError as exc:
            self._emit("err", str(exc))
            return
        count = int(args[1]) if len(args) > 1 and args[1].isdigit() else logs.DEFAULT_TAIL_LINES
        path = logs.service_log_path(self.cfg, service)
        lines = logs.tail(path, lines=count)
        if not lines:
            self._emit("info", f"sin log todavía para {service} ({path})")
            return
        self._emit("info", f"— {service} · últimas {len(lines)} líneas · {path}")
        for line in lines:
            self._emit("raw", line)

    def _cmd_mail(self, args: list[str]) -> None:
        sub = args[0] if args else "setup"
        if sub == "setup" and len(args) <= 1:
            self._wizard = smtp_setup.new_wizard(self.cfg.repo_root)
            self._wizard_rechazos = 0
            self._emit("info", f"Configurar mail (SMTP). Escribí `{smtp_setup.CANCEL_WORD}` para salir.")
            self._wizard_ask()
        elif sub == "test" and len(args) <= 2:
            destino = args[1] if len(args) > 1 else None
            self._run_core(
                "mail test",
                lambda: smtp_setup.send_test_mail(self.rest, self.cfg.repo_root, destino),
            )
        else:
            self._emit("err", f"uso: {find('mail').usage}")

    def _wizard_ask(self) -> None:
        question = self._wizard.current()
        prompt = self.query_one(PROMPT, Prompt)
        self._emit("info", question.text + (f" [{question.default}]" if question.default else ""))
        prompt.password = question.secret
        if question.secret:
            if prompt.suggester is not None:
                self._prompt_suggester = prompt.suggester
            prompt.suggester = None
        elif self._prompt_suggester is not None:
            prompt.suggester = self._prompt_suggester
            self._prompt_suggester = None

    def _wizard_end(self) -> None:
        prompt = self.query_one(PROMPT, Prompt)
        prompt.password = False
        if self._prompt_suggester is not None:
            prompt.suggester = self._prompt_suggester
            self._prompt_suggester = None
        self._wizard = None

    def _wizard_answer(self, line: str) -> None:
        wizard = self._wizard
        secret = wizard.current().secret
        self._emit("cmd", "••••••••" if secret else line)
        if not secret and line.lower() == smtp_setup.CANCEL_WORD:
            self._wizard_end()
            self._emit("info", "Configuración cancelada: .env no se tocó.")
            return
        error = wizard.answer(line)
        if error:
            self._emit("err", error)
            self._wizard_rechazos += 1
            if self._wizard_rechazos >= smtp_setup.MAX_RECHAZOS_SEGUIDOS:
                self._wizard_end()
                self._emit("info", "Configuración cancelada: .env no se tocó.")
                return
        else:
            self._wizard_rechazos = 0
        if not wizard.done:
            self._wizard_ask()
            return
        self._wizard_end()
        smtp_setup.save(self.cfg.repo_root, wizard)
        for resumen in wizard.summary():
            self._emit("info", f"  {resumen}")
        self._emit("out", smtp_setup.RESTART_NOTE)

    def _cmd_grafana(self, args: list[str]) -> None:
        self._emit("out", describe_grafana(self.grafana.info(self.cfg)))

    def _cmd_open(self, args: list[str]) -> None:
        url = (
            self.active_origins.frontend
            if self.active_origins
            else self.open_url or f"http://localhost:{self.cfg.ports.frontend}"
        )
        self.opener(url)
        self._emit("out", f"abriendo {url}")

    def _cmd_help(self, args: list[str]) -> None:
        for line in help_lines():
            self._emit("info", line)

    def _cmd_clear(self, args: list[str]) -> None:
        self.action_wipe_console()

    def _cmd_quit(self, args: list[str]) -> None:
        self.action_quit_app()

    def action_wipe_console(self) -> None:
        try:
            self.query_one("#console", Console).wipe()
        except Exception:  # noqa: BLE001
            pass

    def action_quit_app(self) -> None:
        self._stop_follower()
        self.notices.stop()
        self.processes.shutdown_all()
        self.flaresolverr.stop_flaresolverr(self.cfg)
        self.grafana.stop_grafana(self.cfg)
        self.exit()


def _utcnow() -> datetime:
    return datetime.now(timezone.utc)


def run(cfg: Config, force_env: bool = False) -> int:
    if force_env:
        generate_env(
            cfg.repo_root / ".env.example",
            cfg.repo_root / ".env",
            compute_defaults(cfg),
            force=True,
        )
    ScrappyConsole(cfg).run()
    return 0

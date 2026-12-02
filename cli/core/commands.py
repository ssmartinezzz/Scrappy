from __future__ import annotations

from dataclasses import dataclass, field
from typing import Optional


@dataclass(frozen=True)
class Command:
    name: str
    help: str
    args: str = ""
    aliases: tuple[str, ...] = field(default=())

    @property
    def usage(self) -> str:
        return f"{self.name} {self.args}".strip()


COMMANDS: tuple[Command, ...] = (
    Command("build", "compila frontend (npm) + backend (mvn) y copia el jar"),
    Command(
        "start",
        "levanta backend + frontend; buildea si falta. "
        "Modo: local (default) o lan (IP detectada, o SCRAPPY_*_ORIGIN para pisarla)",
        args="[local|lan]",
        aliases=("up",),
    ),
    Command("stop", "baja backend + frontend sin salir de la consola", aliases=("down",)),
    Command("status", "GET /api/status", aliases=("st",)),
    Command(
        "scrape",
        "POST /api/scrape — dispara un run de scraping; --watch lo sigue en vivo",
        args="[--watch]",
    ),
    Command(
        "watch",
        "sigue el scrape en curso en vivo (SSE /api/events) hasta que termina",
        aliases=("w",),
    ),
    Command("retrain", "POST /api/ml/entrenar — reentrena texto + backfill de embeddings"),
    Command("sites", "GET /api/sitios — lista los sitios configurados", aliases=("ls",)),
    Command("add-site", "POST /api/sitios", args="<nombre> <url> [plataforma]"),
    Command("del-site", "DELETE /api/sitios/{nombre}", args="<nombre>"),
    Command("logs", "muestra el tail del log de un servicio", args="[backend|frontend] [n]"),
    Command(
        "mail",
        "configura el SMTP de los avisos de baja de precio en .env (Gmail/Outlook/Yahoo/otro); "
        "`mail test [destino]` manda un mail de prueba por el backend en marcha",
        args="[setup|test [destino]]",
        aliases=("smtp",),
    ),
    Command("grafana", "muestra URL, usuario y clave de Grafana (si está activado)"),
    Command("open", "abre el dashboard en el navegador"),
    Command("clear", "limpia la consola", aliases=("cls",)),
    Command("help", "esta ayuda", aliases=("?", "h")),
    Command("quit", "sale (baja backend + frontend antes)", aliases=("q", "exit")),
)

_BY_NAME: dict[str, Command] = {}
for _cmd in COMMANDS:
    _BY_NAME[_cmd.name] = _cmd
    for _alias in _cmd.aliases:
        _BY_NAME[_alias] = _cmd


def find(name: str) -> Optional[Command]:
    return _BY_NAME.get(name.strip().lower())


def complete(prefix: str) -> list[str]:
    lowered = prefix.strip().lower()
    return sorted(c.name for c in COMMANDS if c.name.startswith(lowered))


def help_lines() -> list[str]:
    width = max(len(c.usage) for c in COMMANDS)
    filas = []
    for c in COMMANDS:
        ayuda = c.help
        if c.aliases:
            ayuda += f"  (alias: {', '.join(c.aliases)})"
        filas.append(f"{c.usage.ljust(width)}   {ayuda}")
    return filas


def menu_text() -> str:
    return "\n".join(f"  {line}" for line in help_lines())

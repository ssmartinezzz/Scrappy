from __future__ import annotations

import json
from datetime import datetime
from typing import Iterable, Optional

from rich.text import Text
from textual.suggester import Suggester
from textual.widgets import RichLog, Static

from cli.core.commands import complete
from cli.core.health import Check

_KINDS = {
    "cmd": ("❯", "bold #7dd3fc"),
    "out": ("·", "#d7e3ea"),
    "err": ("✗", "bold #ff6b6b"),
    "info": ("›", "#9aa7b0"),
    "raw": (" ", "dim #9aa7b0"),
}


def format_payload(payload: object) -> str:
    if isinstance(payload, str):
        return payload
    try:
        if isinstance(payload, (list, tuple)):
            if not payload:
                return "[]"
            rows = [json.dumps(item, ensure_ascii=False) for item in payload]
            body = ",\n".join(f"  {row}" for row in rows)
            return f"[\n{body}\n]"
        if isinstance(payload, dict):
            return json.dumps(payload, indent=2, ensure_ascii=False, sort_keys=False)
    except (TypeError, ValueError):
        return str(payload)
    return str(payload)


class StatusBar(Static):
    def __init__(self, *args, **kwargs) -> None:
        super().__init__(*args, **kwargs)
        self.last_line = "consultando…"
        self.update(self.last_line)

    @staticmethod
    def line(checks: Iterable[Check]) -> str:
        cells = []
        for c in checks:
            mark = "[b green]●[/]" if c.ok else "[b red]○[/]"
            cells.append(f"{mark} {c.short or c.name}")
        return "  ".join(cells) if cells else "sin datos"

    def update_health(self, checks: Iterable[Check]) -> None:
        self.last_line = self.line(checks)
        self.update(self.last_line)


class LiveScrape(Static):
    def __init__(self, *args, **kwargs) -> None:
        super().__init__(*args, **kwargs)
        self.last_text = ""
        self.display = False

    def show(self, lines: Iterable[str]) -> None:
        self.last_text = "\n".join(lines)
        self.update(Text(self.last_text))
        self.display = True

    def hide(self) -> None:
        self.display = False


class HintBar(Static):
    DEFAULT = "tab completa · ↑↓ historial · help lista todo · ctrl+c sale"

    def __init__(self, *args, **kwargs) -> None:
        super().__init__(*args, **kwargs)
        self.text = self.DEFAULT
        self.update(self.text)

    def show(self, text: Optional[str] = None) -> None:
        self.text = text or self.DEFAULT
        self.update(self.text)


class Console(RichLog):
    def __init__(self, *args, **kwargs) -> None:
        kwargs.setdefault("markup", False)
        kwargs.setdefault("highlight", False)
        kwargs.setdefault("wrap", True)
        kwargs.setdefault("min_width", 20)
        super().__init__(*args, **kwargs)
        self.history: list[str] = []

    @staticmethod
    def build_line(
        kind: str,
        text: str,
        when: Optional[datetime] = None,
        stamped: bool = True,
    ) -> Text:
        mark, style = _KINDS.get(kind, _KINDS["out"])
        stamp = (when or datetime.now()).strftime("%H:%M:%S")
        line = Text(no_wrap=False)
        line.append(stamp if stamped else " " * len(stamp), style="dim #5b6b76")
        line.append(f" {mark} " if stamped else "   ", style=style)
        line.append(text, style=style)
        return line

    def emit(self, kind: str, text: str) -> None:
        chunks = str(text).splitlines() or [""]
        for index, chunk in enumerate(chunks):
            line = self.build_line(kind, chunk, stamped=index == 0)
            self.history.append(line.plain)
            self.write(line)

    def wipe(self) -> None:
        self.history.clear()
        self.clear()


def verb_completion(value: str) -> Optional[str]:
    if not value or value != value.lstrip() or " " in value:
        return None
    matches = complete(value)
    return matches[0] if matches else None


class CommandSuggester(Suggester):
    def __init__(self) -> None:
        super().__init__(use_cache=True, case_sensitive=False)

    async def get_suggestion(self, value: str) -> Optional[str]:
        return verb_completion(value)

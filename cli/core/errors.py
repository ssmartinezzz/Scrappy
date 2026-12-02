from __future__ import annotations


class CliError(Exception):
    def __init__(self, message: str, action: str | None = None) -> None:
        self.message = message
        self.action = action
        full = message if action is None else f"{message} — {action}"
        super().__init__(full)


class ConfigError(CliError):
    pass


class EnvGenError(CliError):
    pass


class BuildError(CliError):
    pass


class RestError(CliError):
    pass


class ProcessError(CliError):
    pass

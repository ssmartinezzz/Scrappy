from __future__ import annotations

import sys
from pathlib import Path

import pytest

_REPO_ROOT = Path(__file__).resolve().parents[2]
if str(_REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(_REPO_ROOT))


@pytest.fixture(autouse=True)
def _no_real_docker(monkeypatch):
    def _blocked(argv, **kwargs):
        raise RuntimeError(
            "real Docker reached from a test — pass a fake runner"
        )

    monkeypatch.setattr("cli.core.lan_proxy._run_docker", _blocked)
    monkeypatch.setattr("cli.core.flaresolverr._run_docker", _blocked)
    monkeypatch.setattr("cli.core.grafana._run_command", _blocked)


@pytest.fixture
def repo_root() -> Path:
    return _REPO_ROOT


@pytest.fixture
def fake_repo(tmp_path: Path) -> Path:
    (tmp_path / "scraper").mkdir()
    (tmp_path / "frontend").mkdir()
    (tmp_path / "INSTALAR_Y_CORRER.bat").write_text("@echo off\n", encoding="utf-8")
    return tmp_path


class _FakeGrafana:
    def __init__(self, info=None) -> None:
        self._info = info
        self.stopped_with = []

    def info(self, cfg):
        return self._info

    def stop_grafana(self, cfg):
        self.stopped_with.append(cfg)


@pytest.fixture
def fake_grafana():
    return _FakeGrafana

# -*- coding: utf-8 -*-
import re
from pathlib import Path

import ml_embeddings

_MIGRATION = (
    Path(__file__).resolve().parent.parent
    / "scraper" / "src" / "main" / "resources" / "db" / "migration" / "V153__producto_visual.sql"
)


def _seeded(table):
    sql = _MIGRATION.read_text(encoding="utf-8")
    match = re.search(rf"INSERT INTO {table} \(nombre\) VALUES\s+(.*?);", sql, re.S)
    assert match, f"V153 seeds no rows into {table}"
    return set(re.findall(r"\('([^']+)'\)", match.group(1)))


def _prompt_labels(signal):
    return {label for _prompt, label in ml_embeddings.PROMPTS[signal]}


def test_fit_lookup_is_seeded_with_every_label_the_scorer_can_emit():
    assert _seeded("fit") == _prompt_labels("fit")


def test_estampado_lookup_is_seeded_with_every_label_the_scorer_can_emit():
    assert _seeded("estampado") == _prompt_labels("estampado")


def test_escote_lookup_is_seeded_with_every_label_the_scorer_can_emit():
    assert _seeded("escote") == _prompt_labels("escote")


def test_color_lookup_is_seeded_with_every_colour_of_the_palette():
    assert _seeded("color") == set(ml_embeddings.COLOR_PALETTE)


def test_persist_visual_attrs_resolves_names_through_the_lookups_and_skips_all_blank_rows():
    import inspect

    source = inspect.getsource(ml_embeddings._persist_visual_attrs)
    for lookup in ("fit", "estampado", "escote", "color"):
        assert f"LEFT JOIN {lookup} " in source
    assert "(f.id IS NOT NULL OR e.id IS NOT NULL OR s.id IS NOT NULL OR c.id IS NOT NULL)" in source
    assert "UPDATE productos" not in source


class _RecordingCursor:
    def __init__(self, sink):
        self._sink = sink

    def execute(self, sql, params=()):
        self._sink.append((" ".join(sql.split()), tuple(params)))

    def close(self):
        pass


class _RecordingConnection:
    def __init__(self):
        self.statements = []

    def cursor(self):
        return _RecordingCursor(self.statements)


def test_persist_visual_attrs_binds_blank_names_as_blank_so_nullif_turns_them_into_null():
    conn = _RecordingConnection()

    ml_embeddings._persist_visual_attrs(conn, "http://x/p1", {"fit": "", "estampado": "liso"}, None)

    (sql, params), = conn.statements
    assert params == ("", "liso", "", None, "http://x/p1")
    assert sql.count("NULLIF(%s, '')") == 4

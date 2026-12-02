# -*- coding: utf-8 -*-
import re
from pathlib import Path

_ML_DIR = Path(__file__).resolve().parent.parent / "scraper" / "src" / "main" / "resources" / "ml"

_INTEGER_LITERAL_ACTIVO = re.compile(r"\bactivo\b\s*=\s*[01]\b")


def _read(filename):
    path = _ML_DIR / filename
    assert path.is_file(), f"expected {path} to exist"
    return path.read_text(encoding="utf-8")


def test_ml_train_has_no_integer_literal_activo_comparison():
    content = _read("ml_train.py")
    assert not _INTEGER_LITERAL_ACTIVO.search(content), (
        "ml_train.py still compares activo to an integer literal (0/1) — "
        "productos.activo is BOOLEAN as of V5, use 'activo' or 'activo = true/false'"
    )


def test_ml_embeddings_has_no_integer_literal_activo_comparison():
    content = _read("ml_embeddings.py")
    assert not _INTEGER_LITERAL_ACTIVO.search(content), (
        "ml_embeddings.py still compares activo to an integer literal (0/1) — "
        "productos.activo is BOOLEAN as of V5, use 'activo' or 'activo = true/false'"
    )

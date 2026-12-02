# -*- coding: utf-8 -*-
import sys
from pathlib import Path

_ML_DIR = Path(__file__).resolve().parent.parent / "scraper" / "src" / "main" / "resources" / "ml"
if str(_ML_DIR) not in sys.path:
    sys.path.insert(0, str(_ML_DIR))

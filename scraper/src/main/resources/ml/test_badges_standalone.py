#!/usr/bin/env python3
# -*- coding: utf-8 -*-
import sys
import importlib.util
from pathlib import Path

_here = Path(__file__).parent
_spec = importlib.util.spec_from_file_location("ml_pipeline", _here / "ml_pipeline.py")
ml_pipeline = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ml_pipeline)

assign_badges = ml_pipeline.assign_badges

failures = []


def check(name, actual, expected):
    if actual != expected:
        failures.append(f"FAIL {name}: expected {expected!r}, got {actual!r}")
    else:
        print(f"ok   {name}")


check(
    "priority_order_all_time_low_beats_below_market",
    assign_badges(hist=True, comp=15, mz=-2.0, cheap=True, alta=False,
                   trend='estable', exp=False, ratio=1.0, desc_pct=0, es_oferta_real=False),
    ['all_time_low', 'below_market'],
)

check(
    "multi_badge_trending_plus_verified_deal",
    assign_badges(hist=False, comp=60, mz=0.0, cheap=False, alta=True,
                   trend='estable', exp=False, ratio=1.25, desc_pct=25, es_oferta_real=True),
    ['verified_deal', 'trending'],
)

check(
    "three_way_priority_order",
    assign_badges(hist=True, comp=15, mz=-2.0, cheap=True, alta=False,
                   trend='estable', exp=False, ratio=1.25, desc_pct=25, es_oferta_real=True),
    ['all_time_low', 'below_market', 'verified_deal'],
)

check(
    "no_badges_when_no_condition_matches",
    assign_badges(hist=False, comp=50, mz=0.0, cheap=False, alta=False,
                   trend='estable', exp=False, ratio=1.0, desc_pct=0, es_oferta_real=False),
    [],
)

check(
    "single_badge_trending_only",
    assign_badges(hist=False, comp=40, mz=0.0, cheap=False, alta=True,
                   trend='estable', exp=False, ratio=1.0, desc_pct=0, es_oferta_real=False),
    ['trending'],
)

check(
    "above_market_plus_fake_discount",
    assign_badges(hist=False, comp=85, mz=1.6, cheap=False, alta=False,
                   trend='estable', exp=False, ratio=1.05, desc_pct=5, es_oferta_real=False),
    ['above_market', 'fake_discount'],
)

print()
if failures:
    for f in failures:
        print(f)
    print(f"\n{len(failures)} assertion(s) FAILED")
    sys.exit(1)
else:
    print(f"All {6} standalone badge-assignment checks passed.")
    sys.exit(0)

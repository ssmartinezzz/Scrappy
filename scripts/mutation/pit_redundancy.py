#!/usr/bin/env python3
"""Redundancy candidates from a PIT full-matrix mutations.xml (stdlib only).

Usage: pit_redundancy.py MUTATIONS_XML [-o REPORT.md] [--methods N]

Needs a run with fullMutationMatrix=true, otherwise killingTests holds one test
per mutant and every number here is meaningless.

Per test class: mutants it covers, mutants it kills, mutants ONLY it kills
(unique). Classes with zero unique kills are candidates, NOT verdicts: the
matrix only covers the mutated target, and a class that is redundant here may be
the sole guard of another package.
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

CLASS_RE = re.compile(r"\[class:([^\]]+)\]")
METHOD_RE = re.compile(r"\[method:([^\]]+)\]")


def parse_test(raw):
    """'pkg.Cls.[engine:..]/[class:pkg.Cls]/[method:m()]' -> (class, 'Cls#m()')."""
    c = CLASS_RE.search(raw)
    m = METHOD_RE.search(raw)
    cls = c.group(1) if c else raw.split(".[", 1)[0]
    return cls, f"{cls}#{m.group(1) if m else raw}"


def split(text):
    return [t for t in (text or "").split("|") if t]


def analyse(path):
    root = ET.parse(path).getroot()
    mutants = []  # (killer_classes, killer_methods, cover_classes, cover_methods)
    statuses = defaultdict(int)
    for mu in root.iter("mutation"):
        statuses[mu.get("status")] += 1
        k = [parse_test(t) for t in split(mu.findtext("killingTests"))]
        cv = [parse_test(t) for t in split(mu.findtext("coveringTests"))]
        mutants.append(({c for c, _ in k}, {m for _, m in k},
                        {c for c, _ in cv}, {m for _, m in cv}))
    return statuses, mutants


def render(path, statuses, mutants, max_methods):
    cls = defaultdict(lambda: {"cover": 0, "kill": 0, "uniq": 0})
    meth = defaultdict(lambda: {"cover": 0, "kill": 0, "uniq": 0})
    for kc, km, cc, cm in mutants:
        for c in cc:
            cls[c]["cover"] += 1
        for m in cm:
            meth[m]["cover"] += 1
        for c in kc:
            cls[c]["kill"] += 1
        for m in km:
            meth[m]["kill"] += 1
        if len(kc) == 1:
            cls[next(iter(kc))]["uniq"] += 1
        if len(km) == 1:
            meth[next(iter(km))]["uniq"] += 1

    total = len(mutants)
    killed = sum(1 for m in mutants if m[0])
    multi = sum(1 for m in mutants if m[2] and len(m[2]) > 0)
    out = [f"# PIT redundancy report\n", f"Source: `{path}`\n",
           "## Run summary\n",
           f"- Mutants: {total} ({', '.join(f'{k}={v}' for k, v in sorted(statuses.items()))})",
           f"- Mutants killed by at least one test: {killed}",
           f"- Mutants covered by at least one test: {multi}",
           f"- Test classes seen: {len(cls)}, test methods seen: {len(meth)}\n"]
    if total and not any(len(m[1]) > 1 for m in mutants):
        out.append("> WARNING: no mutant has more than one killing test. "
                   "Was fullMutationMatrix enabled? The unique-kill numbers are not reliable.\n")

    rows = sorted(cls.items(), key=lambda kv: (kv[1]["uniq"], kv[1]["kill"], kv[0]))
    out += ["## Test classes\n", "| Test class | Covers | Kills | Unique kills |", "|---|---:|---:|---:|"]
    for c, v in rows:
        out.append(f"| `{c}` | {v['cover']} | {v['kill']} | {v['uniq']} |")

    zero = [(c, v) for c, v in rows if v["uniq"] == 0]
    never = [c for c, v in zero if v["kill"] == 0]
    dup = [(c, v) for c, v in zero if v["kill"] > 0]
    out += ["", "## Redundancy candidates (zero unique kills on this target)\n",
            "Caveat: zero unique kills here does NOT mean useless. The matrix only "
            "covers the mutated target; these tests may be the only guard of other packages. "
            "Check them against a wider PIT run before deleting anything.\n",
            f"### Kill nothing at all ({len(never)})\n"]
    out += [f"- `{c}`" for c in never] or ["- none"]
    out += ["", f"### Kill only mutants that other classes also kill ({len(dup)})\n"]
    out += [f"- `{c}` (kills {v['kill']}, all shared)" for c, v in dup] or ["- none"]

    mz = sorted(m for m, v in meth.items() if v["uniq"] == 0)
    out += ["", f"## Test methods with zero unique kills ({len(mz)} of {len(meth)})\n",
            "Method-level duplicates inside a class that does have unique kills "
            "are the likeliest cleanup targets; same caveat applies.\n"]
    out += [f"- `{m}` (kills {meth[m]['kill']})" for m in mz[:max_methods]]
    if len(mz) > max_methods:
        out.append(f"- ... {len(mz) - max_methods} more (raise --methods)")
    return "\n".join(out) + "\n"


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("xml")
    ap.add_argument("-o", "--output")
    ap.add_argument("--methods", type=int, default=100, help="max methods to list")
    a = ap.parse_args()
    statuses, mutants = analyse(a.xml)
    report = render(a.xml, statuses, mutants, a.methods)
    if a.output:
        with open(a.output, "w", encoding="utf-8") as f:
            f.write(report)
    else:
        sys.stdout.write(report)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Greedy (optionally time-weighted) set cover over a PIT full mutation matrix.

Finds a small set of test classes that still kills every killed mutant; the rest
are candidates for removal. Overlap is not uselessness: review before deleting.

Usage: pit_set_cover.py mutations.xml [surefire-reports-dir]
With a surefire dir, each class is weighted by its run time, so the kept set
minimises total time instead of class count. Stdlib only.
"""
import collections
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET


REPO_ROOT = os.path.realpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))


def inside_repo(path):
    return os.path.commonpath((REPO_ROOT, path)) == REPO_ROOT


def kills_by_class(arg):
    path = os.path.realpath(arg)
    if not inside_repo(path):
        raise SystemExit(f'refusing a path outside the repository: {arg}')
    kills = collections.defaultdict(set)
    for i, m in enumerate(ET.parse(path).getroot().iter('mutation')):
        for t in (m.findtext('killingTests') or '').split('|'):
            c = re.match(r'([\w.$]+?)\.\[engine', t)
            if t:
                kills[c.group(1) if c else t].add(i)
    return kills


def times_by_class(arg):
    report_dir = os.path.realpath(arg)
    if not inside_repo(report_dir):
        raise SystemExit(f'refusing a path outside the repository: {arg}')
    times = collections.defaultdict(float)
    for f in glob.glob(f'{report_dir}/TEST-*.xml'):
        for tc in ET.parse(f).getroot().iter('testcase'):
            times[tc.get('classname')] += float(tc.get('time') or 0)
    return times


def main():
    kills = kills_by_class(sys.argv[1])
    times = times_by_class(sys.argv[2]) if len(sys.argv) > 2 else {}
    cost = lambda k: max(times.get(k, 0.0), 0.001) if times else 1.0
    left, kept = set().union(*kills.values()), []
    total = len(left)
    while left:
        best = max(kills, key=lambda k, left=left: len(kills[k] & left) / cost(k))
        kept.append(best)
        left -= kills[best]
    drop = sorted(set(kills) - set(kept), key=lambda k: -cost(k))
    t_all = sum(cost(k) for k in kills) if times else 0
    t_drop = sum(cost(k) for k in drop) if times else 0
    print(f'# Set cover ({"time-weighted" if times else "by count"})\n')
    print(f'- Killed mutants preserved: {total}')
    print(f'- Test classes: {len(kills)}, kept {len(kept)}, removable {len(drop)}')
    if times:
        print(f'- Time of killing classes: {t_all:.2f}s, removable: {t_drop:.2f}s ({100*t_drop/t_all:.0f}%)')
    print('\n| Removable class | Kills | Time (s) |\n|---|---:|---:|')
    for k in drop:
        print(f'| `{k}` | {len(kills[k])} | {times.get(k, 0):.2f} |')


if __name__ == '__main__':
    main()

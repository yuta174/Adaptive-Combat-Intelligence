#!/usr/bin/env python3
"""Extract, validate, and summarize the registry dump from a successful fixture."""
import argparse
from collections import Counter
from pathlib import Path
import re

HEADER = "skill_id\timplementation\tdeclared_modes\tknown_aci_modes\tcategory\n"

def audit(server_log):
    log = re.sub(r"\x1b\[[0-9;]*m", "", server_log.read_text(errors="replace"))
    if "ACI-FIXTURE-DONE" not in log or "ACI-FIXTURE-FAIL" in log or "All dimensions are saved" not in log:
        raise ValueError("Server fixture did not complete and save cleanly")
    rows = {}
    for line in log.splitlines():
        if not line.startswith("ACI-COVERAGE "):
            continue
        columns = line.removeprefix("ACI-COVERAGE ").split("\t")
        if len(columns) != 5 or ":" not in columns[0] or columns[0] in rows:
            raise ValueError("Invalid or duplicate row: " + line)
        if columns[-1].startswith("audit error"):
            raise ValueError("Runtime registry audit error: " + line)
        rows[columns[0]] = columns
    if not rows:
        raise ValueError("No coverage records in the fixture log")
    return rows

def check_baseline(old_path, rows, expected_added):
    lines = old_path.read_text().splitlines()
    if not lines or lines[0] != HEADER.strip():
        raise ValueError(f"Invalid baseline header: {old_path}")
    old = {}
    for line in lines[1:]:
        row = line.split("\t")
        if len(row) != 5 or row[0] in old:
            raise ValueError(f"Invalid baseline row: {line}")
        old[row[0]] = row
    if old.keys() != rows.keys():
        raise ValueError(f"Registry changed: removed={sorted(old.keys()-rows.keys())}, "
                         f"new={sorted(rows.keys()-old.keys())}")
    new_modes = set()
    for key, row in rows.items():
        previous = old[key]
        if row[1:3] != previous[1:3]:
            raise ValueError(f"{key} changed implementation or declared mode count")
        modes = set(re.findall(r"\d+", row[3]))
        former = set(re.findall(r"\d+", previous[3]))
        if former - modes:
            raise ValueError(f"{key} lost known modes: {sorted(former-modes)}")
        if modes - former:
            new_modes.add(key)
        elif row != previous:
            raise ValueError(f"{key} changed without gaining a mode: {previous[3:]} -> {row[3:]}")
    if expected_added is not None and new_modes != set(expected_added):
        raise ValueError(f"Wrong set of newly supported skills: "
                         f"missing={sorted(set(expected_added)-new_modes)}, "
                         f"unexpected={sorted(new_modes-set(expected_added))}")
    return new_modes


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("server_log", type=Path)
    p.add_argument("--output", type=Path, required=True)
    p.add_argument("--require-mode-zero", nargs="*", default=[])
    p.add_argument("--baseline", type=Path, help="Prior coverage TSV from the same runtime stack")
    p.add_argument("--expect-added", nargs="*", help="Exact skill IDs expected to gain an ACI mode")
    a = p.parse_args()
    if a.expect_added is not None and a.baseline is None:
        p.error("--expect-added requires --baseline")
    rows = audit(a.server_log)
    for skill in a.require_mode_zero:
        if skill not in rows or "0" not in re.findall(r"\d+", rows[skill][3]):
            p.error(f"{skill} was not audited as having an ACI mode-zero adapter")
    if a.baseline is not None:
        try:
            added = check_baseline(a.baseline, rows, a.expect_added)
        except ValueError as exc:
            p.error(str(exc))
        print(f"{len(added)} skills gained a known mode; no registry or mode losses against baseline")
    counts = Counter(row[-1] for row in rows.values())
    a.output.write_text(HEADER + "".join("\t".join(rows[key]) + "\n" for key in sorted(rows)))
    active = sum(counts[key] for key in ("adapter", "partial adapter", "toggle adapter"))
    print(f"{len(rows):,} skill IDs, {active} with active modes or toggles")
    for category, count in sorted(counts.items()):
        print(f"{category}: {count}")

if __name__ == "__main__":
    main()

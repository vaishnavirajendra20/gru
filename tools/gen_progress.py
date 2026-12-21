#!/usr/bin/env python3
"""Keep PROGRESS.md in sync with the part list of AI_BUILD_PLAN.md (task T0.6.4).

Reads every `### PART x.y - Title` and stage heading from the plan. Existing PROGRESS.md rows keep their status and
notes; missing parts are added as TODO; parts that no longer exist are reported (never silently deleted); titles are
refreshed. Everything outside the per-stage tables (header, position, gates, notes) is preserved.

  python tools/gen_progress.py          # rewrite PROGRESS.md
  python tools/gen_progress.py --check  # exit 1 if it is out of sync (for CI)
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLAN = ROOT / "AI_BUILD_PLAN.md"
PROG = ROOT / "PROGRESS.md"
HEAD = "| Part | Title | Status | Notes / blockers / human gates |\n|---|---|---|---|"


def plan_parts():
    stages, cur = {}, None
    for line in PLAN.read_text(encoding="utf-8").split("\n"):
        m = re.match(r"^# STAGE (\d+) - (.+)$", line)
        if m:
            cur = int(m.group(1))
            stages[cur] = {"name": m.group(2).strip(), "parts": []}
            continue
        m = re.match(r"^### PART (\d+)\.(\d+) - (.+)$", line)
        if m and int(m.group(1)) in stages:
            stages[int(m.group(1))]["parts"].append((f"{m.group(1)}.{m.group(2)}", m.group(3).strip()))
    return stages


def existing_rows(text):
    rows = {}
    for line in text.split("\n"):
        m = re.match(r"^\| (\d+\.\d+) \| (.*?) \| (.*?) \| (.*) \|\s*$", line)
        if m:
            rows[m.group(1)] = (m.group(2), m.group(3), m.group(4))
    return rows


def main():
    text = PROG.read_text(encoding="utf-8")
    rows = existing_rows(text)
    stages = plan_parts()
    known = {p for s in stages.values() for p, _ in s["parts"]}
    orphans = sorted(set(rows) - known)
    out = text
    added = 0
    for n, st in stages.items():
        m = re.search(rf"(^## Stage {n} - .*?\n(?:Gate status:.*\n)?\n?)((?:\|.*\n)+)", out, re.M)
        body = []
        for pid, title in st["parts"]:
            if pid in rows:
                _, status, notes = rows[pid]
            else:
                status, notes, added = "TODO", "", added + 1
            body.append(f"| {pid} | {title} | {status} | {notes} |".replace("|  |", "| |"))
        table = HEAD + "\n" + "\n".join(body) + "\n"
        if m:
            out = out[: m.start(2)] + table + out[m.end(2):]
        else:
            print(f"warning: no section for stage {n} in PROGRESS.md", file=sys.stderr)
    if orphans:
        print("warning: rows with no matching plan part (kept in place if inside a table was rewritten away): " + ", ".join(orphans))
    if "--check" in sys.argv:
        if out != text:
            print("PROGRESS.md is out of sync with AI_BUILD_PLAN.md; run python tools/gen_progress.py")
            return 1
        print("PROGRESS.md in sync")
        return 0
    if out != text:
        PROG.write_text(out, encoding="utf-8", newline="\n")
    print(f"PROGRESS.md updated: {added} new part(s), {len(orphans)} orphan(s)")
    return 0


sys.exit(main())

#!/usr/bin/env python3
"""Generate docs/PLAN_SCHEDULE.md from AI_BUILD_PLAN.md (task T0.3.1-T0.3.3, T0.3.5).

Reads every `### PART x.y` block: title, `Depends:`, `Human gate:`, and its task count. Builds the dependency
graph, computes earliest start / finish and the longest (critical) path with effort estimates, and writes the
Mermaid graph, the estimate table, the risk ranking and the human-gate calendar.

Effort numbers are PLANNING ESTIMATES derived by a stated formula from task count and flags. They are not
measurements. Re-run after changing the plan or the estimate model:  python tools/gen_plan_schedule.py
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLAN = ROOT / "AI_BUILD_PLAN.md"
OUT = ROOT / "docs" / "PLAN_SCHEDULE.md"

STAGE_NAMES = {}
parts = {}  # id -> dict


def pid_key(p):
    a, b = p.split(".")
    return int(a), int(b)


def parse():
    text = PLAN.read_text(encoding="utf-8")
    lines = text.split("\n")
    cur = None
    for line in lines:
        m = re.match(r"^# STAGE (\d+) - (.+)$", line)
        if m:
            STAGE_NAMES[int(m.group(1))] = m.group(2).strip().title()
            cur = None
            continue
        m = re.match(r"^### PART (\d+\.\d+) - (.+)$", line)
        if m:
            cur = {"id": m.group(1), "title": m.group(2).strip(), "tasks": 0, "depends": "", "gate": "", "goal": ""}
            parts[cur["id"]] = cur
            continue
        if line.startswith("### STAGE") or line.startswith("====") or line.startswith("# STAGE"):
            cur = None
            continue
        if cur is None:
            continue
        m = re.match(r"^Master: .*?\| Depends: (.*?) \| Human gate: (.*)$", line)
        if m:
            cur["depends"], cur["gate"] = m.group(1).strip(), m.group(2).strip()
        if line.startswith("Goal:"):
            cur["goal"] = line[5:].strip()
        if re.match(rf"^- T{re.escape(cur['id'])}\.\d+", line):
            cur["tasks"] += 1


def stage_of(pid):
    return int(pid.split(".")[0])


def resolve_deps(pid, raw):
    raw = re.sub(r"\(.*?\)", "", raw).strip()
    if raw.lower().startswith("none") or not raw:
        return []
    m = re.match(r"Stages (\d+)-(\d+)", raw)
    if m:
        out = []
        for s in range(int(m.group(1)), int(m.group(2)) + 1):
            ids = [p for p in parts if stage_of(p) == s]
            out.append(max(ids, key=pid_key))
        return out
    deps = []
    for tok in [t.strip() for t in raw.split(",") if t.strip()]:
        r = re.match(r"^(\d+)\.(\d+)-(\d+)\.(\d+)$", tok) or re.match(r"^(\d+)\.(\d+)-(\d+)$", tok)
        if r and len(r.groups()) == 4:
            s, a, _, b = r.groups()
            deps += [f"{s}.{i}" for i in range(int(a), int(b) + 1)]
        elif r:
            s, a, b = r.groups()
            deps += [f"{s}.{i}" for i in range(int(a), int(b) + 1)]
        elif re.match(r"^\d+\.\d+$", tok):
            deps.append(tok)
        else:
            raise SystemExit(f"Cannot parse dependency '{tok}' of part {pid}")
    return deps


RESEARCH = re.compile(r"research|prototype|spike|evaluat|optimi[sz]|benchmark|validate|tune|accelerat", re.I)


def estimate(p):
    gates = set(re.findall(r"HG-[A-Z]+", p["gate"]))
    p["gates"] = sorted(gates)
    p["device"] = "HG-DEVICE" in gates
    p["research"] = bool(RESEARCH.search(p["title"] + " " + p["goal"]))
    likely = 1.0 + 0.5 * p["tasks"]
    if p["device"]:
        likely *= 1.25
    if p["research"]:
        likely *= 1.15
    spread = 2.2 if (p["device"] or p["research"]) else 1.8
    p["likely"] = round(likely * 2) / 2
    p["low"] = max(0.5, round(likely * 0.7 * 2) / 2)
    p["high"] = round(likely * spread * 2) / 2
    p["uncertain"] = p["device"] or p["research"]


def schedule():
    order = sorted(parts, key=pid_key)
    for pid in order:
        parts[pid]["deps"] = resolve_deps(pid, parts[pid]["depends"])
        for d in parts[pid]["deps"]:
            if d not in parts:
                raise SystemExit(f"Part {pid} depends on unknown part {d}")
    done = {}
    stack = []

    def finish(pid):
        if pid in done:
            return done[pid]
        if pid in stack:
            raise SystemExit("Dependency cycle through " + pid)
        stack.append(pid)
        p = parts[pid]
        best, via = 0.0, None
        for d in p["deps"]:
            f = finish(d)
            if via is None or f > best:
                best, via = f, d
        stack.pop()
        p["start"] = best
        p["via"] = via
        p["finish"] = best + p["likely"]
        p["finish_high"] = None
        done[pid] = p["finish"]
        return p["finish"]

    for pid in order:
        finish(pid)


def path_to(pid):
    out = []
    while pid:
        out.append(pid)
        pid = parts[pid]["via"]
    return list(reversed(out))


def main():
    parse()
    for p in parts.values():
        estimate(p)
    schedule()
    order = sorted(parts, key=pid_key)
    n = len(order)
    core_end = "5.10"
    core = path_to(core_end)
    full = path_to("11.10")
    core_set = set(core)
    total = sum(p["likely"] for p in parts.values())
    total_low = sum(p["low"] for p in parts.values())
    total_high = sum(p["high"] for p in parts.values())

    w = []
    w.append("# Plan schedule, estimates and human-gate calendar")
    w.append("")
    w.append("Generated by `tools/gen_plan_schedule.py` from `AI_BUILD_PLAN.md` (Part 0.3). Do not edit by hand: change the plan or the script and re-run. Re-generated at every stage gate (section 5).")
    w.append("")
    w.append(f"Parts: {n}. All numbers below are **planning estimates**, not measurements. Unit: *agent-session* = one focused working session of an AI agent on this repository (roughly one sitting). Wall-clock time depends on how fast the owner answers human gates, so no calendar dates are promised.")
    w.append("")
    w.append("## 1. Estimate model (T0.3.2)")
    w.append("")
    w.append("- Likely = (1 + 0.5 x number of tasks in the part) sessions, x1.25 if the part has an HG-DEVICE gate, x1.15 if it is research/prototype/benchmark work, rounded to 0.5.")
    w.append("- Low = 0.7 x likely. High = 1.8 x likely, or 2.2 x likely for high-uncertainty parts (device-dependent or research-dependent).")
    w.append("- Calibrate after Stage 0: compare these numbers with the sessions actually spent (PROGRESS.md) and adjust the multipliers in the script.")
    w.append(f"- Project total: **{total_low:g} low / {total:g} likely / {total_high:g} high** agent-sessions (sum over all parts; includes work that can run in parallel).")
    w.append(f"- Core loop (Parts 0.1 to {core_end}, critical path): **{parts[core_end]['finish']:g} likely sessions** end to end.")
    w.append(f"- Full path to the release candidate (Part 11.10): **{parts['11.10']['finish']:g} likely sessions** on the longest chain.")
    w.append("")
    w.append("## 2. Critical path (T0.3.1)")
    w.append("")
    w.append("Longest dependency chain by likely effort. Delay anywhere on it delays the finish; parts off it have slack.")
    w.append("")
    w.append(f"**Core loop to the tutor (Stage 0 to 5):** " + " -> ".join(core))
    w.append("")
    w.append("**Full path to release candidate:** " + " -> ".join(full))
    w.append("")
    w.append("| Part | Title | Likely | Starts at (sessions) | Finishes at | Flags |")
    w.append("|---|---|---|---|---|---|")
    for pid in full:
        p = parts[pid]
        flags = ", ".join(f for f, on in (("device", p["device"]), ("research", p["research"])) if on) or "-"
        mark = "**" if pid in core_set else ""
        w.append(f"| {mark}{pid}{mark} | {p['title']} | {p['likely']:g} | {p['start']:g} | {p['finish']:g} | {flags} |")
    w.append("")
    w.append("Bold rows are also on the core-loop path (highlighted in the graph below).")
    w.append("")
    w.append("## 3. Dependency graph of all parts (T0.3.1)")
    w.append("")
    w.append("Arrows point from a part to the part that depends on it. Thick red arrows are the core-loop critical path. Dashed boxes are high-uncertainty (device- or research-dependent).")
    w.append("")
    w.append("```mermaid")
    w.append("flowchart LR")
    stages = sorted({stage_of(p) for p in parts})
    for s in stages:
        w.append(f'  subgraph S{s}["Stage {s}: {STAGE_NAMES.get(s, "")}"]')
        for pid in sorted([p for p in parts if stage_of(p) == s], key=pid_key):
            w.append(f'    P{pid.replace(".", "_")}["{pid}"]')
        w.append("  end")
    edges = []
    for pid in order:
        for d in parts[pid]["deps"]:
            edges.append((d, pid))
    core_edges = {(a, b) for a, b in zip(core, core[1:])}
    for a, b in edges:
        w.append(f'  P{a.replace(".", "_")} --> P{b.replace(".", "_")}')
    idx = [i for i, e in enumerate(edges) if e in core_edges]
    if idx:
        w.append("  linkStyle " + ",".join(map(str, idx)) + " stroke:#d33,stroke-width:3px")
    unc = [pid for pid in order if parts[pid]["uncertain"]]
    w.append("  classDef risky stroke:#c60,stroke-dasharray:4 3;")
    w.append("  classDef crit fill:#fdd,stroke:#d33;")
    w.append("  class " + ",".join(f"P{p.replace('.', '_')}" for p in unc) + " risky;")
    w.append("  class " + ",".join(f"P{p.replace('.', '_')}" for p in core) + " crit;")
    w.append("```")
    w.append("")
    w.append("## 4. Estimates per part (T0.3.2)")
    w.append("")
    w.append("`!` marks high-uncertainty parts. Gates: D device, O owner, A asset, S students, E expert (optional), C account.")
    w.append("")
    w.append("| Part | Title | Tasks | Low | Likely | High | Critical | Gates | Depends |")
    w.append("|---|---|---|---|---|---|---|---|---|")
    short = {"HG-DEVICE": "D", "HG-OWNER": "O", "HG-ASSET": "A", "HG-STUDENTS": "S", "HG-EXPERT": "E", "HG-ACCOUNT": "C"}
    for pid in order:
        p = parts[pid]
        g = "".join(short.get(x, "?") for x in p["gates"]) or "-"
        crit = "core" if pid in core_set else ("full" if pid in full else "")
        bang = " !" if p["uncertain"] else ""
        w.append(f"| {pid}{bang} | {p['title']} | {p['tasks']} | {p['low']:g} | {p['likely']:g} | {p['high']:g} | {crit} | {g} | {', '.join(p['deps']) or '-'} |")
    w.append("")
    w.append("## 5. Risk-ordered view")
    w.append("")
    w.append("Parts ranked by spread (high minus low) with a bonus for sitting on a critical path. The earliest spikes (Part 0.5, SPIKE-A to D) exist to shrink the top of this list before Stage 2 starts.")
    w.append("")
    ranked = sorted(parts.values(), key=lambda p: (-(p["high"] - p["low"] + (3 if p["id"] in core_set else 0) + (1.5 if p["id"] in full else 0)), pid_key(p["id"])))
    w.append("| Rank | Part | Title | Spread | Why risky | De-risked by |")
    w.append("|---|---|---|---|---|---|")
    derisk = {
        "device": "SPIKE-A on a real tablet (0.5), Part 1.4 device tiers",
        "research": "Stage 0 spikes and Stage 1 research parts",
    }
    for i, p in enumerate(ranked[:20], 1):
        why = ", ".join(x for x, on in (("needs a real device", p["device"]), ("research/measurement outcome unknown", p["research"]), ("on the critical path", p["id"] in full)) if on)
        d = derisk["device"] if p["device"] else derisk["research"] if p["research"] else "Early tests in the part itself"
        w.append(f"| {i} | {p['id']} | {p['title']} | {p['high'] - p['low']:g} | {why} | {d} |")
    w.append("")
    w.append("## 6. Human-gate calendar (T0.3.3)")
    w.append("")
    w.append("Each row: the part that needs the gate, and the point on the longest chain by which it must be resolved (`Needed by` = estimated agent-sessions after project start when that part would otherwise begin, assuming earlier parts take their likely effort). Lead time is a planning assumption for how long the human side usually takes; start the gate earlier than the lead time requires. HG-EXPERT never blocks (D-006). HG-DEVICE and HG-STUDENTS are deferred and never block (D-010): their checks run in the Device Validation Round (Part 11.1) and the final tester round (Part 11.10), see `docs/device-queue.md`.")
    w.append("")
    lead = {
        "HG-DEVICE": "1-2 days if a suitable device is owned; 1-3 weeks to borrow or buy a tablet",
        "HG-OWNER": "same day to a few days (a decision or an approval in chat)",
        "HG-ASSET": "1-3 days (pick or approve documents, models, datasets)",
        "HG-STUDENTS": "about 1 week to schedule informal testers (owner and friends)",
        "HG-EXPERT": "about 1 week; optional, proceed without it and mark UNVERIFIED",
        "HG-ACCOUNT": "owner only, about 1 week for accounts and signing keys; the agent never creates these",
    }
    w.append("| Gate type | Typical lead time (assumption) |")
    w.append("|---|---|")
    for g in short:
        w.append(f"| {g} | {lead[g]} |")
    w.append("")
    w.append("| Part | Gate(s) | Blocks the part? | Needed by (sessions) | What is needed |")
    w.append("|---|---|---|---|---|")
    for pid in order:
        p = parts[pid]
        if not p["gates"]:
            continue
        blocking = [g for g in p["gates"] if g not in ("HG-EXPERT", "HG-DEVICE", "HG-STUDENTS")]
        flag = "yes" if blocking else "no (optional or deferred)"
        what = re.sub(r"\s+", " ", p["gate"]).replace("|", "/")
        w.append(f"| {pid} | {', '.join(p['gates'])} | {flag} | {p['start']:g} | {what} |")
    w.append("")
    w.append("### Earliest unavoidable gates")
    w.append("")
    first = {}
    for pid in order:
        for g in parts[pid]["gates"]:
            first.setdefault(g, pid)
    w.append("| Gate type | First part that needs it | Needed by (sessions) |")
    w.append("|---|---|---|")
    for g in short:
        if g in first:
            w.append(f"| {g} | {first[g]} | {parts[first[g]]['start']:g} |")
    w.append("")
    w.append("Counts of parts per gate type: " + ", ".join(f"{g}: {sum(1 for p in parts.values() if g in p['gates'])}" for g in short) + ".")
    w.append("")
    w.append("## 7. Review cadence (T0.3.5)")
    w.append("")
    w.append("- At every stage gate (plan section 1.3) re-run `python tools/gen_plan_schedule.py`, then compare actual sessions spent (from `PROGRESS.md`) with the estimates for the finished stage.")
    w.append("- Update the multipliers in the script when actuals differ from estimates by more than 30 percent, and record the change in `DECISION_LOG.md`.")
    w.append("- Re-check the risk register: a spike with a no-go result re-opens the affected parts and the critical path is recomputed.")
    w.append("- Re-check `docs/RESOURCE_PLAN.md` for devices and accounts that the next stage needs, and open the gate files (`docs/human-gates/`) at least one lead time ahead.")
    w.append("- Record the review as one line in `docs/PROJECT_LOG.md` (created in Part 0.6).")
    w.append("")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(w) + "\n", encoding="utf-8", newline="\n")
    print(f"Wrote {OUT.relative_to(ROOT)}: {n} parts, {len(edges)} edges, core loop {parts[core_end]['finish']:g} sessions, "
          f"full {parts['11.10']['finish']:g}, total {total:g} likely")
    return 0


if __name__ == "__main__":
    sys.exit(main())

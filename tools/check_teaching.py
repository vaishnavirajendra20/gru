#!/usr/bin/env python3
"""Validates teaching-library strategies against their schema (the parts of JSON Schema it uses)."""
import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
schema = json.loads((ROOT / "teaching-library/schema/strategy.schema.json").read_text(encoding="utf-8"))
errors = []


def check(value, spec, where):
    if "enum" in spec and value not in spec["enum"]:
        errors.append(f"{where}: {value!r} not allowed")
    kind = spec.get("type")
    if kind == "string":
        if not isinstance(value, str) or len(value) < spec.get("minLength", 0) or not re.search(spec.get("pattern", ""), value):
            errors.append(f"{where}: bad text")
    elif kind == "array":
        if not isinstance(value, list) or len(value) < spec.get("minItems", 0):
            errors.append(f"{where}: too few items")
        else:
            for i, item in enumerate(value):
                check(item, spec["items"], f"{where}[{i}]")
    elif kind == "object":
        if not isinstance(value, dict):
            errors.append(f"{where}: not an object")
            return
        errors.extend(f"{where}: missing {key}" for key in spec.get("required", []) if key not in value)
        for key, item in value.items():
            if key in spec.get("properties", {}):
                check(item, spec["properties"][key], f"{where}.{key}")
            elif spec.get("additionalProperties") is False:
                errors.append(f"{where}: unknown field {key}")


ids = set()
for path in sorted((ROOT / "teaching-library/strategies").glob("*.json")):
    data = json.loads(path.read_text(encoding="utf-8"))
    check(data, schema, path.stem)
    if data.get("id") != path.stem:
        errors.append(f"{path.stem}: id does not match the file name")
    ids.add(data.get("id"))
# Every strategy named by the tutoring evaluation set must exist.
for line in (ROOT / "datasets/tutoring-scenarios/v1/scenarios.jsonl").read_text(encoding="utf-8").splitlines():
    if line.strip():
        row = json.loads(line)
        for name in [row["expectedStrategy"], *row.get("acceptableAlternatives", [])]:
            if name not in ids:
                errors.append(f"dataset {row['id']}: no strategy '{name}'")
# A released strategy cannot change without a new version and a new release entry (plan T5.8.5).
release = json.loads((ROOT / "teaching-library/release.json").read_text(encoding="utf-8"))["strategies"]
if set(release) != ids:
    errors.append(f"release.json and strategies differ: {sorted(set(release) ^ ids)}")
for name in ids & set(release):
    path = ROOT / f"teaching-library/strategies/{name}.json"
    digest = hashlib.sha256(path.read_bytes().replace(b"\r\n", b"\n")).hexdigest()
    version = json.loads(path.read_text(encoding="utf-8"))["version"]
    if release[name] != {"version": version, "sha256": digest}:
        errors.append(f"{name}: changed since its release; bump its version and release it (teaching-library/README.md)")
for rule in json.loads((ROOT / "teaching-library/rules/selection-v1.json").read_text(encoding="utf-8"))["rules"]:
    if rule["strategy"] not in ids:
        errors.append(f"selection rule {rule['when']}: no strategy '{rule['strategy']}'")
print("\n".join(errors) or f"teaching library OK: {len(ids)} strategies")
sys.exit(1 if errors else 0)

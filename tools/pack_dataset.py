#!/usr/bin/env python3
"""Writes the manifest and registry row of a dataset folder from the .jsonl files in it.

  python tools/pack_dataset.py datasets/tool-calls/v1 tool-call "What it holds."
"""
import hashlib
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]


def main():
    folder, task_type, description = pathlib.Path(sys.argv[1]), sys.argv[2], sys.argv[3]
    entries, count = [], 0
    for path in sorted(folder.glob("*.jsonl")):
        data = path.read_bytes().replace(b"\r\n", b"\n")
        path.write_bytes(data)
        count += len([line for line in data.splitlines() if line.strip()])
        entries.append({"path": path.name, "sha256": hashlib.sha256(data).hexdigest()})
    checksum = hashlib.sha256("".join(f"{e['path']}:{e['sha256']}\n" for e in entries).encode()).hexdigest()
    name, version = folder.parent.name, int(folder.name.lstrip("v"))
    manifest = {
        "name": name, "version": version, "description": description, "language": "en",
        "licence": "CC0-1.0 (written for this project; no third-party material)", "taskType": task_type,
        "schemaVersion": 1, "author": "project:hand-written", "synthetic": True, "reviewStatus": "UNREVIEWED",
        "files": entries, "checksum": checksum,
    }
    (folder / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8", newline="\n")
    registry = ROOT / "datasets" / "REGISTRY.md"
    row = (f"| {name} | {version} | {task_type} | {count} | True | CC0-1.0 | project:hand-written | UNREVIEWED "
           f"| `{checksum[:12]}` |")
    lines = [l for l in registry.read_text(encoding="utf-8").rstrip("\n").split("\n")
             if not l.startswith(f"| {name} | {version} |")]
    last = max(i for i, l in enumerate(lines) if l.startswith("|"))
    lines.insert(last + 1, row)
    registry.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(name, count, checksum[:12])


if __name__ == "__main__":
    main()

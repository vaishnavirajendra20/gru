#!/usr/bin/env python3
"""Writes datasets/seed-library/v1: the seed passages as files of different formats, and cross-document questions.

Run:  python tools/gen_library_dataset.py   (deterministic)

The evaluation suite imports these through the app's own parsers and chunker. The camera-scan format is drawn on the
device from reactions-moles.scan.txt, one paragraph per picture.
"""
import io
import json
import textwrap
import zipfile
from xml.sax.saxutils import escape

from gen_seed_datasets import DS, write_dataset, write_jsonl

W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
A = "http://schemas.openxmlformats.org/drawingml/2006/main"
P = "http://schemas.openxmlformats.org/presentationml/2006/main"
R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"


def zipped(parts):
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for name, text in parts:
            # A fixed date keeps the bytes, and so the checksum, the same on every run.
            info = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, '<?xml version="1.0" encoding="UTF-8"?>' + text)
    return out.getvalue()


def docx(title, paragraphs):
    run = lambda text: f"<w:r><w:t>{escape(text)}</w:t></w:r>"
    body = f'<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr>{run(title)}</w:p>'
    body += '<w:p><w:r><w:br w:type="page"/></w:r></w:p>'.join(f"<w:p>{run(p)}</w:p>" for p in paragraphs)
    return zipped([
        ("[Content_Types].xml", '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"/>'),
        ("word/document.xml", f'<w:document xmlns:w="{W}"><w:body>{body}</w:body></w:document>'),
    ])


def pptx(title, paragraphs):
    ids = "".join(f'<p:sldId id="{256 + i}" r:id="r{i}"/>' for i in range(len(paragraphs)))
    rels = "".join(f'<Relationship Id="r{i}" Target="slides/slide{i + 1}.xml"/>' for i in range(len(paragraphs)))
    para = lambda text: f"<a:p><a:r><a:t>{escape(text)}</a:t></a:r></a:p>"
    slides = [
        (f"ppt/slides/slide{i + 1}.xml",
         f'<p:sld xmlns:p="{P}" xmlns:a="{A}"><p:cSld><p:spTree>'
         f'<p:sp><p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr><p:txBody>{para(title)}</p:txBody></p:sp>'
         f"<p:sp><p:txBody>{para(text)}</p:txBody></p:sp></p:spTree></p:cSld></p:sld>")
        for i, text in enumerate(paragraphs)
    ]
    return zipped([
        ("[Content_Types].xml", '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"/>'),
        ("ppt/presentation.xml", f'<p:presentation xmlns:p="{P}" xmlns:r="{R}"><p:sldIdLst>{ids}</p:sldIdLst></p:presentation>'),
        ("ppt/_rels/presentation.xml.rels",
         f'<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">{rels}</Relationships>'),
    ] + slides)


def pdf(title, paragraphs):
    """One paragraph per page in Helvetica; written by hand so that no library is needed."""
    def text(lines):
        shown = " T* ".join("(%s) Tj" % l.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)") for l in lines)
        return f"BT /F1 12 Tf 14 TL 72 760 Td {shown} ET"

    pages = [textwrap.wrap(p, 70) for p in paragraphs]
    pages[0] = [title, ""] + pages[0]
    kids = " ".join(f"{4 + 2 * i} 0 R" for i in range(len(pages)))
    objects = [
        "<< /Type /Catalog /Pages 2 0 R >>",
        f"<< /Type /Pages /Kids [{kids}] /Count {len(pages)} >>",
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
    ]
    for i, lines in enumerate(pages):
        stream = text(lines)
        objects.append("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                       f"/Resources << /Font << /F1 3 0 R >> >> /Contents {5 + 2 * i} 0 R >>")
        objects.append(f"<< /Length {len(stream)} >>\nstream\n{stream}\nendstream")
    out, offsets = "%PDF-1.4\n", []
    for n, body in enumerate(objects, 1):
        offsets.append(len(out))
        out += f"{n} 0 obj\n{body}\nendobj\n"
    xref = len(out)
    out += f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n" + "".join(f"{o:010d} 00000 n \n" for o in offsets)
    out += f"trailer\n<< /Size {len(objects) + 1} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n"
    return out.encode("latin-1")


CROSS = [
    ("How is kinetic energy different from momentum?", ["energy-electricity-p02", "mechanics-p09"]),
    ("What is power and how is an ionic bond formed?", ["energy-electricity-p04", "atoms-bonding-p06"]),
    ("Compare weight with gravitational potential energy", ["mechanics-p07", "energy-electricity-p02"]),
    ("What is a mole and what is a radian?", ["reactions-moles-p04", "geometry-trigonometry-p07"]),
    ("How are a quadratic formula and Pythagoras' theorem stated?", ["algebra-basics-p04", "geometry-trigonometry-p02"]),
    ("Compare an isotope with a mole", ["atoms-bonding-p03", "reactions-moles-p04"]),
    ("What is work done and what is the area of a circle?", ["energy-electricity-p01", "geometry-trigonometry-p03"]),
    ("Why do metals conduct and what is electric current?", ["atoms-bonding-p08", "energy-electricity-p05"]),
    ("What is the gradient of a line and what is acceleration?", ["algebra-basics-p06", "mechanics-p02"]),
    ("What is an acid and what is friction?", ["reactions-moles-p06", "mechanics-p08"]),
]


def main():
    d = DS / "seed-library" / "v1"
    (d / "documents").mkdir(parents=True, exist_ok=True)
    docs = {}
    for line in (DS / "seed-docs" / "v1" / "passages.jsonl").read_text(encoding="utf-8").splitlines():
        row = json.loads(line)
        docs.setdefault(row["docId"], (row["title"], []))[1].append(row["text"])
    made = {
        "algebra-basics.md": lambda t, ps: (f"# {t}\n\n" + "\n\n".join(ps) + "\n").encode(),
        "geometry-trigonometry.docx": docx,
        "mechanics.pdf": pdf,
        "energy-electricity.pptx": pptx,
        "atoms-bonding.txt": lambda t, ps: (t + "\n\n" + "\n\n".join(ps) + "\n").encode(),
        "reactions-moles.scan.txt": lambda t, ps: ("\n\n".join(ps) + "\n").encode(),
    }
    for name, make in made.items():
        (d / "documents" / name).write_bytes(make(*docs[name.split(".")[0]]))
    rows = [{"id": f"lib-{i:02d}", "question": q, "expectedPassageIds": ids, "mustAbstain": False,
             "author": "project:hand-written"} for i, (q, ids) in enumerate(CROSS, 1)]
    write_jsonl(d / "questions.jsonl", rows)
    manifest = write_dataset(
        "seed-library", 1,
        "The seed passages as Markdown, Word, PDF, slides, plain text and scan files, and questions that need two files.",
        "retrieval", ["questions.jsonl"] + [f"documents/{n}" for n in made], author="project:hand-written",
        corpus="seed-docs/v1")
    print(len(rows), manifest["checksum"][:12])


if __name__ == "__main__":
    main()

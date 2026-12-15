#!/usr/bin/env python3
"""kimun PDF extractor pod: a PDF path on argv -> JSON blocks on stdout.

One block per text block of the source: {"page": <1-based>, "bbox": [x0, y0, x1, y1],
"kind": "paragraph"|"heading", "text": "..."}. Coordinates are PDF points in the
page's own space (top-left origin in both backends below). The PDF stays the
authority; this output is a derived, regenerable projection source.

Backends, in order: PyMuPDF (`fitz`) when importable (block-level, with font
sizes, so headings are detected against the body's dominant size), else poppler's
`pdftotext -bbox` (word boxes grouped by line; every block is a paragraph).
Neither present, or an unreadable PDF, exits 2 with the reason on stderr.
"""
import json
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import Counter


def from_pymupdf(path):
    try:
        import pymupdf as fitz
    except ImportError:
        import fitz  # noqa: F401  (ImportError means: try the next backend)

    doc = fitz.open(path)
    sizes = Counter()
    raw = []
    for pno, page in enumerate(doc, start=1):
        for block in page.get_text("dict")["blocks"]:
            if block.get("type") != 0:
                continue
            lines = []
            block_sizes = []
            for line in block["lines"]:
                text = "".join(span["text"] for span in line["spans"]).strip()
                if text:
                    lines.append(text)
                block_sizes.extend(span["size"] for span in line["spans"] if span["text"].strip())
            if lines:
                raw.append((pno, block["bbox"], lines, block_sizes))
                sizes.update(round(s) for s in block_sizes)
    body = sizes.most_common(1)[0][0] if sizes else 0
    return {
        "backend": "pymupdf",
        "pages": doc.page_count,
        "blocks": [
            {
                "page": pno,
                "bbox": [round(v, 2) for v in bbox],
                "kind": "heading" if body and max(sizes_ or [0]) > body + 1.5 else "paragraph",
                "text": " ".join(lines),
            }
            for pno, bbox, lines, sizes_ in raw
        ],
    }


def from_pdftotext(path):
    proc = subprocess.run(
        ["pdftotext", "-bbox", path, "-"], capture_output=True, text=True
    )
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr.strip() or "pdftotext failed")
    root = ET.fromstring(proc.stdout)
    ns = {"x": "http://www.w3.org/1999/xhtml"}
    blocks = []
    pages = root.findall(".//x:page", ns)
    for pno, page in enumerate(pages, start=1):
        # Words sit directly under <page> (older popplers nest block/line); group
        # words into lines by their yMin so both shapes read the same.
        lines = {}
        for w in page.iter(f"{{{ns['x']}}}word"):
            if w.text and w.text.strip():
                lines.setdefault(round(float(w.get("yMin"))), []).append(w)
        for y in sorted(lines):
            words = sorted(lines[y], key=lambda w: float(w.get("xMin")))
            bbox = [
                min(float(w.get("xMin")) for w in words),
                min(float(w.get("yMin")) for w in words),
                max(float(w.get("xMax")) for w in words),
                max(float(w.get("yMax")) for w in words),
            ]
            blocks.append(
                {
                    "page": pno,
                    "bbox": [round(v, 2) for v in bbox],
                    "kind": "paragraph",
                    "text": " ".join(w.text for w in words),
                }
            )
    return {"backend": "pdftotext", "pages": len(pages), "blocks": blocks}


def main():
    if len(sys.argv) != 2:
        print("usage: kimun_pdf_extract.py <file.pdf>", file=sys.stderr)
        return 2
    errors = []
    for backend in (from_pymupdf, from_pdftotext):
        try:
            print(json.dumps(backend(sys.argv[1])))
            return 0
        except ImportError:
            errors.append(f"{backend.__name__}: backend not installed")
        except Exception as exc:  # unreadable PDF or broken poppler XML
            errors.append(f"{backend.__name__}: {exc}")
    print("kimun pdf extractor: " + "; ".join(errors), file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main())

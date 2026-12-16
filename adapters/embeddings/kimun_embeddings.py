#!/usr/bin/env python3
"""kimun's optional embeddings adapter: one JSON request per line on stdin, one answer per line.

Owner decision 2026-12-16: embeddings are optional (like Jev) but, once active, they are
offered and used. kimun starts this process when `adapters/embeddings/.venv` exists (created
by `bb embeddings-env`) unless KIMUN_EMBEDDINGS=0.

Request:  {"id": n, "texts": ["...", ...]}
Answer:   {"id": n, "model": "<name>", "vectors": [[...], ...]}   (L2-normalized)
          {"id": n, "error": "<message>"}

Vectors are cached on disk by SHA-256 of (model, text) in a SQLite file under
$KIMUN_EMBEDDINGS_CACHE (default ~/.cache/kimun/embeddings), so a term embedded once is not
embedded again by later processes. The model files live in the same directory.
"""
from __future__ import annotations

import hashlib
import json
import os
import sqlite3
import struct
import sys
from pathlib import Path

MODEL = os.environ.get("KIMUN_EMBEDDINGS_MODEL",
                       "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2")
CACHE = Path(os.environ.get("KIMUN_EMBEDDINGS_CACHE",
                            str(Path.home() / ".cache" / "kimun" / "embeddings")))


def _key(text: str) -> str:
    return hashlib.sha256(f"{MODEL}\n{text}".encode("utf-8")).hexdigest()


def _pack(vec) -> bytes:
    return struct.pack(f"{len(vec)}f", *vec)


def _unpack(blob: bytes) -> list[float]:
    return list(struct.unpack(f"{len(blob) // 4}f", blob))


def _normalize(vec) -> list[float]:
    n = sum(float(x) * float(x) for x in vec) ** 0.5 or 1.0
    return [float(x) / n for x in vec]


class Embedder:
    def __init__(self) -> None:
        CACHE.mkdir(parents=True, exist_ok=True)
        self.db = sqlite3.connect(str(CACHE / "vectors.sqlite"))
        self.db.execute("CREATE TABLE IF NOT EXISTS v (k TEXT PRIMARY KEY, vec BLOB)")
        self.model = None

    def _model(self):
        if self.model is None:
            from fastembed import TextEmbedding
            self.model = TextEmbedding(MODEL, cache_dir=str(CACHE / "models"))
        return self.model

    def embed(self, texts: list[str]) -> list[list[float]]:
        keys = [_key(t) for t in texts]
        found = {}
        for i in range(0, len(keys), 500):
            chunk = keys[i:i + 500]
            q = "SELECT k, vec FROM v WHERE k IN (%s)" % ",".join("?" * len(chunk))
            found.update({k: _unpack(b) for k, b in self.db.execute(q, chunk)})
        missing = [i for i, k in enumerate(keys) if k not in found]
        if missing:
            vecs = list(self._model().embed([texts[i] for i in missing]))
            rows = []
            for i, v in zip(missing, vecs):
                nv = _normalize(v)
                found[keys[i]] = nv
                rows.append((keys[i], _pack(nv)))
            self.db.executemany("INSERT OR REPLACE INTO v VALUES (?, ?)", rows)
            self.db.commit()
        return [found[k] for k in keys]


def main() -> int:
    emb = Embedder()
    for line in sys.stdin:
        if not line.strip():
            continue
        req = None
        try:
            req = json.loads(line)
            rid = req.get("id")
            texts = [str(t) for t in req.get("texts", [])]
            out = {"id": rid, "model": MODEL, "vectors": emb.embed(texts)}
        except Exception as exc:  # one bad request never kills the adapter
            out = {"id": req.get("id") if isinstance(req, dict) else None, "error": str(exc)}
        sys.stdout.write(json.dumps(out) + "\n")
        sys.stdout.flush()
    return 0


if __name__ == "__main__":
    sys.exit(main())

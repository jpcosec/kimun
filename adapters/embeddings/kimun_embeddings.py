#!/usr/bin/env python3
"""kimun's optional embeddings adapter: one JSON request per line on stdin, one answer per line.

Owner decision 2026-12-16: embeddings are optional (like Jev) but, once active, they are
offered and used. kimun starts this process when `adapters/embeddings/.venv` exists (created
by `bb embeddings-env`) unless KIMUN_EMBEDDINGS=0.

Request:  {"id": n, "query": "...", "texts": ["...", ...]}   score the query against the texts
          {"id": n, "texts": ["...", ...]}                    the vectors of the texts
Answer:   {"id": n, "model": "<name>", "scores": [...]}   (cosine of the query and each text)
          {"id": n, "model": "<name>", "vectors": [[...], ...]}   (L2-normalized, in the order asked)
          {"id": n, "model": "<name>", "pending": m}      (m texts have no vector yet)
          {"id": n, "error": "<message>"}

A request never waits for the missing texts: they are queued and computed in batches between
requests, each batch saved as soon as it is done, so a process that is killed keeps them. The
caller asks again. The model runs on $KIMUN_EMBEDDINGS_THREADS threads (default 2).

Vectors are cached on disk by SHA-256 of (model, text) in a SQLite file under
$KIMUN_EMBEDDINGS_CACHE (default ~/.cache/kimun/embeddings), so a term embedded once is not
embedded again by later processes. The model files live in the same directory.
"""
from __future__ import annotations

import hashlib
import itertools
import json
import os
import queue
import sqlite3
import struct
import sys
import threading
from pathlib import Path

MODEL = os.environ.get("KIMUN_EMBEDDINGS_MODEL",
                       "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2")
CACHE = Path(os.environ.get("KIMUN_EMBEDDINGS_CACHE",
                            str(Path.home() / ".cache" / "kimun" / "embeddings")))
THREADS = int(os.environ.get("KIMUN_EMBEDDINGS_THREADS", "2"))
BATCH = 16  # texts computed (and saved) between two looks at stdin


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
        self.pending: dict[str, str] = {}  # key -> text, in the order asked
        self.failure = None  # why the last background batch failed

    def _model(self):
        if self.model is None:
            from fastembed import TextEmbedding
            self.model = TextEmbedding(MODEL, cache_dir=str(CACHE / "models"), threads=THREADS)
        return self.model

    def _cached(self, keys: list[str]) -> dict[str, bytes]:
        found = {}
        for i in range(0, len(keys), 500):
            chunk = keys[i:i + 500]
            q = "SELECT k, vec FROM v WHERE k IN (%s)" % ",".join("?" * len(chunk))
            found.update(self.db.execute(q, chunk))
        return found

    def _compute(self, items: list[tuple[str, str]]) -> dict[str, bytes]:
        """Embeds the (key, text) items and saves them."""
        vecs = self._model().embed([text for _, text in items])
        rows = [(k, _pack(_normalize(v))) for (k, _), v in zip(items, vecs)]
        self.db.executemany("INSERT OR REPLACE INTO v VALUES (?, ?)", rows)
        self.db.commit()
        return dict(rows)

    def step(self) -> None:
        """Computes one batch of the pending texts."""
        batch = list(itertools.islice(self.pending.items(), BATCH))
        try:
            self._compute(batch)
        except Exception as exc:  # told to the next request that needs vectors
            self.failure = str(exc)
            self.pending.clear()
            return
        for k, _ in batch:
            del self.pending[k]

    def _lookup(self, keys: list[str], texts: list[str]) -> tuple[dict[str, bytes], dict[str, str]]:
        """The cached vectors of `keys`, and the missing ones queued for the next batches.
        Raises RuntimeError when the last background batch failed."""
        found = self._cached(keys)
        missing = {k: t for k, t in zip(keys, texts) if k not in found}
        if missing:
            if self.failure:
                why, self.failure = self.failure, None
                raise RuntimeError(why)
            self.pending.update(missing)
        return found, missing

    def vectors(self, texts: list[str]) -> dict:
        """{"vectors": [[...], ...]} in the order asked when every text has its vector,
        else {"pending": n}."""
        keys = [_key(t) for t in texts]
        found, missing = self._lookup(keys, texts)
        if missing:
            return {"pending": len(missing)}
        return {"vectors": [_unpack(found[k]) for k in keys]}

    def score(self, query: str, texts: list[str]) -> dict:
        """{"scores": [...]} when every text has its vector, else {"pending": n}."""
        keys = [_key(t) for t in texts]
        found, missing = self._lookup(keys, texts)
        if missing:
            return {"pending": len(missing)}
        qkey = _key(query)
        found.update(self._cached([qkey]))
        if qkey not in found:
            found.update(self._compute([(qkey, query)]))
        import numpy as np
        q = np.frombuffer(found[qkey], dtype=np.float32).astype(np.float64)
        m = np.frombuffer(b"".join(found[k] for k in keys), dtype=np.float32)
        m = m.astype(np.float64).reshape(len(keys), len(q))
        # row by row, so equal vectors score exactly equal (a BLAS product need not)
        return {"scores": (m * q).sum(axis=1).tolist()}


def _answer(emb: Embedder, line: str) -> dict:
    req = None
    try:
        req = json.loads(line)
        texts = [str(t) for t in req.get("texts", [])]
        if req.get("query") is not None:
            return {"id": req.get("id"), "model": MODEL, **emb.score(str(req["query"]), texts)}
        return {"id": req.get("id"), "model": MODEL, **emb.vectors(texts)}
    except Exception as exc:  # one bad request never kills the adapter
        return {"id": req.get("id") if isinstance(req, dict) else None, "error": str(exc)}


def main() -> int:
    emb = Embedder()
    lines: queue.Queue = queue.Queue()

    def read() -> None:
        for line in sys.stdin:
            lines.put(line)
        lines.put(None)

    threading.Thread(target=read, daemon=True).start()
    while True:
        try:
            line = lines.get(block=not emb.pending)
        except queue.Empty:
            emb.step()
            continue
        if line is None:
            return 0
        if line.strip():
            sys.stdout.write(json.dumps(_answer(emb, line)) + "\n")
            sys.stdout.flush()


if __name__ == "__main__":
    sys.exit(main())

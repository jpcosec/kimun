"""The optional embeddings adapter: normalized vectors, a disk cache, one bad request never kills it."""
import importlib.util
import json
import subprocess
import sys
from pathlib import Path

import pytest

pytest.importorskip("fastembed")

ADAPTER = Path(__file__).resolve().parents[1] / "kimun_embeddings.py"


def run(lines, tmp_path):
    env = {"KIMUN_EMBEDDINGS_CACHE": str(Path.home() / ".cache" / "kimun" / "embeddings"),
           "PATH": "/usr/bin:/bin", "HOME": str(Path.home())}
    out = subprocess.run([sys.executable, str(ADAPTER)], input="\n".join(lines) + "\n",
                         capture_output=True, text=True, env=env, timeout=600)
    return [json.loads(l) for l in out.stdout.splitlines() if l.strip()]


def test_vectors_are_normalized_and_semantic(tmp_path):
    [a] = run([json.dumps({"id": 1, "texts": ["¿Qué es una acción en APOS?",
                                              "Una Acción requiere guía externa paso a paso",
                                              "store datalevin compacto"]})], tmp_path)
    q, near, far = a["vectors"]
    norm = sum(x * x for x in q) ** 0.5
    assert abs(norm - 1.0) < 1e-3
    dot = lambda u, v: sum(x * y for x, y in zip(u, v))
    assert dot(q, near) > dot(q, far)


def test_a_bad_request_answers_an_error_and_the_next_one_works(tmp_path):
    a, b = run(["not json", json.dumps({"id": 2, "texts": ["hola"]})], tmp_path)
    assert "error" in a
    assert b["id"] == 2 and len(b["vectors"]) == 1

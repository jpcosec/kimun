"""The embeddings adapter: scores, batches saved as computed, pending texts, one bad request never kills it.

The first tests run the adapter against a stand-in `fastembed` (deterministic vectors, a
controllable delay), so they need no model; the last one uses the real model when it is there.
"""
import hashlib
import json
import math
import os
import sqlite3
import struct
import subprocess
import sys
import time
from pathlib import Path

import pytest

pytest.importorskip("numpy")

ADAPTER = Path(__file__).resolve().parents[1] / "kimun_embeddings.py"

FAKE = '''
import hashlib, os, time

class TextEmbedding:
    def __init__(self, model, cache_dir=None, threads=None):
        if os.environ.get("FAKE_BROKEN"):
            raise RuntimeError("no model")

    def embed(self, texts):
        time.sleep(float(os.environ.get("FAKE_DELAY", "0")))
        return [[b - 127.5 for b in hashlib.sha256(t.encode()).digest()[:8]] for t in texts]
'''

TEXTS = [f"term {i}" for i in range(40)]


def environment(tmp_path, fake=True, **extra):
    env = {"KIMUN_EMBEDDINGS_CACHE": str(tmp_path / "cache"), "PATH": "/usr/bin:/bin",
           "HOME": str(Path.home()), **extra}
    if fake:
        (tmp_path / "fake").mkdir(exist_ok=True)
        (tmp_path / "fake" / "fastembed.py").write_text(FAKE)
        env["PYTHONPATH"] = str(tmp_path / "fake")
    return env


class Adapter:
    def __init__(self, env):
        self.p = subprocess.Popen([sys.executable, str(ADAPTER)], stdin=subprocess.PIPE,
                                  stdout=subprocess.PIPE, text=True, env=env)
        self.n = 0

    def send(self, line):
        self.p.stdin.write(line + "\n")
        self.p.stdin.flush()
        return json.loads(self.p.stdout.readline())

    def ask(self, query, texts):
        self.n += 1
        return self.send(json.dumps({"id": self.n, "query": query, "texts": texts}))

    def vec(self, texts):
        self.n += 1
        return self.send(json.dumps({"id": self.n, "texts": texts}))

    def vectors(self, texts, timeout=60):
        end = time.time() + timeout
        while time.time() < end:
            a = self.vec(texts)
            if "pending" not in a:
                return a["vectors"]
            time.sleep(0.05)
        raise AssertionError("still pending")

    def scores(self, query, texts, timeout=60):
        end = time.time() + timeout
        while time.time() < end:
            a = self.ask(query, texts)
            if "pending" not in a:
                return a["scores"]
            time.sleep(0.05)
        raise AssertionError("still pending")

    def kill(self):
        self.p.kill()
        self.p.wait()


def saved(tmp_path):
    db = tmp_path / "cache" / "vectors.sqlite"
    if not db.exists():
        return 0
    return sqlite3.connect(str(db)).execute("SELECT count(*) FROM v").fetchone()[0]


def test_missing_texts_answer_at_once_and_are_computed_between_requests(tmp_path):
    a = Adapter(environment(tmp_path, FAKE_DELAY="0.5"))
    try:
        start = time.time()
        assert a.ask("q", TEXTS)["pending"] == len(TEXTS)
        assert time.time() - start < 5
        end = time.time() + 30
        while saved(tmp_path) < len(TEXTS) and time.time() < end:
            time.sleep(0.1)  # no request: the adapter goes on by itself
        assert saved(tmp_path) == len(TEXTS)
        assert len(a.ask("q", TEXTS)["scores"]) == len(TEXTS)
    finally:
        a.kill()


def test_killed_in_the_middle_keeps_what_it_computed(tmp_path):
    a = Adapter(environment(tmp_path, FAKE_DELAY="1"))
    a.ask("q", TEXTS)
    while saved(tmp_path) == 0:
        time.sleep(0.05)
    a.kill()
    kept = saved(tmp_path)
    assert 0 < kept < len(TEXTS)
    b = Adapter(environment(tmp_path))
    try:
        assert b.ask("q", TEXTS)["pending"] == len(TEXTS) - kept
    finally:
        b.kill()


def test_scores_order_as_the_dot_of_the_cached_vectors(tmp_path):
    """The order search had when it received the vectors and multiplied them itself."""
    texts = TEXTS + [TEXTS[0]]
    a = Adapter(environment(tmp_path))
    try:
        scores = a.scores("q", texts)
    finally:
        a.kill()
    db = sqlite3.connect(str(tmp_path / "cache" / "vectors.sqlite"))
    rows = [struct.unpack("8f", b) for (b,) in db.execute("SELECT vec FROM v")]

    def vector(text):
        import hashlib
        raw = [b - 127.5 for b in hashlib.sha256(text.encode()).digest()[:8]]
        n = math.sqrt(sum(x * x for x in raw))
        return struct.unpack("8f", struct.pack("8f", *[x / n for x in raw]))

    assert all(vector(t) in rows for t in texts)
    q = vector("q")
    today = [sum(x * y for x, y in zip(q, vector(t))) for t in texts]
    assert scores == pytest.approx(today, abs=1e-12)
    order = lambda s: sorted(range(len(texts)), key=lambda i: (-s[i], texts[i]))
    assert order(scores) == order(today)
    assert scores[0] == scores[-1]


def test_a_broken_model_answers_an_error_and_the_adapter_stays(tmp_path):
    a = Adapter(environment(tmp_path, FAKE_BROKEN="1"))
    try:
        assert a.ask("q", TEXTS)["pending"] == len(TEXTS)
        time.sleep(0.5)
        assert "no model" in a.ask("q", TEXTS)["error"]
        assert a.ask("q", TEXTS)["pending"] == len(TEXTS)
    finally:
        a.kill()


def fake_vector(text):
    raw = [b - 127.5 for b in hashlib.sha256(text.encode()).digest()[:8]]
    n = math.sqrt(sum(x * x for x in raw))
    return [x / n for x in raw]


def test_vectors_answer_one_per_text_in_the_order_asked(tmp_path):
    texts = TEXTS + [TEXTS[0]]
    a = Adapter(environment(tmp_path))
    try:
        vs = a.vectors(texts)
    finally:
        a.kill()
    assert len(vs) == len(texts)
    for got, text in zip(vs, texts):
        assert got == pytest.approx(fake_vector(text), abs=1e-6)
    assert vs[0] == vs[-1]  # repeated texts get the same vector


def test_vectors_pending_first_and_then_the_vectors(tmp_path):
    a = Adapter(environment(tmp_path, FAKE_DELAY="0.5"))
    try:
        assert a.vec(TEXTS)["pending"] == len(TEXTS)
        vs = a.vectors(TEXTS, timeout=30)
        assert len(vs) == len(TEXTS)
        for got, text in zip(vs, TEXTS):
            assert got == pytest.approx(fake_vector(text), abs=1e-6)
    finally:
        a.kill()


def test_vectors_a_broken_batch_answers_an_error_and_the_adapter_stays(tmp_path):
    a = Adapter(environment(tmp_path, FAKE_BROKEN="1"))
    try:
        assert a.vec(TEXTS)["pending"] == len(TEXTS)
        time.sleep(0.5)
        assert "no model" in a.vec(TEXTS)["error"]
        assert a.vec(TEXTS)["pending"] == len(TEXTS)
    finally:
        a.kill()


def test_a_query_request_answers_scores_as_before_next_to_vectors(tmp_path):
    a = Adapter(environment(tmp_path))
    try:
        assert len(a.vectors(["hola"])) == 1
        scores = a.scores("q", ["hola"])
        assert len(scores) == 1
        assert -1.001 < scores[0] <= 1.001
    finally:
        a.kill()


def test_a_bad_request_answers_an_error_and_the_next_one_works(tmp_path):
    a = Adapter(environment(tmp_path))
    try:
        assert "error" in a.send("not json")
        assert len(a.scores("q", ["hola"])) == 1
    finally:
        a.kill()


def test_the_real_model_is_semantic(tmp_path):
    pytest.importorskip("fastembed")
    models = Path.home() / ".cache" / "kimun" / "embeddings" / "models"
    if not models.is_dir():
        pytest.skip("the model is not downloaded")
    (tmp_path / "cache").mkdir()
    (tmp_path / "cache" / "models").symlink_to(models)
    a = Adapter(environment(tmp_path, fake=False))
    try:
        near, far = a.scores("¿Qué es una acción en APOS?",
                             ["Una Acción requiere guía externa paso a paso",
                              "store datalevin compacto"], timeout=300)
        assert -1.001 < far < near < 1.001
    finally:
        a.kill()

"""`kimun.ingest`: the `stores ingest --from-v1` wrapper over the real command line."""

from __future__ import annotations

import json

import pytest

from kimun import ingest

DOCUMENT = {
    "id": "20261201-140437-unclear-fixture",
    "model": "InboxNoteDoc",
    "path": "desk/inbox/20261201-140437-unclear-fixture.md",
    "fields": {},
    "hashes": {"source": "a8c1", "content": "e9c0", "fields": {"kind": "6831"}},
}

ANSWER = {
    "ok": True,
    "command": "stores ingest",
    "data": {
        "documents": [DOCUMENT],
        "lost": [{"id": "ghost", "path": "core/documents/GhostDoc/x.yaml",
                  "reason": "unmappable-model", "detail": "model `GhostDoc` is not declared"}],
        "summary": {"input": 2, "documents": 1, "lost": 1, "lost-documents": 1,
                    "lost-fields": 0, "by-reason": {"unmappable-model": 1}, "models": 2,
                    "store": "/tmp/store"},
    },
}


def test_ingest_v1_builds_the_command_and_reads_documents_and_lost(answers, kimun_bin, tmp_path):
    log = answers({"stores ingest": ANSWER})
    result = ingest.ingest_v1("/tmp/store", binary=None)
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "stores", "ingest", "--from-v1", "/tmp/store"]
    assert [d.id for d in result.documents] == ["20261201-140437-unclear-fixture"]
    document = result.documents[0]
    assert document.model == "InboxNoteDoc"
    assert document.path.endswith(".md")
    assert document.hashes["fields"] == {"kind": "6831"}
    assert [item.reason for item in result.lost] == ["unmappable-model"]
    assert result.summary["input"] == 2


def test_every_input_is_accounted_for(answers, kimun_bin):
    answers({"stores ingest": ANSWER})
    result = ingest.ingest_v1("/tmp/store")
    assert result.input_count == 2
    assert result.accounted_for() is True


def test_the_loss_vocabulary_is_the_documented_one(answers, kimun_bin):
    answers({"stores ingest": ANSWER})
    result = ingest.ingest_v1("/tmp/store")
    assert ingest.loss_reasons(result) == ["unmappable-model"]
    assert set(ingest.loss_reasons(result)) <= set(ingest.LOSS_REASONS)


def test_a_store_that_cannot_be_read_raises_the_command_s_error(answers, kimun_bin):
    answers({"stores ingest": {"ok": False,
                               "error": {"type": "ingest/unreadable-store",
                                         "message": "not an SLDB v1 store: /nope is not a directory",
                                         "data": {"store": "/nope"}},
                               "exit": 5}})
    with pytest.raises(Exception) as caught:
        ingest.ingest_v1("/nope")
    assert getattr(caught.value, "type") == "ingest/unreadable-store"
    assert getattr(caught.value, "exit") == 5


def test_accounted_for_is_false_when_a_count_is_missing(answers, kimun_bin):
    broken = json.loads(json.dumps(ANSWER))
    broken["data"]["summary"]["lost-documents"] = 0
    answers({"stores ingest": broken})
    result = ingest.ingest_v1("/tmp/store")
    assert result.accounted_for() is False

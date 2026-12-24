"""Reading an SLDB v1 store: `kimun stores ingest --from-v1 PATH` (docs/v2/18 §1).

Read-only by construction: the command never writes to the store it reads. Every input
document is either in `documents` or in `lost` with one of the closed reasons the
command documents (`kimun.sldb-v1.core`): `unmappable-model`, `unknown-field`,
`missing-payload`, `unsupported-field-type`.
"""

from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any, Iterable, Mapping, Optional

from .cli import KimunResult, run

#: The closed vocabulary of loss reasons (`kimun.sldb-v1.core`).
LOSS_REASONS = ("unmappable-model", "unknown-field", "missing-payload", "unsupported-field-type")


@dataclass
class Document:
    """One emitted document: `{:id :model :path :fields :hashes}`."""

    id: str
    model: Optional[str] = None
    path: Optional[str] = None
    fields: Mapping[str, Any] = field(default_factory=dict)
    hashes: Mapping[str, Any] = field(default_factory=dict)

    @classmethod
    def from_json(cls, payload: Mapping[str, Any]) -> "Document":
        """Builds one from the command's JSON."""
        return cls(
            id=str(payload.get("id") or ""),
            model=payload.get("model"),
            path=payload.get("path"),
            fields=payload.get("fields") or {},
            hashes=payload.get("hashes") or {},
        )


@dataclass
class Lost:
    """One dropped document or field: `{:id :path :reason :detail}`."""

    id: str
    reason: str
    path: Optional[str] = None
    detail: Optional[str] = None

    @classmethod
    def from_json(cls, payload: Mapping[str, Any]) -> "Lost":
        """Builds one from the command's JSON."""
        return cls(
            id=str(payload.get("id") or ""),
            reason=str(payload.get("reason") or ""),
            path=payload.get("path"),
            detail=payload.get("detail"),
        )


@dataclass
class Ingest:
    """`documents`, `lost` and the command's `summary`."""

    documents: list[Document]
    lost: list[Lost]
    summary: Mapping[str, Any]

    @property
    def input_count(self) -> int:
        """How many payload files the store had (`summary.input`)."""
        return int(self.summary.get("input") or 0)

    def accounted_for(self) -> bool:
        """Whether every input is either an emitted document or a document-level loss."""
        documents = int(self.summary.get("documents") or 0)
        lost_documents = int(self.summary.get("lost-documents") or 0)
        return documents + lost_documents == self.input_count


def ingest_v1(path: str, *, project: Optional[str] = None, binary: Optional[str] = None,
              timeout: float = 600.0) -> Ingest:
    """Reads the SLDB v1 store at `path` (a `.sldb` directory) and returns its `Ingest`.

    `project` and `binary` are passed to `kimun.cli.run`; the path is the only thing
    this wrapper adds to the command line.

    Set `project` to a directory **outside** any kimun store: a working directory that
    walks up to one makes the CLI take its store surface, which does not know
    `--from-v1` (`org.babashka/cli: Unknown option`). Reading a store from inside another
    project is not something the command supports today.
    """
    result: KimunResult = run(["stores", "ingest", "--from-v1", str(path)], project=project,
                              binary=binary, timeout=timeout)
    data = result.data
    return Ingest(
        documents=[Document.from_json(d) for d in data.get("documents") or []],
        lost=[Lost.from_json(item) for item in data.get("lost") or []],
        summary=data.get("summary") or {},
    )


def loss_reasons(ingest: Ingest) -> Iterable[str]:
    """The distinct loss reasons present in `ingest` (for assertions and logs)."""
    return sorted({item.reason for item in ingest.lost})

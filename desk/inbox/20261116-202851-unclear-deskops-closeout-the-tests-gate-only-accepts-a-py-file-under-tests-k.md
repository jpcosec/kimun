---
sldb:
  by: agent
  at: '2026-12-14T10:31:24Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion | alert
kind: unclear
# e.g., other_repo
sender_project: kimun
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-11-16T20:28:51'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-14T07:31:22'
# why the note was acknowledged; empty when no reason was given
ack_reason: 'Still true in the installed deskops (core/closeout_gates.py: reference_points_to_test
  requires suffix .py). The task task-finish-wip-leer-readers-by-class no longer exists
  in desk/tasks; its readers moved to SLDB_1/deskops/kimun/packages/deskops/readers
  (checked 2026-12-14). No kimun-side action: widen the gate in deskops if Clojure
  tests must count.'
# conversation thread/message the note came from, e.g. #hilo/1234
---

# deskops closeout: the tests gate only accepts a .py file under tests/. k

_Describe the incoming message with enough evidence to triage._

deskops closeout: the tests gate (deskops/services/closeout_gates.py, reference_points_to_test) only accepts an existing .py file under a tests/ directory. kimun is Clojure (test/kimun/**/*.cljc), so a task.code here cannot show tests evidence and cannot be closed with deskops closeout commit; closeout_evidence is not editable after creation. task-finish-wip-leer-readers-by-class is integrated in main (2e350e22, 0da0d23e; suite in runs/subagents/2026-11-16-leer/coordinator/full-test.txt) and stays at ritual-closeout for this reason (2026-11-16).

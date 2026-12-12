---
sldb:
  by: agent
  at: '2026-12-12T21:37:25Z'
  authority: generated
  via: create_document
id: task-registrar-decisiones-del-dueno-2026-12-12-rs1-d-g-fuera-de-alcance-ratificaciones-descartes
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- docs/v2/05-estado.md
- docs/v2/drafts/decisiones-pendientes.md
- docs/v2/drafts/preguntas-abiertas.md
- docs/v2/12-ecosistema-y-pendientes.md
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Registrar decisiones del dueno 2026-12-12 (RS1, D-G fuera de alcance, ratificaciones, descartes)

## Rationale

_Explain why this task exists or the business driver behind it._

Owner decisions in chat 2026-12-12, in order: (1) RS1: 'dale, pero no vamos a reemplazar sldb ahora' (criterion approved, replacement deferred); (2) D-G compatibility: 'esto esta fuera del alcance actual' (out of scope, deferred undecided); (3) revised semantic-model table #1-10 (decisiones-pendientes.md, 2026-12-01): 'dale' (ratified); (4) spec16/ring team inferences (M1e, 16-det, P1-linea, A1.1): 'dale' (ratified); (5) store-era open questions (U1, F1-H3, RENOMBRAR, K1f-campo, LATIDO remainder, S2b-anclas): 'dale' to discarding them as obsolete after the 2026-12-02 store retirement; (6) first release: 'dale' (authorized; executed as its own task).

## Goal

_Describe the concrete result this task must produce._

Docs record the six decisions in repo style: 05-estado.md gets a dated 2026-12-12 note; decisiones-pendientes.md marks #1-10 ratified and D-G/RS1 status; preguntas-abiertas.md closes M1e/16-det/P1-linea/A1.1 as ratified and U1/F1-H3/RENOMBRAR/K1f-campo/LATIDO/S2b-anclas as discarded-obsolete in its Cerradas table; 12 RS1 row notes criterion approved + replacement deferred. Owner words quoted verbatim as cita.

## Scope

_State what is in scope and what is out of scope._

IN: docs/v2/05-estado.md (top dated note only), docs/v2/drafts/decisiones-pendientes.md, docs/v2/drafts/preguntas-abiertas.md, docs/v2/12-ecosistema-y-pendientes.md (RS1 row note only). OUT: code, D-G substance, actual sldb replacement, release execution.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) 05-estado: add 'Decisiones del dueno 2026-12-12' note quoting the six answers in order. 2) decisiones-pendientes: strike/mark #1-10 section ratified 2026-12-12 (keep proposals table as history, add ratification line), D-G row untouched except scope note if present there. 3) preguntas-abiertas: move ratified rows to Cerradas with cita 'dale' 2026-12-12; move obsolete rows to Cerradas with reason store retired 2026-12-02 + owner 'dale'. 4) 12: RS1 row append note. 5) Grep-verify no active-table row remains for closed ids.

## Validation

_List the checks required before this task can close._

- bin/kimun include check
- deskops graph missing --root .

## Done When

_Name the observable condition that makes the task complete._

Active tables in preguntas-abiertas.md no longer list M1e/16-det/P1-linea/A1.1/U1/F1-H3/RENOMBRAR/K1f-campo/LATIDO/S2b-anclas as open; 05-estado note quotes all six owner answers; RS1 row says approved + deferred.

Done: 05-estado.md carries «Decisiones del dueño, 2026-12-12» as its first top note, with the six answers verbatim and in order (release only recorded, not executed). `grep -c '^| <id> |' docs/v2/drafts/preguntas-abiertas.md` is 0 for all ten ids, which now live in the new «Cerradas el 2026-12-12 (dueño)» table (M1e/16-det/P1-linea/A1.1 ratified; U1/F1-H3/RENOMBRAR/K1f-campo/LATIDO/S2b-anclas discarded as obsolete, reason store surface retired 2026-12-02, `05-estado.md:18`); the active-table header note lists `D-G` as the only open one, annotated out of scope by the owner and not decided. decisiones-pendientes.md marks #1-10 ratified. The `12 §1` `RS1` row ends with the owner's criterion approved + replacement deferred.

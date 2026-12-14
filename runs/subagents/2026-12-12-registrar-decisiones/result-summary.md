# Registrar decisiones del dueño 2026-12-12

Task: `desk/tasks/task-registrar-decisiones-del-dueno-2026-12-12-rs1-d-g-fuera-de-alcance-ratificaciones-descartes.md`
No commit. Only the 4 docs + the task file.

## Owner answers, verbatim and in order

1. RS1 — «dale, pero no vamos a reemplazar sldb ahora»
2. D-G — «esto esta fuera del alcance actual»
3. tabla semántica #1-10 — «dale»
4. inferencias spec 16 / anillos (M1e, 16-det, P1-linea, A1.1) — «dale»
5. descartar preguntas de la era del store — «dale»
6. release — «dale» (autorizada; se ejecuta en su propia tarea, aquí solo registrada)

## docs/v2/05-estado.md

New first top note «Decisiones del dueño, 2026-12-12», quoting the six answers in order and
pointing to where each lands. Release recorded as authorized only; no release file touched.

## docs/v2/drafts/preguntas-abiertas.md

- Rows `M1e`, `16-det`, `P1-linea`, `A1.1`, `U1`, `F1-H3`, `RENOMBRAR`, `K1f-campo`, `LATIDO`,
  `S2b-anclas` removed from the active table and recorded in the new «Cerradas el 2026-12-12
  (dueño)» table:
  - ratified: `M1e`, `16-det`, `P1-linea`, `A1.1` — cita «dale» (2026-12-12);
  - discarded as obsolete (store surface retired 2026-12-02, `05-estado.md:18`): `U1`, `F1-H3`,
    `RENOMBRAR`, `K1f-campo`, `LATIDO` (only the «how to detect a change without rereading
    everything» piece survives, answered by the git sensor), `S2b-anclas` — cita «dale».
- `D-G` stays in the active table, annotated **(Dueño, 2026-12-12: «esto esta fuera del alcance
  actual» — diferida; NO decidida.)**
- The «Poda 2026-11-16» header note now says one question is open (`D-G`) and that the owner
  deferred it; the stale «sigue en la tabla activa: LATIDO / RENOMBRAR» sentence is struck.

## docs/v2/drafts/decisiones-pendientes.md

Ratification block above the semantic-model table: #1-10 approved 2026-12-12 («dale»), table kept
as history; #11 noted done and #12 without object in code.

## docs/v2/12-ecosistema-y-pendientes.md

`§1` `RS1` row (line 116) ends with: «Criterio aprobado por el dueño el 2026-12-12: «dale, pero no
vamos a reemplazar sldb ahora» — el criterio de la prueba queda aprobado y el reemplazo de sldb
queda **diferido**, no ejecutado.»

## Verification

- `grep -c '^| <id> |' docs/v2/drafts/preguntas-abiertas.md` → 0 for all ten ids
  (M1e, 16-det, P1-linea, A1.1, U1, F1-H3, RENOMBRAR, K1f-campo, LATIDO, S2b-anclas).
- Active table now holds: `D-G` (annotated deferred), `RS1`, `SERVE-4`, `GRAMATICA-CLJ`, `RAZON`,
  `PRUEBAS-ALMACEN`.
- `bin/kimun include check`: `"warnings": []`, all counts 0.
- `deskops graph missing --root .`: `No missing graph references found.`

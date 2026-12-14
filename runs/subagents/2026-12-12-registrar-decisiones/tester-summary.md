# Tester validation — registrar decisiones 2026-12-12

Task: `desk/tasks/task-registrar-decisiones-del-dueno-2026-12-12-rs1-d-g-fuera-de-alcance-ratificaciones-descartes.md`
Independent run, no code edits, no `bb`. MemAvailable 7.1–7.3 GiB.

## Verdict: PASS (1 internal inconsistency flag, non-blocking)

### 1. `docs/v2/drafts/preguntas-abiertas.md` — PASS

- Active table (header `:71`, only `D-G` at `:73`) holds no rows for `M1e`, `16-det`, `P1-linea`,
  `A1.1`, `U1`, `F1-H3`, `RENOMBRAR`, `K1f-campo`, `LATIDO`, `S2b-anclas` — `grep -cF "| <id> |"` = 0
  for all ten. Active remainder: `D-G`, `RS1`, `SERVE-4`, `GRAMATICA-CLJ`, `RAZON`, `PRUEBAS-ALMACEN`.
- Header note (`:5-7`) now says only `D-G` is open and the owner deferred it; stale
  «sigue en la tabla activa: LATIDO / RENOMBRAR» sentence gone.
- `## Cerradas el 2026-12-12 (dueño)` table (`:82-97`) has all ten rows with correct kind:
  `M1e`, `16-det`, `P1-linea`, `A1.1` = **Ratificada**; `U1`, `F1-H3`, `RENOMBRAR`, `K1f-campo`,
  `LATIDO`, `S2b-anclas` = **Descartada por obsoleta** (store surface retired 2026-12-02,
  `05-estado.md:18`); every row cites «dale» (2026-12-12).
- `LATIDO` correctly carries the surviving «detectar un cambio sin releer todo» piece → git sensor.

### 2. `D-G` — PASS

- Still in the active table (`:73`) with annotation «Dueño, 2026-12-12: «esto esta fuera del alcance
  actual» — fuera del alcance actual, diferida; NO decidida.» and a `:99-100` note stating it is not
  in the closed table. Not marked decided anywhere.

### 3. `docs/v2/05-estado.md` — PASS

- New first note «Decisiones del dueño, 2026-12-12» quotes six answers verbatim, in order:
  (1) RS1, (2) D-G, (3) tabla #1-10, (4) inferencias spec 16/anillos, (5) descartar era del store,
  (6) release «dale» — autorizada, ejecutada en su propia tarea, solo registrada.

### 4. Ratification blocks — PASS

- `decisiones-pendientes.md:9-14`: block above the semantic table, #1-10 approved 2026-12-12 («dale»),
  table kept as history; #11 noted cumplida (`40331019`), #12 without object in code, substance still
  owner-open.
- `12-ecosistema-y-pendientes.md:116` (`RS1` row) ends with «Criterio aprobado por el dueño el
  2026-12-12: «dale, pero no vamos a reemplazar sldb ahora» — … diferido, no ejecutado».

### 5. Tooling — PASS

- `bin/kimun include check`: `ok: true`, all six findings 0, `warnings: []`.
- `deskops graph missing --root .`: `No missing graph references found.`

## Notes

- Inconsistency inside `12 §1` row `RS1`: the row still reads «Criterio propuesto por el equipo,
  pendiente del dueño (no es decisión)» before ending with the 2026-12-12 approval. The trailing
  note is correct; the earlier clause is now stale.
- `05-estado.md` H1 still says «nota al día 2026-12-02»; the new note is dated 2026-12-12.
- Scope matches claim: only the four docs + task file modified (no commit).

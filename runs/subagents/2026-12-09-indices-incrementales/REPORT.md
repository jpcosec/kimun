# Índices Datalog incrementales, gate sin falsos vocab.canon y presupuesto del desk (2026-12-09)

Trabajo empezado por un subagente que se quedó sin créditos; lo terminó la sesión coordinadora.

- `kernel/query/datalog.cljc`: `add-datoms-to-indexes`, `retract-datoms-from-indexes`,
  `apply-delta-to-indexes`; `MemoryEngine/apply-delta!` los usa en vez de reconstruir.
  Test diferencial `incremental-indexes-equal-a-full-rebuild` (3 semillas × 400 ediciones
  aleatorias, igualdad estricta contra `db-indexes`).
- Bug previo corregido en `tx-map->datoms`: `(some-> x #(str "rel:" %))` daba una función, no
  un id, para relaciones, tipos, vistas, proyecciones, contextos, plugins, comandos y hooks.
- `lib/declare/gate.cljc`: `scan-canon-usage` ya no cuenta parámetros ni bindings locales
  (`title`, `subject`…) como uso de `vocab.canon`. Test `gate_test.cljc`.
- `face/cli/specs.cljc`: tres descripciones desfasadas desde `pkg init` y `doctor --compact`
  (rompían `main_test`).
- `scripts/bench/desk_budget.py`: presupuesto sobre los 328 `.md` del desk (`desk-budget.json`).

Validación: `bb-test.txt` (suite completa; las 3 fallas de `main_test` son las de specs,
corregidas después: `main_test` 100/100).

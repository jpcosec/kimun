# Proyecciones incrementales: releer solo el documento que cambió (2026-12-09)

Seguimiento de `../2026-12-09-sync-incremental/`. El dueño objetó que releer los 328
documentos tras cada edición es justo lo que el árbol Merkle y el grafo debían evitar.

## Medición antes (desk real, una edición de `desk/tasks/Board.md`)

| fase | ms |
|---|---|
| ingesta de proyecciones de los 328 documentos (con caché) | 1583 |
| transacción de 5653 ops de proyección | 815 |
| retracción, relectura con lectores, diff | < 30 |
| `apply-incremental-files!` total | 2743 |
| consulta después de la edición (índice incremental) | 38 |

## Cambio

Un documento proyectado depende solo de su texto y del mapa `id → path` del proyecto.
`ingest-project` acepta `:known-ids` y devuelve `:id->path` y `:linked`; la sesión guarda
`:projection-ids` y `:projection-linked`. `refresh-projections` relee solo los documentos
enlazados que cambiaron cuando el conjunto enlazado y el mapa de ids no cambian; si un id se
renombra o un documento enlazado aparece o desaparece, hace la ingesta completa.

## Después

- `apply-incremental-files!`: 2743 → 268 ms; consulta siguiente 40 ms.
- `desk-budget.json`: `edit_query` 3.9 → 1.35 s (consulta caliente sin edición: 1.24 s; el
  resto es el arranque del cliente `bb`). Presupuesto bajado a 2.5 s.
- `test/kimun/ops/plugins_incremental_test.cljc` `projection-sync-reads-only-what-changed`:
  edición de cuerpo (0 ingestas completas), id renombrado, documento nuevo, documento borrado
  (1 cada uno) y archivo no enlazado (0); en todos, db y motor iguales a una sesión recién abierta.
- `bb-test.txt`: suite completa.

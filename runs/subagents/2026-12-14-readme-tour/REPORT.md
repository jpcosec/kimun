# El tour del README: corre, y tres afirmaciones eran falsas

Corte del 2026-12-14. Se ejecutó el «Five-minute tour» del `README.md` en un proyecto temporal
(git, `kimun/`, `docs/spec.md`, tres declaraciones) con `bin/kimun` y el pod:

- `declare read` → 3 proposiciones; `declare anchors --since HEAD` → `:anchored`, `:opened 0`;
  tras editar el archivo → `:mutated`, `:opened 1`; `declare about Cache` → 1 fila;
  `declare add` → escribe la proposición nueva; `stores seen --set HEAD`, `stores changed`,
  `stores sense --once` y `stores health` → exit 0. `tour.txt` tiene las salidas.
- La última línea del bloque, `fields get docs/note.md title`, fallaba (exit 1, `docs/missing`:
  el tour no crea un documento con `def-projection`). Se quitó y se añadió la aclaración de que
  `fields get|set` necesita una proyección.
- `kimun mcp` ya no dice que expone solo declare/stores/code/eval: agrega `plugins` y `types`.
- `declare about` incluye `--proposition ID`.
- «Todo comando imprime un envelope» tiene dos excepciones reales que el README ahora dice:
  `stores heartbeat` (NDJSON) y `mcp` (una línea JSON-RPC por respuesta).
- El layout estaba desactualizado: el kernel tiene nueve módulos (`action`), y `lib`/`ops`
  incluyen `scxml`, `code`, `languages` y `detector`, `contrib`.

## Validación

- `tour.txt`: los 10 comandos del tour, todos exit 0 (el bloque ya sin `fields get`).
- `bb lint` (136 archivos, 27 paquetes) y `bin/kimun include check` limpios.

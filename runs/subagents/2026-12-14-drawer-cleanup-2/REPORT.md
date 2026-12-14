# El merge restauró 8 entradas del drawer ya resueltas; se vuelven a quitar

Corte del 2026-12-14, sobre `8e290bad`. El merge con el snapshot de JP (`7b568556`) revirtió parte
de la limpieza del drawer: volvían a estar `task-compare…`, `task-declared-debt…`,
`task-deskops-views…`, `task-documentos-reversibles…`, `task-editar-diagramas…`,
`task-editor-estructural…`, `task-fichas…` y `task-propagar-ediciones…`, todas ya implementadas
y con evidencia en `main`. Se quitaron con `deskops drawer remove --reason --ref` (mismos refs:
fe230f82, 75c663e6, 74ed6abd, a93f0855, 0b90ada1).

Quedan 6: `busqueda-de-texto-libre` (investigación), `declaration-files` (deskops),
`design-kimun` (coordinador), `lean` (postergado), `tags-on-any-node` (parcial) y
`ulid-descartado` (nota archivada por decisión del dueño; se queda).

## Validación

- `removed.txt`: las 8 bajas; `after.txt`: 6 restantes, `deskops list tasks` sin abiertas,
  `deskops doctor` healthy.

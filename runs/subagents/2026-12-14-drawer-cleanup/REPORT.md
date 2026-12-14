# Limpieza del drawer: 11 entradas ya resueltas salen de la cola

Corte del 2026-12-14. El drawer de `desk/` tenía 22 entradas, 11 de ellas ya resueltas en
`main` (varias desde noviembre). Se quitaron con `deskops drawer remove --reason … --ref …`
para que la cola refleje lo que falta:

`task-arboles-y-anclaje-genericos…` (93702a36), `task-cache-of-readings-by-git-blob-hash`
(a463c86a), `task-compare-declare-about-with-the-sldb-edge-index-on-the-desk` (fe230f82),
`task-declared-debt-of-the-new-path` (75c663e6),
`task-deskops-views-as-declare-generate-recipes` (74ed6abd),
`task-fichas-and-graph-queries-over-propositions` (0b90ada1),
`task-frontmatter-with-a-blank-line-inside…` (53dbb1e5, verificado con un lector sobre
frontmatter con línea en blanco y escalar multilínea),
`task-modulo-accion-del-kernel…` (bdc8e0c8),
`task-readers-for-every-class-of-the-deskops-desk` (a6323f10),
`task-retire-the-previous-store-once-declarations-replace-it` (1f0d98c5),
`task-sacar-del-kernel-lo-que-no-es-kernel…` (b9949e31).

Quedan 11: las bloqueadas por diseño/dueño (`design-kimun…`, `documentos-reversibles…`,
`editar-diagramas…`, `editor-estructural…`, `propagar-ediciones…`, `busqueda-de-texto-libre…`,
`lean…`, `first-release…`, `declaration-files-cannot-share-helper-functions`),
`generate-leftovers…` (parcial: huérfanos hechos; docstring tipado sin diseñar) y
`tags-on-any-node…` (parcial: autoindexación hecha; reemplazar `check_rings` pendiente).

## Validación

- `removed.txt`: las 11 bajas con su motivo y ref.
- `after.txt`: quedan 11 archivos; `deskops list tasks` vacío; `deskops message list` sin
  abiertos; `deskops doctor` healthy.

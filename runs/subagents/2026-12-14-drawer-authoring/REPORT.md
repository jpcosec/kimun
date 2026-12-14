# Cuatro entradas del drawer ya estaban implementadas en `a93f0855`

Corte del 2026-12-14. El commit `a93f0855` (2026-12-03) implementó y probó las primitivas que
pedían estas cuatro entradas del drawer, y los propios namespaces las citan:

- `editor-estructural…`: `author-structural-edit!` (`:move :wrap :unwrap :extract` de bloques,
  con `:expected-hash`/`:base` y hook antes-de-escribir; `authoring_structural_test`).
- `propagar-ediciones…`: `propagation-plan` y `correction-form` (`lib/declare/propagate.cljc`,
  propuestas `:proposed` sin mutar historia).
- `editar-diagramas…`: `diagram-amend-form` append-only (`:retract :redirect :retype :rename`,
  con `:replaces`/`:retracts` y `:reason`; `lib/declare/amend.cljc`).
- `documentos-reversibles…`: `writeback-plan` de bloques generados editados, con ida y vuelta
  (`lib/declare/generate.cljc`).

Se ejecutó su prueba (4 pruebas, 43 aserciones, 0 fallos) y se quitaron las cuatro entradas con
`deskops drawer remove --reason --ref a93f0855`.

## Validación

- `directed.txt`: `kimun.lib.declare.authoring-structural-test` verde.
- `after.txt`: quedan 7 entradas en el drawer (todas bloqueadas o parciales); `deskops list
  tasks` vacío; `deskops doctor` healthy.

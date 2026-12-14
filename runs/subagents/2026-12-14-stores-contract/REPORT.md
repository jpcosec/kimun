# Las filas del store y el contrato del latido en `06` eran de la versión vieja

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md §3 stores` describía `health` como
`{:status :summary :findings :actions :next :scope}`, `sense` con `:tracked :valid :signals
:counts :summary :scope`, `changed` con `:changed :marks :summary` y `seen` con `:commit` sin
`--set`; y el contrato de `stores heartbeat` hablaba de un store abierto en cada latido,
`kimun.surface.signals`, `sequence`/`:store`/`:revision`/`:observation`, cancelación y `fatal`.
Nada de eso es lo que hace el código hoy (`face/cli/commands/stores.cljc`).

Se actualizaron las cinco filas y la sección «El latido» con lo verificado ejecutando cada
comando en un proyecto git temporal: `health` → `{:verdict :status :moved :loose :missing}`;
`sense` → `{:mode :observed-at :certainty :consequences :changed}`; `changed` →
`{:since :head :dirty :files}` (+`:pointer`); `seen` → `{:head :behind}` / con `--set`
`{:commit :head :behind}`; `heartbeat` corre un detector residente en memoria y emite
`started`/`beat`/`error`/`stopped` con `event`, `data` = `stores sense`, `detector
{mode ticks events actions}` y termina con `reason "completed"`.

## Validación

- `check_stores_contract.py` + `diff.txt`: ejecuta los seis comandos en un proyecto temporal y
  compara las claves exactas de cada `:data` y de los eventos NDJSON con lo que dice `06`; 0
  fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

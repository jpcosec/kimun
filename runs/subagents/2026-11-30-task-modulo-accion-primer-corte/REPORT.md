# task-modulo-accion-del-kernel-primer-corte-con-hooks

Ejecutor: subagente en el worktree `kimun-kernel2`, rama `feat/kernel-fuera`, commit `fd0088ac`.
Lo guarda el coordinador a partir del reporte final del ejecutor. La definición que sigue el
corte es la del spec de sldb (`abiertos/hooks.md`, sección «Definición»).

## Qué existe

**`def-hook` en `kimun/*.clj`:**
`(def-hook nombre "doc" {:on #{:manual :before-write} :when <Datalog> :effect :calculate|:reject :scope :calculate|:write-inside :run (fn [ctx] …)})`.
- Va por el mismo camino que `def-plugin`: op `:def-hook` en `kernel.graph.db` y validación en
  `check-hook-spec`.
- El autor sale de la metadata de la forma.
- Datalevin guarda `:hook/name` y `:hook/spec-edn`.
- Lo entienden la sesión y el lector de declaraciones, así que un hook mal escrito en
  `kimun/*.clj` se rechaza al guardar el archivo.

**`kimun.kernel.action.hooks`:**
- `select` elige los hooks que corresponden a un evento.
- `run!` evalúa la condición con Datalog: sin `:when`, el hook corre siempre; con `:when` vacío,
  no corre.
- `run!` ejecuta el código del hook por el puerto `kimun.kernel.ports.exec/Executor`. La
  implementación es `ops.sdk/session-executor`, y el kernel no requiere sci.
- Lo calculado entra con `:how :calculated` y `:by "hook <nombre> (declared by …)"`.
- Las cuatro compuertas: condición, autor, alcance (`action/out-of-scope`) y origen.
- `guard-write!` corre los hooks de antes de escribir, en orden de nombre. Si uno rechaza, la
  escritura falla con `action/rejected`.

**Enganche antes de escribir.** Está en `authoring/save-document!`, que gana `:guard`, dentro del
mismo `:before-write`, después de la comprobación de declaraciones. Lo usan `write-file!`,
`save-blocks!`, `declare-add!` (y por él `reanchor!`) y `generate!`. Sin hooks declarados, todo se
comporta igual que antes.

**Operaciones del SDK:**
- `(hooks)` lista los hooks.
- `(run-hook nombre [sujeto])` dispara uno a mano. Lo calculado entra solo a la sesión viva, nunca
  a `kimun/*.clj`, y no se permite en `--read-only`.
- No se agregó herramienta MCP, ruta HTTP ni endpoint del bridge.

**check_rings.** `action` puede requerir `ports`, `graph`, `query`, `support` y `anchoring`.
Ningún otro módulo del kernel puede requerir `action`. `pending-crossings` no cambió.

## Notas

- La respuesta de un rechazo trae también `:status :rejected`.
- Si un hook `:reject` devuelve `nil` o `{}`, la escritura pasa.
- `:when` se evalúa sin enlazar el sujeto a la consulta. Queda pendiente para el disparo por
  cambio de ancla.
- `def-hook` no está en la ayuda del REPL puro.

**Queda fuera de este corte:**
- el disparo por cambio de ancla o de estado;
- los efectos observar y proponer;
- los comandos externos.

## Validación

La corrida del ejecutor está en `full-suite.txt` y la del coordinador en `coordinator-suite.txt`.

| Comprobación | Resultado |
|---|---|
| `bb test` | 1243 tests, 0 fallas (9 nuevos) |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| `declare anchors` | 0 rotas |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |

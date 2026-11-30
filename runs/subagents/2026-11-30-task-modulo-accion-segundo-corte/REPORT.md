# task-modulo-accion-segundo-corte-disparo-por-cambio-de-ancla-observar-y-proponer

Ejecutor: subagente en el worktree `kimun-accion2`, rama `feat/accion-2`, commit `898e114e`. El
coordinador escribió este REPORT a partir del reporte final del ejecutor. El corte sigue el spec
de hooks de sldb (`abiertos/hooks.md`, «Definición»).

## Qué existe ahora

**`(react)`.** Calcula la certeza igual que `(certainty)` y después corre `hooks/on-support`:
- cada hook `:anchor-changed` corre una vez por nodo movido o suelto;
- los nodos van en orden de referencia y los hooks en orden de nombre;
- el resultado es `{:certainty … :hooks […]}`.

`(certainty)` no cambió y no dispara nada, porque preguntar no cambia el grafo (principio 8).

**`:observe`.**
- La respuesta es `{:observed [{:r :a :value}]}`.
- Cada valor queda como proposición `:observed`.
- Si el valor es un ancla `(at …)`, lleva `:fingerprint`. La huella es la misma que calcula
  Anclaje: la pasa el SDK y el kernel no lee archivos.
- Un ancla que no resuelve da `action/bad-result`.

**`:propose`.**
- La respuesta es `{:propositions […] :why s}`, y `:why` es obligatorio.
- Lo propuesto queda `:proposed`. Es la primera vez que algo produce ese valor (principio 6).
- El id es el mismo que asigna `transact`, mediante `db/proposition-id` nuevo.
- `:why` y `:fingerprint` quedan en la proposición, fuera de su id (`db/proposition-notes`).

**Propuestas:**

| Operación | Qué hace |
|---|---|
| `(proposals)` | Lista las `:proposed` que ningún hecho `action/accepted` ni `action/dismissed` cerró. |
| `(accept-proposal id)` | Declara la proposición en el archivo del hook, por `declare-add!`. Lleva autor, fecha y motivo «accepted proposal <id>», y pasa por el guardia antes de escribir. Además deja el hecho calculado `(action/accepted prop:<id> autor)`. |
| `(dismiss-proposal id motivo)` | Deja el hecho calculado `(action/dismissed prop:<id> motivo)`. No borra nada (principio 7). |

**`:when` con el sujeto.** Si la consulta declara `?subject` en `:in`, recibe el sujeto del
evento.

**Alcance.** Un hook `:observe` o `:propose` con `:scope :write-inside` da `action/out-of-scope`,
al declararlo y al correrlo.

## Notas

- **Propuestas pendientes al aceptar.** Aceptar recarga la sesión a través de `declare-add!`.
  Para no perder las otras propuestas pendientes, que viven solo en la sesión, `accept-proposal`
  las vuelve a poner. Persistir las propuestas pendientes queda para otra tarea, según la
  decisión (a) de la tarea.
- **Requires.** `action` ahora requiere `kimun.kernel.ports.default` como host para los ids. Está
  permitido, y `pending-crossings` no cambió.
- **Fuera de este corte:**
  - el disparo por cambio de estado de un nodo;
  - los comandos externos;
  - Jev;
  - cualquier endpoint web o MCP.

## Validación

| Comprobación | Resultado |
|---|---|
| `bb test` | 1248 tests, 0 fallas (5 nuevos) |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| `declare anchors` | 0 rotas |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |

La corrida del ejecutor está en `full-suite.txt` y la del coordinador en `coordinator-suite.txt`.

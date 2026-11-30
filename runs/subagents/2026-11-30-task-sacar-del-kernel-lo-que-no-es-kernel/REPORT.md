# task-sacar-del-kernel-lo-que-no-es-kernel

Ejecutor: subagente (Sonnet) en el worktree `kimun-kernel2`, rama `feat/kernel-fuera`, commit
`4ccbce7b`, con una corrección pedida por el coordinador. Lo guarda el coordinador a partir de los
dos reportes del ejecutor.

## Movimientos (git mv, src y pruebas)

| Antes | Después |
|---|---|
| `kimun.kernel.base.envelope` | `kimun.ops.envelope` |
| `kimun.kernel.ports.author` | `kimun.ops.author` |
| `kimun.kernel.query.views` | `kimun.lib.views.views` |
| `kimun.kernel.query.traversal` | `kimun.lib.views.traversal` |
| `kimun.kernel.query.model` | `kimun.lib.views.model` |
| `kimun.kernel.query.graph` | `kimun.lib.views.graph` |

`kimun.kernel.query` queda solo con `datalog`.

`node-id` pasó a `kimun.kernel.base.ref`, construido sobre `endpoint-ref`. Lo usan:
- `kernel.support.support`, que ya no requiere Consulta;
- `ops.sdk`;
- `lib.views.graph`.

## Corrección del coordinador

La tarea decía `envelope` → `face`. El ejecutor lo hizo así, pero `ops.plugins` construye
envelopes, y `ops` no puede requerir `face`. Para cumplir la regla inyectó los constructores por
`ctx`.

El coordinador decidió otra cosa: el envelope es la forma del resultado que produce `ops` y que
las caras muestran, así que va en `ops` (`kimun.ops.envelope`). Las caras pueden requerir `ops`.
La inyección por `ctx` se revirtió entera, y `ops.plugins` quedó como antes salvo la línea del
require.

## check_rings

Se agregó el módulo `lib.views`, con `clojure.` como única dependencia externa. `pending-crossings`
sigue con su única entrada (`base.canon` → `ports.core`).

## Validación

La corrida del ejecutor está en `full-suite.txt` y la del coordinador en `coordinator-suite.txt`.

| Comprobación | Resultado |
|---|---|
| `bb test` | 1228 tests, 0 fallas |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| `declare anchors` | 5 resueltas, 0 rotas |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |

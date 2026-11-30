# task-politica-de-aportes-de-modelos-y-propuestas-persistidas

Ejecutor: subagente en el worktree `kimun-sem`, rama `feat/sem`, commit `bf36f88e`. El coordinador
escribió este REPORT a partir del reporte final del ejecutor. La tarea aplica el principio 1 del
dueño (2026-12-01): los modelos son actores, se automatiza lo más posible y el sistema aprende de
las correcciones.

## Qué existe

**Política.**
- Los hooks tienen un disparo nuevo, `:contribution`, y un efecto nuevo, `:decide`.
- Un hook `:decide` responde `{:decision :accept|:propose|:discard :reason}`.
- Si no hay política, o si su `:when` no responde o falla, la decisión es `:propose`.
- Dos hooks `:decide` son un error (`action/ambiguous-policy`), y ese error salta al cargar la
  sesión.

**Aportes.**
- Viven en `kimun.kernel.action.contributions`, que son funciones puras.
- Cada aporte trae autor con versión, `:why` y una `:probability` opcional.
- Una relación no declarada se rechaza.

**Propuestas guardadas.**
- Todo queda en `kimun/contributions.edn`: un evento por línea, con las claves ordenadas.
- Se escribe con el guardia de antes de escribir, de modo que valen los hooks y el modo de solo
  lectura.
- `(proposals)` lee ese archivo, así que las propuestas pendientes sobreviven a `reload!`.

**Operaciones del SDK:**
- `contribute!` declara lo aceptado en `kimun/contributions.clj`, con autor, motivo y probabilidad.
- `replace-proposal`.
- `contribution-log`, también filtrado por modelo.
- `ask-contributor!`.

**Puerto.**
- `kimun.kernel.ports.contributor` define el contrato de un contribuyente.
- `kimun.ops.contrib/stub-contributor` lee los aportes de un archivo `.edn`.
- No hay llamadas de red ni credenciales.

## Decisiones del ejecutor, aceptadas por el coordinador

- Un hook `:propose` que se vuelve a disparar no repite su propuesta mientras siga pendiente. Si
  la repitiera, cada `(react)` la duplicaría. Los aportes de modelos sí se registran siempre.
- Con el log dañado, la sesión carga igual, pero las operaciones que lo leen o lo escriben fallan
  con `action/bad-log` en vez de devolver vacío. Así no se escribe encima de datos rotos.
- La probabilidad queda en la metadata de la declaración aceptada, pero no se vuelve a leer como
  campo de la proposición. Es deuda menor.

## Validación

| Comprobación | Resultado |
|---|---|
| `bb test` | 1270 tests, 0 fallas (9 nuevos) |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| `declare anchors` | 0 rotas |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |
| búsqueda de código de red | limpia |

La corrida del ejecutor y `umbrales-y-reload.txt` están en este directorio. La corrida del
coordinador está en `coordinator-suite.txt`.

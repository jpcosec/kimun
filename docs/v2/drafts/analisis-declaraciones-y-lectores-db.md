---
estado: borrador
posee: cómo quedó el evaluador único de declaraciones, y quién lee `(:db @state)` en `session`
fuentes: [components/declaration, components/session, components/graph, components/project-session, docs/v2/drafts/diseno-database-datomic.md]
al: 2026-12-25
---

# Un solo evaluador de declaraciones, y los lectores de `(:db @state)`

No es autoridad. La tabla de lectores se hizo sobre `d90a9b24` y sus líneas son de ese commit. Prepara los cortes 4 y 5
de `diseno-database-datomic.md`. Marcas: **[L]** leído en el código, **[C]** comprobado corriendo un
script temporal en la JVM, **[S]** supuesto. Rutas cortas: `decl` =
`components/declaration/src/kimun/declaration/core.cljc`, `sess` =
`components/session/src/kimun/session/session.cljc`, `graph` = `components/graph/src/kimun/graph/db.cljc`.

## Un solo evaluador

`kimun.declaration` evalúa los archivos y `session` aplica el resultado: `load-sources!` y `ensure-vocab!`
leen con `declaration/read-sources`, dicen sus `ops` con `graph/transact` y guardan las funciones de
comandos y hooks. Un archivo sin funciones propias sale del caché de evaluación, así que abrir un proyecto
no lo evalúa otra vez. `kimun.project-session.applied-test` comprueba que lo leído llega entero a la base.

Con `--no-reading` un archivo que usa `def-relation` se rechaza, como ya pasaba en la apertura normal: en un
archivo se escribe `relation`.

`eval!` evalúa en un contexto de `declaration/interactive`, con los mismos macros: cada forma da una op que
`session` aplica al momento, y devuelve lo que la base guardó. Sus relaciones no llevan contexto y también se
escriben `def-relation`. Lo que declara un handler o un hook cuando corre entra por el mismo camino.

## Decidido por el dueño, 2026-12-25

- **Una declaración no consulta la base mientras se carga:** `q` y las demás dan error durante la carga y
  funcionan dentro de handlers, hooks, recetas y lecturas. El resultado no depende del orden de los archivos.
- **Cambia lo que ve un proyecto existente:** lo que declara una función auxiliar importada aparece en el
  archivo que la llama; las definiciones heredan `:how` y `:by` del `ns`; y `session` pasa a rechazar un
  contexto reservado, una ruta de `generated` fuera del proyecto y una `:reason` en blanco.

## Quién lee `(:db @state)` en `session`

65 apariciones de `(:db ` en `sess`, 73 lecturas contando las desestructuradas [C]. Por tarea:

| Tarea | Dónde (líneas) | Qué lee | Pasa a |
|---|---|---|---|
| **A. Consultas del usuario** | `query-fns` 745-771; `q`, `d-q`, `d-pull` 625-641 | todo, por `graph` y `scxml` | `q`/`pull` sobre `(db conn)` |
| **B. Resolver nombres** | `session-resolve-opts` 124, llamada en 403-574; `q-dispatch` 632 | `:relations` y `:types`; en 124, solo si no hay scope activo | nada en 124: el scope lo trae `declaration`; 632 pasa con A |
| **C. Devolver lo recién escrito** | `assert-fn` 270-274, `type-of-fn` 321, `last-prop-of` 195 | largo y último de `:propositions` | nada: el id se calcula antes (`graph/proposition-id`) |
| **D. Aplicar ops y sincronizar** | `transact-one!` 184, `delta-sync-opts` 163, `transact!` 1678, `d-transact` 663 | base antes y después | `publish!`; `delta-sync-opts` desaparece |
| **E. Armar la carga** | `populate-state!` 870-875, `hydrate-closures!` 913, `eval-entries-into!` 1344-1568, `ensure-vocab!` 1655-1667 | `:contexts`, `:relations`, `:types`, proposiciones del contexto | resultado de `read-project`; la jerarquía calculada (870) sobre `with-ops` |
| **F. Validar antes de confirmar** | `load-sources!` 1613-1639 | `:hooks`, `:projections` | las mismas funciones sobre `with-ops` |
| **G. Entregar la base entera** | `snapshot` 1007, `box-db` 1726, `eval!` 1055, `dispatch!` 1710, resúmenes 1628 y 1644 | la base como valor | `(db conn)` |

**El trabajo grande está en G, no en `session`**: `snapshot` y `box-db` entregan el mapa a otros 19
componentes [C: `rg` de las dos llamadas en `src`], casi siempre como `current-db` en su `sdk.cljc`. El corte 5 debe contar esos lectores
además de los de este archivo.

### Orden para pasarlos a consultas

1. **B y C** se van solos con el evaluador único, sin tocar Datomic.
2. **E y F** quedan sobre `read-project` y `with-ops` (cortes 2 y 4).
3. **D** pasa a `publish!` (corte 4).
4. **A**, empezando por los listados simples (`types`, `plugins`, `commands`, `relations`, `views`,
   `projections`, `summary`), después `about`, `about-path`, `terms` y `typed`, y al final `scxml-*`.
5. **G**, un componente por tarea; `:propositions` se borra cuando no quede ninguno.

## Qué no miré

Los paquetes de `kimun/packages` más allá de la búsqueda de consultas, proyectos externos, el camino
tibio de Datalevin, y el costo con muchas más declaraciones que las 461 de este repo.

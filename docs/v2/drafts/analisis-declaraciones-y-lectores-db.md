---
estado: borrador
posee: qué repiten `declaration` y `session` al evaluar declaraciones, y quién lee `(:db @state)` en `session`
fuentes: [components/declaration, components/session, components/graph, components/project-session, docs/v2/drafts/diseno-database-datomic.md]
al: 2026-12-24
---

# Un solo evaluador de declaraciones, y los lectores de `(:db @state)`

Análisis de solo lectura sobre `d90a9b24`; no cambia código y no es autoridad. Prepara los cortes 4 y 5
de `diseno-database-datomic.md`. Marcas: **[L]** leído en el código, **[C]** comprobado corriendo un
script temporal en la JVM, **[S]** supuesto. Rutas cortas: `decl` =
`components/declaration/src/kimun/declaration/core.cljc`, `sess` =
`components/session/src/kimun/session/session.cljc`, `graph` = `components/graph/src/kimun/graph/db.cljc`.

## Respuesta corta

- **Sí, es el mismo lenguaje implementado dos veces**, y al abrir un proyecto cada archivo se evalúa
  con las dos: primero `declaration` (para obtener los `reading` y las recetas) y después `session`
  (para llenar la base) [L: `project_session/core.cljc`, `reading-assert-ops` y `open-project-session`].
- **Sobre este repo dan lo mismo**: 7 archivos, 461 proposiciones, 0 de diferencia en id, posición,
  `:how`, `:by`, notas y `:also-at`. En las definiciones difiere el `:by` de las dos proyecciones
  (tabla de abajo) [C].
- **Puede quedar en un solo lugar**: `declaration` evalúa y `session` aplica el resultado. No hay ciclo:
  `declaration` no llega a `session` por ninguna dependencia [C, sobre los `require` de `src`].
- **Lo que obliga a pensar es una cosa:** qué ve una declaración que consulta la base mientras se carga.
  Hoy cada lado responde distinto, y el mismo archivo da proposiciones distintas [C].
- Hay un **tercer evaluador**, `session/repl.cljc`: en producción solo se usa su `help-entries`;
  `eval-form` y `eval-forms` los llaman solo tests (`views`, `notation` y el suyo) [L].

## Qué es igual

| Pieza | `decl` | `sess` |
|---|---|---|
| nombre a string | `ext-name` 471 | `name-str` 89 |
| argumento a nodo | `node-of` 133 | `node-of` 105 |
| opciones de resolución | `resolve-opts` 264 | `session-resolve-opts` 124 |
| `plugin/comando` | `split-cmd-name` 675 | `split-cmd` 149 |
| autor y nota de la forma | `form-by` 155, `form-note` 164 | `form-by` 220, `form-note` 206 |
| macros `expand-*` | 274-296, 504-837 | dentro de `session-impl-fns`, 399-623 |
| registrar cada forma | `define!`, `emit!`, `def-*!`, `node-shape!` | `*-fn` de `session-impl-fns`, 264-500 |
| fuente de los macros | `vocab-macros-src` 789 | `vocab-macros-src` 774 |
| cabecera `ns` | `ns-info` 998, `scan` 1055 | `parse-ns-header` 1062 |
| relaciones de un `vocab.*` | `scan-vocab-relations` 1364 | `scan-vocab-rel-forms` 1122 |
| cierre y orden de fuentes | `resolve-all-entries` 1381, `order-user` 1422 | `resolve-vocab-closure` 1151, `resolve-source-entries` 1180, `topo-order` 1204 |
| preludios de imports y `canon` | `prelude` 1084, `canon-prelude` 1130 | `imported-rel-prelude` 1227, `canon-rel-prelude` 1142 |
| evaluar un archivo | `evaluate-file` 1140 | cuerpo de `eval-entries-into!` 1336 |

El armado del scope, los alias implícitos, los prefijos ambiguos y el `isa` incorporado siguen los mismos
pasos en `evaluate-file` y `eval-entries-into!` [L]. Lo compartido de verdad ya vive en `name-resolution`
(`gate`, `resolve`) y en `graph` (`types`, `shape-form`, `literal`).

Además `declaration` repite validaciones que `graph` hace al transactar: R/A/B (`check-rab!` 195 contra
`check-assert-rab!` en `graph` 177), relación redefinida, y specs de tipo, plugin y comando [L].

## Qué difiere de verdad

| Caso | `declaration` | `session` | |
|---|---|---|---|
| consulta durante la carga (`q`, `d-q`, `about`) | respuestas vacías o fijas | la base en curso | [C]: con `d-q` o `about` en un `when`, `session` agrega una proposición que `declaration` no ve |
| proposición que emite una función auxiliar de otro archivo | **se pierde sin aviso** | queda en el contexto que la usa, con el archivo del uso y la línea de la definición | [C] |
| nombre sin comillas en una consulta, `(q {:r dep})`, y reglas de `d-q` | las acepta desde 2026-12-24; antes rechazaba el archivo | las acepta | [C] |
| `(relations)` durante la carga | claves locales (`dep`) | claves con contexto (`p/dep`) | [C]: el mismo `when` da una proposición solo en `declaration` |
| `:how` y `:by` del `ns` en tipos, plugins, comandos, vistas, proyecciones y hooks | los ignora: `:declared` y el autor de la forma | los hereda | [C] en tipos, vistas y proyecciones; [L] en el resto |
| `^{:reason ""}` | error | la acepta | [C] |
| proposición repetida con `:reason` | la pierde | la guarda en `:also-at` | [C] |
| `(generated "../x" …)` | error | la acepta | [C] |
| `(ns user)` y otros nombres reservados | error | lo acepta | [C] |
| segundo `ns` en un archivo | `declare/no-context` | falla con otro error | [C] |
| errores | `:declare/*` con archivo y línea | `:session/*`, `:db/*`, `:action/*`, a menudo sin línea | [C] |
| tiempo máximo por archivo | `run-limited` | no tiene | [L] |
| `reading`, recetas de `generated` | las registra | las ignora | [L] |
| `:run` de un hook | la descarta (`def-hook!` 639) | la guarda en `:hook-fns` | [L] |
| consultas dentro de un handler, después de cargar | respuestas vacías | la base viva (`eval-active?`) | [L] |
| archivos rotos con `:tolerant?` | `read-project-tolerant` | revierte el estado del archivo | [L] |

En un proyecto abierto lo que `declaration` rechaza no llega a `session`, porque va primero. Con
`--no-reading`, `eval` y las aperturas directas de `session/open` esa barrera no está [L].

`:probability` se acepta en `sess` 206, pero `graph` no la guarda (`proposition-notes`, 155): el valor se
pierde sin aviso [C].

El test `kimun.project-session.parity-test` fija la tabla. Ningún test nombra
`:session/arity`, `:session/invalid-arg`, `:session/bad-node`, `:session/source-error` ni
`:session/syntax` [C: `rg` sobre `*_test.cljc`]: pasar a los errores `:declare/*` no rompe tests conocidos.

## Propuesta: `declaration` evalúa, `session` aplica

1. **`evaluate-file` devuelve también lo que hoy pierde**: las `:run` de los hooks (como ya hace con
   `command-handlers`, en metadata) y la `:reason` de las repetidas; y sus definiciones heredan `:how` y `:by` del `ns`. Lo que emite una
   función auxiliar importada va al archivo que la llama, con la línea de la llamada.
2. **Las funciones de consulta se pasan a `make-ctx`** en vez de los valores fijos de `decl` 845-884.
   `session` pasa las suyas; con eso los handlers y hooks siguen viendo la base viva.
3. **`results->ops`**: los resultados de `read-project` se convierten en las ops que `graph/transact` ya
   recibe. `session/load-sources!` queda en leer, convertir, transactar y guardar funciones.
4. **La sesión interactiva (`eval!`) usa los mismos macros** con otro destino: cada forma produce una op y
   se aplica al momento. Sus nombres no llevan contexto (`qualify-rel?` falso): es un parámetro, no otra copia.

Se borra en `sess`: `session-impl-fns` salvo consultas y `d-transact!`, de `parse-ns-header` a
`imported-rel-prelude` (1062-1235) y el cuerpo de evaluación de `eval-entries-into!`; y
`session/repl.cljc` salvo `help-entries`, pasando sus tests a `session/open`. Son del orden de 900 líneas
[S: por rangos, sin haberlo hecho]. Abrir un proyecto deja de evaluar cada archivo dos veces: la segunda
pasada costó 0,2-0,6 s de 0,9-2,4 s en este repo [C, dos corridas en un proceso].

**Sirve al corte 4**: si toda escritura de declaraciones sale como ops de un solo lugar, `publish!`
reemplaza un `transact` y no las 12 llamadas a `transact-one!` [C].

### Orden, un commit cada uno

1. Test de paridad: el mismo texto por las dos vías, con los casos de la tabla. Fija el punto de partida.
2. `evaluate-file` conserva `:run` y `:reason`; las consultas entran por parámetro.
3. `load-sources!` y `ensure-vocab!` pasan a `read-project` + ops. Ojo con el caché de vocabularios
   (`load-or-build-vocab-snapshot!`, 1316) y con `:tolerant?`: es el paso de más riesgo.
4. `eval!` usa los macros de `declaration`.
5. Se borra el evaluador de `repl.cljc`.

### Por decidir

**¿Una declaración puede consultar la base mientras se carga?** Recomiendo que no: que `q` y las demás
den error durante la carga y funcionen dentro de handlers, hooks y recetas. El resultado deja de depender
del orden de los archivos, y las consultas en la carga tampoco encajan con `publish!`, que escribe todo en
una transacción. No encontré ninguna declaración de `kimun/` que lo haga [C, por texto]; proyectos de
afuera no los miré.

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

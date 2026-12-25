---
estado: vigente
posee: reglas de código, docstrings y tests
fuentes: [scripts/check_code.clj]
al: 2026-12-25
---

# SLDB v2 — Estándares mínimos de código

> Reglas que `bb lint` hace cumplir antes de cada `bb test`. Lo que no se puede
> comprobar mecánicamente se lista como norma de revisión. Autoridad: por debajo de
> `01`, `14` y `02` (orden de `docs/v2/README.md`), por encima de cualquier atom de práctica.

## 1. Dependencias y estado

Cómo se dividen los bricks y quién puede usar a quién es de Polylith (`19-polylith.md`) y lo
comprueba `poly check`: un brick usa a un componente solo por su interface, y sin ciclos. No hay capas
ni anillos entre bricks. `bb lint` (`scripts/check_code.clj`) agrega:

- Un brick declara en su `deps.edn` toda librería que su `src` requiere.
- Los bricks puros (`pure-bricks` en el script) no tienen `def` global mutable
  (`atom`/`ref`/`agent`/`volatile!`) ni `#?`, salvo `base.err`. Lo que necesitan de la plataforma
  (hash, normalización de texto, ids, reloj, ficheros) lo reciben como argumento (`host`), un
  protocolo de `kimun.host.core`.
- `requiring-resolve` solo en los namespaces de `requiring-resolve-allowlist`.
- Un símbolo citado `'kimun.<otro brick>…` en `src` nombra una interface (`kimun.<brick>.interface…`):
  `poly check` no ve ese uso. Los namespaces que inyecta un intérprete (`interpreter-namespaces`) no son
  bricks.
- Un `kimun.…` citado entre backticks en un docstring o comentario de `src` existe: es un namespace
  del repo, o un namespace y un var suyo.
- La sincronización incremental tiene un dueño (`sync-owner`).
- Ningún brick pasa de `brick-loc-limit` líneas.

Decisiones que siguen valiendo sobre bricks concretos:

- **Acción no evalúa código** (2026-11-30): `kimun.action.hooks` evalúa la condición
  `:when` de un hook con la función de consulta que recibe (`:query-fn`), corre su código por el puerto
  `kimun.action.executor/Executor` que recibe como argumento (`run!` con `{:execute …}`) y
  devuelve lo que produce con su origen (`:how :calculated`, `:observed` o `:proposed`, `:by
  "hook <nombre> (declared by <autor>)"`). La implementación que corre el `:run` en el sci
  aislado de las declaraciones vive en `kimun.project-writer.guarded/session-executor`; `action` no
  requiere `sci`. Tampoco lee archivos: la huella de lo que observa un hook `:observe` la da la
  función `:fingerprint` que recibe `run!` (el hash de `kimun.anchoring.declared/states`).
- **`kimun.semantic-engine` habla con los motores semánticos por un puerto** (2026-12-01):
  `kimun.semantic-engine.engine/SemanticEngine` y su implementación `kimun.semantic-engine.process`, que
  arranca una vez por proceso bb el adaptador Python de `adapters/semantic/` (stdio, una
  línea JSON por petición; nada escucha en un puerto) y guarda su estado en un átomo de la
  librería. De fuera usa `clojure.*`, `babashka.*` y `cheshire.*`.
- **Árboles y Anclaje no conocen ningún lenguaje** (2026-11-30): `kimun.language-contract.core`
  define el contrato (un mapa `:id :accepts? :locator :parts :find`, `:states` y
  `:unsupported` opcionales) y `kimun.anchoring.declared` ancla con los `:languages`
  que recibe. Markdown y Clojure son librerías (`kimun.markdown.anchors/language`,
  `kimun.clojure.interface/language`) y quien llama pasa `kimun.languages/default`.
  Agregar un lenguaje no los toca.
- **Un puerto por capacidad** (`Hasher`, `TextNormalizer`, `IdMinter`, `TextSegmenter` y
  `LazyMaps` en `kimun.host.core`); `kimun.host.interface` expone la implementación
  estándar del host Babashka/JVM.

## 2. Compartimentación

- Un namespace = una responsabilidad nombrable en una frase (la primera línea del
  docstring del `ns`). Si hace falta un "y", son dos namespaces.
- Tamaño orientativo: ≤ 300 líneas por namespace; ≤ 40 líneas por función.
- Los bricks puros exponen funciones sobre **valores**: reciben el store/árbol/nodo y devuelven
  uno nuevo. Las únicas funciones con efectos viven en los bricks de integración (`git`, `tree-sitter`, `database`…) y terminan en `!`.
- Los errores son `ex-info` con `:type` namespaced (`:canon/invalid-value`,
  `:node/invalid`, `:edge/invalid`, `:tree/invalid`, `:plan/rejected`, `:plan/conflict`,
  `:store/error`, `:store/stale`, `:graph/bad-literal`) y datos suficientes para reproducir el fallo. Nunca
  `throw` de strings ni excepciones de plataforma desde un brick puro.

## 3. Docstrings

- Todo `ns`, `defn`, `defmacro`, `defprotocol` (y cada método), `def` público y
  `defrecord` público lleva docstring. `defn-` puede omitirla si el nombre basta.
- El docstring dice **qué** garantiza y cita la sección de `docs/v2/02` que implementa
  (`"(§3.1)"`), no cómo está escrito.
- `bb lint` falla si un var público de cualquier componente o base no tiene docstring
  (`scripts/check_code.clj` recorre todos los namespaces).

## 4. Nombres y forma

- Kebab-case; predicados terminan en `?`; efectos en `!`; conversiones `a->b`.
- Datos antes que macros; `defrecord` solo para implementar protocolos.
- Nada de `declare` cruzado entre namespaces; los ciclos se resuelven con puertos.
- Entre los bricks puros, reader conditionals solo en `base.err`; `#?(:clj …)` sin rama `:cljs` es una deuda
  registrada en el drawer de paridad Node, no un permiso.

## 5. Tests

- Un archivo `*_test.cljc` por namespace, con el mismo nombre; un namespace puede tener
  un segundo archivo de tests cuando el primero se acerca al límite razonable.
- Para cada promesa normativa de `docs/v2/02` (regla, fila de tabla, invariante) existe
  un test que **fallaría si la promesa se rompiera**; la tabla
  `docs/v2/tests/promises.md` lo registra. Un test que compara la función consigo misma
  no cuenta.
- Tres capas por hito: fixture dorado congelado (`test/fixtures/*.edn`), propiedades
  test.check con generadores compartidos en `components/kernel/test/kimun/kernel/test_util.cljc` y casos
  negativos (cada `reject`/`fail` del código tiene al menos un test que lo dispara).
- Los fixtures se generan **una vez** con la implementación, se revisan a mano y se
  congelan; regenerarlos exige una nota en el propio fichero con el motivo (norma de
  revisión, no comprobada por `bb lint`).
- Cada corrida de cierre queda en `runs/subagents/<run>/validation.log`.
- **Datos sintéticos, nunca archivos de trabajo** (JP, 2026-12-07). Ningún test ni
  comparación lee el desk, el `.sldb/` o los documentos de un proyecto real (deskops, IR,
  graph_ui, kimun mismo). Portar una librería (su código: modelos, reglas, transiciones,
  CLI) no es portar sus archivos de trabajo. La prueba construye en un directorio temporal
  un corpus sintético **útil**: los modelos reales de la librería, con documentos generados
  que cubren cada clase, cada relación y los casos borde (referencia rota, campo opcional
  ausente, documento fuera de perfil). Es la misma regla que el principio 1 de
  `sldb/docs/spec/mecanismos/disciplina-de-tests.md`.
- Un test no deja nada fuera de su directorio temporal: las bases usan `:mem`; las de
  reapertura viven en ese directorio y se borran con él.

## 6. Aplicación

- `bb lint` (módulos + docstrings) corre antes de `bb test`; ambos deben estar en
  verde para cerrar una task, igual que la suite completa en la JVM (`scripts/test_jvm.sh`; `bb test`
  solo cubre el cliente y los scripts, `19`).
- Las revisiones de código citan este documento; una desviación se registra como nota
  en `desk/inbox/`, nunca en un comentario.

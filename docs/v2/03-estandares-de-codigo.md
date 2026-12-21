---
estado: vigente
posee: reglas de dependencia entre capas, docstrings y tests
fuentes: [scripts/check_rings.clj, components/*/brick.edn]
al: 2026-12-21
---

# SLDB v2 — Estándares mínimos de código

> Reglas que `bb lint` hace cumplir antes de cada `bb test`. Lo que no se puede
> comprobar mecánicamente se lista como norma de revisión. Autoridad: por debajo de
> `01`, `14` y `02` (orden de `docs/v2/README.md`), por encima de cualquier atom de práctica.

## 1. Módulos y reglas de dependencia

Desde la conversión Polylith (`19-polylith.md`) ya no hay namespaces bajo
`src/`: cada módulo es un **componente** (`components/<nombre>/src/kimun/<nombre>/`)
del kernel, de `lib` u `ops`, y las caras son **bases** (`bases/cli`,
`bases/http`, `bases/mcp`). `scripts/check_rings.clj` lo hace cumplir sobre
`components/*/src` y `bases/*/src` (los prefijos antiguos
`kimun.kernel.<m>.*`/`kimun.lib.<m>.*`/`kimun.face.*` se siguen reconociendo
para namespaces sintéticos de `lint_test`):

```
componentes del kernel   kimun.base.* kimun.ports.* kimun.graph.* kimun.query.*
                         kimun.trees.* kimun.anchoring.* kimun.projection.*
                         kimun.support.* kimun.action.*        (antes kimun.kernel.<m>.*)
componentes lib          kimun.declare.* kimun.session.* kimun.models.* kimun.links.*
                         kimun.analysis.* kimun.notation.* kimun.typing.* kimun.views.*
                         kimun.markdown.* kimun.clojure.* kimun.code.* kimun.rdf.*
                         kimun.pkg.* kimun.scxml.* kimun.languages.* kimun.yaml.*
                         (antes kimun.lib.<nombre>.*)
componente ops           kimun.ops.*    ← lo que compone (`sdk`, `plugins`, `author`,
                         `envelope`, `pkg`, `detector`, `contrib`); los suyos que
                         coinciden en nombre con un componente lib viven dentro de ops
bases (face)             kimun.cli.* (base cli)  kimun.http.* (base http)
                         kimun.mcp.* (base mcp)
componentes face         kimun.errors.* kimun.out.* kimun.code-mode.*
                         (piezas compartidas de más de una base, tras su interfaz)
```

**La regla de la interfaz** (`19`): fuera de un componente solo se requieren
sus namespaces `kimun.<nombre>.interface.<sub>`; dentro de una base, los
propios. `poly check` (estructural, JVM) y `bb lint` (capas, Babashka) lo
hacen cumplir; una base no depende de otra base y ningún componente de una
base (la entrada `serve`/`mcp` vive en su base y `cli` la llama con `run`
inyectado).

Reglas (el lint resuelve cada namespace por su módulo; también vigilan los
`(requiring-resolve (quote …))`):

- Todo módulo del kernel puede requerir `base`. Además: `ports` no requiere otro módulo;
  `graph` requiere `ports`; `query` requiere `graph`; `trees` requiere `graph` y `ports`;
  `anchoring` requiere `trees`, `graph` y `ports`; `projection` requiere `trees`, `graph`,
  `anchoring` y `ports`; `support` requiere `graph`, `query` y `anchoring`; `action` requiere
  `ports`, `graph`, `query`, `support` y `anchoring` (Sostén se apoya en Anclaje), y ningún
  otro módulo del kernel requiere `action` (`lib`, `ops` y `face` sí pueden, como a todo el
  kernel). De fuera, `action` solo usa `clojure.*`.
- **Acción no evalúa código** (2026-11-30): `kimun.action.hooks` evalúa la condición
  `:when` de un hook con `kimun.query.datalog`, corre su código por el puerto
  `kimun.ports.exec/Executor` que recibe como argumento (`run!` con `{:execute …}`) y
  devuelve lo que produce con su origen (`:how :calculated`, `:observed` o `:proposed`, `:by
  "hook <nombre> (declared by <autor>)"`). La implementación que corre el `:run` en el sci
  aislado de las declaraciones vive en `ops` (`kimun.ops.sdk/session-executor`); el kernel nunca
  requiere `sci`. Tampoco lee archivos: la huella de lo que observa un hook `:observe` la da la
  función `:fingerprint` que recibe `run!` (en `ops`, el hash de `kimun.anchoring.declared/states`).
- Ningún módulo del kernel requiere `lib`, `ops` ni `face`.
- `lib` requiere el kernel y `lib` (solo aristas de `lib-deps`). `ops` requiere todo menos `face`. `face` (bases y sus componentes compartidos) requiere `ops`, `face` y el vocabulario de error del kernel; nada más arriba.
- Las bibliotecas externas (`clojure.*`, `babashka.*`, `sci.*`, `cheshire.*`, `clj-yaml.*`,
  `org.httpkit.*`) se permiten por módulo (`external-libs`), tan estrechas como el código
  las necesita.
- **`kimun.rdf` habla con los motores semánticos por un puerto** (2026-12-01):
  `kimun.rdf.engine/SemanticEngine` y su implementación `kimun.rdf.process`, que
  arranca una vez por proceso bb el adaptador Python de `adapters/semantic/` (stdio, una
  línea JSON por petición; nada escucha en un puerto) y guarda su estado en un átomo de la
  librería. De fuera usa `clojure.*`, `babashka.*` y `cheshire.*`.
- Ningún `def` global mutable (`atom`/`ref`/`agent`/`volatile!`) en el kernel, salvo en
  `ports`. Sin `#?` en el kernel, salvo en `ports` y `base.err`.
- **Árboles y Anclaje no conocen ningún lenguaje** (2026-11-30): `kimun.trees.language`
  define el contrato (un mapa `:id :accepts? :locator :parts :find`, `:states` y
  `:unsupported` opcionales) y `kimun.anchoring.declared` ancla con los `:languages`
  que recibe. Markdown y Clojure son librerías (`kimun.markdown.anchors/language`,
  `kimun.clojure.interface/language`) y quien llama pasa `kimun.languages/default`.
  Agregar un lenguaje no toca el kernel.
- **La deuda** se escribe en `pending-crossings` de `scripts/check_rings.clj`: namespace →
  requires que hoy violan una regla. Un cruce fuera del mapa falla, y también una entrada
  que ya no hace falta: el mapa solo puede achicarse. Hoy está vacío.
- Un namespace de un componente o base fuera de todo módulo falla.

- **El kernel no importa nada de fuera**: fuera de `ports`, ni `babashka.*`, ni `java.*` ni
  `js/*`. Lo que necesita de la plataforma (hash, normalización de texto, ids, reloj,
  ficheros) lo define como **puerto** (un `defprotocol`) en `kimun.ports.core` y lo
  recibe como argumento (`host`). Ningún `def` global mutable, ningún dynamic var para
  inyectar el host.
- **Un puerto por capacidad** (`Hasher`, `TextNormalizer`, `IdMinter`, `TextSegmenter` y
  `LazyMaps` en `ports.core`, más los de cada puerto en `ports/*`: git, treesitter, datalevin,
  seen, exec…); `kimun.ports.default` compone la implementación estándar del host
  Babashka/JVM. (El `Backend` del store viejo, `kimun.legacy.*`, se retiró el 2026-12-02,
  `05-estado.md`.)

## 2. Compartimentación

- Un namespace = una responsabilidad nombrable en una frase (la primera línea del
  docstring del `ns`). Si hace falta un "y", son dos namespaces.
- Tamaño orientativo: ≤ 300 líneas por namespace del kernel; ≤ 40 líneas por función.
- El kernel expone funciones sobre **valores**: reciben el store/árbol/nodo y devuelven
  uno nuevo. Las únicas funciones con efectos viven en `kimun.ports.*` y terminan en `!`.
- Los errores son `ex-info` con `:type` namespaced (`:canon/invalid-value`,
  `:node/invalid`, `:edge/invalid`, `:tree/invalid`, `:plan/rejected`, `:plan/conflict`,
  `:store/error`, `:store/stale`, `:graph/bad-literal`) y datos suficientes para reproducir el fallo. Nunca
  `throw` de strings ni excepciones de plataforma desde el kernel.

## 3. Docstrings

- Todo `ns`, `defn`, `defmacro`, `defprotocol` (y cada método), `def` público y
  `defrecord` público lleva docstring. `defn-` puede omitirla si el nombre basta.
- El docstring dice **qué** garantiza y cita la sección de `docs/v2/02` que implementa
  (`"(§3.1)"`), no cómo está escrito.
- `bb lint` falla si un var público de cualquier componente o base no tiene docstring
  (`scripts/check_rings.clj` recorre todos los namespaces).

## 4. Nombres y forma

- Kebab-case; predicados terminan en `?`; efectos en `!`; conversiones `a->b`.
- Datos antes que macros; `defrecord` solo para implementar protocolos.
- Nada de `declare` cruzado entre namespaces; los ciclos se resuelven con puertos.
- Reader conditionals solo en `kimun.ports.*` (y en `base.err`) dentro del kernel; `#?(:clj …)` sin rama `:cljs` es una deuda
  registrada en el drawer de paridad Node, no un permiso.

## 5. Tests

- Un archivo `*_test.cljc` por namespace, con el mismo nombre; un namespace puede tener
  un segundo archivo de tests cuando el primero se acerca al límite razonable.
- Para cada promesa normativa de `docs/v2/02` (regla, fila de tabla, invariante) existe
  un test que **fallaría si la promesa se rompiera**; la tabla
  `docs/v2/tests/promises.md` lo registra. Un test que compara la función consigo misma
  no cuenta.
- Tres capas por hito: fixture dorado congelado (`test/fixtures/*.edn`), propiedades
  test.check con generadores compartidos en `test/kimun/kernel/base/test_util.cljc` y casos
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
- Un test no deja nada fuera de su directorio temporal: las bases efímeras
  (Datalevin) se borran al cerrarse (`kimun.ports.datalevin/close-conn`).

## 6. Aplicación

- `bb lint` (módulos + docstrings) corre antes de `bb test`; ambos deben estar en
  verde para cerrar una task.
- Las revisiones de código citan este documento; una desviación se registra como nota
  en `desk/inbox/`, nunca en un comentario.

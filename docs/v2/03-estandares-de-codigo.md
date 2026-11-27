# SLDB v2 — Estándares mínimos de código

> Reglas que `bb lint` hace cumplir antes de cada `bb test`. Lo que no se puede
> comprobar mecánicamente se lista como norma de revisión. Autoridad: por debajo de
> `01`, `14` y `02` (orden de `docs/v2/README.md`), por encima de cualquier atom de práctica.

## 1. Anillos de dependencia

Cinco anillos concéntricos estrictos (`ring n` → solo `ring <= n`; nunca hacia afuera, incluyendo llamadas estáticas a `requiring-resolve`):

```
ring 0  kimun.kernel.*   ← puro: datos + funciones (`envelope`, `err`, `store`…);
                          requiere SOLO clojure.* y kimun.kernel.*; sin `#?` (salvo `kimun.kernel.err`),
                          sin `atom`/`ref`/`agent`/`volatile!` globales ni I/O
ring 1  kimun.host.*     ← adaptadores: implementan los puertos del kernel; único lugar con
                          reader conditionals (#?), imports de plataforma e I/O; + babashka.*
ring 2  kimun.surface.markdown.*, kimun.engine.*
                         ← Markdown base y motor de sesión/AST: requieren anillos <= 2, + babashka.*,
                          y `kimun.engine.*` + `sci.*`; nunca `kimun.surface.*` (fuera de markdown),
                          `kimun.graph.*`, `kimun.plugins.*` ni `kimun.cli.*`
ring 3  kimun.surface.*, kimun.graph.*, kimun.plugins.*
                         ← superficies (`models`, `index`, `http`, `mcp`, `errors`, `store-io`…),
                          grafo (`14 §19`, decisión 43) y plugins: requieren anillos <= 3 (cada
                          prefijo con sus bibliotecas permitidas: `cheshire.*`, `clj-yaml.*`,
                          `org.httpkit.*`, `sci.*`, `babashka.*`); **nunca `kimun.cli.*`**
ring 4  kimun.cli.*, tests
                         ← CLI y pruebas: componen todo el sistema y pueden requerir cualquier anillo (0–4)
```

- El lint resuelve cada namespace por el prefijo **más específico**
  (`kimun.surface.markdown.*` antes que `kimun.surface.*`, y prefijos explícitos por anillo
  sin catch-all), de modo que el kernel, el host, el Markdown base y el motor conservan sus
  fronteras estrictas y ninguna superficie o plugin puede requerir o resolver `kimun.cli.*`.

- **La base no depende del grafo** (`14 §19` regla 3): solo `kimun.graph.*`,
  `kimun.plugins.*` y `kimun.cli.*` (`graph-clients`) pueden requerir `kimun.graph.*`;
  `kimun.surface.*` y `kimun.engine.*` nunca lo requieren. El paquete se separa por cortes (P1,
  `12 §1`). Primer corte (P1): `kimun.graph.{model,io,query,traversal,analysis,store}` (antes
  `kimun.surface.graph.*`). Segundo corte (P1b): `kimun.graph.edges` (antes
  `kimun.surface.edges`) y `kimun.graph.export` (la mitad de exportación de
  `kimun.surface.semantic`: `export`, `export->snapshot`, `contract-version`). Los cruces
  que queden se escriben uno por uno en `pending-graph-crossings` de
  `scripts/check_rings.clj`; hoy está vacía. Un cruce fuera de esa lista falla, y también
  una entrada que ya no hace falta: la lista solo se achica.
  Quedan en la superficie, y por qué: `kimun.surface.models.*` y el DAG de etiquetas de
  `kimun.surface.semantic` (`model-tags`, `tags-of`, `dag`, `reach`…), porque la base los
  requiere (`surface.docs`, `fields`, `sections`, `index.*`, `http.views`); mover
  `models.*` además choca con el anillo del grafo, que no admite `kimun.host.` (el selector
  CST usa el parser), y depende de separar anclaje de generación (spec 16) y de K1
  (implementación del contrato D0).

- **El kernel no importa nada de fuera**: ni `kimun.host.*`, ni `babashka.*`, ni `java.*`
  ni `js/*`. Lo que necesita de la plataforma (hash, normalización de texto, ids,
  reloj, ficheros) lo define como **puerto** (un `defprotocol`) en `kimun.kernel.ports` y
  lo recibe como argumento (`host`). Ningún `def` global mutable, ningún dynamic var
  para inyectar el host.
- **Un puerto por capacidad** (`Hasher`, `TextNormalizer`, `IdMinter`, `Backend`);
  `kimun.host.default` compone la implementación estándar del host Babashka/JVM.
- `kimun.kernel.store` define el puerto `Backend`; `kimun.host.fs-store` lo implementa.
- Dirección de las flechas: `ring n` → `ring <= n` siempre; nunca lateral hacia otro
  adaptador ni hacia fuera. El script `scripts/check_rings.clj` falla ante cualquier
  `:require` o `(requiring-resolve (quote …))` que rompa esto.

## 2. Compartimentación

- Un namespace = una responsabilidad nombrable en una frase (la primera línea del
  docstring del `ns`). Si hace falta un "y", son dos namespaces.
- Tamaño orientativo: ≤ 300 líneas por namespace del kernel; ≤ 40 líneas por función.
- El kernel expone funciones sobre **valores**: reciben el store/árbol/nodo y devuelven
  uno nuevo. Las únicas funciones con efectos viven en `kimun.host.*` y terminan en `!`.
- Los errores son `ex-info` con `:type` namespaced (`:canon/invalid-value`,
  `:node/invalid`, `:edge/invalid`, `:tree/invalid`, `:plan/rejected`, `:plan/conflict`,
  `:store/error`, `:store/stale`) y datos suficientes para reproducir el fallo. Nunca
  `throw` de strings ni excepciones de plataforma desde el kernel.

## 3. Docstrings

- Todo `ns`, `defn`, `defmacro`, `defprotocol` (y cada método), `def` público y
  `defrecord` público lleva docstring. `defn-` puede omitirla si el nombre basta.
- El docstring dice **qué** garantiza y cita la sección de `docs/v2/02` que implementa
  (`"(§3.1)"`), no cómo está escrito.
- `bb lint` falla si un var público de cualquier anillo de `src/` no tiene docstring
  (`scripts/check_rings.clj` recorre todos los namespaces, no solo kernel y host).

## 4. Nombres y forma

- Kebab-case; predicados terminan en `?`; efectos en `!`; conversiones `a->b`.
- Datos antes que macros; `defrecord` solo para implementar protocolos.
- Nada de `declare` cruzado entre namespaces; los ciclos se resuelven con puertos.
- Reader conditionals solo en `kimun.host.*`; `#?(:clj …)` sin rama `:cljs` es una deuda
  registrada en el drawer de paridad Node, no un permiso.

## 5. Tests

- Un archivo `*_test.cljc` por namespace, con el mismo nombre; un namespace puede tener
  un segundo archivo de tests cuando el primero se acerca al límite razonable.
- Para cada promesa normativa de `docs/v2/02` (regla, fila de tabla, invariante) existe
  un test que **fallaría si la promesa se rompiera**; la tabla
  `docs/v2/tests/promises.md` lo registra. Un test que compara la función consigo misma
  no cuenta.
- Tres capas por hito: fixture dorado congelado (`test/fixtures/*.edn`), propiedades
  test.check con generadores compartidos (`test/kimun/kernel/generators.cljc`) y casos
  negativos (cada `reject`/`fail` del código tiene al menos un test que lo dispara).
- Los fixtures se generan **una vez** con la implementación, se revisan a mano y se
  congelan; regenerarlos exige una nota en el propio fichero con el motivo (norma de
  revisión, no comprobada por `bb lint`).
- Cada corrida de cierre queda en `runs/subagents/<run>/validation.log`.

## 6. Aplicación

- `bb lint` (anillos + docstrings) corre antes de `bb test`; ambos deben estar en
  verde para cerrar una task.
- Las revisiones de código citan este documento; una desviación se registra como nota
  en `desk/inbox/`, nunca en un comentario.

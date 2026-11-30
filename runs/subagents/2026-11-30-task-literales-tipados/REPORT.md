# task-literales-tipados-y-textos-con-idioma-en-el-kernel

Ejecutor: subagente en el worktree `kimun-literales`, rama `feat/literales`, commit `53391959`.
Lo guarda el coordinador a partir del reporte final del ejecutor. Lo decidió el dueño el
2026-11-30 («si, me sorprende que no lo hayamos tenido antes»).

## Qué existe

**Forma del dato:**
- Un literal tipado es `{:literal "<forma léxica>" :datatype "xsd:<tipo>"}`.
- Un texto con idioma es `{:literal "<texto>" :lang "<etiqueta BCP 47>"}`.
- `node-kind` los reconoce como `:literal`, y `kernel.graph.db` los valida antes de calcular la
  huella.
- Los escalares de antes (string, número, keyword, booleano) no cambian.

**Validación** en `kimun.kernel.graph.literal`, del módulo Grafo, que solo requiere `base`:
- Tipos: `string`, `boolean`, `integer`, `nonNegativeInteger`, `decimal`, `double`, `date`,
  `dateTime`, `dateTimeStamp`, `time`, `duration`, `gYear`, `gYearMonth` y `anyURI`.
- Usa las expresiones de XSD 1.1, sin calendario.
- Un error es `:graph/bad-literal`, con `{:datatype :lexical}`.

**Gramática.** Funciona en la sesión viva y en el lector de declaraciones:
- `#xsd/<tipo> "forma"`;
- `#lang/<etiqueta> "texto"`;
- `#inst "…"`, que se lee como `xsd:dateTime`.

**Datalevin.** Gana `:literal/lexical`, `:literal/datatype` y `:literal/lang`. Las consultas por
tipo y por idioma están probadas sobre el evaluador puro y sobre Datalevin real.

**Oráculo.** Hay dos nodos nuevos en `test/fixtures/nodes.edn` (fecha e idioma) con su id
congelado. `bb oracle` los comprueba sin cambiar código: 11 filas y 0 diferencias. `canon` no
cambió.

## Antes y después

- **Ids:** los 774 ids existentes siguen iguales. Se agregaron 7 proposiciones, todas porque el
  repo lee su propio código: el namespace nuevo y sus requires.
- **`(certainty)`:** idéntica después del commit.
- **`declare anchors`:** 0 rotas. Solo cambian la huella y las líneas de dos formas `ns` que
  ganaron un require.

## Desviaciones

El coordinador acepta las tres.

1. `xsd:anyURI` exige texto no vacío y sin espacios. XSD admite cualquier texto.
2. `#inst` guarda el texto tal como lo escribió el autor y exige un `dateTime` completo:
   `#inst "2026"` es error.
3. Las capturas de antes y después no son idénticas byte a byte, por la razón dicha arriba.

## Validación

| Comprobación | Resultado |
|---|---|
| `bb test` | 1261 tests, 0 fallas (13 nuevos) |
| `bb oracle` | 11 filas, 0 diferencias |
| `include check` | ok |
| `declare anchors` | 0 rotas |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |

La corrida del ejecutor está en `full-suite.txt` y la del coordinador en `coordinator-suite.txt`.

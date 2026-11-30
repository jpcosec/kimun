# task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-kernel

Ejecutor: subagente en el worktree `kimun-kernel2`, rama `feat/kernel-fuera`, commit `515ac75c`.
El coordinador guardó este reporte a partir del reporte final del ejecutor.

## El contrato de un lenguaje

Vive en `kimun.kernel.trees.language`, que es el único namespace que queda en `kernel.trees`. Un
lenguaje es un mapa con estas claves:

| Clave | Qué es |
|---|---|
| `:id` | keyword |
| `:accepts?` | `(fn [path] bool)` |
| `:locator` | `(fn [at path locator])` → `{:kind :locator}`, o `nil` si no es una forma suya; una forma suya mal escrita lanza `declare/bad-locator` |
| `:parts` | `(fn [host text])` |
| `:find` | `(fn [parts locator])` → partes con `:locator :kind :lines :hash` |
| `:states` | opcional: la fila de `mark-states` |
| `:unsupported` | opcional: el motivo, como texto |

El namespace también trae funciones para validar un lenguaje y para dar el error
`declare/bad-locator`, con el mismo id, mensaje y datos de antes.

## Qué quedó en el kernel y qué salió

- **`kernel.anchoring.declared`:**
  - despacha por `:languages`;
  - conserva la limpieza de rutas, el ancla de archivo entero y la regla de no abrir un archivo
    que git no reporta;
  - conserva las dos máquinas de estado de siempre, copiadas tal cual: la que guía `:find` y la
    que guía `:states`.
- **`kernel.anchoring.marks`:** conserva lo genérico (`mark-states`, `advance-marks`,
  `field-anchors`).
- **Salieron:**
  - `kernel.trees.{cst, cst-ast, profile, ast, inline, render, blocks}` → `lib.markdown.*`, junto
    con la parte específica de Markdown de `marks`, que va a `lib.markdown.anchors`;
  - `clojure-anchors` → `lib.clojure.anchors`;
  - `ast-compact` → `lib.analysis.ast-compact`.
- **Nuevo:** `kimun.lib.languages/default`, que es `[markdown clojure]`. Lo pasan `lib.declare`,
  `lib.typing`, `ops.sdk` y `face.cli`.

## check_rings

- Hay tres módulos nuevos: `lib.markdown`, `lib.clojure` y `lib.languages`.
- `kernel.trees` ya no tiene dependencias externas y perdió la excepción de reader conditionals.
- `pending-crossings` no cambió.
- `lint_test` tiene casos nuevos: que el kernel requiera una librería falla.

## Antes y después

Las capturas están en este directorio.

- `declare anchors`, normal y con `--since`: idéntico byte a byte.
- `certainty` y `consequences`: valores idénticos. Solo cambia el conteo de proposiciones
  (751 → 764), porque `kimun/architecture.clj` lee los namespaces nuevos y genera más
  proposiciones.
- `view-data {:hierarchy "kimun"}`: no puede ser idéntico, porque lista namespaces. El mapeo de
  nombres viejos a nuevos (`comparison.txt`) muestra:
  - 3 nodos nuevos;
  - 9 nodos que solo cambian de padre;
  - las aristas cambian solo por los requires nuevos.

## Desviaciones

El coordinador las acepta.

1. El contrato tiene una clave opcional más, `:unsupported`. Sin ella el kernel tendría que
   conocer los textos de Markdown y de Clojure.
2. Cuando ningún lenguaje ubica un localizador, la forma la lee el primer lenguaje de la lista
   que sabe leerla. Así se conserva el comportamiento de hoy (`:kind :section` en un `.txt`).
   **Es deuda:** el kernel no debería depender del orden de la lista. Queda anotada para la tarea
   de unificar los caminos de Markdown.
3. El `:parts` de Markdown devuelve su mapa de anclas, no una secuencia plana.
4. Quedan dos máquinas de estado en el kernel para que el resultado sea idéntico byte a byte.

## Validación

La corrida del ejecutor está en `full-suite.txt` y la del coordinador en `coordinator-suite.txt`.

| Comprobación | Resultado |
|---|---|
| `bb test` | 1234 tests, 0 fallas (seis nuevos: el contrato, un lenguaje inventado de prueba y casos de lint) |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| `declare anchors` | 5 resueltas, 0 rotas, idéntico byte a byte |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |

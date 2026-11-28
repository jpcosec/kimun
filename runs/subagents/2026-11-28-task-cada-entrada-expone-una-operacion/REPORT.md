# task-cada-entrada-expone-una-operacion: informe del ejecutor

> El harness no dejó que el ejecutor escribiera este archivo; lo guarda el coordinador con el texto de su reporte final, en resumen.

## Rutas que cambiaron
- `GET /api/file`: antes leía el disco con `read_text`; ahora llama a `(read-file p)`.
- `GET /api/types`: antes evaluaba un mapa compuesto; ahora llama a `(type-report)`, una operación nueva.
- `POST /api/author/save` con `content`: antes hacía `(do (write-file! …) (decompose-doc …))`; ahora llama a `(write-file! p content opts)`.
- En `server.py` ya no quedan `(do `, `open(`, `read_text` ni `read_bytes`.

## Comprobar antes de escribir
- `authoring/check-declarations!` corre `declare/read-project` sobre todo `kimun/**/*.clj`, con el archivo destino reemplazado en memoria.
- Si falla, el error `declare/*` sube y no se escribe nada.
- `declare-add!` ya valida por su cuenta, así que pasa `:declarations-checked true` para no duplicar la comprobación.

## Respuesta de las escrituras
`write-file!` y `save-blocks!` devuelven `{:path :kind :bytes :line-count :written true :document <decompose-doc>}`. `kimunClient.js` lee `value.document`.

## Tests
- `writes-to-declarations-are-checked-before-writing`, en `sexpr_sdk_test`: tres escrituras inválidas (unresolved, syntax y duplicate-context, que cubre todo el proyecto) fallan y dejan el archivo intacto; una válida pasa.
- `api-routes-are-one-sdk-call-each`, en `http_test`.
- Test espía del bridge, `test_every_route_sends_one_sdk_operation`:
  - la lista de operaciones permitidas sale de `(sdk-catalog)` y la de tools, de `tools/list`;
  - cubre todas las rutas de `do_GET`/`do_POST` y exige exactamente una llamada por ruta.
- `test_a_save_that_breaks_the_declarations_is_refused`.

## Resultados
- `bb lint`: ok.
- sexpr-sdk-test: 7 tests, 91 aserciones.
- 22 namespaces juntos: 177 tests, 1321 aserciones, 0 fallas.
- bridge: 16 tests.
- web: 156 tests (ver la nota del coordinador abajo).
- build: ok.
- e2e: 11.
- Tres mutaciones, todas detectadas.

## Límites
- `/api/health` no llama a ninguna operación: es el estado del propio bridge.
- `/api/eval` expone la evaluación tal cual.
- El cliente REPL envuelve el código en `(do …)` como parte del transporte.
- `/api/files` y `/api/anchors` filtran en Python, pero no leen contenido.
- Cada escritura ahora descompone el archivo, así que cuesta más trabajo.

## Coordinador
`npm test` fallaba de forma intermitente por timeout en `notation-layout.test.js`, un test preexistente: el layout ELK con la máquina cargada pasaba de 5 s. Se subió `testTimeout` a 20000 en `vitest.config.js`.

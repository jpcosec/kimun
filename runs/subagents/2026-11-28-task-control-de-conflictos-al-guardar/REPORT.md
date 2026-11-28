# task-control-de-conflictos-al-guardar — REPORT

Worktree `/home/jp/proyectos/kimun-vistas`, rama `feat/vistas-y-grafo`. Sin commit.
Tarea: `desk/tasks/task-control-de-conflictos-al-guardar.md`; diseño: `docs/v2/drafts/diseno-vistas-y-grafo.md §3.6`.

## Qué cambió

- `src/kimun/plugins/authoring.cljc`: `decompose-document` lee los bytes una vez, devuelve
  `:content-hash` (sha-256 hex de los bytes exactos, vía `kimun.host.hash/sha256-hex`) y decodifica
  el texto de esos bytes. Hay dos funciones nuevas, `file-hash` y `check-expected-hash!`, que lanza
  `:authoring/conflict` con `{:path :expected :actual}`. `save-document!` acepta `:expected-hash` en
  su mapa de opciones y compara antes de escribir. Sin la clave, el comportamiento no cambia.
- `src/kimun/plugins/sexpr_sdk.cljc`: aridades `(write-file! path content opts)` y
  `(save-blocks! path blocks opts)`. `declare-add!` acepta `:expected-hash` y compara antes de todo.
  `sdk-catalog-entries` está actualizado. `save-blocks!` devuelve el doc re-descompuesto, con el
  hash nuevo.
- `src/kimun/engine/session.cljc` (**fuera del alcance listado**): `unwrap-error` agrega
  `"authoring"` a la lista blanca de namespaces de dominio. Sin eso sci convierte el error en
  `session/eval` (exit 3). Con el cambio llega como `authoring/conflict`, exit 4.
- `prototypes/kimun-web/bridge/server.py`: `_write_opts` lee `expected_hash` (opcional; si no es un
  string o viene vacío responde 400) y lo pasa a `write-file!`, `save-blocks!` y `declare-add!`.
  `authoring/conflict` responde 409 con el envelope de error existente.
- `prototypes/kimun-web/src/services/kimunClient.js`: `saveAuthorDocument` y `addDeclaration` aceptan
  `expectedHash` (se envía como `expected_hash`); el error lleva `error.data`.
- `prototypes/kimun-web/src/views/AuthorWorkspace.jsx`: guardar manda `doc['content-hash']`.
  `setDoc(updated)` toma el hash nuevo de la respuesta, así que el segundo guardado no da conflicto.
  Ante un conflicto aparece un `Banner` warning (`data-testid="save-conflict"`): «El archivo cambió
  en disco desde que lo abriste», con el botón Recargar. El borrador queda visible. Recargar pide
  confirmación, relee el disco y reemplaza el borrador.

## Tests nuevos (cada uno falla sin el cambio)

- `test/kimun/plugins/sexpr_sdk_test.cljc` `authoring-writes-reject-stale-expected-hash`: el hash
  coincide con un sha-256 calculado aparte. Con hash viejo, `save-blocks!` y `write-file!` fallan con
  `authoring/conflict`, exit 4 y data path/expected/actual, sin tocar el archivo. Con el hash vigente
  escribe, y el hash devuelto permite un segundo guardado. `declare-add!` con hash viejo no agrega
  nada.
- `bridge/tests/test_bridge.py` `test_author_writes_with_stale_expected_hash_answer_409`: el
  documento trae `content-hash`. El save con hash viejo da 409 con el envelope y sin escribir. Dos
  saves seguidos con el hash de cada respuesta dan 200. El declare con hash viejo da 409.
- `src/services/__tests__/kimunClient.test.js` (archivo nuevo): el cliente envía `expected_hash`, y
  el 409 llega con `status`, `code` y `data`.
- `e2e/authoring.spec.js` «saves twice in a row and shows a conflict when the file changed on disk»:
  dos guardados seguidos funcionan. Después de una escritura externa se ve el aviso, el borrador
  sigue en el textarea y el disco no cambia. Recargar (confirmando) trae el contenido del disco.

No se ajustó ningún test existente.

## Números

- lint: 131 archivos ok, exit 0.
- directed: 4 tests, 47 aserciones, 0 fallas.
- bridge: 10 passed.
- web: vitest 39/39 en 8 archivos, build ok, playwright 4 passed.
- mutation.txt:
  1. `src/` sin el cambio: 11 fallas en el test Clojure.
  2. `src/` sin el cambio: 2 fallas en el bridge. Falla también el test viejo, porque el bridge
     ahora siempre manda `opts`.
  3. Solo sin el 409 en `server.py`: el test nuevo da 422 != 409.
  4. Solo sin `"authoring"` en `session.cljc`: 5 fallas.
  5. Cliente y vista sin el cambio: 2 fallas en vitest y la e2e nueva falla.

  Todo se restauró y se verificó idéntico, sin `git stash`.

## Desvíos y límites

- Se tocó `session.cljc`, que no estaba en el alcance: era necesario para conservar el tipo
  `authoring/conflict` que fija la DECISIÓN. La otra opción era `:author/conflict`, el namespace que
  ya usan los demás errores de authoring, pero contradice el preflight.
- Comparar y escribir no es atómico: queda una ventana de milisegundos. No es un CAS con candado.
- «Declarar tipo» en la vista no manda hash, porque el destino no es el documento abierto. El
  cliente y el bridge ya lo aceptan, para `task-web-crear-relacion-desde-el-grafo`.
- `src/kimun/surface/http.cljc` (`/api/author/save` en Clojure) no lee `expected_hash` porque estaba
  fuera del alcance. Ya mapea exit 4 a 409.
- Un hash esperado contra un archivo inexistente da conflicto (`:actual nil`).
- La e2e no puede envolverse en un `flock` externo de `/tmp/kimun-bb.lock`: el bridge de playwright
  toma ese candado y el `flock` externo lo bloquea. Se corrió como dice la tarea.
- No hubo una mutación aparte para «no actualizar el hash tras guardar». La cubre la e2e de dos
  guardados seguidos.

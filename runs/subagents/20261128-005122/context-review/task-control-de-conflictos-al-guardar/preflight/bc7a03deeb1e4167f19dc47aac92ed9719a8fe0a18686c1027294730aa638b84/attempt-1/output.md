REFORMULACION

Encargo ejecutable (task.code, no agregado): evitar pérdidas de escritura en autoría comparando un hash sha-256 esperado. Resultado: `save-blocks!`, `write-file!` y `declare-add!` aceptan opcionalmente `:expected-hash`; si el archivo en disco no coincide, fallan con `:authoring/conflict` sin escribir. El bridge traduce ese error a HTTP 409 y AuthorWorkspace muestra el conflicto con botón Recargar conservando el texto editado. Repo: `kimun`; superficies en `src/kimun/plugins/authoring.cljc`, `sexpr_sdk.cljc`, tests Clojure, bridge Python, cliente JS, vista React y e2e. Límites: no cambiar formato de bloques ni rutas existentes.

AMBIGUEDADES

1. «hash sha-256 del contenido leído» frente a «bytes UTF-8 del archivo en disco»: no queda fijado si el hash se calcula sobre el texto cargado o sobre los bytes exactos del disco; obliga a inventar el tratamiento de saltos de línea, normalización o contenido no guardado.
2. «el body acepta expected_hash y lo pasa a la expresión»: no se especifica el nombre exacto del campo JSON, su tipo ni la forma del envelope de error 409; obliga a inventar el contrato bridge-SDK.
3. «muestra 'El archivo cambio en disco desde que lo abriste' con Recargar, y el texto editado sigue visible»: no se aclara si Recargar descarta el borrador y relee disco, o solo actualiza el estado de conflicto; obliga a inventar la UX.
4. «test/kimun/plugins/sexpr_sdk_test.cljc o un test nuevo test/kimun/plugins/authoring_test.cljc»: deja abierta la ubicación del test; obliga a elegir archivo y convención.
5. «Toda escritura de autoría [...] acepta el hash» frente a «sin :expected-hash el comportamiento no cambia»: no fija si las nuevas aridades con `opts` son obligatorias o compatibles con llamadas previas; obliga a inventar la firma pública.

DRY-RUN

Lecturas hipotéticas: TaskDoc, `authoring.cljc`, `sexpr_sdk.cljc`, tests, `server.py`, `kimunClient.js`, `AuthorWorkspace.jsx`, e2e y `docs/v2/drafts/diseno-vistas-y-grafo.md` §3.6. Cambios previstos: añadir `:content-hash`; aceptar `:expected-hash` y lanzar error tipado; actualizar aridades y catálogo SDK; mapear `expected_hash` a 409; enviar hash y mostrar conflicto. Dependencias: `kimun.host.hash/sha256-hex`, constructor de errores `kimun.kernel.err`, mapeo bridge y estado React. Validaciones futuras: `bb lint`, test Clojure, pytest, `npm test`, build y e2e. Sin ejecutar nada.

FUTURO

Otro nodo o humano ejecutará las validaciones, revisará el diff y decidirá aceptación o commit.

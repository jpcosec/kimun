REFORMULACION  
Propósito: implementar control de concurrencia optimista en escrituras de autoría. Resultado: `save-blocks!`, `write-file!` y `declare-add!` aceptan `:expected-hash` sha-256; si el archivo en disco difiere, fallan con `authoring/conflict` sin escribir; el bridge responde 409 y la vista Autoría conserva el borrador y ofrece Recargar. Repo: `/home/jp/proyectos/kimun`. Límites: solo los archivos listados; fuera “cambiar el formato de bloques o las rutas existentes”. Es `task.code`, no un agregado.

AMBIGUEDADES  
1. Test: Scope dice “test/kimun/plugins/sexpr_sdk_test.cljc o un test nuevo test/kimun/plugins/authoring_test.cljc”, pero Decisiones dice “Los tests de Clojure van en test/kimun/plugins/sexpr_sdk_test.cljc.” Obliga a inventar si se permite `authoring_test.cljc` y si la validación debe incluirlo.  
2. Obligatoriedad: “Toda escritura… acepta el hash” frente a “sin :expected-hash el comportamiento no cambia” y “si se omite no se compara”. Obliga a decidir si el hash es obligatorio o retrocompatible opcional.  
3. Archivo ausente/ilegible: “si el archivo en disco ya no tiene ese hash falla…” no define `actual` ni qué error/data usar si no existe o no puede leerse. Obliga a inventar ese caso.  
4. Origen del hash en `declare-add!`: “Toda escritura… acepta el hash sha-256 del contenido leído” y “bytes exactos del archivo en disco” no aclaran qué archivo se hashea para una declaración. Obliga a definir el objetivo.  
5. Validación: el comando solo ejecuta “kimun.plugins.sexpr-sdk-test”; si se crea otro test, no queda cubierto. Obliga a inventar el comando o descartar el archivo nuevo.

DRY-RUN  
Un ejecutor futuro leería TaskDoc, rituales del Board, pills/átomos ligados y los archivos nombrados: `authoring.cljc`, `sexpr_sdk.cljc`, tests, `server.py`, `test_bridge.py`, `kimunClient.js`, `AuthorWorkspace.jsx`, `authoring.spec.js`. Cambios previstos: agregar `:content-hash`; opciones `:expected-hash` y error tipado; actualizar `sdk-catalog`/aridades; bridge `expected_hash`→409; cliente envía `contentHash`; vista muestra aviso/Recargar; tests. Dependencias: `kimun.host.hash/sha256-hex`, `kimun.kernel.err`, envelope del bridge y rutas existentes. Validaciones futuras: `bb lint`; test de `sexpr-sdk-test`; `pytest` del bridge; `npm test`, `build` y `test:e2e`. Sin ejecutar.

FUTURO  
Otro nodo/Board ejecutará rituales y validaciones; el ejecutor entregará cambios y `REPORT.md`. Un humano resolverá las ambigüedades de alcance/contrato y confirmará el cierre si pasan las validaciones.

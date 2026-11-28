## REFORMULACION
Encargo ejecutable `task.code` (no agregado): evitar que una escritura de autoría sobrescriba cambios ocurridos en disco entre lectura y guardado. Resultado: `save-document!`/`save-blocks!`, `write-file!` y `declare-add!` aceptan `:expected-hash`; si no coincide con el sha-256 de los bytes actuales, fallan con `:authoring/conflict` sin escribir; el bridge responde 409 con el envelope existente; Autoría muestra el conflicto y permite Recargar conservando el texto editado. Repo: `/home/jp/proyectos/kimun`. Límites: tocar solo authoring, SDK, tests Clojure, bridge y tests, cliente, `AuthorWorkspace.jsx` y e2e indicados; fuera: formato de bloques y rutas existentes.

## AMBIGUEDADES
1. “Toda escritura de autoria (save-blocks!, write-file!, declare-add!)” frente a “save-document!, write-file! y declare-add! aceptan un mapa de opciones” y “(save-blocks! path blocks opts)”. Obliga a inventar si `save-blocks!` es alias/wrapper público de `save-document!`, un renombre o dos funciones distintas; afecta aridades, catálogo SDK y tests.
2. “authoring/decompose-document agrega :content-hash” frente a “decompose-doc lo devuelve”. Obliga a inventar el nombre exacto de la función y su espacio de nombres.
3. “guardar envia el contentHash del documento cargado”. No dice si tras un guardado exitoso la vista actualiza ese hash. Obliga a inventar la política; si no se refresca, el siguiente guardado conflictúa falsamente.

## DRY-RUN
Sin ejecutar: leer TaskDoc, `diseno-vistas-y-grafo.md §3.6`, `authoring.cljc`, `sexpr_sdk.cljc`, tests, `server.py`, `kimunClient.js`, `AuthorWorkspace.jsx` y e2e. Cambios previstos: añadir hash al decompose; comparar opciones antes de escribir; error tipado con datos; actualizar aridades y catálogo; aceptar `expected_hash` en bridge y mapear a 409; enviar hash desde cliente; mostrar aviso/Recargar; añadir tests Clojure, bridge y e2e. Dependencias: `kimun.host.hash/sha256-hex`, `kimun.kernel.err`, envelope de error y evaluación de expresiones del bridge. Validaciones futuras: `bb lint`, test Clojure de `sexpr-sdk-test`, `pytest` del bridge, `npm test`, build y e2e.

## FUTURO
El ejecutor produce código y resultados de validación. Un humano decide aprobación del plan, confirma el texto exacto del diálogo de Recargar y acepta la UX final; CI/entorno confirma lint, tests y e2e.

## REFORMULACION
**Propósito:** aplicar el principio de `docs/v2/principios.md`: toda acción es una operación de kimun y cada entrada solo la expone; todo cambio se propone, comprueba y solo se escribe si pasa.

**Resultado:** en `prototypes/kimun-web/bridge/server.py`, cada ruta llama exactamente a una operación del SDK incluida en `sdk-catalog`, con argumentos, sin `(do ...)` ni lecturas propias de disco. Las escrituras en `kimun/**/*.clj` validan antes que el proyecto sigue leyéndose con el contenido nuevo; si no, fallan con error `declare/*` sin escribir. Se añaden operaciones/catálogo y tests del bridge y Clojure.

**Repo:** `/home/jp/proyectos/kimun`.

**Límites:** dentro, bridge, sus tests, `sexpr_sdk.cljc`, `authoring.cljc`, `sexpr_sdk_test.cljc` y `http/routes.cljc` si compone expresiones. Fuera, cambios en la web salvo los necesarios por la nueva forma de respuesta.

## AMBIGUEDADES
1. “`save-blocks! o write-file!`”: no fija cuál debe usar `/api/author/save`; obliga a inventar el criterio de elección.
2. “`{:written .. :document (decompose-doc ..)} o equivalente documentado`”: no define el contrato exacto; obliga a inventar claves y forma de respuesta.
3. “`sobre el conjunto de archivos con el contenido nuevo en memoria`”: no indica cómo se representa ese overlay ni si incluye todo el proyecto; obliga a inventar la interfaz de `declare/read-project`.
4. “`si la ruta de destino esta bajo kimun/`”: no aclara si es relativa a la raíz del repo, al cwd o al proyecto; obliga a inventar la resolución.
5. “`cambiar la web salvo lo que rompa por el cambio de forma de respuesta`”: no acota qué roturas son aceptables; obliga a inventar el alcance permitido.

## DRY-RUN
**Lecturas previstas:** `server.py`, `test_bridge.py`, `sexpr_sdk.cljc`, `authoring.cljc`, `sexpr_sdk_test.cljc`, `routes.cljc`, `principios.md` y definiciones de `sdk-catalog`/`declare`.

**Cambios previstos:** inventariar rutas; sustituir composiciones y lecturas directas por operaciones; añadir/ajustar catálogo; implementar comprobación previa en `save-blocks!`/`write-file!`; añadir espía de expresiones y test de escritura rechazada.

**Dependencias:** binario `bb`, pod treesitter, `pytest`, Node/npm y API de `declare/read-project`.

**Validaciones futuras:** lint, test Clojure, pytest del bridge, tests/build/e2e web; además, comprobar ausencia de `(do ` y `open(` de archivos del proyecto en `server.py`.

## FUTURO
Un humano debe aprobar el contrato de respuesta y resolver las ambigüedades. Otro nodo de integración ajustará la web si el nuevo shape rompe consumidores y verificará el cierre tras las validaciones.

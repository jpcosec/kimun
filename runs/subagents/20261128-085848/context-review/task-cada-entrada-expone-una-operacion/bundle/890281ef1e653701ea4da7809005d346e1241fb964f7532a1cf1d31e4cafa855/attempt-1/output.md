REFORMULACION
Propósito: aplicar el principio de docs/v2/principios.md —todo lo hacible es una operación de kimun y cada entrada solo la expone— en el bridge de kimun-web. Resultado: en prototypes/kimun-web/bridge/server.py cada ruta llama exactamente a una operación del SDK con sus argumentos (sin (do ...) ni lecturas de disco propias); las escrituras sobre kimun/**/*.clj validan con declare/read-project el contenido nuevo antes de escribir y, si falla, propagan declare/* sin escribir. Repo: kimun. Superficie: bridge/server.py y tests, sexpr_sdk.cljc, authoring.cljc, sexpr_sdk_test.cljc, routes.cljc si compone. Límites: fuera cambiar la web salvo lo que rompa por la nueva forma de respuesta; no duplicar la validación que ya hace declare-add!.

AMBIGUEDADES
1. "o equivalente documentado" — obliga a inventar la forma exacta de retorno y su contrato de consumo.
2. "src/kimun/surface/http/routes.cljc si arma expresiones compuestas" — alcance condicional; obliga a decidir si entra.
3. "con op en el catalogo de sdk-catalog" — no dice si el catálogo es dato en ejecución o lista estática; obliga a inventar la comprobación.
4. "sobre el conjunto de archivos con el contenido nuevo en memoria" — no especifica cómo inyecta read-project contenido no escrito.
5. "falla con el error declare/*" — no fija qué error concreto.
6. "cambiar la web salvo lo que rompa por el cambio de forma de respuesta" — frontera indefinida.
7. Paso 2 asigna retorno de documento a write-file! y luego dice "Igual para write-file!" — secuencia ambigua.

DRY-RUN
Lecturas: los archivos citados más docs/v2/principios.md; inventario de rutas GET/POST y expresiones. Cambios previstos: sustituir composiciones por operaciones (p. ej. /api/file → (read-file p)); hacer que save-blocks!/write-file! devuelvan {… :document …} tras escribir; añadir validación pre-escritura solo bajo kimun/ y .clj; tests espía en bridge y test Clojure de rechazo. Dependencias: bb, pod treesitter, memcap, flock, pytest, npm/e2e. Validaciones futuras: los cuatro comandos de Validation; Done When: espía cubre todas las rutas, test de rechazo falla sin cambio, no quedan (do ni open( en server.py.

FUTURO
Otro nodo o humano debe fijar la forma de retorno y el contrato web, decidir routes.cljc, definir la fuente de verdad del catálogo y el error declare/* concreto, y aprobar la ejecución. Nada de eso se decide aquí.

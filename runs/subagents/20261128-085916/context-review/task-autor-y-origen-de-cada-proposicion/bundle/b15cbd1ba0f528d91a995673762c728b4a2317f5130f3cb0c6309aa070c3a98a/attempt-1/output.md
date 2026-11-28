REFORMULACION
Propósito: que toda proposición del grafo kimun declare su origen (`:how`) y su autor (`:by`), conforme al principio 6.
Resultado: proposiciones con `:how` (`:declared`, `:observed`, `:proposed` o `:calculated`) y `:by`; autor explícito en las escrituras; exposición en view-data, about, about-path, resolve-ref y web; jerarquía derivada de puntos marcada como calculada.
Repo: `/home/jp/proyectos/kimun` (Clojure/bb y prototipo web).
Límites: dentro, `declare.cljc`, `session.cljc`, `db.cljc`, `graph_db.cljc`, `views.cljc`, `sexpr_sdk.cljc`, `bridge/server.py`, `prototypes/kimun-web/src` y sus tests; fuera, Sosten. Cierre sujeto a los cuatro comandos de validación.

AMBIGUEDADES
1. «:how (:declared, :observed, :proposed o :calculated)»: el Implementation Path solo describe declared, observed y calculated; no hay ruta para `:proposed`. Obliga a inventar cuándo se emite.
2. «las que escriben las entradas llevan autor explicito»: «entradas» no se define. Obliga a inventar si son archivos de entrada, formas declarativas u otro concepto.
3. «en :also-at cuando la misma proposicion se declara dos veces»: no se especifica la forma de `:also-at`. Obliga a inventar su estructura y claves.
4. «git config user.name del root»: «root» puede ser la raíz del repo o la raíz git. Obliga a elegir una.
5. «los rituales enrutados por el Board, las pills ligadas, los átomos ligados» frente a `pills: []`, `atoms: []`, `history: []` del TaskDoc. Obliga a inventar cuáles son.

DRY-RUN
Lecturas: TaskDoc; `docs/v2/principios.md`; archivos del alcance y sus tests; bridge y web. Cambios previstos: leer metadatos y readings en `declare.cljc`; propagar asserts en `session.cljc`; persistir `:how`/`:by` y `:also-at` en `db.cljc`; metadata de aristas en `graph_db.cljc`; marcar calculado en `views.cljc`; `declare-add!` con `:by` en `sexpr_sdk.cljc`; fallback de autor en `server.py`; mostrar autor/origen en inspector, hover y RelationDialog. Dependencias: pod treesitter, bb, memcap, flock, Python y npm. Validaciones futuras: lint, tests Clojure, pytest del bridge y npm test/build/e2e. Nada ejecutado.

FUTURO
Otro nodo o el Board resuelve rituales, pills y átomos y rellena summary/status/history. Un humano decide la semántica de `:proposed`, la forma de `:also-at`, el «root» del autor por defecto y la aceptación de dejar Sosten fuera de alcance.

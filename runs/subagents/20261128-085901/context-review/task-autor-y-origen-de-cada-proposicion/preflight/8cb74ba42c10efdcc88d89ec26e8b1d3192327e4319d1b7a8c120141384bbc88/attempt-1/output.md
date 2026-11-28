## REFORMULACION

Propósito: adoptar el Principio 6 (toda proposición es dicha por alguien y con un modo de conocimiento), hoy ausente: las proposiciones solo traen contexto y archivo:línea, y las relaciones creadas desde el grafo se escriben sin autor. Resultado: toda proposición del grafo lleva `:how` (`:declared`, `:observed`, `:proposed`, `:calculated`) y `:by`; las entradas llevan autor explícito; view-data, about, about-path, resolve-ref de prop: y la web lo muestran; parent, grupos y ancestros derivados de puntos se marcan como calculados. Repo: kimun (`/home/jp/proyectos/kimun`). Límites: dentro surface/declare.cljc, engine/session.cljc, kernel/db.cljc, plugins/graph_db.cljc, views.cljc, sexpr_sdk.cljc, bridge/server.py, prototypes/kimun-web/src y sus tests; fuera: Sosten.

## AMBIGUEDADES

1. «son :how :observed con :by "reading <archivo>:<linea>" (el autor de una accion es quien declaro la regla, principio 4)» — ¿el `:by` observado es el string "reading archivo:línea" o el autor de la regla? Obliga a inventar cuál valor va en `:by`.
2. «:also-at conserva cada aparicion con su :how y :by» — no define forma ni clave de `:also-at`. Obliga a inventar la estructura.
3. «una forma de primer nivel en kimun/*.clj es :how :declared» — no aclara si toda forma de primer nivel es proposición. Obliga a inventar el criterio.
4. «git config user.name del root» — ¿raíz del repo o usuario root del sistema? Obliga a inventar cuál ejecutar.

## DRY-RUN

Tarea ejecutable (task.code), no agregado. Lecturas: los siete archivos fuente listados y sus tests. Cambios previstos: propagar `:how`/`:by` desde declare.cljc y session.cljc; persistir en db.cljc con `:also-at`; metadata de aristas en graph_db.cljc; exponer en views.cljc y sexpr_sdk.cljc (`declare-add!` con `{:by}`); añadir `:how`/`:by` en about/resolve-ref; autor en server.py (KIMUN_AUTHOR → git user.name → "kimun-web"); render en inspector, hover y RelationDialog. Dependencias: pod treesitter y lock `/tmp/kimun-bb.lock`. Validaciones futuras: `bb lint`; suite Clojure indicada; pytest del bridge; `npm test`, build y e2e. Nada ejecutado.

## FUTURO

Un humano resuelve las ambigüedades (semántica de `:by` observado, forma de `:also-at`, alcance de "forma de primer nivel", origen de git user.name) y acepta el cierre; otro nodo implementa después. La verificación e2e y el cierre quedan fuera de este nodo.

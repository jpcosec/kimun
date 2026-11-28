## REFORMULACION

Propósito: que el grafo de kimun-web se lea mediante vistas declarativas (foco, query o jerarquía) en lugar de un grafo plano. Resultado: namespace nuevo `kimun.plugins.views` con `view-data` que devuelve un subgrafo JSON-friendly (nodos con `:parent`, aristas con ancestros de relación, grupos), `def-view`/`(views)` declarables y persistidas, SDK y bridge (`POST /api/view`, `GET /api/views`). Repo: `/home/jp/proyectos/kimun`. Dentro: engine/plugins, `types.cljc` si falta, `declare.cljc`, `repl`, `sexpr_sdk`, tests y bridge; fuera: notaciones y UI. Depende de `task-referencias-comunes-entre-vistas`.

## AMBIGUEDADES

1. "src/kimun/engine o src/kimun/plugins" — la "o" da dos rutas; obliga a inventar dónde vive el archivo (aunque el namespace sugiera plugins).
2. "solo para ancestros de nombres de relacion si falta" — "si falta" exige decidir si `ancestors-of` cubre relaciones; obliga a inventar el criterio de comprobación.
3. "el de un termino sale de su propio nombre" — no define cómo identificar un nodo "termino" (`:kind`); obliga a inventar esa taxonomía.
4. "los valores del resultado que son ids de nodo del grafo" — no dice cómo recorrer filas o tuplas anidadas; obliga a inventar el aplanado.
5. "El recorte ordena por distancia al foco" — query y hierarchy no tienen foco; obliga a inventar el criterio de orden para ellas.
6. "declarar en kimun/*.clj" — no concreta glob ni ruta de descubrimiento; obliga a inventarlos.
7. "resolve-ref de 'view:n' existe si n esta declarada" — no define la forma del payload; obliga a inventarla.
8. "POST /api/view con {spec} o {view: nombre}" — sin contrato de respuesta ni errores; obliga a inventar envelope y códigos.

## DRY-RUN

Es `task.code` ejecutable, no agregado. Lecturas: el TaskDoc, `docs/v2/drafts/diseno-vistas-y-grafo.md`, `kimun.graph.traversal`, `db->graph`, `types/ancestors-of`, `declare.cljc`, `repl`, `sexpr_sdk`, `server.py` y sus tests. Cambios: crear `views.cljc` y `views_test.cljc`, tocar declare/repl/sdk, quizá `types.cljc`, endpoints y test Python. Dependencia: `task-referencias-comunes-entre-vistas` cerrada. Validaciones futuras: `bb lint`, tests views/declare/repl y pytest del bridge, con los comandos `flock`/`memcap` del doc. Sin ejecutar nada.

## FUTURO

Otro nodo aporta la dependencia de referencias comunes; un humano/preflight aprueba el paso de `draft` y resuelve las ambigüedades anteriores; notaciones y UI quedan para otras tareas.

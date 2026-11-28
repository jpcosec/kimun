REFORMULACION
Nodo ejecutable (task.code) en /home/jp/proyectos/kimun. Propósito: que las vistas del grafo sean datos consultables en vez del grafo plano de 92 nodos. Resultado: namespace kimun.plugins.views con view-data que acepta {:focus…}, {:query datalog} o {:hierarchy prefijo} y devuelve subgrafo JSON-friendly (:nodes con :parent por jerarquía de puntos, :edges con :relation-ancestors, :groups, :truncated); def-view/views declarables vía declare.cljc y repl; exposición en sexpr_sdk y bridge (POST /api/view, GET /api/views); tests nuevos. Límites: no notaciones ni UI; depende de task-referencias-comunes-entre-vistas.

AMBIGUEDADES
1. "el de otro nodo, del primer tipo enlazado en orden alfabetico": no dice si ordena ids o labels de tipo. Obligaría a inventar el criterio de orden.
2. "los valores del resultado que son ids de nodo del grafo": no define cómo reconocer un id de nodo (lookup, forma, tipo). Obligaría a inventar la prueba de pertenencia.
3. "El recorte ordena por distancia al foco": en specs :query y :hierarchy no hay foco. Obligaría a inventar el origen de distancia.
4. ":context" en "se guarda {:name :doc :spec :context}" y en aristas: no se especifica su contenido. Obligaría a inventar qué metadatos guardar.
5. "resolve-ref de view: usa esto": no indica dónde se registra ni cómo se compone con el resolve-ref existente. Obligaría a inventar el punto de integración.

DRY-RUN
Lecturas: TaskDoc, docs/v2/drafts/diseno-vistas-y-grafo.md, graph-db/db->graph, kimun.graph.traversal, types/ancestors-of, declare.cljc, kernel.db/repl, sexpr_sdk, bridge/server.py y tests. Cambios: crear views.cljc y views_test; tocar declare/repl/sdk; añadir rutas y test Python. Dependencias: task-referencias-comunes-entre-vistas, Datalog del kernel, traversal. Validaciones futuras: bb lint, tests Clojure de views/declare/repl y pytest del bridge (comandos del TaskDoc). Sin ejecutar.

FUTURO
Otro nodo entrega task-referencias-comunes-entre-vistas. Un humano decide las ambigüedades 1–5, notaciones/UI y aprueba el contrato del bridge.

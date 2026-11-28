## REFORMULACION

Encargo: implementar en el repo `/home/jp/proyectos/kimun` un sistema de vistas sobre el grafo, donde una vista es un dato (`{:focus ...}`, `{:query datalog}` o `{:hierarchy prefijo}`) y `view-data` devuelve un subgrafo JSON-friendly con nodos/aristas tipados, `:parent` calculado por jerarquía de puntos y ancestros de relación. Incluye: namespace nuevo `kimun.plugins.views`, declaración `def-view` en `kimun/*.clj` con listado `(views)`, soporte en `declare.cljc`, `repl`, `sexpr_sdk.cljc`, tests nuevos y endpoints bridge `POST /api/view` y `GET /api/views` en `prototypes/kimun-web/bridge/server.py`. Límites: fuera notaciones (otra tarea) y UI; tocar solo los ficheros enumerados. Resultado observable: tests de vistas/declare/repl/pytest en verde y subgrafo pequeño para `{:focus "RingZeroNamespace" :depth 1}`.

## AMBIGUEDADES

1. «`:parent` sale de los ancestros por puntos (types/ancestors-of) del termino o del primer tipo enlazado»: no define precedencia cuando hay varios tipos ni qué separador/segmentación usar. Obligaría a inventar regla de desempate.
2. «`:relations [..] :types [..]`»: no indica formato (keywords, nombres, ancestros incluidos). Obligaría a inventar el contrato del filtro.
3. «query -> ejecutar el Datalog del kernel y tomar los IDs devueltos»: no dice qué columna/variable es ID ni qué hacer con resultados no-ID. Obligaría a inventar esa convención.
4. «ancestros de su relacion» y «solo para ancestros de nombres de relacion si falta»: no define qué es ancestro de una relación. Obligaría a inventar la semántica.
5. «Limite por defecto 200 nodos con `:truncated`»: no fija orden de recorte ni si cuentan aristas/grupos. Obligaría a inventar política.
6. «los grupos intermedios que no existen como nodos se crean como grupos»: no da esquema de id/label ni si cuentan como nodos. Obligaría a inventar el modelo.
7. «`def-view` ... forma declarable, valida el spec»: no especifica sintaxis exacta ni claves de doc/contexto. Obligaría a inventar la macro y validaciones.
8. «`resolve-ref de view: usa esto`»: no aclara cómo integra con resolve-ref existente. Obligaría a inventar el enganche.

## DRY-RUN

Lecturas: este TaskDoc, `task-referencias-comunes-entre-vistas`, ficheros listados en Scope, tests existentes y bridge. Cambios previstos: crear `src/kimun/plugins/views.cljc` + `test/.../views_test.cljc`; ajustar `types.cljc`, `declare.cljc`, `repl`, `sexpr_sdk.cljc`, `server.py` y su test. Dependencias: tarea de referencias comunes completada; `db->graph`, `graph.traversal`, Datalog del kernel y utilidades de declaración disponibles. Validaciones futuras: `bb lint`, tres suites Clojure citadas, `pytest` del bridge y comprobación Done When (profundidad 1/2, filtros, query, jerarquía, `:parent`, `def-view`, `/api/view`). Sin ejecutar nada.

## FUTURO

Deciden otros nodos/humanos: completar la tarea dependiente antes de ejecutar; aceptar o rechazar el resultado; resolver las ambigüedades anteriores; abordar notaciones y UI en tareas separadas.

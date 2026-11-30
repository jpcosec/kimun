## REFORMULACION

Propósito: dotar al grafo semántico de kimun de dos piezas base —un compilador determinista Clojure→Turtle/TriG y un proceso Python de larga vida que envuelve rdflib/owlrl/pySHACL/pyoxigraph tras un puerto Clojure— más la verificación de ida y vuelta por isomorfismo. Resultado: librería kimun.lib.rdf (iri, turtle, engine, process), adapters/semantic/ con CLI JSON, SDK (export-rdf, export-rdf-check, semantic-health), CI que crea el entorno, notas de docs y evidencia en runs/subagents/2026-11-30-task-rdf-turtle-y-adaptador/. Repo: kimun, en el worktree que crea `deskops dispatch start executor` desde main. Límites: fuera leer vocabularios, compilar Turtle→Clojure, razonar, SHACL, SPARQL, nombres canónicos, namespace por store y cualquier cambio a canon o ids.

## AMBIGUEDADES

1. «una sesión (un valor de kimun.kernel.graph.db)» y «sobre este repo (kimun/*.clj)»: no dice qué db concreta ni cómo se carga; obliga a inventar el punto de entrada de export-rdf.
2. «desde main, con su rama .»: el nombre de rama falta; obliga a inventar convención de nombrado.
3. «contexto cuyo ns tiene metadata {:iri I}»: no indica cómo se obtiene esa metadata; obliga a inventar la fuente.
4. «Con :turtle y más de un contexto, la salida es la unión sin grafos»: no aclara si las reificaciones de procedencia se emiten igual como tripletas sueltas; obliga a decidir.
5. «unos veinte más»: número de namespaces no acotado; obliga a inventar el conjunto.

## DRY-RUN

Lecturas: docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §3-§4, decisiones-pendientes.md, AGENTS.md, scripts/check_rings.clj, kimun.kernel.graph.db, base.ref, base.err, ops.sdk y sdk-catalog-entries, .github/workflows/ci.yml, runs/research/2026-11-30-vocabularios/. Cambios previstos: alta de kimun.lib.rdf.* en `libs`/`external-libs`; ficheros iri/turtle/engine/process con pruebas .cljc; adapters/semantic/ (paquete, requirements, tests), tarea `bb semantic-env`, .gitignore; ops SDK; workflow CI; notas de docs. Dependencias: uv y Python 3.12/3.13, rdflib==7.6.0, owrl/pyshacl/pyoxigraph fijados en lock, bb, pod treesitter, memcap. Validaciones futuras: bb test, bb oracle, include check, declare anchors, suite web, pytest del adaptador, export-rdf-check con :isomorphic true y dos corridas con sha256 idéntico. Nada se ejecuta aquí.

## FUTURO

El coordinador escribe REPORT.md y decide la aceptación; el dueño ya fijó las decisiones 3/5/6/7 (2026-12-01). La tarea de vocabularios consumirá el Turtle producido para el camino inverso Turtle→Clojure. La provisión de runners de CI y del entorno en cada máquina queda fuera del ejecutor.

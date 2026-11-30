REFORMULACION
Propósito: crear las dos piezas base del modelo semántico: compilador determinista Clojure→Turtle/TriG y adaptador Python de larga vida para rdflib/owlrl/pySHACL/pyoxigraph. Resultado: librería `kimun.lib.rdf.*`, adaptador `adapters/semantic/`, puerto `SemanticEngine`, SDK `export-rdf`/`export-rdf-check`/`semantic-health`, CI, docs y evidencia. Repo: worktree `/home/jp/proyectos/kimun-rdf`, rama `feat/rdf-turtle`, desde `main`. Límites: fuera vocabularios, razonamiento, SHACL, SPARQL, nombres canónicos, namespace por store y cambios a canon/ids.

AMBIGUEDADES
1. «El dueño respondió el 2026-12-01» frente a la fecha actual 2026-11-30. Obligaría a decidir si la respuesta existe o es futura.
2. «la última versión publicada el día de la tarea» para owlrl, pyshacl y pyoxigraph. Obligaría a fijar una fecha/registro concreto de resolución.
3. «los cuatro :how»: antes se listan how, declared, observed, proposed, calculated y keyword. Obligaría a inventar cuáles cuatro cubre el golden.
4. «unos veinte más» namespaces antes de reportar. Obligaría a fijar un número y una lista no definidos.
5. «la entrada documentada de kimun.kernel.base.canon» sin ruta ni identificador. Obligaría a localizarla o inventar cuál es.
6. «la sesión de este repo (kimun/*.clj)» no define el conjunto exacto de datos. Obligaría a inventar el fixture o la DB de prueba.

DRY-RUN
Lecturas: TaskDoc y docs citados (§3/§4, decisiones, AGENTS, `check_rings`, canon). Cambios previstos: añadir `rdf` a anillos; crear `iri`, `turtle`, `engine`, `process`; adaptador con operaciones y errores; SDK; CI; docs; tests; evidencia. Dependencias: `kimun.kernel.graph.db`, `ref/render`, `err`, `babashka.process`, `uv`/Python, rdflib/owlrl/pyshacl/pyoxigraph. Validaciones futuras: `bb test`, `bb oracle`, include check, anclas, pytest adaptador/web, `export-rdf-check` isomorfo, sha256 idéntico en dos corridas. Sin ejecutar nada.

FUTURO
El coordinador escribe `REPORT.md`; el ejecutor resuelve versiones y entorno reales; un humano revisa docs; las tareas posteriores de vocabularios, razonamiento, SHACL y SPARQL consumen compilador y adaptador.

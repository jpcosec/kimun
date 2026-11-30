REFORMULACION
Encargo ejecutable (no agregado): crear en el repo kimun (/home/jp/proyectos/kimun) las dos piezas centrales del modelo semántico. Propósito: un compilador determinista Clojure→Turtle/TriG con reglas públicas y un adaptador Python de larga vida sobre rdflib/owlrl/pySHACL/pyoxigraph. Resultado: `kimun.lib.rdf.iri`, `.turtle`, `.engine` y `.process`; `adapters/semantic/`; SDK `export-rdf`/`export-rdf-check`/`semantic-health`; CI que crea el entorno; docs y evidencia. Límites: solo A–H; fuera leer vocabularios, Turtle→Clojure, razonamiento, SHACL, SPARQL, nombres canónicos, namespace por store y cambios a canon/ids.

AMBIGUEDADES
1. «la última versión publicada el día de la tarea» convive con fechas 2026-11-30/2026-12-01: obliga a inventar la fecha efectiva y las versiones exactas de owlrl, pyshacl y pyoxigraph.
2. «Ejecutar los namespaces nuevos junto con unos veinte más»: obliga a inventar qué namespaces y cuántos exactamente.
3. «{:isomorphic :triples :only-turtle :only-reference :lost}» frente a «only_a/only_b»: obliga a decidir el mapeo entre claves.
4. «contexto -> urn:kimun:context:<nombre del contexto>» no especifica codificación, aunque los términos usan porcentaje RFC 3986: obliga a decidir escapes.
5. «deskops dispatch start executor desde main, con su rama (a mano: uno nuevo desde main)»: obliga a decidir si se usa dispatch o worktree manual.

DRY-RUN
Lecturas: TaskDoc, `docs/v2/drafts/decisiones-pendientes.md`, diseño §3/§4, `scripts/check_rings.clj`, AGENTS.md, libs/kernel existentes, SDK, CI y docs. Cambios previstos: nuevos namespaces rdf; paquete y pruebas Python; requirements; anillos; SDK/catálogo; CI; notas; evidencia en `runs/subagents/2026-11-30-task-rdf-turtle-y-adaptador/`. Dependencias: bb, uv, Python 3.12/3.13, rdflib==7.6.0 y compatibles, `KIMUN_SEMANTIC_PYTHON`, memcap/flock, suite web. Validaciones futuras: `bb test`, `bb oracle`, include check, anclas, pytest del adaptador y web, `export-rdf-check` con isomorfismo y dos exportaciones con sha256 idéntico. Nada se ejecuta aquí.

FUTURO
El coordinador crea el worktree y escribe REPORT.md; el humano/CI provee checkout, venv y herramientas. Los nodos de vocabularios, razonamiento, SHACL y SPARQL consumirán reglas e `iri->ref`; el dueño acepta el cierre.

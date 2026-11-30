## REFORMULACION
El nodo es una tarea ejecutable, no un agregado. Propósito: añadir al repo kimun (`/home/jp/proyectos/kimun`) las piezas base del modelo semántico: compilador determinista Clojure→Turtle/TriG/N-Quads y proceso Python de larga vida sobre rdflib/owlrl/pySHACL/pyoxigraph. Resultado: `kimun.lib.rdf` (`iri`, `turtle`, `engine`, `process`), `adapters/semantic/` con protocolo `health/parse/serialize/isomorphic`, entorno uv, ops `export-rdf`/`export-rdf-check`/`semantic-health`, CI y docs. Repo: kimun, en worktree creado por `deskops dispatch start executor`; rutas independientes de máquina. Límites: fuera leer vocabularios, compilar Turtle a Clojure, razonar, SHACL, SPARQL, nombres canónicos, namespace por store y cambios a canon/ids.

## AMBIGUEDADES
1. «Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar»: no identifica cuáles; obligaría a inventar la lista de namespaces.
2. «nota fechada en docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §3»: no da fecha ni texto exacto; obligaría a inventar fecha y redacción.
3. «las mismas tripletas como N-Quads, una por línea y ordenadas»: no define criterio de orden; obligaría a inventar la clave de ordenación.

## DRY-RUN
Un ejecutor futuro leería TaskDoc, AGENTS.md, docs citados, `scripts/check_rings.clj`, `sdk-catalog-entries` y CI. Crearía el worktree con deskops y seguiría: (1) adaptador Python y pytest; (2) `kimun.lib.rdf.iri` y `turtle` con goldens; (3) `engine`/`process` con pruebas de proceso; (4) SDK y `export-rdf-check`. Cambios previstos: namespaces nuevos, `adapters/semantic/`, `requirements.txt`/lock, pruebas, `ci.yml`, docs, entrada SDK y `scripts/check_rings.clj`. Dependencias: uv, Python 3.12/3.13, rdflib 7.6.0, babashka.process, flock/memcap y pod treesitter. Validaciones futuras: `bb test`, `bb oracle`, include check, anclas, pytest del adaptador, suite web, `export-rdf-check` con `:isomorphic true` y dos `export-rdf` con sha256 idéntico. Sin ejecutar nada.

## FUTURO
uv resolverá y fijará versiones en `requirements.lock`; el coordinador escribirá `REPORT.md`; CI creará el entorno y ejecutará pruebas; el Board/dueño validará el cierre.

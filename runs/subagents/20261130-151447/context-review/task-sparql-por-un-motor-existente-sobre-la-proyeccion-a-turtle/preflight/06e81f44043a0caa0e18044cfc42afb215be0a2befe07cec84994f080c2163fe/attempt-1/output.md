REFORMULACION
Propósito: reemplazar el traductor SPARQL→Datalog por un motor existente. Resultado: (A) operación `sparql` en el adaptador kimun_semantic (pyoxigraph en memoria sobre TriG, grafo por defecto como unión, solo lectura, caché por sha256 del texto); (B) `kimun.lib.rdf.sparql` con `(sparql q)` / `(sparql q {:contexts :limit})`, que proyecta con `kimun.lib.rdf.turtle`, mapea IRI/literal/bnode y devuelve `:looked`; (C) entrada en sdk-catalog-entries y CLI `kimun sparql`; (D) nota fechada en §5.7. Repo: worktree nuevo /home/jp/proyectos/kimun-sparql, rama feat/sparql desde main con la tarea del compilador Turtle ya integrada. Límites: fuera traductor a Datalog, actualizaciones, endpoint HTTP SPARQL y razonar antes de consultar. Evidencia en runs/subagents/2026-11-30-task-sparql/.

AMBIGUEDADES
1. «"triples": "<N-Quads ordenadas>"»: no fija criterio de orden; obligaría a inventar el comparador.
2. «:limit (por defecto 1000) corta :rows y la respuesta trae :truncated true cuando cortó»: no aclara si aplica a ASK/CONSTRUCT/DESCRIBE ni si corta en consulta o post-proceso; obligaría a inventar esa semántica.
3. «solo los contextos pedidos, todos por defecto»: no define tipo/forma de los contextos ni si el grafo por defecto entra; obligaría a inventar el contrato de `:contexts`.
4. «CLI nueva `kimun sparql QUERY | -f FILE [--context C …] [--limit N]`»: no dice qué identifica C ni qué ocurre si se dan QUERY y -f; obligaría a inventar.
5. «El adaptador conserva el Store … mientras el sha256 del texto no cambie»: no fija alcance (proceso) ni concurrencia; obligaría a inventar la política de caché.
6. «unos veinte más»: no enumera namespaces; obligaría a inventar la lista.
7. «error "read-only"» y «los :semantic/* del puerto»: no enumeran esos errores ni cómo se detecta una actualización; obligaría a inventar el mapeo.

DRY-RUN
Lecturas: TaskDoc, diseño §5.7, decisiones-pendientes.md, principios.md, AGENTS.md, `kimun.lib.rdf.turtle`/`iri`, `kimun.ops.sdk`, `kimun.face.cli.main`, adaptador semantic y tests. Cambios previstos: operación sparql + pytest; namespace clojure + sparql_test.cljc; entrada de catálogo; comando CLI y registro en main; nota fechada; directorio de evidencia. Dependencias: tarea del compilador Turtle integrada, pyoxigraph en el venv, pod treesitter, flock/memcap. Validaciones futuras: bb test, bb oracle, include check, declare anchors, pytest adapters, pytest bridge/vitest/build/playwright y `bin/kimun sparql 'SELECT …'` con `:looked`.

FUTURO
El coordinador escribe REPORT.md; un humano decide el merge de feat/sparql y la aceptación de la evidencia; otro nodo aporta la tarea del compilador Turtle ya integrada.

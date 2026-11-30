REFORMULACION

Nodo ejecutable `task.code`, no agregado. Propósito: crear las dos bases del modelo semántico de kimun y su comprobación de ida y vuelta. Resultado: (1) compilador determinista Clojure→Turtle/TriG en `kimun.lib.rdf.*` con reglas públicas, PROV, XSD y contextos como grafos; (2) proceso Python de larga vida en `adapters/semantic/` con contrato health/parse/serialize/isomorphic, puerto `SemanticEngine`, SDK, CI y docs; (3) `export-rdf-check` isomorfo sobre este repo. Repo: kimun. Límites: fuera leer vocabularios, Turtle→Clojure, razonamiento, SHACL, SPARQL, nombres canónicos, namespace por store y cambios a canon/ids.

AMBIGUEDADES

1. “Worktree: el que crea `deskops dispatch start executor` desde main, con su rama (a mano: uno nuevo desde main)” frente a “no se crea otro a mano”. Obliga a inventar si el worktree/rama se crea manualmente o solo por dispatch.
2. “los cuatro :how” frente a “how, declared, observed, proposed, calculated, keyword”. Obliga a decidir qué cuatro valores cubre el golden.
3. “owlrl, pyshacl y pyoxigraph en la última versión publicada el día de la tarea” frente a “las que resuelva uv el dia de la ejecucion”. Obliga a fijar qué fecha manda y si el lock refleja “última” o resolución.
4. “`:lost` dice que se perdió la separación por contexto” frente a “`:lost` como `{:what :id :reason}`”. Obliga a inventar la forma exacta de esa entrada para Turtle multitcontexto.
5. “Una proposición que es A o B de otra se nombra `urn:kimun:prop:<id>`”: no aclara si `<id>` es el de la proposición interna o el término contenedor. Obliga a decidir el identificador.

DRY-RUN

Lecturas: TaskDoc, `docs/v2/drafts/diseno-modelo-semantico-del-grafo.md` §3-4, decisiones del dueño, `AGENTS.md`, `scripts/check_rings.clj`, `bb.edn`, API de `kimun.kernel.graph.db`, `canon`/`ref`, workflow CI y pruebas existentes. Cambios previstos: nueva librería `kimun.lib.rdf`; `iri`, `turtle`, `engine`, `process`; adaptador Python con `requirements.lock`, pruebas pytest y `bb semantic-env`; SDK, CI y notas. Dependencias: babashka, pod treesitter, memcap, uv/Python 3.12-3.13, rdflib 7.6.0 y dependencias lockeadas, proceso disponible vía `KIMUN_SEMANTIC_PYTHON`. Validaciones futuras: `bb test`, `bb oracle`, include check, anclas, pytest del adaptador, suite web, `export-rdf-check` isomorfo y dos `export-rdf` con sha256 idéntico.

FUTURO

`deskops dispatch start executor` crea worktree y rama; CI crea el entorno; el coordinador escribe `REPORT.md`; el humano provee checkout principal, pod y memcap. Tareas posteriores consumirán `iri->ref`, vocabularios, razonamiento, SHACL y SPARQL.

## REFORMULACION
Encargo: compilar 18 vocabularios RDF (Turtle/RDF-XML) a contextos Clojure deterministas `vocab.<p>`, con propiedades como `relation` y `:kind`, clases/individuos como términos, anónimos y listas normalizados, procedencia por sha256 y pérdidas informadas. Además: operación `triples` en el adaptador, regla R/A/B en el kernel, carga por `:require`, anclaje y roundtrip isomorfo. Resultado: los 18 `.clj`, `sources.edn`, fuentes versionadas, CLI `kimun vocab compile/check`, pruebas y evidencia. Repo: worktree `/home/jp/proyectos/kimun-vocab`, rama `feat/vocab-compile`, desde `main` con la tarea del compilador Turtle integrada. Límites: fuera razonamiento, SHACL, caché `.edn`, SPARQL, gramática siempre cargada y namespace por store.

## AMBIGUEDADES
1. «Las 15 medidas se copian de /tmp/vocabs-data.XJz9/» no enumera cuáles son; obliga a inferirlas de `fuentes.sha256`.
2. «en el orden de N-Triples ordenadas» no define clave ni criterio; obliga a inventar el orden.
3. «:compiler "kimun vocab compile <versión del compilador>"» no define cómo se obtiene la versión; obliga a inventar la cadena.
4. «si una URL ya sirve otro contenido, se usa la copia de /tmp; si tampoco existe, se registra el sha256 nuevo» no cubre que /tmp exista pero no coincida con `fuentes.sha256`; obliga a decidir.
5. «la equivalente que publique el mismo editor, anotada» no define equivalencia; obliga a inventar el criterio.
6. «Ejecutar los namespaces nuevos junto con unos veinte más» no dice cuáles; obliga a elegirlos.
7. «`kimun vocab check [p]`» no define el comportamiento sin `p`; obliga a decidir si revisa los 18.

## DRY-RUN
Lecturas previstas: este TaskDoc, `AGENTS.md`, `docs/v2/drafts/decisiones-pendientes.md` y `diseno-modelo-semantico-del-grafo.md`, `runs/research/2026-11-30-vocabularios/{fuentes.sha256,deps.py}`, fuentes en `/tmp` o URLs, kernel, adaptador semántico, `bb.edn`, fixtures y pruebas. Cambios previstos: operación `triples`; `relation` con `:kind` y regla R/A/B; lectores `#iri`, `#typed` y colecciones; compilador puro y CLI; carga por `:require`; `kimun/vocab.clj`; `sources.edn`; 18 contextos y pruebas. Dependencias: tarea Turtle integrada, `rdflib`, pod treesitter, venv Python, classpath con `resources`, copias locales o red. Validaciones futuras: `bb test`, `bb oracle`, `include check`, `declare anchors`, pytest/vitest/build/Playwright, `pytest` del adaptador, `vocab check` y doble compilación con sha256 idéntico. No ejecuto nada.

## FUTURO
El coordinador escribe `REPORT.md`; un humano decide sustituciones de fuentes, sha256 nuevos y equivalencias dudosas. La tarea previa aporta `export-rdf` y el compilador Turtle; la tarea de razonamiento compilará `sh`.

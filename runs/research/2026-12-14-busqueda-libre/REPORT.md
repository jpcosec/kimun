# Búsqueda de texto libre sobre el grafo: qué hay hoy y las tres vías del dueño

2026-12-14. Investigación (sin implementar) de la entrada del drawer
`task-busqueda-de-texto-libre-sobre-el-grafo`: sldb tiene tres búsquedas de texto libre
(`sections_find`, `explore`/`repo_text_search`, `corpus_rank`; ver
`SLDB_1/sala/2026-12-02-migracion-kimun/taxonomia-vs-kimun.md` §«Búsqueda de texto»), y el
dueño propuso evaluar tres vías: embedding, algo tipo JEV y descomposición del texto con
recuperación por query.

## Lo que kimun ya tiene (comprobado)

- **Proposiciones y términos, no texto de cuerpo.** `declare about TÉRMINO` encuentra
  proposiciones que nombran el término; `declare about --path RUTA` lo que está anclado o
  cubierto por `(files …)`; `declare members 'GLOB'` archivos; `declare terms` términos. En un
  proyecto de prueba (`experiment.txt`) con «ornitorrinco» dentro de un párrafo:
  `declare about ornitorrinco` → 0 resultados; `about --path docs/spec.md` → 1 fila (el ancla),
  y `git grep` sí lo encuentra en la línea 5.
- **Títulos de sección ya son proposiciones.** Los lectores emiten `has-section` con el título
  (p. ej. en el desk de deskops); `q`/`sparql` sobre ellas pueden buscar por título (regex en
  SPARQL), aunque hoy no hay un comando de «buscar sección».
- **Consulta sobre el grafo:** `q`/Datalog, `kimun sparql` (SPARQL 1.1 sobre la proyección
  TriG, motor `pyoxigraph`), `graph-*`, `view-data`. Nada de fuzzy ni ranking de texto.
- **Texto crudo del repo:** fuera del grafo, `git grep` (la realidad vive en las fuentes; git
  ya es el sensor de archivo). `code.symbols` sí lee docstrings y firmas de código como
  proposiciones, pero no el cuerpo de un Markdown.

## Las tres vías

1. **Embeddings.** Encaja como **motor derivado del Anillo 2** (`DerivedEngine` con `sync!`,
   `query`, `verify`, `reset!`, `lib/pkg/contracts.cljc`): se reconstruye desde el grafo y no
   tiene autoridad. Sirve para `corpus_rank` y similitud; la decisión 38 fija modelo
   multilingüe sin idioma/plantilla (test `dog/perro/hund`). Costures: modelo (tamaño en el
   jar/bundle, Babashka), qué texto se embebe (¿sólo anclado/secciones, o cuerpo entero?), y
   privacidad si el modelo es remoto. `G3` ya está en el drawer, condicionado a `G1`.
2. **Algo tipo JEV (TypeSafe).** No es recuperación: es un **actor que propone** términos o
   juicios tipados a partir de texto. Encaja con lo que existe: `:proposed`, `(proposals)`,
   `accept-proposal`, `dismiss-proposal`, políticas por `def-hook` y la decisión 9 de
   `drafts/decisiones-pendientes.md` (adaptador tras un puerto; todo entra `:proposed`; permiso
   por proyecto para mandar contenido afuera; devuelve probabilidad y `:why`). Complementa
   normalización de vocabulario (canónicos/SKOS), no busca.
3. **Descomposición del texto y recuperación por query.** Ya existe la mitad: los anclas
   `(at …)` localizan secciones/párrafos y `has-section` ya son proposiciones. Queda decidir si
   se **convierten párrafos en proposiciones** (crece el AST, justo lo que el dueño quiere
   evitar; la compactación de `types compact` mitiga pero no resuelve), o si se hace un
   **índice derivado del Anillo 2** de texto (invertido/TF-IDF) por hash de blob —como la
   caché de lecturas `a463c86a`— que responde búsquedas y ranking sin meter el texto al grafo.
   `repo_text_search` puede ser simplemente `git grep` (o el índice sobre archivos de git).

## Lectura conservadora (para decidir, no decide)

- Lo más barato y fiel al principio 5: **búsqueda de secciones sobre `has-section` ya leído**
  (Datalog/SPARQL) y **texto del repo con `git grep`**; no requiere datos nuevos.
- Si hace falta ranking o fuzzy: **índice de texto derivado del Anillo 2** (reconstruible,
  llaveado por blob de git), no nodos por párrafo.
- Embeddings: sólo si `corpus_rank`/similitud semántica lo pide; motor derivado del Anillo 2 y
  modelo local; `G3` sigue esperando `G1`/`D-G`.
- JEV: puerto de propuestas (`:proposed`), con permiso por proyecto; útil para vocabulario y
  fichas, no sustituye la búsqueda.

## Límites de esta nota

- No se probó `sparql` con `FILTER regex` sobre `has-section` (el adaptador semántico está
  instalado, 17 pruebas, pero no se corrió aquí); la afirmación se apoya en `sparql.cljc` y en
  los `has-section` que emiten los lectores.
- No se mide coste de un índice de texto ni de embeddings sobre el desk real.
- Ninguna de las tres vías se implementó: la entrada del drawer sigue abierta para decisión.

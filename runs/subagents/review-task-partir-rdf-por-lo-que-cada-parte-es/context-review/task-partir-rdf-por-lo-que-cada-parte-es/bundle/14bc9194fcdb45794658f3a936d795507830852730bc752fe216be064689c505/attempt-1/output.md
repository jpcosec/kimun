**REFORMULACION**
- **Propósito:** dejar `rdf` solo como traductor entre el grafo y RDF, y mover el resto de sus piezas a componentes propios, para que el repo siga siendo un Polylith ordenado protegido por `poly`.
- **Resultado:** `iri` y `turtle` se quedan en `rdf`. `engine` y `process` pasan a `semantic-engine`, `shapes` a `shacl`, `reason` a `reasoner`, `sparql` sigue en `sparql`, `embeddings` en `embeddings`, `specir_project` a `specir-rdf`, y `vocab` y `overlaps` a `vocabulary`. Los tests se mueven con su código. Ningún componente que salga de `rdf` tiene más de dos interfaces.
- **Repo:** kimun, rama `refactor/partir-rdf` sobre `main`.
- **Límites:** sin cambio de comportamiento, sin alias de compatibilidad. Se actualizan referencias en código, scripts, projects y docs vigentes, excepto `runs`, `desk`, `docs/v2/drafts` y `bitacora.md`.

**AMBIGUEDADES**
1. "Una interface es un namespace kimun.<brick>.interface o kimun.<brick>.interface.<sub>": no dice si los subnamespaces cuentan como interfaces separadas. Obligaría a inventar el conteo del criterio "más de dos interfaces" de "Done When".
2. "Ningún componente que salga de rdf": no aclara si `vocabulary`, que ya existe y recibe `vocab` y `overlaps`, entra en el criterio.
3. "semantic-engine", "shacl", "reasoner", "specir-rdf": el texto solo marca `vocabulary` como "que ya existe". No dice si los demás existen ni cómo se registran en `projects`. Obligaría a inventar si crearlos.
4. "se mueve la función que lo causa al brick dueño del tema y se anota": no indica dónde se anota ni qué criterio define el dueño del tema.
5. "docs vigentes": no define qué es vigente fuera de la exclusión de `docs/v2/drafts`.
6. "bb test" y "scripts/test_jvm.sh": no dicen qué resultado se espera ni si hay fallos previos admitidos.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** el TaskDoc, `components/rdf`, `components/vocabulary` y las referencias a sus namespaces en código, scripts, projects y docs.
- **Cambios previstos:** crear la rama; mover ficheros y tests según el mapa; reescribir namespaces a `kimun.<brick>.interface`; actualizar requires y referencias; mover la función de cualquier ciclo y anotarla.
- **Dependencias:** los bricks de destino deben existir en la estructura del workspace.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`. Commit como evidencia de cierre.

**FUTURO**
- Un humano decide si los bricks nuevos se crean con esos nombres y si se aceptan los subnamespaces como interfaces.
- Un ejecutor crea los componentes nuevos y registra los proyectos.
- Un humano decide el dueño de cualquier función que cause un ciclo.

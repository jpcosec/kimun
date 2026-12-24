**REFORMULACION**
- **Propósito:** dejar `rdf` solo como traductor entre el grafo y RDF, y dar a cada parte restante un componente con nombre propio, dentro de un Polylith protegido por `poly`.
- **Resultado:** `iri` y `turtle` quedan en `rdf`. `engine` y `process` pasan a `semantic-engine`, `shapes` a `shacl`, `reason` a `reasoner`, `sparql` a `sparql`, `embeddings` a `embeddings`, `specir_project` a `specir-rdf`, y `vocab` y `overlaps` a `vocabulary`. Los tests siguen a su código, no hay alias, y los ciclos se resuelven moviendo la función causante y anotándolo.
- **Repo:** kimun, rama `refactor/partir-rdf` desde `main`.
- **Límites:** sin cambio de comportamiento. Quedan fuera `runs`, `desk`, `docs/v2/drafts` y `bitacora.md`. Hecho cuando ningún componente que salga de `rdf` tenga más de dos interfaces.

**AMBIGUEDADES**
1. "Ningún componente que salga de rdf tiene más de dos interfaces": no define qué componentes "salen" de `rdf` ni si `iri` y `turtle` cuentan. Tampoco dice si un `interface.<sub>` suma como interfaz. Hay que inventar el criterio de conteo.
2. "rdf queda solo como traductor entre el grafo y RDF" frente a "iri y turtle quedan en rdf": no está claro si `turtle` (serialización) entra en el traductor o debería moverse.
3. "docs vigentes": no define qué docs son vigentes. Hay que decidir cuáles se actualizan.
4. "semantic-engine… shacl… reasoner…": no indica si estos bricks existen o hay que crearlos. Que solo "vocabulary, que ya existe" se marque así sugiere que los demás no existen, pero no lo afirma.
5. "specir_project a specir-rdf": no queda claro si el namespace es `kimun.specir-rdf` o `kimun.specir_rdf`.
6. "se mueve la función… al brick dueño del tema y se anota": no dice quién es el dueño de cada función en conflicto, ni dónde se anota (¿en el task, en el código?).
7. "scripts/test_jvm.sh": no consta que exista. Si falta, la validación no se puede ejecutar.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `components/rdf`, `components/vocabulary`, la configuración de `poly`, y búsqueda de `require` que apunten a `rdf` en código, scripts, projects y docs.
- **Cambios previstos:** crear la rama; crear los namespaces `kimun.<brick>.interface` por destino; mover fuentes y tests; reescribir `ns` y `require`; borrar de `rdf` lo movido; anotar los ciclos resueltos.
- **Dependencias:** ordenar los movimientos según el grafo de `require` para evitar ciclos. Las ambigüedades 1–6 deben resolverse antes de mover.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y el conteo de interfaces de los componentes que salen de `rdf`.

**FUTURO**
- **Ejecutor:** crear la rama, mover código, actualizar referencias y correr las validaciones.
- **Humano:** fijar los criterios de las ambigüedades, aprobar los bricks nuevos y confirmar la resolución de ciclos.
- **Cierre:** commit y evidencia de tests, según `closeout_evidence`.

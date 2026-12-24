**REFORMULACION**
- **Propósito:** corregir los bricks de declare según Polylith, donde cada componente tiene un nombre que dice qué es. declare junta once interfaces y eso infla los projects cli, http y mcp.
- **Resultado:** cada interfaz sale a su propio componente (o a un componente con nombre de cosa), sin cambiar comportamiento. Criterio de listo: "Ningún componente que salga de declare tiene más de dos interfaces."
- **Repo:** kimun, rama `refactor/partir-declare`, basada en la de ports.
- **Límites:** solo `components/declare`, sus tests y referencias en código, scripts y docs vigentes. Excluye runs, desk, docs/v2/drafts y bitacora.md.

**AMBIGUEDADES**
1. "Ningún componente que salga de declare tiene más de dos interfaces." No define qué cuenta como interfaz (¿funciones públicas, namespaces, `defprotocol`?). Obligaría a inventar el criterio de medición.
2. "gate y resolve a name-resolution" y "reading y reading-cache a source-reading" fusionan piezas. Chocan con "cada cosa es su propio componente". Obligaría a elegir si se fusionan o se separan.
3. "amend y propagate a amendment" también fusiona dos. Mismo conflicto que el punto 2.
4. "sobre la de ports" no dice si la rama de ports ya está mergeada. Obligaría a inventar la base.
5. "referencias en ... docs vigentes" no define qué es "vigente". Obligaría a decidir qué documentos tocar.
6. Dentro solo figura "components/declare", pero "Rationale" habla de projects cli, http y mcp. No queda claro si sus deps se actualizan. Obligaría a decidir el alcance.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** árbol de `components/declare`, sus namespaces y tests; búsqueda de referencias a cada una de las once interfaces fuera de las exclusiones.
- **Cambios previstos:** crear un componente por destino (declaration, name-resolution, proposition, source-reading, document-editor, doc-generator, amendment, include), mover código y tests, actualizar requires y deps de projects.
- **Dependencias:** rama de ports, y resolver las ambigüedades 2 y 3.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, más conteo de interfaces por componente.

**FUTURO**
- Un nodo ejecutor aplicaría los cambios y produciría el commit y la evidencia de tests.
- Un humano decide la base de la rama y el criterio de interfaces si las ambigüedades no se resuelven antes.

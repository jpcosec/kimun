## REFORMULACION
- **Propósito:** que `kimun doctor` valide SHACL solo sobre las proposiciones vigentes. Una máquina con estado declarado y luego avanzado con `:replaces` no debe violar `sh:maxCount 1` en `spec-status`.
- **Resultado:** el data-graph de `shapes.cljc` excluye las proposiciones reemplazadas (con `support/replaced-ids`, como `machine/standing`), y hay tests que reproducen el caso en shapes y doctor.
- **Repo:** kimun (`components/rdf`, `components/doctor`).
- **Límites:** `shapes-graph` y `export-rdf` quedan fuera de alcance.

## AMBIGUEDADES
1. "el grafo de formas (shapes-graph) y export-rdf, que siguen incluyendo todo": el input no dice si `export-rdf` usa el mismo data-graph. Si lo usa, el cambio le afecta y habría que inventar cómo separarlos.
2. "con kimun.support.interface.support/replaced-ids": no se indica la firma ni qué entrada recibe (¿proposiciones, sesión?). Habría que inventarla.
3. "replaced-ids devuelve la anterior": no aclara si el reemplazo es transitivo (A reemplazada por B, B por C). Habría que inventar la semántica.
4. "la frase del docstring de check-anchors que dice lo contrario se corrige": el texto exacto no aparece, así que la corrección obliga a inventar el contenido.
5. "en un proyecto temporal con sus archivos .clj": no se define el fixture ni su contenido, y habría que inventarlo.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** `shapes.cljc` (data-graph), `machine.cljc` (`standing`), interfaz de `support` (`replaced-ids`), `shapes_test.cljc`, `doctor_test.cljc`, docstring de `check-anchors`.
- **Cambios previstos:** filtrar `:propositions` con `replaced-ids` antes de compilar el data-graph; añadir test de shapes (dos valores con `sh:maxCount 1`, el segundo con `:replaces` del primero, sin resultados, y control sin `:replaces` con violación); añadir test de doctor en proyecto temporal sin `shapes/Violation`; corregir el docstring.
- **Dependencias:** `support/replaced-ids` y `machine/standing` como referencia de comportamiento.
- **Validaciones futuras:** `bb lint`, `bb test kimun.doctor.doctor-test`, `bb test kimun.rdf.shapes-test`.

## FUTURO
- Un humano decide si `export-rdf` debe seguir incluyendo las reemplazadas, en caso de que comparta el data-graph.
- El ejecutor produce el commit y la evidencia de tests del closeout.

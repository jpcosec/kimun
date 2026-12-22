## REFORMULACION

- **Propósito:** que `kimun doctor` valide SHACL solo sobre las proposiciones vigentes. Las reemplazadas por otra con `:replaces` deben quedar fuera, para que una máquina con estado declarado y luego avanzado no viole `sh:maxCount 1`.
- **Resultado:** el data-graph de `shapes.cljc` excluye las proposiciones reemplazadas (vía `replaced-ids`) antes de compilar. Hay tests nuevos en `shapes_test` y `doctor_test`, y `bb lint` más los dos namespaces de test quedan en verde.
- **Repo:** `kimun`, componentes `rdf` y `doctor`.
- **Límites:** fuera de alcance el grafo de formas (`shapes-graph`) y `export-rdf`.

## AMBIGUEDADES

1. Cita: "la frase del docstring de check-anchors que dice lo contrario se corrige". Obliga a inventar la ubicación de ese docstring, que no está en el Scope, y su texto actual.
2. Cita: "Así vale para toda llamada a validate-shapes (doctor, SDK y operational-value)". El efecto en SDK y operational-value no aparece en Scope ni en Validation; no se sabe si debe verificarse.
3. Cita: "Medido el 2026-12-22: la sesión que abre el doctor conserva :replaces". La medición no tiene evidencia en el input; obliga a asumirla como cierta.
4. Cita: "kimun.support.interface.support/replaced-ids, como hace kimun.scxml.machine/standing". No se indica si `replaced-ids` es API pública ni cómo trata cadenas de reemplazo (A por B, B por C).
5. Cita: "en un proyecto temporal con sus archivos .clj". Obliga a inventar el fixture: qué archivos, qué spec y qué comando dispara el doctor.
6. Cita: "una relación con sh:maxCount 1 y dos valores". No se dice si el test usa `op-ok -> spec-status` o un caso genérico.
7. Cita: "(principio 7)" en el Rationale. El texto del principio no está en el input.

## DRY-RUN

- **Lecturas previstas:** `shapes.cljc` (data-graph), `shapes_test.cljc`, `doctor_test.cljc`, `replaced-ids` en support, `standing` en scxml como referencia, y el docstring de `check-anchors` (ubicación por confirmar).
- **Cambios previstos:** en data-graph, filtrar `:propositions` con `replaced-ids` antes de compilar; añadir test de shapes (con y sin `:replaces`); añadir test de doctor en proyecto temporal; corregir el docstring indicado.
- **Dependencias:** `rdf` depende de `support`; `doctor` depende de `rdf`; el cambio alcanza a los llamadores de `validate-shapes`.
- **Validaciones futuras:** `bb lint`, `bb test kimun.rdf.shapes-test`, `bb test kimun.doctor.doctor-test`, y comprobar que sin `:replaces` la violación sigue apareciendo.

Nada de lo anterior se ha ejecutado.

## FUTURO

- Un ejecutor produce el parche, los tests nuevos y el commit con la evidencia de `tests` y `commit`.
- Un humano decide si el alcance se amplía a SDK y operational-value.
- Un humano decide el criterio para cadenas de reemplazo.
- Un humano confirma la ubicación del docstring de `check-anchors` y si la medición del 2026-12-22 sigue vigente.

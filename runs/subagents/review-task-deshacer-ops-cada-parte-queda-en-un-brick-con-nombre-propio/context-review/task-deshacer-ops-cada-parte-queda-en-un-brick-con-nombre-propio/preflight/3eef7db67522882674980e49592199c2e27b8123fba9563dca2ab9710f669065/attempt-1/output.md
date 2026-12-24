## REFORMULACION
- **Propósito:** eliminar el brick `ops` de Polylith y reubicar cada una de sus partes en un componente con nombre funcional, porque `ops` agrupa por rol técnico y reúne 21 bricks.
- **Resultado:** `components/ops` deja de existir, sus partes quedan en bricks nuevos (envelope, contrib, include, sldb-v1, vocabulary, declaration-files, search, reference, project-writer, sdk, pdf, pkg), los tests se mueven con su código y ningún archivo vigente nombra `kimun.ops`. El comportamiento no cambia.
- **Repo:** kimun.
- **Límites:** fuera de alcance `runtime`, `ports` y `declare`, y cualquier cambio en la CLI o en el formato de respuestas.

## AMBIGUEDADES
1. "Fuera: cambiar … runtime, ports y declare" frente a "declaration-files (ops.declare)". No queda claro si `ops.declare` se mueve (sí, según Implementation Path) o si el brick `declare` queda intacto. Habría que decidir si se toca.
2. "sdk (el resto de ops.sdk)". El nombre `sdk` describe un rol técnico, lo que contradice el Rationale ("un componente tiene un nombre que dice qué es"). Habría que inventar un nombre funcional.
3. "ningún archivo vigente". La Scope no define qué es "vigente". Habría que decidir si cuentan los docs históricos, los ADR o los planes.
4. "poly check y las dos suites pasan" frente a Validation, que lista cuatro comandos (incluido `bb lint`). Habría que decidir si `bb lint` es requisito de cierre.
5. Ubicación de `session` y `workspace-io`. Se citan como causa del ciclo, pero no tienen destino en el mapa. Habría que inventarlo.
6. Actualización de los `deps` de los projects cli, http y mcp. El texto no lo menciona, aunque el resultado lo exige. Habría que suponerlo.
7. `closeout_evidence` pide `commit`, pero Done When no lo exige. No sé si el commit es parte del cierre.

## DRY-RUN
Un ejecutor futuro, hipotéticamente y sin ejecutar nada:
- **Lecturas:** árbol de `components/ops`, `poly/` y los `deps.edn` de cli, http y mcp; grep de `kimun.ops` para inventariar referencias.
- **Cambios previstos:** crear un directorio por brick nuevo; mover archivo y test de cada namespace según el mapa; reescribir `ns`, `require` y alias; actualizar los deps de los projects; reemplazar referencias en docs vigentes; borrar `components/ops` al final.
- **Dependencias:** `vocabulary` y `declaration-files` dependen de `rdf` y `declare`; el ciclo se detecta con `poly check`.
- **Validaciones futuras, en este orden:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y grep de `kimun.ops` sin resultados en vigentes.

## FUTURO
- Un humano decide el nombre funcional de `sdk` y la ubicación de `session` y `workspace-io`.
- Un humano decide qué cuenta como "vigente" y si `bb lint` y el commit son requisitos de cierre.
- Un nodo ejecutor realiza el movimiento y las validaciones una vez resueltas las decisiones anteriores.

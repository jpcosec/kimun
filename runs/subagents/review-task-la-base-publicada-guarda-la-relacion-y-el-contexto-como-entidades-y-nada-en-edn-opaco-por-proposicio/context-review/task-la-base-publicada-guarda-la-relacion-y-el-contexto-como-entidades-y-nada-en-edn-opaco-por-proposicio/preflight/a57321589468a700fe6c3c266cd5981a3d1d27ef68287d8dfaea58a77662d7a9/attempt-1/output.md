## REFORMULACION
- **Propósito:** que la base publicada por graph-store represente relaciones y contextos como entidades, sin EDN opaco por proposición. Es el corte T1 (D1 + D6a) del plan del grafo contextual.
- **Resultado:** `:prop/r` y `:prop/context` como refs a entidades; entidades `:rel/*` y `:context/*`; `:prop/source` en lugar de `:prop/source-file`; atributos para lo que hoy va a extra-edn; sin `:prop/extra-edn` ni `:anchoring/extra-edn`. Abrir un proyecto devuelve el mismo grafo de mapas. Se sube `schema-version` y una base anterior se rehace desde los archivos.
- **Repo:** kimun. Toca `components/database`, `components/graph-store` y, solo si se comparte, `datom-mapping`.
- **Límites:** fuera la vista `:mem` de graph-query y translate, la cabeza/cas/retractEntity, RAB, fuente/revisión/ocurrencia, la jerarquía de contextos y cualquier atributo de sentido o verdad.

## AMBIGUEDADES
1. "dar atributo a cada cosa que hoy va a extra-edn (medido en este repo: :source, :a y :b con :iri o literal no string)": la medición no está en el input y no se dan los nombres de los nuevos atributos (para `:iri`, literales, `:source`). Habría que inventarlos.
2. "`:prop/source` en vez de `:prop/source-file`" y "sacar relaciones y contextos de `:blob/*`": no se define el mapeo de `source-file` a `source` ni qué contiene `:blob/*`. Habría que inventar ambos.
3. "subir schema-version" y "se aparta y se rehace": no hay número de versión ni mecanismo de apartado.
4. "lo no declarado crea la entidad sin más datos": no se dice cómo se identifica una entidad no declarada en el lookup por `:entity/id`.
5. "lo que haga falta en datom-mapping solo si lo comparten": el criterio de "compartir" no está definido.
6. "ida y vuelta del grafo de este repo o de un fixture": el caso de prueba queda abierto.
7. "el grafo leído de la base es igual al escrito": no se precisa si la igualdad compara refs, ids o mapas resueltos.
8. "como ya pasa cuando no abre": afirma un comportamiento actual que el input no permite verificar.

## DRY-RUN
(hipotético, sin ejecutar)
- **Lecturas:** docs/v2/drafts/diseno-grafo-publicado-crab.md (§2, §3, §4, §7, §8.2-8.3); `runs/research/2026-12-28-crab-datomic/medir.clj` (crab-schema); core.cljc y stored.cljc actuales; tests existentes.
- **Cambios previstos:** esquema en core.cljc con refs, entidades rel/context y `source`, más `schema-version` incrementado. En stored.cljc: escritura con lookup refs, lectura de vuelta al mismo mapa y borrado de extra-edn. Tests nuevos: ida y vuelta, consulta Datalog que une proposición y relación por ref, y apertura de una base de versión anterior.
- **Dependencias:** el documento de diseño y crab-schema ya probado. No toca `:mem` ni translate.
- **Validaciones futuras:** `scripts/test_jvm.sh kimun.database kimun.graph-store kimun.datom-mapping`; `bb lint`; búsqueda de `extra-edn` en esquema y src sin resultados; tests nuevos en verde.

## FUTURO
- Un humano o un nodo de diseño debe fijar los nombres de atributos para iri, literales y source (ambigüedad 1).
- Un humano debe fijar el mapeo `source-file`→`source` y el contenido de `:blob/*` (ambigüedad 2).
- Un humano debe fijar el número de versión y el mecanismo de apartado (ambigüedad 3).
- Un humano debe decidir si `datom-mapping` se toca y el caso de prueba (ambigüedades 5 y 6).
- El criterio de igualdad debe quedar en la spec antes de ejecutar (ambigüedad 7).

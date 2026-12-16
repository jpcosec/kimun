## REFORMULACION

Tarea ejecutable de código en `/home/jp/proyectos/kimun`; no es agregado ni paquete. Propósito: cumplir la decisión 24 reescribiendo el mapeo de `:how` sobre PROV-O. Resultado: al exportar a RDF, cada `:how` de una proposición produce su forma PROV: `:declared` → `prov:wasAttributedTo` del autor con actividad de declaración (`archivo:línea`); `:observed` → `prov:wasGeneratedBy`; `:calculated` → `prov:wasGeneratedBy` de la actividad de cálculo; `:proposed` → `prov:wasGeneratedBy` de la actividad del hook `:propose`. `kimun:how` se conserva como índice. Límites: tocar `components/rdf/src/kimun/rdf/turtle.cljc` (tabla de mapeo `:to` por `:how`) y sus tests; actualizar filas 24/31/35 de `docs/v2/drafts/preguntas-abiertas.md` solo si cambia el mapeo; no tocar el `:how` interno de `graph/db`. Cierre: test con una proposición de cada `:how`, cada una con tripleta PROV hacia `prov:Activity`/`prov:Agent` tipada; `bb lint` y `bb test kimun.rdf` verdes.

## AMBIGUEDADES

1. «la retracción no existe como prov:wasInvalidatedBy» aparece en Rationale, pero Goal, Scope y Done When no la incluyen. Obligaría a inventar si `prov:wasInvalidatedBy` entra en alcance, qué `:how` la representa y cómo probarla.
2. «`:declared` → prov:wasAttributedTo del autor con la actividad de declaración (archivo:línea)»: PROV-O relaciona `wasAttributedTo` con agente, no con actividad. Obligaría a inventar si se usa atribución calificada, qué actividad y cómo modelar `archivo:línea`.
3. «actividad de cálculo (p.ej. owlrl)» y «actividad del hook `:propose`» no fijan URI, tipo ni fuente de esos datos. Obligaría a inventar identificadores y cómo obtenerlos del grafo.
4. «fila 24/31/35 si cambia algo del mapeo» no define qué cambio exige actualizar cada fila. Obligaría a inventar el criterio editorial.

## DRY-RUN

Lecturas previstas: TaskDoc, `turtle.cljc`, tests de `kimun.rdf`, `resources/kimun/vocab/prov.clj` y filas 24/31/35 del documento de preguntas. Cambios previstos: ampliar la tabla de mapeo `:how`→tripletas PROV para los cuatro valores, conservar `kimun:how`, asegurar tipado de actividad/agente y añadir fixture/test con una proposición por `:how`; actualizar documentación solo si cambia el mapeo. Dependencias: vocabulario PROV existente, ruta de exportación RDF y metadatos de actividad disponibles para cálculo/declaración/hook; `graph/db` permanece intacto. Validaciones futuras: ejecutar `bb lint` y `bb test kimun.rdf`, y revisar que el test cubra las cuatro tripletas y tipos. Nada se ejecuta ahora.

## FUTURO

Un humano debe resolver las ambigüedades anteriores (alcance de retracción, modelado de actividad de declaración, URIs/fuente de actividades y criterio documental). Otro ejecutor implementará y abrirá el cambio; CI aportará resultados y el dueño aceptará o pedirá ajustes.

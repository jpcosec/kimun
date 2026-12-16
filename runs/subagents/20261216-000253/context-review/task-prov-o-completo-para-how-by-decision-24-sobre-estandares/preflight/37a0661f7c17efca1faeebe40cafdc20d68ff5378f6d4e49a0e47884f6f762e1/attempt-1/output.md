## REFORMULACION

Encargo: en el repo `/home/jp/proyectos/kimun`, ampliar la exportación RDF de proposiciones para que cada `:how` tenga forma PROV-O completa en `components/rdf/src/kimun/rdf/turtle.cljc`, manteniendo `kimun:how` como índice. Resultado: al exportar, `:declared` emite `prov:wasAttributedTo` del autor con actividad de declaración (archivo:línea); `:observed` conserva `prov:wasGeneratedBy` de la lectura; `:calculated` emite `prov:wasGeneratedBy` de la actividad de cálculo (p. ej. owlrl); `:proposed`, `prov:wasGeneratedBy` de la actividad del hook `:propose`. Límites: tocar solo `turtle.cljc` y sus tests; actualizar filas 24/31/35 de `docs/v2/drafts/preguntas-abiertas.md` si cambia el mapeo; no modificar el `:how` interno de graph/db. Cierre: test con una proposición de cada `:how` que verifique el triple PROV hacia `prov:Activity`/`prov:Agent` tipados, más `bb lint` y `bb test kimun.rdf` verdes.

## AMBIGUEDADES

1. «`:declared → prov:wasAttributedTo del autor con la actividad de declaración (archivo:línea)`»: no especifica el IRI/nodo de la actividad ni si el autor es agente ya existente. Obligaría a inventar formato de identificador y tipado.
2. «`:calculated → prov:wasGeneratedBy la actividad de cálculo (p.ej. owlrl)`»: «p.ej.» deja abierto qué actividad usar para cálculos distintos de owlrl. Obligaría a inventar una convención general.
3. «`:proposed → prov:wasGeneratedBy la actividad del hook :propose`»: no define cómo se identifica esa actividad. Obligaría a inventar su nodo.
4. «`:proposed … actividad del hook :propose`» frente al Rationale «la retracción no existe como prov:wasInvalidatedBy»: no queda claro si implementar retracción o solo documentarla. Obligaría a decidir alcance.
5. «fila 24/31/35 si cambia algo del mapeo»: condición abierta. Obligaría a inventar criterio de actualización.

## DRY-RUN

Lecturas previstas: `turtle.cljc`, sus tests, `resources/kimun/vocab/prov.clj`, definiciones de `:how` en graph/db (solo lectura) y filas 24/31/35. Cambios previstos: ampliar tabla `:to` por `:how` y emitir triples PROV; añadir fixture/test con los cuatro casos. Dependencias: vocabulario PROV existente e identificadores de actividad disponibles. Validaciones futuras: `bb lint`, `bb test kimun.rdf`, test nuevo.

## FUTURO

El nodo produce código, test y posible edición del documento de preguntas; un humano decide las convenciones de identificadores PROV señaladas en ambigüedades si no las resuelve el ejecutor.

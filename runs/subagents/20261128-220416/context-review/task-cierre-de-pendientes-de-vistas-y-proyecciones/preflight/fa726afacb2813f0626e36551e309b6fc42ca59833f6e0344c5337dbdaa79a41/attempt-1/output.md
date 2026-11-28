## REFORMULACION
Encargo ejecutable (`task.code`, no agregado) en el repo `/home/jp/proyectos/kimun`: cerrar pendientes detectados en tres reportes del 2026-11-28. Resultado: `kimun view export` verifica la vuelta e informa `:projection` (con `:lost`); `render-view` incorpora `:looked` y `NotationView` muestra el resumen Mire; `graph-db` delega la referencia canónica en `declared-anchors/endpoint-ref`; Datalog expone `:proposition/how` y `:proposition/by`; una e2e cubre autor en hover del documento. Límites: tocar los archivos y tests citados; fuera de alcance cambiar formatos existentes salvo agregar claves.

## AMBIGUEDADES
1. “render-view trae :looked y NotationView muestra el resumen Mire”: no define forma de `:looked`, texto “Mire” ni contrato del formateador; obliga a inventar API y formato.
2. “graph-db/node->ref delega en kimun.surface.declared-anchors/endpoint-ref (plugins puede requerir surface)”: “puede” no decide dependencia ni firma; obliga a elegir arquitectura.
3. “usar export-check”: no indica ubicación, firma ni semántica; obliga a inventar su invocación.
4. “aparece 'declarada (sin autor)' o el autor del fixture”: no identifica fixture, selector, tramo ni criterio alternativo; obliga a inventar expectativa e2e.
5. “datalog: db->datoms agrega atributos :proposition/how y :proposition/by” frente a “proyecta :how y :by”: nombres inconsistentes; obliga a decidir claves finales.

## DRY-RUN
Lecturas: TaskDoc, reportes citados, `core_plugins.cljc`, `notation.cljc`, `graph_db.cljc`, `declared_anchors.cljc`, `datalog.cljc`, esquema, `projectionText.js`, `NotationView.jsx`, `document.spec.js` y tests. Cambios previstos: export con `export-check`; propagar `:looked`; centralizar `node->ref`; añadir datoms de autoría/origen; ampliar e2e. Dependencias: Babashka, pod treesitter, Node/npm, Playwright, esquema Datalog y formateador existente. Validaciones futuras: `bb lint`, tests Clojure indicados, pytest del bridge, `npm test`, build y e2e. Sin ejecutar nada.

## FUTURO
El ejecutor futuro producirá diff, tests y evidencia de validación; el nodo integrador consumirá los reportes y el resultado. Un humano decidirá la aprobación, las resoluciones concretas de las ambigüedades y si se acepta la dependencia `plugins → surface`.

## REFORMULACION

Propósito: que declarar una relación entre dos nodos desde la vista de grafo cueste casi lo mismo que subrayar, con relaciones libres (docs/v2/drafts/diseno-vistas-y-grafo.md §2 y §1). Resultado: en /home/jp/proyectos/kimun/prototypes/kimun-web, conectar dos nodos (onConnect) o seleccionarlos y pulsar "Relacionar"; diálogo con relación libre (autocompleta existentes; si es nueva pide docstring y declara `relation`), archivo destino `kimun/*.clj` (defecto `kimun/notas.clj`), formas enviadas con `declare-add!` y `expected_hash`, y refresco del grafo. Límites: dentro GraphView.jsx, RelationDialog.jsx, kimunClient.js, server.py solo si falta `expected_hash`, tests vitest del armado y una e2e; fuera borrar/editar proposiciones existentes. Es tarea ejecutable (`task.code`), no agregado.

## AMBIGUEDADES

1. "validado contra kimun/*.clj" — no dice qué validación (glob, existencia, permisos). Obliga a inventar la regla.
2. "con los mapas del localizador en EDN" — formato de esos mapas no especificado. Obliga a inventar su estructura.
3. "si es nueva pide su docstring" — criterio de "nueva" (match exacto, mayúsculas) no definido. Obliga a inventar la comparación.
4. "mas las presentes en la vista" — cómo fusionar/deduplicar con `(relations)` no se indica. Obliga a inventar el merge.
5. "un termino se escribe como simbolo con su nombre" — nombres con espacios o caracteres especiales sin regla. Obliga a inventar escapado.
6. Goal: "con el hash esperado de ese archivo" frente a "expected_hash se omite si el archivo no existe" — tensión no resuelta. Obliga a decidir precedencia.

## DRY-RUN

Lecturas: TaskDoc, diseno-vistas-y-grafo, GraphView.jsx, RelationDialog.jsx, kimunClient.js, bridge/server.py, tests vitest, e2e; endpoints /api/graph, /api/author/document, /api/author/declare, /api/eval. Cambios previstos: modo conectar, diálogo, armado de formas, envío con `expected_hash`, manejo 409 con Recargar, refresco view-data. Dependencias: task-control-de-conflictos-al-guardar, task-web-vista-de-grafo-por-foco. Validaciones futuras: `npm test && npm run build && test:e2e` con KIMUN_POD, y pytest del bridge con memcap/flock. Sin ejecutar nada.

## FUTURO

El ejecutor decide detalles de implementación y si toca server.py; un humano revisa, mergea y valida la e2e; nodos posteriores cubrirán editar/borrar proposiciones; el Board enruta rituales.

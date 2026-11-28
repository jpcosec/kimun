## REFORMULACION
Propósito: permitir declarar una relación entre dos nodos del grafo web sin editar diagramas completos. Resultado: en la vista de grafo se eligen o arrastran dos nodos, se abre un diálogo, se elige o crea una relación libre, se arman las formas `(relation ...)` si es nueva y `(R A B)`, y se envían con `declare-add!` y `expected_hash` al archivo `kimun/*.clj` elegido (por defecto `kimun/notas.clj`); luego se refresca el grafo. Repo: `/home/jp/proyectos/kimun`, superficies `prototypes/kimun-web` (`GraphView.jsx`, `RelationDialog.jsx`, `kimunClient.js`, `bridge/server.py` condicional, tests vitest/e2e). Límites: fuera borrar o editar proposiciones; el bridge solo se toca si falta `expected_hash`. Aceptación: e2e en proyecto temporal con dos términos, relation y proposición en `notas.clj`, y arista visible.

## AMBIGUEDADES
1. “se seleccionan dos nodos (o se arrastra de uno a otro)” frente a “Modo conectar en React Flow (onConnect) o seleccionar dos nodos y boton 'Relacionar'”: no queda claro si se exigen ambas interacciones o basta una; obligaría a inventar UX y cobertura.
2. “A y B como simbolo si son terminos o (at "ruta" loc...) si son anclajes”: no define cómo representa el nodo un término/anclaje ni la forma de `ruta`/`loc`; obligaría a inventar el mapeo.
3. “el archivo kimun/*.clj elegido (por defecto kimun/notas.clj)”: no describe selector, validación ni listado de archivos; obligaría a inventar esa interfaz.
4. “expected_hash ... o vacio si no existe”: no aclara si “vacío” es `null`, `""` u omisión, ni el contrato de `decompose-doc`; obligaría a inventar el payload.
5. “409 mostrar conflicto y recargar”: no dice qué recargar (grafo, diálogo, archivo); obligaría a inventar el flujo.
6. “combobox con las de /api/graph o (relations)”: no fija endpoint ni formato de respuesta; obligaría a inventar la normalización.

## DRY-RUN
Lecturas hipotéticas: `GraphView.jsx`, `RelationDialog.jsx`, `kimunClient.js`, `server.py`, endpoints de grafo y tests existentes. Cambios previstos: interacción de conexión/selección, diálogo, cliente HTTP, paso condicional de `expected_hash`, tests vitest y e2e. Dependencias: `task-control-de-conflictos-al-guardar`, `task-web-vista-de-grafo-por-foco`, React Flow, `declare-add!`, `decompose-doc` y bloqueo del bridge. Validaciones futuras: `npm test`, `npm run build`, e2e con `KIMUN_POD` y pytest del bridge. Sin ejecutar nada.

## FUTURO
El nodo ejecutor implementará lo anterior; un humano resolverá las ambigüedades de UX y contrato; las tareas dependientes aportan manejo de conflictos y vista de grafo; la e2e decide la aceptación.

## REFORMULACION
Encargo ejecutable (task.code, no agregado): en la web Kimun, desde la vista de grafo, permitir seleccionar/arrastrar dos nodos y declarar una proposición `R A B` con relación libre (autocompletando existentes; si es nueva, pedir docstring y declararla con `relation`). Se escribe vía `declare-add!` en un archivo `kimun/*.clj` elegido (defecto `kimun/notas.clj`) con el `expected_hash` correspondiente, y el grafo se refresca. Dentro: `GraphView.jsx`, nuevo `RelationDialog.jsx`, `kimunClient.js`, `server.py` solo si falta pasar `expected_hash`, tests vitest del armado y una e2e. Fuera: borrar/editar proposiciones. Resultado observable: e2e en proyecto temporal conecta dos términos con relación nueva, el archivo contiene `relation` y proposición, y la arista aparece.

## AMBIGUEDADES
1. "el archivo kimun/*.clj elegido (por defecto kimun/notas.clj)" — no fija raíz ni base de resolución; obligaría a inventar si es relativo al proyecto o al cwd del server.
2. "se escribe (at \"ruta\" loc1 loc2 ..) con los mapas del localizador en EDN" — no especifica forma exacta de los mapas ni orden; obligaría a inventar el EDN serializado.
3. "un anclaje at:<ruta>#[loc..]" — no define parsing de esa cadena ni tolerancia a formatos; obligaría a inventar el parser.
4. "las relaciones existentes salen de POST /api/eval con (relations)" — no da forma del payload ni de la respuesta; obligaría a inventar el contrato.
5. "otras clases no se pueden conectar" — no indica cómo clasificar término/anclaje desde los datos del nodo; obligaría a inventar la detección.
6. "autocompleta las existentes" — no aclara fuente exacta ni merge con las de la vista; obligaría a inventar prioridad.
7. "expected_hash ... o vacio si no existe" vs "se omite si el archivo no existe" — tensión vacío/omitido; obligaría a decidir cuál vale.

## DRY-RUN
Lecturas previstas: `GraphView.jsx`, `kimunClient.js`, `bridge/server.py`, tests existentes. Cambios: añadir modo conectar (onConnect) y botón; crear `RelationDialog.jsx`; ampliar cliente; condicionar `server.py` a `expected_hash`; tests vitest de la forma y e2e. Dependencias: `task-control-de-conflictos-al-guardar`, `task-web-vista-de-grafo-por-foco`. Validaciones futuras: `npm test`, `npm run build`, e2e con `KIMUN_POD`, y pytest del bridge (sin ejecutar).

## FUTURO
Otro nodo/humano debe resolver: raíz de `kimun/*.clj`, contrato exacto `/api/eval (relations)` y de `GET /api/author/document`, esquema EDN del localizador y del parser `at:`, y clasificación término/anclaje en el grafo.

## REFORMULACION
**Propósito:** permitir explorar el grafo desde un foco concreto —una ref, una query o una vista— agrupado por jerarquía, porque “El grafo entero no se lee”.
**Resultado:** una vista `graph` en `prototypes/kimun-web` que consulta `/api/view`, dibuja con React Flow nodos agrupados por `:parent`, ofrece profundidad, dirección, filtros, query Datalog, selección con `RefLink` y doble clic para re-centrar.
**Repo:** `prototypes/kimun-web`.
**Límites:** dentro, `GraphView.jsx`, `src/graph/`, `viewData` en `kimunClient.js`, tests vitest y e2e; fuera, notaciones. Depende de `task-vistas-como-query-con-jerarquia` y `task-web-navegacion-por-referencias`. Es una tarea de código ejecutable, no un agregado.

## AMBIGUEDADES
1. “recibe una ref (foco) o una vista declarada”: no define cómo una vista declarada se convierte en foco/spec ni la precedencia; obligaría a inventar parámetros y resolución.
2. “controles de profundidad, direccion, filtro de relaciones y tipos”: no fija valores de dirección, defaults ni persistencia en URL; obligaría a inventar su semántica.
3. “acciones abrir aqui/al lado”: no concreta rutas, panel dividido ni comportamiento de navegación; obligaría a inventar la interacción.
4. “extendido con las relaciones que hagan falta”: no enumera relaciones ni datos del proyecto temporal; obligaría a inventar el fixture e2e.

## DRY-RUN
**Lecturas previstas:** TaskDoc; `docs/v2/drafts/diseno-vistas-y-grafo.md` §2 y §3.3; tareas dependientes y sus tests; `GraphWorkspace.jsx`; `src/graph/`; `kimunClient.js`; registro de vistas/rutas; `e2e/support/tempProject.js`; `package.json`.
**Cambios previstos:** crear `GraphView.jsx`; adaptar `toFlowElements` para grupos anidados y layout elkjs; pintar aristas; añadir controles, query y aviso `:truncated`; selector `/api/views`; `viewData` contra `/api/view`; registrar la vista, retirar `GraphWorkspace`; tests vitest y e2e adaptada.
**Dependencias:** API `/api/view` y `/api/views`, `RefLink`, registro de vistas, `elkjs`.
**Validaciones futuras:** `npm test`, `npm run build` y la e2e indicada con `KIMUN_POD=...`; no ejecutadas.

## FUTURO
La API y el registro de vistas los aportan los nodos dependientes; la instalación de `elkjs` y la disponibilidad del binario del pod condicionan la validación. Un humano decide la aceptación visual/funcional tras las validaciones.

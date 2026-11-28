## REFORMULACION
Propósito: construir en `prototypes/kimun-web` una vista web de grafo por foco que permita explorar la vecindad de una ref o una query, agrupada por jerarquía. Resultado: `GraphView.jsx` (sustituye `GraphWorkspace.jsx`), transformación a React Flow con grupos `:parent`, layout jerárquico, controles de profundidad/dirección/relaciones/tipos, query Datalog, selección con `RefLink` y re-centrado por doble clic. Repo: proyecto `kimun`, prototipo web. Límites: quedan fuera las notaciones; el nodo es ejecutable, no agregado.

## AMBIGUEDADES
1. “viewData(spec) en el cliente -> POST /api/view”: no se define el esquema de `spec` ni la respuesta; obligaría a inventar contrato, parámetros y errores.
2. “layout jerárquico con elkjs (layered...)” y antes “elkjs o dagre”: la elección final no está cerrada; obligaría a inventar dependencia y configuración.
3. “relaciones (multi-select de las presentes), tipos”: no se especifica de dónde salen las listas ni su formato; obligaría a inventar campos de respuesta.
4. “color por relacion raiz”: no se define “relación raíz”; obligaría a inventar una regla de derivación.
5. “Registrar la vista con accepts para cualquier ref”: no se indica el mecanismo ni el archivo de registro; obligaría a inventar API interna y criterio de aceptación.
6. “reemplaza GraphWorkspace.jsx”: no aclara si se elimina, renombra o mantiene compatibilidad; obligaría a inventar migración y rutas.
7. “un termino del proyecto temporal”: no se define fixture ni proyecto temporal; obligaría a inventar datos e2e deterministas.

## DRY-RUN
Lecturas futuras: TaskDoc, `GraphWorkspace.jsx`, `src/graph/`, `kimunClient.js`, tests vitest, e2e y contratos `/api/view` y `/api/views`. Cambios previstos: crear `GraphView.jsx`; adaptar `toFlowElements` para grupos/parentId y layout; añadir `viewData`; construir panel de controles, selector de vistas, selección/RefLink y re-centrado; adaptar tests. Dependencias: endpoints de vista, React Flow, motor de layout y componentes de navegación. Validaciones futuras: `npm test`, `npm run build` y e2e con pod.

## FUTURO
Otro nodo o humano debe cerrar contratos de `/api/view` y `/api/views`, elegir motor de layout, definir formato de relaciones/tipos y “relación raíz”, establecer el registro de vistas y preparar el fixture e2e.

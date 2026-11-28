REFORMULACION
Tarea ejecutable, no agregado. Propósito: sustituir GraphWorkspace por una vista web `graph` focalizada, que parta de una ref o de una vista declarada, consulte `/api/view` y dibuje la vecindad con React Flow. Resultado: `GraphView.jsx`; transformación `toFlowElements` con grupos `:parent`, layout jerárquico elkjs y aristas etiquetadas/coloreadas por relación raíz; controles de profundidad, dirección, relaciones, tipos, query Datalog y aviso de truncado; selector de vistas; selección con RefLink (“abrir aquí/al lado”) y doble clic para re-centrar; alta en el registro de vistas que acepte cualquier ref; tests y e2e adaptada. Repo: `/home/jp/proyectos/kimun`, superficie `prototypes/kimun-web`. Límites: quedan fuera las notaciones; se asume integrada `task-vistas-como-query-con-jerarquia` y disponible el registro de `task-web-navegacion-por-referencias`.

AMBIGUEDADES
1. “recibe una ref (foco) o una vista declarada”: no define formato de URL/params ni precedencia; obligaría a inventar el contrato de entrada.
2. “controles de profundidad, direccion”: no fija semántica exacta de profundidad ni valores de dirección; obligaría a inventar comportamiento.
3. “filtro de relaciones y tipos”: no aclara si “tipos” son tipos de nodo, de relación o ambos; obligaría a inventar el filtrado.
4. “campo de query Datalog”: no especifica cómo se combina con foco/profundidad ni validación/errores; obligaría a inventar su integración.
5. “extendido con las relaciones que hagan falta”: no concreta fixture ni relaciones; obligaría a inventar datos e2e.
6. “Registrar la vista con accepts para cualquier ref”: no detalla el esquema `accepts`; obligaría a inventar la API del registro.

DRY-RUN
Lecturas: TaskDoc, documento de diseño citado, tareas dependientes y sus tests, `/api/view` y `/api/views`, registro de vistas, `GraphWorkspace.jsx`, `kimunClient.js`, `src/graph/`, `e2e/graph-and-catalog.spec.js`, `tempProject.js`, `package.json`. Cambios previstos: crear `GraphView.jsx`; adaptar transformación/layout; añadir `viewData`; registrar ruta `graph`; eliminar `GraphWorkspace.jsx`; adaptar e2e y añadir tests vitest. Dependencias: elkjs, endpoints y registro existentes. Validaciones futuras: `npm test`, `npm run build` y e2e con `KIMUN_POD` indicado, sin ejecutar ahora.

FUTURO
Otros nodos deben entregar `/api/view`, `/api/views`, el registro de vistas y el proyecto temporal ampliado. Un humano decide cómo resolver las ambigüedades y acepta el resultado.

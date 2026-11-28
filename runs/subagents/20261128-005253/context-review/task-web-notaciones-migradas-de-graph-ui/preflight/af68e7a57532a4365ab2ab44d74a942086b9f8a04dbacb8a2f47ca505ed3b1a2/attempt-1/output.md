## REFORMULACION
Propósito: migrar a kimun-web los módulos de dibujo de notaciones ya probados en graph_ui, sin rehacerlos. Resultado: copias anotadas en `prototypes/kimun-web/src/notation/`, tests portados a vitest, `NotationView.jsx`, cliente, botón “Ver como notacion” en GraphView y una e2e. Repo: kimun; fuentes en `/home/jp/proyectos/SLDB_1/UIs/graph_ui`. Límites: dentro, copiar/adaptar solo imports, portar tests sin cambiar aserciones, integrar React y descargas YAML/SVG; fuera, editar diagramas. Validación: `npm test`, `npm run build` y e2e con `KIMUN_POD=...`. Cierre: tests portados pasan, e2e encuentra rótulos statechart/hierarchy y el YAML descargado contiene `type:`.

## AMBIGUEDADES
1. “selector con las diez de /api/notations”: no se define contrato, ids ni etiquetas; obligaría a inventar la forma de la respuesta y el mapeo del selector.
2. “src/services/kimunClient.js”: no se aclara si existe ni qué métodos añadir; obligaría a inventar la API del cliente.
3. “las refs vienen en nodes[].doc o id”: falta prioridad y formato; obligaría a inventar la extracción de ref y las props de RefLink.
4. “error notation/*”: no se especifica forma del error ni dónde mostrarlo; obligaría a inventar el contrato y el mensaje tipado.
5. “/api/view/export”: faltan parámetros, formato de petición y nombre de archivo; obligaría a inventar la llamada de descarga.
6. “una e2e” frente a “una e2e abre una vista con notacion statechart y otra con hierarchy”: no queda claro si es un test con dos escenarios o dos tests; obligaría a decidir el alcance.
7. “elkjs ya o agregarlo; el worker de ELK de vendor/ si lo usan”: obligaría a inventar si se añade dependencia o se copia worker.
8. “sus tests portados a vitest”: no se enumeran los tests; obligaría a inventar el conjunto a portar.

## DRY-RUN
Lecturas previas: módulos y tests de graph_ui, `notation-view.js`, GraphView, servicios, endpoints `/api/view`, `/api/notations`, `/api/view/export`, `package.json` y `vendor/`. Cambios previstos: copiar siete `.mjs` y `notation.css` con cabecera de origen; adaptar imports; portar tests; crear NotationView, métodos de cliente, botón y e2e. Dependencias: elkjs/worker, RefLink y contratos API. Validaciones futuras: tests vitest, build, e2e con pod y comprobación del YAML. Sin ejecutar nada.

## FUTURO
Otros nodos deben entregar las tareas dependientes: notaciones de specIR, vista de grafo por foco y exportación a spec. Un humano decide aceptación, selección final de tests y contrato de UI/API si no está documentado.

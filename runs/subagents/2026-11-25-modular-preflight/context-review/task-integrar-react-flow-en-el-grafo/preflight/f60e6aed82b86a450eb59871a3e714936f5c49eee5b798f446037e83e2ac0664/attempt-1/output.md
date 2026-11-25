REFORMULACION
Propósito: integrar React Flow (`@xyflow/react`) en el grafo de `prototypes/kimun-web`, sustituyendo el grafo imperativo `src/graph.js`. Resultado: adaptador puro `src/graph/toFlowElements.js` que transforme `demoNodes`, `descriptions` y `selectedId` en `{nodes, edges}` con posiciones iniciales deterministas y sin auto-enlaces; componente `src/components/GraphCanvas.jsx` con selección de nodo, zoom y paneo, conectado a `navigationMachine`; pruebas unitarias, build y Playwright en verde; evidencia en `REPORT.md`. Repo: `prototypes/kimun-web`. Límites: fuera de alcance backend MCP y estilos Astryx; retirar `src/graph.js` solo si queda sin consumidores. Es una tarea ejecutable `task.code`, no un agregado.

AMBIGUEDADES
1. “conectado a navigationMachine al seleccionar un nodo”: no se define contrato de props, evento ni acción; obligaría a inventar la API de `GraphCanvas`.
2. “posiciones iniciales deterministas”: no se especifica algoritmo ni coordenadas; obligaría a inventar el layout.
3. “demoNodes + descriptions + selectedId”: no se dan formas ni tipos; obligaría a inventar esquema y fixtures.
4. “para los 8 nodos”: no se identifica el conjunto exacto; obligaría a inventar los datos de prueba.
5. “apertura de documento”: no se describe el flujo ni selectores; obligaría a inventar los pasos Playwright.
6. “runs/subagents/YYYY-MM-DD-react-flow/REPORT.md”: contiene fecha y directorio genéricos; obligaría a inventar la ruta concreta.
7. “Estilos Astryx”: no se define su frontera; obligaría a inventar qué cambios quedan excluidos.

DRY-RUN
Lecturas hipotéticas: `package.json`, `src/graph.js`, consumidores del grafo, `navigationMachine`, `demoNodes`/`descriptions`, configuración de test/build/Playwright. Cambios previstos: añadir dependencia; crear `toFlowElements.js` y su test; crear `GraphCanvas.jsx`; cablear selección; eliminar `src/graph.js` si no tiene consumidores; escribir `REPORT.md`. Dependencias: `task-migrar-navegacion-web-a-react-y-xstate` y APIs existentes. Validaciones futuras: `npm test` (8 nodos, aristas, selección), `npm run build` y Playwright (render, selección, documento, zoom, paneo). Sin ejecutar nada.

FUTURO
Otro nodo o un humano debe resolver las ambigüedades anteriores —contrato de `navigationMachine`, layout, fixtures, ruta de evidencia y flujo Playwright—, confirmar el estado de la dependencia y aportar el entorno de prueba. El ejecutor futuro producirá código, tests y `REPORT.md`; no decidirá alcance.

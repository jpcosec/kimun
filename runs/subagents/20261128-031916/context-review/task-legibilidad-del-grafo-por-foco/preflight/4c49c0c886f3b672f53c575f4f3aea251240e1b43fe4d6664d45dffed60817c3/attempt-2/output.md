REFORMULACION
Propósito: hacer legible la vecindad del grafo con foco, evitando el amasijo actual. Resultado: `view-data` con `:focus` devuelve por defecto solo aristas de recorrido y cuenta las ocultas; `:edges "all"` devuelve todas; la web enruta aristas por ELK, atenúa las no incidentes, agrupa abanicos grandes en `+N`, ofrece interruptor “Todas las aristas” y avisa de aristas ocultas. Repo: `/home/jp/proyectos/kimun`. Límites: no cambia `query` ni `hierarchy` ni notaciones. Es una tarea ejecutable `task.code`, no un agregado.

AMBIGUEDADES
1. “solo las aristas de recorrido (las que unen nodos a distancias consecutivas del foco)” y “|dist(a)-dist(b)| = 1”: no aclara si el BFS es dirigido ni cómo tratar aristas entrantes; obligaría a inventar el criterio de dirección.
2. “Validar :edges en check-view-spec (kernel/db.cljc) si los specs declarados lo usan”: no identifica qué specs lo declaran ni qué hacer con valores inválidos; obligaría a inventar el alcance de validación.
3. “aristas que no inciden en el nodo seleccionado, o en el foco si no hay selección”: no define qué pasa si hay selección fuera de la vecindad o si selección y foco difieren; obligaría a inventar precedencia.
4. “mas de 12 vecinos hoja (sin otras aristas en la vista) por la misma relacion”: “hoja” y agrupación por relación no quedan definidos con aristas ocultas, dirección o varias relaciones; obligaría a inventar el criterio.
5. “una captura … se guarda en el run dir”: no da la ruta del run dir; obligaría a inventar dónde guardarla.
6. “umbral como constante exportada”: no indica nombre ni módulo; obligaría a inventar el contrato de exportación.

DRY-RUN
Lecturas: TaskDoc, `views.cljc` y test, bridge `server.py` y test, `toFlowElements.js` y tests, `GraphCanvas.jsx`, `GraphView.jsx`, e2e y `tempProject.js`. Cambios: filtrar aristas por distancia, añadir `:edges` y `:hidden-edges`, whitelist del bridge, rutas ELK en `edge.data.points`, tipo `routed`, atenuación, agregación `+N`, interruptor y aviso. Dependencias: BFS existente, coordenadas absolutas de ELK, formato de whitelist y utilidades e2e. Validaciones futuras: `bb lint`, test de `views`, `pytest` del bridge, `npm test`, `npm run build`, e2e y captura con foco `kimun.kernel.db` a profundidad 2. Sin ejecutar.

FUTURO
Un ejecutor implementará y correrá las validaciones; un humano decidirá la aceptación visual de la captura y el conteo final, y posibles ajustes de umbral u opacidad; otro nodo podrá verificar que `query`, `hierarchy` y notaciones no cambian.

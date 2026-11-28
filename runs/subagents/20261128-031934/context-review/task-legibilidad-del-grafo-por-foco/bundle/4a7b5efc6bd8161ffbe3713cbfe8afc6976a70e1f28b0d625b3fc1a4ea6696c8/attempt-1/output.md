REFORMULACION
Propósito: hacer legible la vecindad del grafo reduciendo y ordenando aristas. Resultado: `view-data` con `:focus` devuelve por defecto solo aristas de recorrido y `:hidden-edges`; `:edges "all"` conserva el comportamiento actual; la web dibuja rutas ELK, atenúa aristas no incidentes, agrupa abanicos en `+N`, ofrece interruptor y muestra aristas ocultas. Repo: `/home/jp/proyectos/kimun`. Límites: dentro `views.cljc`, su test, bridge y frontend/e2e nombrados; fuera query, hierarchy y notaciones. El nodo es `task.code` ejecutable, no agregado.

AMBIGUEDADES
1. “solo las aristas de recorrido (las que unen nodos a distancias consecutivas del foco)” frente a “|dist(a)-dist(b)| = 1”: no queda claro si es solo el árbol BFS o también aristas cruzadas entre capas consecutivas; obliga a inventar el criterio.
2. “atenua las que no tocan el nodo seleccionado (o el foco)”: “tocan” puede significar incidentes, entrantes o salientes; obliga a definir incidencia y dirección.
3. “mas de 12 vecinos hoja (sin otras aristas en la vista) por la misma relacion”: ¿hoja según la vista filtrada? ¿la expansión persiste tras recargar o cambiar `edges`? obliga a inventar estado.
4. “umbral como constante exportada”: no indica módulo ni formato de exportación; obliga a decidir ubicación y API.
5. “Validar :edges en check-view-spec (kernel/db.cljc) si los specs declarados lo usan”, mientras Scope excluye `kernel/db.cljc`; obliga a decidir si se modifica fuera de alcance.
6. “una captura ... se guarda en el run dir”: no identifica el run dir; obliga a inventar ruta.
7. “el conteo de aristas visibles baja respecto de 534”: ¿visibles dibujadas o devueltas por `view-data`? obliga a fijar métrica.

DRY-RUN
Lecturas: TaskDoc, `views.cljc`/test, `kernel/db.cljc` si aplica, bridge y tests, `toFlowElements`, `GraphCanvas`, `GraphView`, e2e, docs citados. Cambios previstos: filtrar por distancias BFS, añadir `:edges`/`:hidden-edges`, lista blanca bridge, puntos ELK en aristas, atenuación, agregación `+N`, interruptor y aviso. Dependencias: BFS existente, secciones ELK con contenedores, contrato bridge-frontend, estado local y e2e. Validaciones futuras: lint, test Clojure, pytest, `npm test`, build, e2e y captura comparativa; no se ejecuta nada.

FUTURO
Un nodo ejecutor producirá el diff, tests y captura. Un humano o validador decidirá el cierre tras las validaciones y revisará la captura. El Board enrutará rituales posteriores.

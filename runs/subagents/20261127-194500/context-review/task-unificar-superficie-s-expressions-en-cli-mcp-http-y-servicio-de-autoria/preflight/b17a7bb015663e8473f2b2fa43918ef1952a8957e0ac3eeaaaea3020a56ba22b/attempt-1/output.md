## REFORMULACION

Encargo: unificar todas las operaciones de Kimun como primitivas S-expression y exponerlas por CLI, MCP, HTTP y servicio de autoría por bloques. Resultado esperado: capacidades (archivos, anclajes, tipado universal, compactación AST, grafo BD, recetas, autoría por bloques) disponibles como primitivas en `kimun.engine.session`, CLI, MCP y HTTP. Repo: aparentemente `/mnt/ssd/proyectos/kimun` (cwd), con rutas relativas en Scope (`src/kimun/...`, `prototypes/kimun-web/bridge/*`). Límites: no salir de esas superficies; "sin romper anillos"; cierre solo con `bb lint`, `bb test` y unittest del bridge en verde. El nodo es una tarea de código ejecutable, no un agregado.

## AMBIGUEDADES

1. "Inyectar SDK S-expr y autoria por bloques desde Ring 3 hacia kimun.engine.session sin romper anillos" — "Ring 3" y "anillos" no se definen; obligaría a inventar la arquitectura por anillos y qué capa es Ring 3.
2. "agregar --stdin/-f en eval" — no indica comando, sintaxis ni semántica; obligaría a inventar la interfaz CLI.
3. "endpoints /api/{catalog,eval,graph,types,plugins,author/*}" — sin contratos request/response; obligaría a inventar esquemas y errores.
4. "bb test" y "suite relevante en bb test" — "relevante" es juicio no acotado; obligaría a inventar el subconjunto de tests.
5. "prototypes/kimun-web/bridge/*" con `depends_on: []` y `files: []` — no se declara raíz ni archivos exactos; obligaría a inventar el inventario del bridge.
6. "todas las capacidades ... (archivos, anclajes, tipado universal, compactacion AST, grafo BD, recetas y autoria por bloques)" — enumeración posiblemente abierta; obligaría a inventar primitivas faltantes.

## DRY-RUN

Lecturas: TaskDoc, `engine/session.cljc`, `plugins/{authoring,sexpr_sdk,core_plugins}.cljc`, `cli/repl.cljc`, `surface/{mcp,http/routes,http/views}.cljc`, bridge Python y sus tests.
Cambios previstos: inyección del SDK S-expr y autoría por bloques en session; flags `--stdin/-f` en eval; endpoints `/api/*`; adaptación del bridge; tests nuevos.
Dependencias: `bb`, `python3`, límites de anillos, contratos HTTP/MCP existentes.
Validaciones futuras: `bb lint`, `bb test`, `python3 -m unittest discover -s prototypes/kimun-web/bridge/tests -v`. Nada se ejecuta aquí.

## FUTURO

Un nodo ejecutor implementará los cambios; un humano resolverá las ambigüedades 1–6 y aprobará el alcance; CI determinará el verde de las validaciones.

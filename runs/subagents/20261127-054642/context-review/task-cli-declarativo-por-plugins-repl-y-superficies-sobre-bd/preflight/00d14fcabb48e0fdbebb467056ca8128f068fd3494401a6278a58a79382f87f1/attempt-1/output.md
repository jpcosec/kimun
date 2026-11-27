## REFORMULACION

**Propósito:** convertir el CLI de Kimun en un despachador declarativo extensible por plugins sobre el REPL del núcleo, mover graph/HTTP/MCP a proposiciones de `kernel.db` y detectar generados huérfanos en `--check`.

**Resultado esperado:** plugins `graph_db` y `core_plugins`; `cli.repl`; cableado de `main.cljc` para S-expressions; comandos `types list|check|compact`, `graph cycles|path`; `declare about --proposition ID`; manifiesto de generados y huérfanos con exit 3; exposición de DB/plugins en MCP y HTTP; pruebas dirigidas.

**Repo:** `/mnt/ssd/proyectos/kimun`, según rutas del TaskDoc.

**Límites:** solo los archivos y pruebas listados; depende de tres tareas previas. No se especifican cambios fuera de ese conjunto.

## AMBIGUEDADES

1. “listar/cargar plugins gobernados desde kimun/plugins/*.clj”: los archivos listados son `.cljc`; obliga a inventar directorio, extensión y mecanismo de gobierno.
2. “evaluar S-expressions (eval, '(...)', repl)” y “S-expr directa '(...)'”: no queda claro si `eval` es subcomando, si `'(...)'` es sintaxis literal o forma citada; obliga a inventar gramática CLI.
3. “grupos vigentes”: no se definen; obliga a inventar agrupación y criterio de vigencia.
4. “0 ciclos en kimun/architecture.clj”: no está en `files` y no se define el verificador; obliga a inventar ruta y comprobación.
5. “exponer DB/plugins en MCP y HTTP”: solo se citan `/db/*` y `/plugins`; obliga a inventar contratos, métodos y respuestas.
6. “un plugin gobernado registra un subcomando CLI y tool MCP nuevo”: no se define API de registro ni ciclo de vida; obliga a inventar interfaces.
7. “detectar huerfanos en declare generate --check”: se fija `:orphan` y exit 3, pero no el formato exacto del manifiesto ni la salida; obliga a inventar esquema.

## DRY-RUN

**Lecturas previstas:** TaskDoc, `docs/v2/drafts/arquitectura-anillos-plugins.md`, archivos fuente/pruebas listados y resultados de las tres dependencias.

**Cambios previstos:** crear `plugins/graph_db` y `plugins/core_plugins`; crear `cli/repl`; cablear `cli/main`; ampliar `commands/declare` y `commands/graph`; ajustar `surface/{propositions,generate,mcp,http/routes}`; añadir pruebas de graph, huérfanos y plugins REPL.

**Dependencias:** anillos estrictos, kernel BD/REPL y tipado/compactación deben estar disponibles.

**Validaciones futuras:** `bb lint` sin cruces externos; tests dirigidos con `KIMUN_POD`; comprobación de ciclos; demostración de S-expression, plugin dinámico, `graph cycles` y huérfanos. Nada se ejecuta ahora.

## FUTURO

Corresponde a otro nodo o a un humano resolver las ambigüedades, confirmar dependencias, proveer `KIMUN_POD` y aprobar la aceptación final.

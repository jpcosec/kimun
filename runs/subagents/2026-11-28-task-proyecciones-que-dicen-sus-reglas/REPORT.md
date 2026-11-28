# task-proyecciones-que-dicen-sus-reglas: informe del ejecutor

> El harness no le dejó al ejecutor escribir este archivo, así que lo guarda el coordinador con el contenido de su reporte final, resumido.

## Qué cambió

Todas las proyecciones usan la misma forma: `:projection {:rules :conserves :check :lost}`.

- **Notaciones.** Las 10 declaran `:projection {:rules "notation-contract §4-§6 con la notación <id>" :conserves :part}`.
- **render-view.** Agrega `:check :measured` y `:lost {:skipped-links n :nodes-without-glyph 0}`.
- **export-check**, una operación nueva del SDK, con su lector `kimun.surface.spec-read`. Exporta la vista, relee el YAML y compara nodos y relaciones. Devuelve `{:yaml :projection {... :check :roundtrip :lost {:nodes [...] :edges [[s r t]...]}}}`.
- **preview.** Agrega `:projection {:rules "receta <nombre> en <archivo>:<línea>" :conserves :part :check :origin-per-block :lost {:blocks-without-origin n}}`. Llega también a `declare preview` de la CLI y al MCP.
- **view-data.** Agrega `:looked {:mode :limit :truncated (+ :depth :direction :hidden-edges si hay foco)}`. Un foco `doc:` vacío trae además `:empty-reason`, que vale `sin-marcado` o `archivo-inexistente`.
- **Bridge.**
  - `/api/view/export` sigue respondiendo `text/yaml` y agrega la cabecera `X-Kimun-Lost: <nodos>,<aristas>`.
  - `POST /api/view/check` es nuevo y responde JSON.
- **Web.**
  - NotationView muestra las reglas, qué conserva y cuántos links quedaron sin dibujar, y después de descargar el YAML dice qué se perdió al volver.
  - DocumentView distingue «Este documento no tiene marcado» de «El archivo no existe».
  - GraphView muestra una línea «Miré: …».

## Resultados

- `bb lint`: ok, 139 archivos.
- Pruebas dirigidas: 43 tests, 392 aserciones.
- Mis namespaces junto con otros 20: 192 tests, 1479 aserciones.
- mcp y generate de la CLI: 20 tests, 511 aserciones.
- Bridge: 19. Vitest: 164. Build: ok. E2E: 12.
- Las mutaciones se detectaron todas: notation, views, preview y export-check (ramas de activity, links nest, lector de class y operación nula).

## Tests ajustados

Los cuatro cambian porque la respuesta trae una clave más (`:projection`):

- `notation-test`
- `surface/generate-test`
- `cli/generate-test`
- `cli/mcp-test`

## Decisiones (aceptadas por el coordinador)

1. **Campo `:projection "all"` heredado.** Venía de spec2viz en tres notaciones y nada en kimun lo leía. Se reemplazó por la clave nueva.
2. **Nombre de la receta.** Se tocó `declare.cljc` para tenerlo: la macro `generated` guarda el símbolo como `:name`.
3. **Receta que devuelve un string.** Cuenta como un bloque sin origen.
4. **El export conserva siempre `:part`.** El spec no guarda estilos, marcas ni notas.
5. **Aristas perdidas.** Se reportan con la relación calificada y se comparan por `relation_type`.

## Pendientes

- En activity, `next` se relee siempre como `next`.
- `render-view` no trae `:looked`.
- `kimun view export` de la CLI no hace la comprobación de vuelta.

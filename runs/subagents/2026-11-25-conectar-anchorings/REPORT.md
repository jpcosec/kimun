# Documento y Anchorings con el bridge de Kimun

El corte quedó en el worktree `/tmp/kimun-conectar-anchorings-wt`, como un solo commit sobre `6392e709`. El frontend elige entre la demo y el proyecto de solo lectura al arrancar.

## Uso

- Sin `?bridge`, se usa la demo local y sus claves de almacenamiento existentes.
- `?bridge=1` usa `/api` en el mismo origen. El proxy de Vite apunta a `KIMUN_BRIDGE_URL` o a `http://127.0.0.1:8788`.
- `?bridge=http://127.0.0.1:<puerto>` usa directamente el bridge.

## Implementación

- El bridge Python mantiene un proceso MCP y expone salud, archivos, fuente, anclajes y vista previa. Valida la ruta antes de leer; el join de esta tarea consume archivos, fuente y anclajes.
- El kernel incluye `:lines` cero-based y semiabierto para anclajes estructurales y candidatos cuando hay un rango alineado. El adaptador convierte ese rango en el intervalo inclusivo que muestra el visor.
- El explorador abre archivos reales. Documento renderiza Markdown en modo lectura y muestra resaltado y numeración en Clojure. Anchorings muestra el rango del anclaje seleccionado y el localizador declarado. Los estados `unresolved`, `missing` y `file-missing` muestran la insignia **Sin coincidencia**. Un anclaje resoluble de archivo Clojure completo abarca todas sus líneas.

## Validación observada en el join

| Comando | Resultado |
| --- | --- |
| `npm ci` | 125 paquetes instalados, 0 vulnerabilidades informadas por npm |
| `npm test` | 44 pruebas en 7 archivos |
| `npm run build` | 156 módulos compilados. Vite avisó por el tamaño del bundle y la directiva `use client` de React Flow |
| `npx playwright test` | 8 recorridos Chromium, incluido el bridge real |
| `python3 -m unittest discover -s bridge/tests -p 'test_*.py' -v` | 8 pruebas, ejecutadas bajo el candado global y memcap |

El E2E crea un repositorio Git temporal, inicia el bridge en un puerto asignado por el sistema y libera ambos recursos al terminar. Comprueba que Clojure devuelve `[4, 7]` y que la vista resalta las líneas 5 a 7. Seleccionar el anclaje ausente muestra su localizador y quita el resaltado anterior. El recorrido también abre `.clj` y `.cljc`, comprueba las dos líneas del anclaje de archivo completo y obtiene HTTP 403 al intentar leer `../escape` desde el navegador.

## Evidencia del backend antes del join

El informe del corte WIP registró `bb lint` con 114 archivos, `bb oracle` con 9 filas y 0 diferencias, `include check` con cero hallazgos y una tanda dirigida de 26 namespaces con 189 pruebas y 1699 aserciones sin fallos. El join volvió a ejecutar la suite Python sobre el bridge y la validación web.

# Composiciones con procedencia por bloque

El corte quedó en `/tmp/kimun-composiciones-bloque-wt` como un solo commit sobre `06c82bf5`.

- El kernel acepta recetas que devuelven texto o bloques ordenados. La vista previa incluye el origen de cada bloque trazable y usa el mismo ensamblado que `declare generate`.
- En modo bridge, Composiciones lista las recetas y muestra el texto completo. Cada tarjeta se identifica por el ID del bloque, incluso cuando dos tarjetas comparten origen. Las recetas de texto se muestran sin tarjetas.
- **Ver anclaje** selecciona por ruta, tipo y localizador, y usa el rango de la vista previa para resaltar la fuente. Si el origen existe solo como anclaje inline de la receta, Anchorings lo muestra como origen de la composición. Una tarjeta sintética muestra **Sin origen** y se puede seleccionar sin ofrecer un salto.
- Los recorridos de bridge comparten el manejo del proceso Python y su candado global. El repositorio fixture y el proceso se limpian al terminar, incluso cuando falla una aserción.

## Validación del join

| Comando | Resultado |
| --- | --- |
| `npm ci` | 125 paquetes instalados y 0 vulnerabilidades informadas por npm |
| `npm test` | 48 pruebas en 8 archivos |
| `npm run build` | 157 módulos. Vite avisó por el tamaño del bundle y la directiva `use client` de React Flow |
| `npx playwright test` | 9 recorridos Chromium |
| `python3 -m unittest discover -s bridge/tests -p 'test_*.py' -v` | 8 pruebas |
| `bb lint` | Anillos y docstrings correctos en 114 archivos, con flock, KIMUN_POD y memcap |

El E2E arranca el bridge real con un proyecto Git temporal. Verifica la receta String y una receta de cuatro bloques con dos localizadores en el mismo Markdown, un origen reutilizado y un bloque sintético. Comprueba que los saltos seleccionan los anclajes declarados y resaltan las líneas 3, 7 y 7. Confirma que la vista previa no creó el archivo y, después de cerrar el bridge, ejecuta `bin/kimun declare generate` bajo el candado global y compara el archivo con el texto de la vista previa byte a byte.

## Evidencia previa del backend

El corte WIP registró 221 pruebas y 1819 aserciones sin fallos en 29 namespaces, `bb oracle` con 9 filas y 0 diferencias, e `include check` con cero hallazgos. El join volvió a ejecutar el lint y la suite Python e incorporó la verificación integral en Chromium.

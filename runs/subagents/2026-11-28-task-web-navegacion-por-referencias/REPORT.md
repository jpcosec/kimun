# task-web-navegacion-por-referencias: informe del ejecutor

> El harness no dejó escribir este archivo al ejecutor, así que lo guarda el coordinador con lo que dijo su reporte final, resumido.

kimun-web ahora navega por referencias:
- hasta 3 paneles con historial en la URL (`#/<vista>/<ref>|…?a=<i>`);
- una paleta con Ctrl/Cmd+K (`CommandPalette` de Astryx) que busca archivos y términos, con prefijo antes que subcadena y un máximo de 50 resultados;
- un menú «Vistas» que reemplaza la navegación lateral fija;
- un modal que se cierra con Esc;
- `RefLink`, con origen (fuente/propio/generado) y estado (vigente/cambiado/roto) tomados de `resolveRef`, en un cache que se vacía con cada guardado (`onSaved`/`emitSaved`).

## Archivos nuevos
- `src/shell/route.js` (puro, con `openPanel`, `closePanel` y `setActivePanel`)
- `src/shell/refs.js`
- `src/shell/paletteSearch.js`
- `src/shell/viewRegistry.jsx`
- `src/shell/ShellContext.js`
- `src/shell/PanelLayout.jsx` (ResizeHandle de Astryx, mínimo 280 px)
- `src/shell/Palette.jsx`
- `src/components/RefLink.jsx`
- pruebas en `src/shell/__tests__/`, `src/components/__tests__/RefLink.test.jsx` y `e2e/navigation.spec.js`

## Archivos modificados
- `App.jsx`
- `kimunClient.js`
- `IdeWorkspace.jsx`: el resaltado sale de la ref `at:`.
- `GraphWorkspace.jsx`
- `CatalogWorkspace.jsx`: abre el IDE con refs `at:`.
- `globals.css`
- `README.md`
- `vitest.config.js`: JSX automático.
- e2e existentes: solo cambiaron selectores, porque la navegación lateral pasó al menú «Vistas». Las aserciones no cambiaron.

## Validación
- vitest: 13 archivos, 65 pruebas.
- `npm run build`: ok (solo el aviso de un chunk mayor a 500 kB).
- e2e: 5 de 5.
- `shell-two-panels.png`: el IDE junto al Grafo.
- mutation.txt: 11 mutantes, todos atrapados.

## Desvíos (aceptados por el coordinador)
- Un cuarto panel reemplaza al panel activo.
- `ide` y `author` también abren sin ref, para tener un panel por defecto.
- `open` actúa sobre el panel desde el que se llama. Dentro del modal, «aquí» cambia el modal.
- «Probar en REPL» manda el código a una bandeja compartida, que no queda en la URL.

## Pendientes
- `anchorRef` reconstruye el id `at:` desde el JSON adivinando entre keyword y string. Lo correcto es que el bridge devuelva la ref de cada anclaje. Esto pasa al brief de task-web-navegador-de-documentos.
- Un RefLink a una ref inexistente deja un 404 en la consola.
- Con dos paneles, el IDE queda apretado.
- El Grafo es provisorio hasta task-web-vista-de-grafo-por-foco.

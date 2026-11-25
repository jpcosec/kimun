## REFORMULACION

**Propósito:** entregar un corte verificable de Kimun Web con estética Astryx y visualización de código Clojure.
**Resultado:** en `prototypes/kimun-web`, tokens visuales en `src/styles/tokens.css`; módulo puro `src/code/clojureHighlight.js` (tokenización, numeración y líneas resaltadas para `[start, end]`); componente `src/components/CodeViewer.jsx`; documento `.clj` demo en `src/demo.js` con anclaje de rango fijo; bloque en `src/projections.js` que salta a él; tests y `REPORT.md`.
**Repo:** `prototypes/kimun-web` dentro de `/mnt/ssd/proyectos/kimun`; referencia externa de solo lectura: `/mnt/ssd/proyectos/SLDB_1/sldb/surface/src/styles/paper-tokens.css`.
**Límites:** no importar rutas fuera del repo; no se describe migración de navegación (dependencia previa). Es un nodo ejecutable `task.code`, no un agregado.

## AMBIGUEDADES

1. «alinear el layout tipo IDE de Astryx»: no define layout, componentes ni criterio de aceptación visual; obligaría a inventar el diseño.
2. «tomando como referencia de solo lectura …paper-tokens.css»: no indica qué tokens adaptar ni qué hacer si la ruta no existe; obligaría a inventar selección y fallback.
3. «un documento .clj de demo en src/demo.js con un anclaje de rango fijo»: faltan nombre, contenido y rango; obligaría a inventar el documento y sus líneas.
4. «un bloque en src/projections.js que salte a el»: no define esquema del bloque, destino ni comportamiento de salto; obligaría a inventar la proyección.
5. «Prueba Playwright verificando … salto desde Composiciones al origen .clj»: no especifica selector, ruta ni si el test se versiona; obligaría a inventar el guion.
6. «evidencia en runs/subagents/YYYY-MM-DD-astryx-codigo/REPORT.md»: el marcador de fecha es literal; obligaría a decidir el directorio exacto.

## DRY-RUN

**Lecturas previstas:** TaskDoc, `package.json`, `src/styles/tokens.css`, `style.css`, `demo.js`, `projections.js`, estructura de navegación existente, referencia `paper-tokens.css` y configuración Vitest/Playwright.
**Cambios previstos:** adaptar tokens e importarlos; crear `clojureHighlight.js`, `CodeViewer.jsx` y sus tests; añadir nodo `.clj`, anclaje y bloque de salto; crear `REPORT.md`.
**Dependencias:** tarea previa de migración de navegación, React/XState existentes, Vitest, build y Playwright.
**Validaciones futuras:** `npm test`, `npm run build` y prueba Playwright; registrar evidencia.

## FUTURO

Un humano debe decidir criterio visual Astryx, contenido/rango del `.clj`, esquema del bloque de salto y ruta exacta del reporte. La tarea previa debe aportar la navegación migrada. Otro nodo o humano valida el reporte y cierra la tarea.

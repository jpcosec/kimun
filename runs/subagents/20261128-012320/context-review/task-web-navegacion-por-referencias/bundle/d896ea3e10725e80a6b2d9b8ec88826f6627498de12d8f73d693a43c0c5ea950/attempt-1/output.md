REFORMULACION
El nodo es una tarea de código ejecutable (`task.code`), no un agregado. Propósito: sustituir las cuatro pantallas fijas de kimun-web por un shell de vistas navegables por referencias, según `docs/v2/drafts/diseno-vistas-y-grafo.md`. Resultado: router hash `#/<vista>/<ref-codificada>` con historial atrás/adelante, paneles actual/split hasta 3 redimensionables y cerrables, modal, paleta Cmd/Ctrl+K, `RefLink` con rótulo/origen/estado y registro de IDE, Autoría, Catálogo y Grafo. Repo: `prototypes/kimun-web`. Límites: dentro `App.jsx`, nuevo `src/shell/`, `RefLink.jsx`, `kimunClient.js` (`resolveRef`), adaptación de `src/views/*.jsx`, tests vitest y `e2e/navigation.spec.js`; fuera las vistas nuevas de grafo, notación y documentos. Depende de `task-referencias-comunes-entre-vistas`, ya integrada.

AMBIGUEDADES
1. «con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra»: el input solo contiene el TaskDoc y la instrucción; `history`, `references`, `pills`, `files`, `pointers` y `atoms` están vacíos. Obligaría a inventar rituales, pills, átomos y archivos ligados.
2. «Un cuarto panel reemplaza al ultimo»: no especifica si es el activo, el derecho, el más antiguo o el último de la lista. Obligaría a inventar la política de reemplazo.
3. «el panel activo va en '?a=<indice>' dentro del hash»: no aclara la posición exacta respecto del separador `|` ni si el ejemplo `#/ide/doc%3AREADME.md|graph/RingZeroNamespace` admite ese query. Obligaría a inventar la serialización exacta.

DRY-RUN
Lecturas: TaskDoc, documento de diseño, `App.jsx`, `src/views/*.jsx`, `kimunClient.js`, `package.json` y las e2e existentes. Cambios previstos: crear registro de vistas, router hash, layout de paneles, paleta, `RefLink`, `resolveRef` con caché; adaptar vistas a `{ref, open}`; reemplazar navegación lateral; añadir tests y `e2e/navigation.spec.js`. Dependencias: endpoints `/api/resolve`, `/api/files` y `/api/graph`; `Badge` Astryx; `encodeURIComponent`; historial del navegador. Validaciones futuras: `npm test`, `npm run build` y `test:e2e` con `KIMUN_POD`. Sin ejecutar nada.

FUTURO
Otro nodo debe aportar rituales/Board, pills, átomos y archivos ligados. Un humano confirma la política del cuarto panel y el formato exacto de la URL. La ejecución futura produce código, tests y e2e para validación.

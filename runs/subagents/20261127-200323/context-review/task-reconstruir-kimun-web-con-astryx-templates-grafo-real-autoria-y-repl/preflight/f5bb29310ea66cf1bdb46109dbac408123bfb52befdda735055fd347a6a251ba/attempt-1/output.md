## REFORMULACION
Propósito: sustituir la demo obsoleta basada en Markdown/localStorage por una interfaz real de kimun-web sobre Astryx, conectada al kernel DB, al grafo, a la autoría por bloques y a un REPL S-expr. Resultado: una aplicación construida con `@astryxdesign/core`, `@astryxdesign/richtext` y los templates indicados, consumiendo `/api/*`. Repo: `prototypes/kimun-web/**`. Límites: el trabajo queda acotado a esa ruta; debe instalar Astryx 0.7.17 con Plain CSS layers, retirar la demo localStorage/ProseMirror, implementar cliente API, servicio de autoría, vistas IDE+REPL, Grafo BD, Autoría por bloques y Catálogo, con tests Vitest y Playwright E2E. Cierra con `npm test`, `npm run build`, `npm run test:e2e` en verde y un smoke check contra el repo de Kimun.

## AMBIGUEDADES
1. “contra el servicio real `/api/*`”: no se definen endpoints, contratos, autenticación ni puerto/base URL; obligaría a inventar el protocolo y los payloads.
2. “conectada al kernel DB, grafo, autoria por bloques y REPL S-expr”: no se especifica el comportamiento funcional de cada vista ni el formato S-expr; obligaría a inventar flujos y semántica.
3. “templates oficiales (shell-nav, ide, canvas-editor, editor, table-inbox)”: no se indica qué template corresponde a cada vista ni su composición; obligaría a inventar el mapeo.
4. “eliminar demo localStorage/ProseMirror”: no aclara si se eliminan dependencias, código o ambos, ni si hay sustituciones parciales; obligaría a inventar el alcance de borrado.
5. “smoke check contra el propio repo de Kimun”: no define comando, dataset ni criterio de éxito; obligaría a inventar la comprobación.

## DRY-RUN
- Lecturas: TaskDoc, `prototypes/kimun-web/package.json`, árbol de `src`, configuración Vitest/Playwright, documentación/paquetes Astryx 0.7.17 y definiciones del backend para `/api/*`.
- Cambios previstos: ajustar dependencias y CSS layers; retirar demo localStorage/ProseMirror; añadir cliente API, servicio de autoría, vistas y rutas; actualizar tests unitarios/E2E.
- Dependencias: disponibilidad del backend y contratos API, compatibilidad de Astryx 0.7.17, credenciales/entorno y repo de Kimun para el smoke.
- Validaciones futuras: `npm test`, `npm run build`, `npm run test:e2e` y smoke check; no se ejecuta nada ahora.

## FUTURO
Un humano o nodo de backend debe aportar contratos `/api/*`, autenticación y datos de prueba; diseño debe confirmar mapeo de templates y alcance de eliminación; otro nodo debe definir el smoke check y el criterio verificable del REPL S-expr.

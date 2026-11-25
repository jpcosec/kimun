# Retiro de POST /docs/ingest

La decisión SERVE-4 quedó registrada en `ea7439c6`. Se retiraron la ruta HTTP y el handler que copiaba Markdown recibido a un archivo temporal. La CLI local `docs ingest FILE` se conserva.

La regresión comprueba que el POST anterior devuelve HTTP 404 con `serve/unknown-route` y que el documento enviado no se registra en el store. Las pruebas de autenticación y confinamiento usan rutas HTTP vigentes. El cambio de contrato retira las expectativas de éxito de la ruta antigua.

## Validación

- HTTP dirigida: 42 pruebas, 249 aserciones, 0 fallos y 0 errores.
- `bb lint` (parte de `bb test`): 114 archivos.
- `bb test` con pod: 136 namespaces, 1121 pruebas y 10828 aserciones, 0 fallos y 0 errores.
- `bb oracle`: 9 filas, 0 discrepancias.
- `bin/kimun include check --format text`: limpio, 0 hallazgos.

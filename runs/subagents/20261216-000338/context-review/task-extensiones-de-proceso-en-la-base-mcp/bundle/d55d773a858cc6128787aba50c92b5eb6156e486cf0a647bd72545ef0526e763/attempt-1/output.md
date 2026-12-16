## REFORMULACION

Propósito: incorporar a la base MCP de Kimun extensiones de proceso equivalentes a `python -m sldb mcp --extension`. Resultado observable: `kimun mcp --extension CMD` inicia un proceso externo que registra herramientas mediante JSON por stdio; `tools/list` las expone y `tools/call` las enruta, respetando `:read-only` declarado por la extensión; una extensión que muere produce un error MCP tipado sin detener el servidor. Repo: Kimun, `/home/jp/proyectos/kimun`. Límites: `bases/mcp/src/kimun/mcp/{command,mcp}.cljc`, especificaciones CLI, pruebas en `bases/mcp/test` con fixture, `docs/v2/06 §mcp` y `docs/v2/18`; no incluye paquetes de Anillo 4.

## AMBIGUEDADES

1. «protocolo de registro (JSON por stdio)»: no define mensajes, versión, handshake ni ciclo de vida; obligaría a inventar un esquema interoperable.
2. «con :read-only declarado por la extensión»: no indica dónde ni cómo se declara; obligaría a inventar campo y semántica.
3. «kimun mcp --extension CMD»: no aclara si `CMD` es ruta, cadena con argumentos o repetible; obligaría a inventar análisis de línea de comandos.
4. «opción en bases/cli specs»: no nombra archivo ni forma de especificación; obligaría a inventar ubicación y contrato.
5. «una extensión que muere da error MCP tipado»: no fija código, forma JSON-RPC ni comportamiento ante llamadas pendientes; obligaría a inventar el error.
6. «docs/v2/06 §mcp y docs/v2/18 (quitar el gap)»: no fija redacción ni alcance exacto; obligaría a inventar contenido documental.

## DRY-RUN

Un ejecutor futuro leería `command.cljc`, `mcp.cljc`, sus pruebas, las specs CLI, la documentación citada y la configuración de tareas. Previsto: añadir análisis/validación de `--extension`, gestión del proceso y protocolo JSON por stdio, registro y fusión en `tools/list`, enrutado en `tools/call`, respeto de `:read-only`, manejo tipado de salida y pruebas con extensión fixture. Dependencias: contrato de extensión y utilidades MCP/CLI existentes. Validaciones futuras: `bb lint` y `bb test kimun.mcp`, además de comprobar fixture, anuncio, llamada, error y documentación. No es nodo agregado.

## FUTURO

No se nombran otros nodos hijos. Un humano aceptaría el contrato concreto de extensión, revisaría el cierre frente a «Done When» y decidiría integrar estas extensiones en paquetes de Anillo 4, fuera del encargo.

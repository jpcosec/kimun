## REFORMULACION

Propósito: añadir a la base mcp de Polylith (`bases/mcp`) extensiones de proceso, mecanismo equivalente a `python -m sldb mcp --extension`, actualmente listado como gap aceptado en `docs/v2/18`.

Resultado: `kimun mcp --extension CMD` arranca un proceso externo que anuncia herramientas mediante un protocolo de registro JSON por stdio; `tools/list` las incluye y `tools/call` enruta al proceso, con `:read-only` declarado por la extensión. Una extensión que muere debe producir un error MCP tipado sin tumbar el servidor.

Repo/ficheros: `bases/mcp/src/kimun/mcp/{command,mcp}.cljc`, opción en `bases/cli` specs, tests en `bases/mcp/test` con extensión fixture, `docs/v2/06` §mcp y `docs/v2/18`.

Límites: solo lo anterior; no se mencionan otras bases, transporte distinto de stdio ni cambios ajenos a mcp/cli/docs.

## AMBIGUEDADES

1. "un protocolo de registro (JSON por stdio)": no define mensajes, campos, handshake ni versión. Obligaría a inventar el esquema del protocolo.
2. ":read-only declarado por la extensión": no indica sintaxis ni dónde se declara. Obligaría a inventar el formato.
3. "opción en bases/cli specs": no concreta nombre, posición ni semántica de la opción. Obligaría a inventar la especificación CLI.
4. "una extensión que muere da error MCP tipado": no fija detección, timeout ni código de error. Obligaría a inventar la política de fallo.
5. "docs/v2/18 (quitar el gap)": no indica redacción exacta. Obligaría a inventar el texto documental.

## DRY-RUN

Lecturas: los ficheros de Scope, specs de `bases/cli`, tests existentes de mcp y secciones documentales citadas.

Cambios previstos: extender `command.cljc`/`mcp.cljc` para lanzar y hablar con el proceso extensión; registrar sus herramientas en `tools/list`; enrutar `tools/call`; propagar `:read-only`; convertir muerte de proceso en error MCP tipado; añadir opción y specs CLI; crear fixture y tests; actualizar docs 06 y 18.

Dependencias: protocolo JSON stdio acordado, API MCP existente, specs CLI y fixture ejecutable.

Validaciones futuras: `bb lint`, `bb test kimun.mcp`, y comprobación manual/automatizada de listar, invocar, `:read-only`, extensión caída y docs actualizados. No se ejecuta nada.

## FUTURO

Un ejecutor futuro implementará y validará; probablemente un humano deba confirmar el esquema del protocolo JSON y la sintaxis de `:read-only` antes de cerrar.

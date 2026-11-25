## REFORMULACION

Propósito: entregar un corte verificable del plan de Kimun. Resultado: Code Mode de solo lectura expuesto por MCP. Repo: kimun, con cambios en `surface/code_mode`, `cli/code_mode_worker`, `cli/commands/code`, `cli/main`, `surface/mcp` y dos tests. Límites: SCI aislado sin interop Java, solo funciones `sdk/*` de lectura, sin `add`/`generate`, subproceso `bb` con timeout duro de 5000 ms y `destroyForcibly`, tope de salida de 65536 bytes. Es un nodo ejecutable `task.code`, no un agregado.

## AMBIGUEDADES

1. `summary: ''` y `tags: []`: metadatos vacíos; obliga a inventar resumen y etiquetas.
2. `bb oracle y bin/kimun include check limpios`: no se define qué comandos son; obliga a inventar su invocación.
3. `>=20 namespaces por regla SCI de AGENTS.md`: la regla no está en el input; obliga a inventar el criterio y la lista de namespaces.
4. `runs/subagents/YYYY-MM-DD-code-mode-mcp/REPORT.md`: fecha y formato son plantilla; obliga a fijar el nombre y contenido del reporte.
5. `envelope en EDN/JSON`: no se elige formato; obliga a decidir uno o ambos.
6. `$KIMUN_CODE_MODE_TIMEOUT_MS opcional para tests`: no aclara precedencia en producción; obliga a definir si el entorno puede anular los 5000 ms.
7. `ajustando option-like o :handler`: alternativa abierta; obliga a elegir el mecanismo para aceptar expresiones que empiezan con `-`.
8. `catalog` y las firmas `sdk/*` no tienen esquema; obliga a inventar el contrato de datos y la forma de agrupación `:mutated` por `:path`.

## DRY-RUN

Lecturas: los siete archivos listados; `AGENTS.md` no está en el input. Cambios previstos: crear `code_mode.cljc` y `code_mode_worker.cljc`; editar `code.cljc`, `main.cljc` y `mcp.cljc`; crear `code_mode_test.cljc` y `code_mode_mcp_test.cljc`. Dependencias: `bb`, SCI, `ProcessBuilder`, MCP. Validaciones futuras: `bb lint`, tests (a)–(d), `bb oracle`/include check y reporte. Nada ejecutado.

## FUTURO

Un humano confirma la regla de `AGENTS.md` y el formato de `REPORT.md`; otro nodo corre `bb test` con pod y publica la evidencia; se decide la aceptación del corte y el seguimiento.

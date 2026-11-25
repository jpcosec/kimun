REFORMULACION
Propósito: añadir previsualización de recetas generadas de Kimun. Resultado: función pura `kimun.surface.generate/preview`, subcomando `kimun declare preview [PATH...]` y herramienta MCP `kimun_declare_preview`, devolviendo la misma representación/bytes que `declare generate` sin escribir ni crear archivos. Repo: `/mnt/ssd/proyectos/kimun`, con cambios en `src/kimun/surface/generate.cljc`, `src/kimun/cli/commands/declare.cljc`, `src/kimun/surface/mcp.cljc` y tests indicados. Límites: filtro opcional, error tipado para ruta no declarada, MCP de solo lectura, validación con lint/tests/oracle/include y evidencia en `REPORT.md`. Es un nodo ejecutable (`task.code`), no un agregado ni paquete.

AMBIGUEDADES
1. “funcion pura ... reutilizando generate/run” junto a “sin tocar el disco”: no se explica cómo reutilizar `run` si este escribe; obliga a inventar un refactor o modo dry-run.
2. “filtrar opcionalmente un subconjunto de rutas declaradas”: no aclara si `PATH` son rutas de receta, destinos o identificadores, ni orden/deduplicación.
3. “valida destinos con check-target!”: no define qué destinos ni si valida antes o después del filtro.
4. “actualizando el texto de ayuda en main.cljc si corresponde”: `main.cljc` no está en `files`; “si corresponde” obliga a decidir alcance.
5. “error en ruta desconocida/prohibida”: solo tipa `:declare/unknown-generated` para no declarada; falta conducta para prohibida.
6. “Tanda dirigida (... + 20 namespaces)”: no enumera los 20; obliga a inventarlos.
7. “propiedad opcional paths”: falta tipo/schema de entrada MCP.
8. “arbol git intacto”: no define si admite temporales/untracked.

DRY-RUN
Leería el TaskDoc y los seis archivos listados; condicionalmente `main.cljc`. Inspeccionaría `run`, `check-target!`, `commands`, registro MCP y helpers de test. Cambios previstos: `preview` pura que delegue, `preview-of` registrado como `"preview"`, tool MCP read-only y tests. Dependencias: semántica de `run`/`check-target!`, formato de recetas, `:declared-at`, entorno bb/tree-sitter. Validaciones futuras: lint, tanda dirigida, suite completa, oracle/include check, igualdad byte a byte y `git status`. Nada ejecutado.

FUTURO
Un ejecutor resolverá o consultará las ambigüedades; un humano decidirá alcance de `main.cljc`, lista de namespaces y contrato de errores. La validación producirá `REPORT.md`.

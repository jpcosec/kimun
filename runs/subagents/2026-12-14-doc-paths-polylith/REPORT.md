# Docs vivos: rutas actualizadas al layout Polylith

Corte del 2026-12-14, sobre `a6056e35` (PolyLith ya en `main`). `docs/v2/05`,
`06`, `12` y `18` seguían citando rutas `src/kimun/...` eliminadas por la conversión.

## Hecho

- `06-superficies-y-cli.md`: rutas de CLI/HTTP/MCP/envelope/errores/ingest a
  `bases/{cli,http,mcp}/src/...` y `components/{out,errors,ops}/src/...`; la nota de
  vigencia describe el layout Polylith (`bases`, `components/<nombre>/src/kimun/<nombre>`).
- `18-superficie-para-consumidores.md`: 16 referencias `src/kimun/...` pasadas a sus
  bases/componentes actuales y rangos de línea obsoletos retirados para no citar
  líneas falsas.
- `05-estado.md` y `12-ecosistema-y-pendientes.md`: rutas de código actualizadas a
  `components/...`.
- Comprobación (`check_paths.py`): las 56 referencias entre backticks a
  `components/`/`bases/` en docs vivos existen; 0 faltantes (`check.txt`).

## Validación

- `python3 runs/subagents/2026-12-14-doc-paths-polylith/check_paths.py` →
  `live docs paths: 56 missing: 0` (exit 0).
- `git diff --check` limpio.

## Nombres de namespace actualizados (misma tarea, 2026-12-14)

Además de las rutas, `06`/`17`/`18` citaban namespaces desaparecidos
(`kimun.face.*`, `kimun.lib.*`, `kimun.kernel.*`, tests viejos): pasaron a
`kimun.cli.*`, `kimun.out.interface.out`, `kimun.mcp.mcp`,
`kimun.ops.interface.ingest`, `kimun.languages.interface.languages`,
`kimun.anchoring.interface.declared`, `kimun.markdown.interface.anchors`,
`kimun.rdf.vocab` y `components/rdf/test/kimun/rdf/turtle_test.cljc`.

# Capa Polylith: `workspace.edn` + comprobador de bricks y bases

Corte del 2026-12-14. Decisión del dueño (2026-12-14): «podemos agregarlo». Es una **vista**
Polylith de los paquetes existentes; no mueve directorios, namespaces ni empaquetado.

## Hecho

- `workspace.edn` en la raíz: **27 bricks** derivados de los `pkg.edn` existentes (6 paquetes de
  proyecto en `kimun/packages`: `code/symbols`, `sldb/addresses`, `sldb/cli`, `sldb/docs`,
  `sldb/migrate`, `sldb/onto`; y 21 vocabularios `vocab/*` en
  `resources/kimun/vocab/packages`), con `:name`, `:interface` (archivo de entrada del
  `:entry`), `:implementation`, `:ring` y `:requires`; y **3 bases**:
  `kimun-cli` → `src/kimun/face/cli/main.cljc`, `kimun-serve` →
  `src/kimun/face/http/core.cljc`, `kimun-mcp` → `src/kimun/face/cli/commands/mcp.cljc`.
  Cabecera explícita: los bricks son los paquetes existentes y este cambio no mueve código.
- `scripts/check_polylith.clj`: lee `workspace.edn`; falla (exit 1, hallazgos `POLYLITH:`) si
  falta/no parsea el `pkg.edn` de un brick, falta interfaz/entrada o ensamblaje de base, un
  `:requires` nombra brick inexistente o base, un brick requiere anillo mayor que el suyo, o la
  vista se desvía del manifiesto; sale 0 con `polylith ok: 27 bricks, 3 bases (workspace.edn)`.
- `bb.edn`: tarea `polylith` que invoca el script.
- `docs/v2/19-polylith.md`: mapeo brick=paquete, base=ensamblaje, workspace=declaración+manifiestos,
  regla de anillos+requires, reglas para nuevos bricks y no objetivos (sin reestructurar
  directorios, interfaces = entradas de `pkg.edn`, sin herramienta Polylith). Fila registrada en
  `docs/v2/README.md` después de `18`.

## Validación

- `bb polylith` → `polylith ok: 27 bricks, 3 bases (workspace.edn)` (`polylith.txt`).
- Caso negativo en un workspace temporal (`negative.txt`): exit 1 con las tres infracciones
  esperadas (anillo 1→4, requisito de base, ensamblaje ausente).
- `bb lint` → `rings and docstrings ok: 166 files, 27 packages`, `versions ok: every manifest
  matches versions.edn` (`lint.txt`).
- `bb test kimun.lib.pkg.resolver-test` → 9 tests, 53 assertions, 0 failures, 0 errors
  (`resolver-test.txt`).
- `bin/kimun include check` → envelope `:ok true`, `findings` todos 0 (`include-check.txt`).
- `bb coverage` tras tests directos de comandos: 158/166 namespaces (`coverage.txt`).

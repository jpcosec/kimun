# `pkg new` verificado en los dos extremos (Anillo 1 y Anillo 4)

Sin cambios: verificación de la última superficie que no había ejercitado.

En un proyecto git vacío:

```
pkg new --ring 1 demo/onto  -> ok, 3 files, self-check ok
pkg new --ring 4 demo/cli   -> ok, 3 files, self-check ok
pkg check                   -> ok, by-origin {bundled 21, project 2, locked 0}, findings 0
```

Y el test de contrato que el propio scaffold escribe carga y pasa:

```
demo.onto-test: 1 test, 1 assertion, 0 failures, 0 errors
```

Los tres archivos por paquete son `pkg.edn`, `src/<ns>.clj` y `test/<ns>_test.cljc`; el
`pkg.edn` sale con `:sha256` correcto (lo comprueba `pkg check`), y el test fija el manifiesto y
las fuentes para que `contracts/verify-ring1-package` (o el de Anillo 4) lo valide.

## Estado de la cola

Con esto no queda superficie documentada sin ejercitar: `declare`, `stores`, `include`, `pkg`,
`types`, `graph`, `code`, `models`, `fields`, `view`, `sparql`, `vocab`, `doctor`, `serve`,
`mcp`, `resident`, `eval`/`repl`, más el envoltorio Python y las rutas HTTP.

Lo abierto no es trabajo mío:
- el commit de la tanda (39 rastreados + 40 sin rastrear, inventariados en
  `2026-12-14-commit-ready`) y, detrás, `kimun stores seen --set HEAD` para asentar las 90 anclas
  `repairable` sobre `python/kimun/*.py`;
- tres decisiones que escalé: si `--compact` se salta el rebuild cuando no baja el tamaño, si
  `vocab compile` registra el prefijo en `sources.edn`, y qué se hace con el grupo zombi `models`.

Log: `probe.log`.

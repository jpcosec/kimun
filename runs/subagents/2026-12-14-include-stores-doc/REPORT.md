# `include` y `stores` en `06`: los subcomandos retirados quedan marcados

Corte del 2026-12-14. En `docs/v2/06-superficies-y-cli.md §3`:

- `include` listaba `build` y `status` como vigentes; el grupo tiene solo `check`, `gitignore`
  y `hook` (`face/cli/commands/include.cljc`). Las dos filas quedan marcadas como retiradas con
  el store el 2026-12-02, y `include check` ya no dice «deriva entre declaración, git y store»:
  no abre store (compara `kimun.include.edn` con git y el árbol de trabajo).
- `stores` mezclaba `init|check|verify|show|update|reconcile|link|unlink|links` con los
  vigentes; se agregó la nota que dice cuáles son los cinco de hoy (`health`, `sense`,
  `changed`, `seen`, `heartbeat`) y cuáles son historia.

## Validación

- `check_include_docs.py` + `include-diff.txt`: los 3 subcomandos del código tienen fila
  vigente y `build`/`status` están marcados retirados; 0 fallos.
- `check_stores_docs.py` + `stores-diff.txt`: los 5 vigentes del mapa `commands` están en la
  nota y tienen fila, y los 9 retirados están nombrados como tales; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

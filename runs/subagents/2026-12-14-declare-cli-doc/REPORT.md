# La tabla de `declare` en `06`: faltaba `preview`, `--proposition` y las formas reales de ancla

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md` §3 `declare` describía siete
subcomandos (faltaba `declare preview`), no mencionaba `declare about --proposition` ni
`declare add --by|--entry`, y las formas de `(at …)` estaban mal: decía `{:type :n}` bloque y
`[inicio fin]` rango (el bloque es `[TÍTULOS] {:type T :n N}` y el rango es un tercer elemento
`[S E]`), que en `.clj` «solo se acepta `{:defn}`» (también `:def`, `:ns`, `:docstring` y
`:ns-docstring`) y citaba `kimun.surface.*` (hoy `kimun.lib.*`). Tampoco nombraba las lenguas
de código (`{:symbol …}`, `{:docstring …}`).

Corregido en la tabla; el epígrafe de la raíz pasa a «los ocho comandos».

## Validación

- `check_declare_docs.py` + `diff.txt`: los 8 subcomandos de la tabla son exactamente los del
  `dispatch` de `face/cli/commands/declare.cljc`, y las 10 opciones del grupo
  (`--to --path --context --by --entry --exact --proposition --declared-only --check`, más
  `--since` del comando) aparecen en la sección; 0 diferencias.
- `about-proposition.txt`, `preview.txt`, `read.json`: sobre un proyecto temporal,
  `declare about --proposition ID` devuelve la proposición objetivo y
  `declare preview` devuelve el texto y su `:projection` sin escribir (`out/` no existe).
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Límite

Sigue sin documentarse en `06` la superficie de hoy completa (la nota de vigencia y la tabla MCP
son los cortes anteriores); esta tabla de `declare` sí queda al día.

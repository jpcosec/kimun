# `03-estandares-de-codigo` seguía describiendo el módulo `legacy` y librerías viejas

Corte del 2026-12-14. `docs/v2/03-estandares-de-codigo.md §1` listaba `kimun.legacy.*` como
módulo en cuarentena, decía que el puerto `Backend` vivía en `kimun.legacy.kernel.store`, y su
lista de librerías le faltaban `code`, `pkg`, `scxml` y subarchivos actuales (mencionaba
`markdown/cst`, que se borró); §5 remitía a `test/kimun/legacy/kernel/generators.cljc` (no
existe; los generadores están en `test/kimun/kernel/base/test_util.cljc`).

Se actualizaron: la lista de módulos (kernel de 9, `lib` con `code`/`pkg`/`scxml` y sus
archivos, `ops` con `detector`/`contrib`), las reglas (sin `legacy`), los puertos actuales
(`TextSegmenter`, `LazyMaps`, `ports/*`) y los generadores de tests. Queda una única mención a
`kimun.legacy` para decir que se retiró el 2026-12-02.

## Validación

- `check_03.py` + `diff.txt`: `legacy` solo aparece en la frase del retiro, sin
  `test/kimun/legacy`, y están `scxml`/`pkg`/`code`/`detector`/`TextSegmenter`/`test_util.cljc`;
  0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

# `kimun_declare_remove` en MCP, y la prueba del README al día

Corte del 2026-12-14, sobre `a969c3bc`. El CLI y el envoltorio Python ya tenían
`declare remove`, pero MCP no; se agregó la herramienta `kimun_declare_remove` (escritura,
`:read-only false`, argumentos `to` y `form`, argv `declare remove --to FILE FORM`), la fila en
`06 §3 mcp`, y `mcp_test` espera 40 herramientas.

Además, la suite completa destapó que `wittgenstein_manifest_test` exigía la frase «no published
release» del README, que este worker cambió ayer al publicarse `v2.0.0-alpha.2` (8e290bad): la
aserción pasa a pedir «still being re-architected» y «v2.0.0-alpha.2».

## Validación

- `directed.txt`: `mcp-test` + `wittgenstein-manifest-test` + `main-test`, 27 pruebas, 1 610
  aserciones, 0 fallos.
- `lint.txt`: `bb lint`, 166 archivos, 27 paquetes, ok.
- Nota de la suite completa del coordinador en esta máquina (bb 1.13.219 vs 1.13.231 pedido):
  859 tests, 3 fallos y 2 errores; dos fallos son `resident_test` porque el aviso de versión de
  bb sale por stderr y esos tests exigen stderr vacío; dos errores son timeouts de 10 s al
  evaluar `resources/kimun/vocab/schema.clj` bajo carga (`resolve_test`, `canon_test`); el
  quinto era la aserción del README, corregido aquí.

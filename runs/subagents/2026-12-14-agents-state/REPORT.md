# `AGENTS.md` negaba lo que ya existe: código, lectores, store retirado y `wip/leer`

Corte del 2026-12-14. El párrafo «Direction in one paragraph» del `AGENTS.md` (primera lectura
de todo agente) decía «As of 2026-11-16 … code nodes, the replacement of the old store and the
`G` layer do not exist», «reading sources by class … unfinished, on branch `wip/leer`» y
«Start from traspaso-2026-11-17.md». La rama `wip/leer` no existe; el store se retiró el
2026-12-02; hay lectores por clase, lenguas de código por el pod, paquetes/anillos, RDF,
acción/SCXML, `declare generate|preview`, CLI/REPL/HTTP/MCP/Code Mode.

El párrafo se puso al día: lo que existe hoy (con el store retirado), que `G` espera `D-G`, y
que lo no implementado está en `05 §1` y `06 §6`. Se conservan intactos el criterio de done del
dueño, las decisiones abiertas, los invariantes y las demás reglas.

## Validación

- `check_agents.py` + `diff.txt`: ya no aparecen `wip/leer`, «code nodes… do not exist»,
  «`G` layer do not exist» ni `traspaso-2026-11-17`; sí el retiro, lectores por clase,
  paquetes/anillos, pod, `D-G` y la remisión a `05 §1`; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

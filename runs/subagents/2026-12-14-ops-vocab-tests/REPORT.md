# `kimun.ops.vocab` sin tests directos

Corte del 2026-12-14. Segundo de los namespaces de `ops` sin cubrir que reporta `bb coverage`
(el `kimun vocab` solo se ejercitaba a través de la CLI, y la cobertura mide require directo o
transitivo desde los tests).

## Hecho

- `test/kimun/ops/vocab_test.cljc` (nuevo, 2 tests, 22 aserciones):
  - errores sin adapter: `compile!` con SOURCE ausente → `:vocab/missing`, sin `--prefix` →
    `:cli/usage`, sobre un prefijo `:declared true` → `:vocab/declared`; `check-all` con prefijo
    declarado → `:vocab/declared`, y sobre un dir sin vocabularios → `:vocab/missing`;
  - con el adapter semántico (se salta si no está): `compile!` de un Turtle escrito contra el
    manifiesto escribe `resources/kimun/vocab/mini.clj`, `ns`/`iri`/`out`, 1 relación y 4
    proposiciones, nada perdido; compilar dos veces da el mismo `out-sha256`; `check-all ["mini"]`
    → `:ok`, sin stale ni mismatches; tocar el `.ttl` → `:stale`; un vocabulario declarado a mano
    queda fuera del `check-all` sin prefijo.
- El proyecto temporal copia `resources/kimun/vocab/{rdf,rdfs,owl}.clj` para que el compilador
  conozca sus términos (si no, todo lo externo va a `:lost`).
- Sin cambios en `src/`.

## Validación (salida real)

- `bb test kimun.ops.vocab-test`: Ran 2 tests containing 22 assertions, 0 failures, 0 errors.
- `bb coverage`: `149/166 namespaces covered (89.8%)`, `ops 21/23 (91.3%) direct=11` (antes
  `20/23`, `direct=10`).
- `bb lint`: 166 archivos, 27 paquetes; versions ok.

No se pudo verificar el camino de `:vocab/mismatch` (un compilado que no es isomorfo a su fuente):
haría falta un `.clj` manipulado y el chequeo lo detecta por sha antes; queda como caso abierto.

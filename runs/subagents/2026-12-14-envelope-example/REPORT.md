# El ejemplo del envelope en `06 §1` usaba el error de un store retirado

Corte del 2026-12-14. El ejemplo de `docs/v2/06-superficies-y-cli.md §1` mostraba
`:store {:name "kimun" :path ".kimun"}` y el fallo `store/corrupt`, de la época del store. Los
envelopes de hoy llevan `:store nil` y `:revision nil` (comprobado con `declare read
--declared-only` y `stores seen`), y un fallo típico es `declare/missing` (exit 1).

## Validación

- `envelope.txt`: las claves del envelope real son `ok command store revision data warnings`
  con `store: null`, `revision: null`.
- `check_06.py` + `diff.txt`: `§1` ya no menciona `store/corrupt` y el ejemplo lleva
  `:store nil`; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

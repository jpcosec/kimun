# `docs/v2/06` §6: tres afirmaciones viejas en la lista de «no implementado»

No commit. Un documento (`docs/v2/06-superficies-y-cli.md`, sección 6).

## Qué decía y qué contesta el binario (probado en `/tmp/gprobe`)

| afirmación vieja | realidad (2026-12-13) |
|---|---|
| «No existen `eval`, `next`, `check`, `rel`, `anchors`, `anchor add`, ni el grupo `derive`» | **`eval` existe**: `kimun eval '(+ 1 2)'` → exit 0, `command "eval"`, `data {root, backend, value}`. Los otros seis sí faltan: `next`, `check`, `rel`, `anchors`, `derive`, `anchor add` → `eval/not-available` (exit 6) |
| «no existe código Python en el repositorio (`python/` se borró el 2026-11-15) ni la task `bb wheel`» | hay **ocho módulos** en `python/kimun/` (el envoltorio de `18 §6`, 2026-12-13) con gate en `ci.yml`; `bb wheel` sigue sin existir (0 apariciones en `bb.edn`) |
| «las capacidades `kimun/derive` y `kimun/materialize` se registran al crear el store» | no hay store que las registre desde el 2026-12-02, y ningún comando las ejercita; `derive` no es grupo |

## Cómo queda

La sección conserva su función (decir lo que no hay) y ahora separa lo que **no** existe de lo
que sí: el grupo `eval` está, el evaluador anclado no; el cliente Python está, la wheel no; las
capacidades de derivados ya no se registran. Cada punto con su código de salida probado, y la
nota que daba `python/` por borrado queda explicada (hablaba del adaptador viejo).

## Validación

| check | result |
|---|---|
| `eval '(+ 1 2)'` | exit 0, `command "eval"` |
| `next`, `check`, `rel`, `anchors`, `derive`, `anchor add` | exit 6, `eval/not-available` |
| `python/kimun/*.py` | 8 módulos |
| `bb wheel` | 0 (no existe) |
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |
| `bb lint` | versions ok; rings and docstrings ok |

Log: `probe.log`.

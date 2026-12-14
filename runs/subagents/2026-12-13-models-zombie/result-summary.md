# `models` no está retirado: es un grupo zombi, y mis docs lo habían enterrado

No commit. Dos documentos corregidos (`docs/v2/06` nota, `docs/v2/18` §1 fila de `models`).

## Lo que el binario dice (probado en `/tmp/gprobe`, `KIMUN_POD` puesto)

```
models                exit=6  cli/usage: missing subcommand for `models`; expected one of: check, lis…
models list           exit=0  command "models list", data {count 0, models []}
models show x         exit=1  models/unknown: the project declares no projection named "x"
models add            exit=6  (sin envelope)
stores update         exit=6  (sin envelope)
plugins show models   exit=0  {name models, origin base, commands []}
```

Así que `models` **no** es un grupo retirado: está registrado como plugin base, declara
`commands: []`, y aun así `list` y `show` contestan con envelope y códigos distintos de 6. El
resto del grupo es `cli/usage`. Eso es una incoherencia entre el registro y el comportamiento,
no una superficie documentada — y es exactamente lo que mis dos docs afirmaban mal:

- `06` (nota 2026-12-13) metía `models` en la lista de retirados del 2026-12-02;
- `18` §1 decía que `models list --format json` no tenía equivalente.

## Corrección

- `06`: la lista de retirados queda sin `models`; se añade el párrafo que describe el caso
  (`commands: []` en `plugins show models` frente a `models list`/`show` contestando) y se
  marca como incoherencia a resolver, no como superficie.
- `18` §1: `models list` **sí** contesta (`{count, models}`, exit 0); `models add` y
  `stores update` no existen (exit 6). El resto de la fila (kimun es declarativo) se mantiene.

`graph` también figuraba como retirado en esa misma nota y volvió el 2026-12-13 con otra forma;
la nota ahora lo dice en vez de contarlo entre los muertos.

## Validación

| check | result |
|---|---|
| `models list` / `models show x` / `models add` / `stores update` | **0 / 1 / 6 / 6** (los cuatro reproducidos) |
| `plugins show models` | `commands []` |
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |
| `bb lint` | versions ok; rings and docstrings ok |

Log: `probe.log`.

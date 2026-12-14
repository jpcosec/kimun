# `doctor --compact` funciona, y en un store pequeño *crece*: lo que el test no mira

Verificación, sin cambios de código. Fixture `/tmp/gprobe` con `KIMUN_POD` y el binario del
checkout.

## Lo que contesta

```
sin .kimun/datalevin  -> {"compacted?": false, "reason": "missing-dir", …}
tras eval --datalevin -> {"compacted?": true, "bytes-before": 81920, "bytes-after": 86016,
                          "reclaimed": -4096}
```

O sea: la superficie hace lo que promete —no hay dir → `false` con razón; hay dir → reconstruye
y reporta tamaños— pero `reclaimed` puede ser **negativo**: compactar un store diminuto lo
agranda (una pasada antes, sobre el mismo fixture recién creado, dio −12288). No es una
mentira: es un rebuilding v3 que no comprime, y el número lo dice.

## Por qué esto no lo caza la suite

`test/kimun/ops/doctor_test.cljc:225-242` (`doctor-compact-rebuilds-datalevin-store-v3`) fija
`compacted? true`, `bytes-before` positivo y `bytes-after` positivo — **nunca mira
`reclaimed`**, así que la única señal útil («¿me ahorró algo?») queda sin guardián ni
documentación. La tarea que lo implementó (`task-remates-…`) midió 8.294.400 → 8.294.400 B en
su benchmark, es decir, cero ahorro, coherente con lo de hoy.

## Qué queda para el dueño (no lo cambio yo)

- Si `--compact` debe **saltarse** la reconstrucción cuando el resultado no baja de tamaño, es
  una decisión de comportamiento sobre un comando documentado (`06`), no un bug de forma.
- Si no, el número negativo merece una línea en su docstring y una aserción de `reclaimed` en
  el test, para que un cambio futuro se note.

## Validación

| check | result |
|---|---|
| `doctor --compact` sin dir | `compacted? false`, `reason missing-dir` |
| `doctor --compact` con dir | `compacted? true`, `81920 → 86016`, `reclaimed −4096` |
| `bin/kimun include check` | `"warnings": []` |
| `bb lint` | versions ok; rings and docstrings ok |

Log: `probe.log`.

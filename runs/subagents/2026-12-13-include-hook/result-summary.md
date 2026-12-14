# El hook de `include` bloqueaba todo commit: dos errores en el script

No commit. Archivos: `src/kimun/face/cli/commands/include.cljc`,
`test/kimun/face/cli/include_hook_test.cljc` (nuevo, 3 tests).

## Lo que instalaba (reproducido con `sh .git/hooks/pre-commit`)

```sh
root="$(ops-include/git rev-parse --show-toplevel)"     # sh: ops-include/git: not found
"$root/bin/kimun" include check --staged                # sh: /tmp/gprobe/bin/kimun: not found
```

Dos fallos seguidos, ambos con `exit 127` y, como el script lleva `set -e`, **cualquier commit
del proyecto quedaba bloqueado**:

1. `hook-script` interpolaba el **alias de namespace** `ops-include/git` como si fuera un
   comando: es Clojure, no shell.
2. `"$root/bin/kimun"` sólo existe en el checkout de kimun; un proyecto consumidor que instale
   el hook no tiene `bin/kimun`.

## Cómo queda

```sh
root="$(git rev-parse --show-toplevel)"
if [ -x "$root/bin/kimun" ]; then bin="$root/bin/kimun"; else
  bin="${KIMUN_BIN:-$(command -v kimun || true)}"
fi
if [ -z "$bin" ]; then echo "kimun include hook: no kimun on PATH and KIMUN_BIN is unset" >&2; exit 1; fi
"$bin" include check --staged
```

En el checkout usa `bin/kimun`; en cualquier otro proyecto, `KIMUN_BIN` o el `kimun` del PATH, y
si no hay ninguno lo dice con un mensaje propio en vez de un 127 opaco.

## Verificado

| caso | resultado |
|---|---|
| `sh .git/hooks/pre-commit` en `/tmp/gprobe` (sin `bin/kimun`) | **exit 0** |
| mismo hook con `KIMUN_BIN=/tmp/kimun-stub` | `called include check --staged`, exit 0 |
| `include hook --install` / `--uninstall` / hook ajeno | el test cubre los tres |

## Validación

| check | result |
|---|---|
| `bb test kimun.face.cli.include-hook-test` | 3 tests, 15 assertions, 0 failures |
| `bb lint` | rings and docstrings ok: 166 files, 27 packages |
| `bb test` (completa) | **833 tests, 7914 assertions, 0 failures, 0 errors**, 141 namespaces |
| `bb oracle` | 14 rows, 0 mismatches |

Log: `validation.log`.

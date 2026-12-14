# Qué archivos cuentan para el resident: lo deciden las declaraciones (2026-12-10)

## Pedido

JP, sobre la firma de cambios del resident que ignoraba `.sldb/`: «esto no es sldb, no tenemos
por qué ni para qué replicar sldb ni sus formas de funcionar». Qué cuenta como proyecto no lo
decide una lista de directorios ni la estructura de sldb, sino las declaraciones de kimun.

## Cambio (`src/kimun/ops/workspace.cljc`, `src/kimun/kernel/ports/git.cljc`)

- La lista fija de directorios ignorados (`.sldb`, `.venv`, `node_modules`, `target`,
  `__pycache__`) se fue. Quedan solo `.git` y `.kimun`, que son de git y de kimun.
- `file-scope`: lo que leen las declaraciones de la sesión: el patrón de cada lectura, cada
  `{:files patrón}` y cada ruta anclada, menos lo que git ignora (`git/ignored-paths`, nuevo).
  La firma (`stat-signature`) cubre solo esos archivos.
  - Un `.sldb/*.md` cuenta si una declaración lo lee.
  - `runs/` no cuenta si nadie lo lee: en kimun la firma bajó de 44 557 a 589 archivos.
- `rescope!`: al abrir o sincronizar una sesión se recalcula el alcance; si cambió, todas
  las firmas guardadas se limitan a él.
- `update-session-for-files!` compara las dos firmas sobre el alcance vigente. Sin esto, el
  primer pedido (firmado antes de conocer el alcance) hacía que cada `eval` retirara 4 157
  archivos «borrados» (se vio en `resident status` → `last-syncs`).
- El emparejamiento va por extensión: `**/*.ext` sin regex, el resto con una regex por
  extensión. Una sola regex con todos los globs costaba más que el recorrido (57 ms sobre
  4 746 archivos; ahora 1 ms). La firma con alcance cuesta lo mismo que sin alcance (~40 ms).

## Test

`the-declarations-decide-which-files-count` (`test/kimun/ops/workspace_test.cljc`): una lectura
sobre `.sldb/notes/*.md`; editar ese archivo sincroniza la sesión, tocar `runs/log.txt` no.
Con `.sldb` de vuelta en la lista de ignorados, falla (2 asserts).

## Medición (`desk_budget.py`, segundos; antes = `kimun-final.json`/`deskops-final.json` del 2026-12-09)

| Paso | kimun antes | kimun ahora | deskops antes | deskops ahora |
|---|---|---|---|---|
| cold_local | 6.18 | 6.53 | 12.14 | 12.35 |
| resident_first | 6.95 | 7.26 | 15.94 | 15.87 |
| resident_warm | 0.14 | 0.14 | 0.63 | 0.63 |
| query_warm | 0.17 | 0.17 | 0.59 | 0.62 |
| edit_read | 0.84 | 0.66 | 3.59 | 2.20 |
| edit_query | 0.44 | 0.36 | 0.96 | 1.06 |

Carga de la máquina en `load-scope.txt`. Los pasos en frío varían ±0.5 s entre corridas.

## Suite

`bb-test.txt`.
782 tests, 0 fallas, con el store del repo reconstruido.

## El store Datalevin del repo se volvió a romper (sin causa encontrada)

Una corrida anterior de la suite dio 13 fallas: `canon_test`, `sdk_test` y `graph_test`, todas
por `MDB_PROBLEM` en `.kimun/datalevin`. El store se había reconstruido a las 23:27 (después del
arreglo `7d833d21`) y la suite de entonces pasó; se rompió entre eso y las 00:50. Ese rato
hubo varios procesos sobre el repo: un resident iniciado en primer plano y clientes `eval`
cortados por timeout. Apartado en `.kimun/datalevin.broken-20261210`. Con el store
reconstruido, la suite pasa.

Probé, sin reproducir la falla:
- otro proceso reconstruye con 15 MB (el mapa LMDB crece) mientras uno lo tiene abierto;
- SIGKILL a mitad de una reconstrucción y luego otra escritura;
- tres procesos escribiendo a la vez sobre un store existente.

**Sí encontré otra carrera:** tres procesos que abren a la vez un store que no existe. Uno lo
crea y los otros fallan con «Database requires migration», porque lo ven a medio crear. Queda
pendiente: crear el store bajo un candado de archivo.

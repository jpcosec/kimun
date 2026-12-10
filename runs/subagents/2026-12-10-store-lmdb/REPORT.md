# El store Datalevin del repo se rompe a ratos (2026-12-10, resuelto)

## Síntoma

`.kimun/datalevin` empieza a fallar con `MDB_PROBLEM: Unexpected problem - txn should abort` en
cada escritura. Caen `canon_test`, `sdk_test` y `graph_test`, los tests que usan el store del
repo. Pasó cuatro veces entre el 2026-12-09 y el 2026-12-10. Los stores rotos están apartados
en `.kimun/datalevin.broken-*`.

## Lo que se sabe

- No es un proceso vivo: ninguno tenía el store abierto cuando fallaba.
- El fallo es determinista sobre una copia de `datalevin.broken-20261210`:
  - el sync del CLI falla en una transacción KV de 9 operaciones (`iso2.clj`);
  - el mínimo es `[:del "kimun-files" "src/kimun/ops/workspace.cljc"]`;
  - borrar otras claves funciona;
  - borrar las 558 claves en una sola transacción también funciona.

  Apunta a una página dañada del B-tree que solo toca el rebalanceo de esa clave.
- Lecturas, consultas, `hydrate` y deltas sobre otras claves funcionan.
- Datalevin 1.2.10 (pod). El entorno se abre con `get-conn` y las opciones por defecto.

## Lo que se descartó (sin reproducir)

- La reconstrucción con rename (arreglada en `7d833d21`; con ella seguía rompiéndose).
- Otro proceso que hace crecer el mapa mientras uno tiene el store abierto.
- SIGKILL a mitad de una reconstrucción.
- Tres procesos escribiendo deltas a la vez (`stress.clj`, 3 × 150), comprobando después
  clave por clave.

## Arreglado de paso

La creación concurrente de un store que no existe (`Database requires migration`) ahora va
bajo `<dir>.open-lock`, con test.

## Pendiente

Encontrar qué secuencia daña la página. Candidatos: el WAL de Datalevin 1.x
(`with_runtime_txlog_state_guard`) con varios procesos, o las opciones de entorno por defecto
(`writemap`/`mapasync`). Mientras tanto, el store es derivado: borrarlo lo reconstruye.

## Causa (encontrada después)

kimun fija el pod de Datalevin en 1.2.10 (`kimun.kernel.ports.datalevin/pod-version`), pero si
esa versión no estaba en caché caía a cualquier otra. En esta máquina solo estaba la 1.1.0, y
eso corría. Datalevin 1.2.0 arregló «[KV] prefix overflow page deletion» (datalevin#390):
borrar valores que van a páginas de overflow (más de ~2 KB) en una tabla con
`:prefix-compression`, que es la opción por defecto, daña el árbol. Cada sync incremental hace
exactamente eso sobre `kimun-files`. La clave que fallaba tenía un valor de 2 535 bytes.

Reproducción sintética en un solo proceso (`overflow.clj`): 25 de 360 transacciones
delete+put fallan con 1.1.0 y 0 con 1.2.10. No era concurrencia.

## Arreglo

- `cached-pod-files` usa solo la versión fijada; `ensure-pod!` la descarga si falta.
  `scripts/release.clj` empaqueta solo esa versión.
- Un store que el pod no puede abrir (1.2.x no lee los de 1.1.0) se aparta a
  `<dir>.unreadable-<ms>`, con aviso en stderr, y se reconstruye.
- Tests nuevos en `datalevin_test`: el pod cargado es el fijado, y delete+put de valores en
  overflow no fallan. El segundo falla con 1.1.0 (17 transacciones) y pasa con 1.2.10.

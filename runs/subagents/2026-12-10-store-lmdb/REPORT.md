# El store Datalevin del repo se rompe a ratos (2026-12-10, abierto)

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

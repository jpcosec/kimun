# El lector ve `:ids`: una ruta listada en el Board resuelve al nodo de su documento

Corte del 2026-12-14. Era el único hueco de lector que quedaba en la comparación con sldb
(`edge_target_by_file_stem`, 4 diferencias): `desk/tasks/Board.md` lista los rituales por su
ruta (`desk/rituals/phase.md`) y el id del documento es `ritual-phase`; `board.clj` reducía la
ruta al nombre del archivo (`phase`), así que la proposición nombraba un término que no es el id.

## Hecho

- `lib/declare/declare.cljc`: `(reading (files PATRÓN) LECTOR :ids)` — tercer argumento opcional
  `:ids`; se guarda en el registro del lector (`:ids?`) y viaja en `declare/readers`.
- `lib/declare/reading.cljc`: `run` construye, solo para los lectores que piden `:ids`, el mapa
  plano `{ruta id}` de los archivos del proyecto que declaran `id` en su frontmatter, y lo pone en
  el `doc` como `:ids`. Un lector sin `:ids` no ve la clave ni paga la lectura de frontmatter. El
  `doc` sigue siendo dato plano.
- `scripts/deskops_readers/board.clj`: `has-rituals` usa `(get (:ids doc) ruta)` y cae al nombre
  sin `.md` si el archivo no declara `id`.
- `scripts/deskops_compare.py`: el payload de sldb se nombra como sldb lo resuelve (una ruta de un
  documento conocido vale su `name`), para comparar campo contra campo con el id que kimun ya
  emite; y un `field_values_differ` que es puro par `stem → id` se clasifica como `reader gap`,
  como su fila de arista.
- `docs/v2/06 §3` (`declare read`) y `docs/v2/04 §7.2`: documentan `:ids`.
- `tests/test_deskops_compare.py`: `EXPECTED_EDGES` (BoardDoc rituals 4/4/4/0, `contains` y
  `field`), `EXPECTED_DIFFERENCES` sin `edge_target_by_file_stem`, totales con `reader gap 0`.

## Validación

- `bb test-python`: Ran 27 tests, OK. Comparador: `out of profile 23, sldb artifact 11,
  reader gap 0, real kimun bug 0, unexplained 0`.
- `bb test kimun.lib.declare.*` (15 namespaces): 93 tests, 690 aserciones, 0 fallos;
  `kimun.deskops-readers-test`: 1 test, 34 aserciones, 0 fallos.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.

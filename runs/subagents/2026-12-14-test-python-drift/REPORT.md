# `bb test-python` roto por deriva de deskops/sldb: lectores y corpus al día

Corte del 2026-12-14, tras el merge de robocop2. `bb test-python` (agregado en el merge) fallaba:
`TestSyntheticDeskComparison.setUpClass` moría en `sldb stores build` y, una vez arreglado el
build, el corpus ya no coincidía con lo esperado.

## Causas y arreglos

1. **`stores build` exit 1 por no declaradas.** `deskops init` (HEAD de deskops) escribe 15
   RelationTypeDoc en `sldb/relation_types/*.md` que `store.yaml` no declaraba; el sldb instalado
   ahora falla con `undeclared`. `scripts/deskops_synthetic_desk.py`:
   `declare_builtin_relation_types/1` añade esas 15 entradas (`path` + `name: reltype-<rel>`) a la
   lista `paths` de RelationTypeDoc, sin tocar el resto (los archivos fuera de `store.yaml` a
   propósito siguen fuera). No se usa `sldb stores declare --write`: reescribía todo (predicados,
   `glob`→`paths`) y disolvía los casos borde.
2. **ViewDoc bajo `views/*.md`** (4 vistas que `deskops init` siembra ahora): `views.clj` leía solo
   `deskops/data/views/*.md` → 5 docs sldb vs 1 kimun. Ahora lee ambos globs → 5/5/5.
3. **Secciones de esas vistas**: `sections.clj` ahora también `(reading (files "views/*.md") ...)`
   → `ViewDoc` has_section 10/10/10, sin `sections_differ`.
4. **Ciclo de vida nuevo del paquete**: RelationDocs `task_hands_to_testing`, `superseded`,
   `resolved-by`, `legacy-resolved` (10 aristas que kimun no emitía). `base.clj` declara esas 4
   relaciones y `lifecycle.clj` las mapea en `edge!`.
5. **Expectativas del corpus** (`tests/test_deskops_compare.py`): `EXPECTED_CLASSES`
   (RelationDoc 15, RelationTypeDoc 23, RuleDoc 19, ViewDoc 5) y `EXPECTED_EDGES` (las 3 relaciones
   de ritual ×3, `task_hands_to_testing`, `BoardDoc` pills/rituals/tasks, `has_section ViewDoc 10`,
   `relation_type node 23`).
6. `docs/v2/06-superficies-y-cli.md §6`: el merge había truncado dos viñetas de robocop (`Capa G`
   y `Host Node`); restauradas.

## Validación

- `python3 -m unittest tests.test_deskops_compare`: **27 tests, OK** (14 s).
- `bb test-python`: **Ran 27 tests, OK**.
- `bb lint`: rings and docstrings ok: 166 files, 27 packages; versions ok.
- `bb test kimun.deskops-readers-test`: 1 test, 34 aserciones, 0 fallos.
- `scripts/deskops_compare.py --out-dir`: totales `out of profile 23, sldb artifact 11,
  reader gap 4, real kimun bug 0, unexplained 0` (sin cambios de categoría; las diferencias
  nuevas quedaron explicadas, 0 sin explicar).

## Notas para quien repita

`run_comparison` toma `/tmp/kimun-bb.lock` por invocación: envolverlo además en
`flock /tmp/kimun-bb.lock` produce autobloqueo (se colgó 15 min). Correr `bb test-python` sin
flock exterior.

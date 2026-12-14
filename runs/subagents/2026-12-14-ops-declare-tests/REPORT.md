# `kimun.ops.declare` sin tests directos (cierra el anillo `ops`)

Corte del 2026-12-14. Último namespace de `ops` que `bb coverage` marcaba sin cubrir: el grupo
`kimun declare` solo se probaba por la CLI.

## Hecho

- `test/kimun/ops/declare_test.cljc` (nuevo, 6 tests, 50 aserciones) sobre proyectos temporales:
  - `read-files`: con lectores, `:files`/`:read-propositions`/`:summary` (cuentas de readings);
    `--declared-only` no corre lectores; archivo ausente ⇒ `:declare/missing`; archivo que no
    evalúa ⇒ error `declare/*` cuyo mensaje nombra el archivo;
  - `terms`: los términos de las proposiciones con su cuenta, `:implicit` 0 y el conjunto exacto;
  - `about`: por término, por `--path` (fila `:via :source` de la proposición leída del archivo)
    y por `--proposition` (registro con `:r "app/isa"`); usos rechazados: `--path` fuera de la
    raíz, `--exact` con `--path`, sin TERM;
  - `members`: expande `docs/*.md` con `:files-from :git` en un repo; dos patrones o ninguno ⇒
    `:cli/usage`;
  - `anchors`: `(at "docs/n.md" ["Título"])` sale `:resolved`, sin `--since` ⇒ `:since nil`;
    `--since ""` ⇒ `:cli/usage`;
  - `add-form!` / `remove-form!`: añade la forma firmada `:by "tester"`, repetirla da `:added
    false` con `:reason`, una forma que no evalúa devuelve el `declare/*` y no escribe; `remove`
    la saca y repetirlo da `:removed false`; falta `--to` ⇒ `:cli/usage`.
- Sin cambios en `src/`.

## Validación (salida real)

- `bb test kimun.ops.declare-test`: Ran 6 tests containing 50 assertions, 0 failures, 0 errors.
- `bb coverage`: `151/166 namespaces covered (91.0%)`; **`ops 23/23 (100.0%) direct=13`** (antes
  `22/23`). Quedan sin cubrir solo `kimun.face.cli.*` (15).
- `bb lint`: 166 archivos, 27 paquetes; versions ok.

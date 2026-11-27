# REPORT — T5: Compilable autónomo con Babashka y validación completa (2026-11-27)

## Cambios realizados

- `scripts/release.clj`:
  - Agregada opción `--with-datalevin` que empaqueta el binario `dtlv` (`1.2.10`) junto con `pod-kimun-treesitter` en `lib/`, exporta `KIMUN_DATALEVIN_POD="$DIR/lib/dtlv"` en los lanzadores `bin/kimun` / `bin/kimun.cmd`, y registra `:datalevin-pod` en `MANIFEST.edn`.
  - Los bundles por defecto (`bb release --local-bb` sin `--with-datalevin`) conservan exactamente la misma disposición y reproducibilidad byte a byte (`release_test.cljc` verde).
- `test/kimun/cli/bundle_repl_test.cljc`:
  - Prueba integral fuera del repo (`PATH=/usr/bin:/bin`, `HOME` temporal vacío) que compila `kimun.jar` y un paquete tarball autónomo, y verifica:
    1. Evaluación directa `'(summary)'` y consulta Datalog `'(q [:find ...])'`.
    2. `kimun repl` con estado persistente entre expresiones sobre stdin.
    3. `kimun plugins list` y ejecución de un comando gobernado en `kimun/plugins/hello.clj`.
    4. `kimun types check` validando documento Markdown y `:docstring` Clojure usando el pod de Tree-sitter empacado.
    5. Empaquetado `--with-datalevin` ejecutando `(d-backend)` == `"datalevin"` completamente offline con `HOME` vacío.

## Validación completa en `main` (`validation.log`)

- `bb lint`: `rings and docstrings ok: 129 files` (exit 0)
- `bb oracle`: `9 rows, 0 mismatches` (exit 0)
- `./bin/kimun include check --format text`: `ok: true`, todos los hallazgos en `0` (exit 0)
- `./bin/kimun types check`: `ok: true`, `5` de `5` anclas tipadas de `kimun/architecture.clj` válidas (exit 0)
- `./bin/kimun graph cycles --declarations`: `ok: true`, `0` ciclos en las dependencias internas de Kimun (exit 0)
- `bb jar`: `built target/kimun.jar` (exit 0)
- `bb release --local-bb --platforms linux-amd64`: tarball reproducible generado y verificado (exit 0)
- **Suite completa `bb test` (`KIMUN_POD` activo + `memcap 3`)**:
  `{:test 1170, :pass 11309, :fail 0, :error 0, :namespaces 150}` (exit 0)
- `prototypes/kimun-web`: `node_modules` previo carece de `vitest` (`sh: 1: vitest: not found`) y `react/jsx-runtime` en el entorno actual (sin cambios realizados sobre `prototypes/kimun-web`).

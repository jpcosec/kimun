# Polylith real: workspace poly y piloto `yaml`

Corte del 2026-12-14. Se revirtió la vista falsa de `ed1f1e61` y se montó un workspace
Polylith real con `poly` 0.3.33, sin reestructurar `src/` ni convertir más módulos.

## Versiones y herramientas

- JDK Temurin **21.0.13.1+2** LTS en `~/jdk` (descargado de la API de Adoptium con `curl`, sin
  sudo).
- `poly` **0.3.33 (2026-09-13)** en `~/poly/poly.jar` (release `polyfy/polylith` v0.3.33).
- `~/jdk/bin/java -jar ~/poly/poly.jar version` → `poly 0.3.33 (2026-09-13)`.

## Layout

- `workspace.edn`: formato poly (`:top-namespace "kimun"`, `:interface-ns "interface"`,
  `:default-lib-tool :tools.deps`, `:dialects ["clj"]`, `:vcs {:name "git" :auto-add false}`,
  `:tag-patterns`, `:projects {"development" {:alias "dev"}}`). `poly` lee `.clj` y `.cljc`.
- `deps.edn`: alias `:dev` con `development/src` y `components/yaml/src`, `:test` con
  `test` y `components/yaml/test`, alias `:poly` con `polylith/clj-poly 0.3.33`.
- `components/yaml/` (deps.edn; `src/kimun/yaml/anchors.cljc` implementación;
  `src/kimun/yaml/interface.cljc` interfaz que re-exporta `parts`, `read-locator` y
  `language`; `test/kimun/yaml/interface_test.cljc`; `resources/.keep`).
- `development/src/.keep`, `bases/.keep`, `projects/.keep`.

## Cambios de código

- `kimun.lib.yaml.anchors` → `kimun.yaml.anchors`; los llamadores
  (`src/kimun/lib/languages.cljc`, `test/kimun/kernel/anchoring/recursive_test.cljc`) requieren
  solo `kimun.yaml.interface`.
- `scripts/check_rings.clj`: `module-of` reconoce `kimun.yaml.*` como `[:lib "yaml"]`,
  `module-prefix` usa `kimun.yaml.` para el componente, `external-libs` conserva la regla
  `#{"clojure."}`, y los roots por defecto incluyen `components/*/src` y `bases/*/src`.
- `bb.edn`: `:paths` incluye `components/yaml/src` y `components/yaml/test`; el task `test`
  descubre `components/*/test/**/*_test.cljc` y `bases/*/test/**/*_test.cljc`; `bb jar` añade
  `components/yaml/src` a su classpath. `bin/kimun` sigue usando `bb.edn` (sin cambios).
- `scripts/check_coverage.clj`: audita también componentes y su test; `kimun.yaml.*` cuenta
  como `lib.yaml`.
- Revertida la vista anterior: borrados `scripts/check_polylith.clj`, `docs/v2/19-polylith.md`,
  la tarea `polylith` de `bb.edn` y la fila 19 de `docs/v2/README.md`; el `workspace.edn` falso
  fue reemplazado por el formato poly real.

## Validación

- `~/jdk/bin/java -jar ~/poly/poly.jar check` → `OK` (exit 0) (`poly-check.txt`).
- `poly info` (`poly-info.txt`): `projects: 1 interfaces: 1 bases: 0 components: 1`;
  proyecto `development` alias `dev`, interfaz `yaml` brick `yaml`.
- `bb lint` → `rings and docstrings ok: 167 files, 27 packages`; `versions ok` (`lint.txt`).
- `bb test kimun.yaml.interface-test kimun.kernel.anchoring.recursive-test
  kimun.face.cli.main-test` → 24 tests, 372 assertions, 0 failures, 0 errors (`test.txt`).
- `bin/kimun include check` → `:ok true`, findings todos 0 (`include-check.txt`).
- `bb jar` → `built target/kimun.jar`; `bb --jar target/kimun.jar -- include check` → `:ok true`
  (`jar.txt`, `jar-include-check.txt`).
- `bb coverage` → 167/167 namespaces (100.0%), 1109/1109 vars públicos (`coverage.txt`).

## Fricción encontrada

- Poly 0.3.33 no usa `:default-lib-tool` (clave aceptada por el mapa abierto, pero no está en su
  esquema); `:dialects ["clj"]` es lo que hace leer `.cljc` (confirmado en `doc/workspace.adoc`).
- Poly exige que la interfaz sea `kimun.<componente>.interface` y la implementación viva bajo
  `components/<componente>/src/...`; el monolito restante en `src/` queda fuera de la vista poly
  (fricción de migración, no error de `check`).
- Renombrar el namespace rompe requires directos: hay que actualizar llamadores y la regla de
  anillos; `bb test` solo miraba `test/` y hubo que ampliar su glob a componentes.
- `bb jar` usa classpath explícito `src:resources` y hubo que añadir el path del componente; el
  launcher `bin/kimun` ya toma `:paths` de `bb.edn`.
- `scripts/check_coverage.clj` también escaneaba solo `src/`/`test/`; se amplió para no dejar
  fuera el componente movido.

# Polylith: segundo componente `scxml`

Corte del 2026-12-14. Siguiendo el piloto `yaml`, se migró el siguiente lib pequeño
`kimun.lib.scxml` (1 archivo de implementación, 5 llamadores) a componente Polylith real.

## Hecho

- `components/scxml/src/kimun/scxml/machine.cljc` (antes `src/kimun/lib/scxml/machine.cljc`),
  ns `kimun.scxml.machine`.
- `components/scxml/src/kimun/scxml/interface.cljc`: interfaz pública que re-exporta las 5
  constantes y 13 funciones de `machine`; los llamadores (`ops/detector.cljc`,
  `ops/sdk/scxml.cljc`, `ops/doctor.cljc`, `lib/session/session.cljc`) requieren solo
  `kimun.scxml.interface`.
- Tests movidos a `components/scxml/test/kimun/scxml/` (`machine_test.cljc` e
  `item_lifecycle.clj`, recurso leído como `kimun/scxml/item_lifecycle.clj`), más
  `interface_test.cljc` directo.
- `components/scxml/deps.edn`, `components/scxml/resources/.keep`.
- `workspace.edn` no cambia: poly descubre el componente; `deps.edn` (`:dev`/`:test`) y
  `bb.edn` (`:paths`, `bb jar`) añaden `components/scxml/{src,test}`.
- `scripts/check_rings.clj`: `kimun.scxml.*` cuenta como `[:lib "scxml"]` y conserva su regla
  `#{"clojure."}`; roots incluyen componentes. `scripts/check_coverage.clj` reconoce
  `kimun.scxml.*` como `lib.scxml` y audita el test del componente.
- Rutas de docs actualizadas (`17-estandares.md`, `05-estado.md`).

## Validación

- `~/jdk/bin/java -jar ~/poly/poly.jar check` → `OK` (exit 0); `poly info`: 2 componentes
  (`scxml`, `yaml`), 2 interfaces, 1 proyecto.
- `bb lint` → `rings and docstrings ok: 168 files, 27 packages`, versions ok.
- `bb test kimun.scxml.interface-test kimun.scxml.machine-test
  kimun.ops.detector-rules-test kimun.ops.sdk-test kimun.ops.doctor-test
  kimun.lib.session.session-test kimun.face.cli.main-test`
  → 63 tests, 804 assertions, 0 failures, 0 errors (7 namespaces).
- `bin/kimun include check` → `:ok true`; `bb jar` construye y
  `bb --jar target/kimun.jar -- include check` → `:ok true`.
- `bb coverage` → 168/168 namespaces (100.0%), 1127/1127 vars públicos.

## Fricción

- El fixture `item_lifecycle.clj` se lee por `io/resource`: al mover tests hay que actualizar
  las rutas de recurso en `machine_test.cljc` y `detector_rules_test.cljc`.
- La interfaz tiene 5 constantes y 13 funciones; se mantienen firmas exactas para que poly
  valide los arglists.
- Cada componente exige sumar su path en `bb.edn` (`:paths` y `bb jar`) y en `deps.edn`.

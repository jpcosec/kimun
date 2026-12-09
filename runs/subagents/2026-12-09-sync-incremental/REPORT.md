# Una sola sincronización incremental de archivos, también con proyecciones (2026-12-09)

Punto 2 del trabajo que dejó a medias el subagente "Kimun Core Store Engineer".

## Problema medido

`scripts/bench/desk_budget.py` sobre los 328 `.md` del desk: después de editar un archivo,
la primera consulta tardaba 7.8–8.7 s, lo mismo que abrir la sesión. Con algún `def-projection`
declarado (kimun declara `TaskDoc` y `ReviewDoc`), el residente (`face/cli/resident.cljc`) y
`reload-fn` (`ops/plugins.cljc`) descartaban el camino incremental y reabrían la sesión
completa. El detector (`ops/detector.cljc`) tenía una tercera copia del sync, que ingería
proyecciones solo de los archivos cambiados (perdía referencias entre documentos).

## Cambio

- `ops/plugins.cljc` `apply-incremental-files!` es la única sincronización incremental: retira
  lo observado de los archivos cambiados, relee con los lectores cacheados y, si hay
  proyecciones, reingiere los documentos enlazados (los limpios salen del caché por blob de
  git) y reemplaza las proposiciones `:by "projection …"`. Al motor le manda un delta exacto
  por archivo: todo archivo cuyas proposiciones de proyección cambiaron entra en
  `:retract-sources` y sus proposiciones de `db-after` en `:delta-db` (Datalevin retira por
  archivo). Devuelve `{:db-after :delta-db :touched :reading-errors}`; acepta `:activity-fn` y
  `:watermark` (los usa el detector).
- El residente, `reload-fn` y el detector la llaman; ya no hay condición "sin proyecciones".
- `scripts/check_rings.clj`: `retract-source-files` y `apply-incremental!` solo pueden llamarse
  desde kernel, lib y `kimun.ops.plugins` (verificado con un namespace de prueba en `face`).

## Evidencia

- `test/kimun/ops/plugins_incremental_test.cljc`: editar el título de una nota del fixture de
  proyecciones deja la sesión (db y motor) igual a una recién abierta, sin reevaluar
  declaraciones; con motor de memoria y con Datalevin.
- `desk-budget.json`: `edit_query` 3.9 s (antes 7.8–8.7 s); presupuesto bajado a 6 s.
- `bb-test.txt`: suite completa.

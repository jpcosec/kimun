**REFORMULACION**
- **Propósito:** separar de `components/session` el cálculo de la huella de las fuentes, la comparación entre huellas y el registro PROV, para que no dependan del motor de datos que se reemplazará por Datomic.
- **Resultado:** existe `components/watermark` con `compute`, `diff`, `prov-activity` y `schema-version` en su interface. `components/session/src/kimun/session/engine.cljc` queda solo con el motor de datos. No cambian el valor de `schema-version` ni el formato de la huella.
- **Repo:** `/home/jp/proyectos/kimun`, con componentes en `components/` y configuración en `deps.edn`, `projects/*/deps.edn` y `bb.edn`.
- **Límites:** fuera quedan Datomic, el protocolo EngineStore, los motores, el formato de la huella guardada y las `clean-rel` y `decl-fingerprint` de detector y source-reading.

**AMBIGUEDADES**
1. Scope dice mover `clean-rel` y `decl-fingerprint` desde engine, y "Fuera" excluye "las funciones `clean-rel` y `decl-fingerprint` propias de detector y source-reading". No queda claro cuál de las dos versiones se mueve si ambas existen con ese nombre.
2. Paso 4 pide quitar de la interface solo `compute-watermark`, `diff-watermarks` y `prov-activity`, pero Scope incluye `engine-schema-version`, `clean-rel` y `decl-fingerprint`. Sin cita para ellos en el paso 4, no se sabe si se eliminan de la interface de session.
3. Paso 1 nombra la interface nueva como `compute`, `diff`, `prov-activity`, `schema-version`, mientras que Done When prohíbe alias de los nombres viejos. No queda claro si el renombre es parte del traslado o requiere un alias temporal.
4. Paso 3 dice "y engine.cljc para que use la interface nueva si aún necesita algo", pero Scope lista como usuarios "project-session, detector, journal, session" sin precisar qué debe cambiar en session.
5. Paso 6 dice "projects/*/deps.edn que lo necesiten" sin decir cuáles lo necesitan.
6. Paso 7 dice "docs y docstrings que nombren el lugar anterior", pero el único documento citado es `docs/v2/drafts/diseno-database-datomic.md`. Sin lista, no se sabe qué docs corregir.
7. Validación `ON=bb PARTS=1 scripts/test_jvm.sh ...` usa variables `ON` y `PARTS` que el input no define. Tampoco dice qué hace `bb test-python` respecto a esta tarea.
8. Done When exige que "un proyecto con una huella ya guardada se abre sin reconstruirse", pero no nombra proyecto ni fixture para comprobarlo.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `engine.cljc`, `interface/engine.cljc`, `engine_test.cljc`, los consumidores (`project_session/core.cljc`, `detector.cljc`, `journal/core.cljc`), `deps.edn` raíz, `projects/*/deps.edn` y `bb.edn`.
- **Cambios previstos:** crear `components/watermark` (`deps.edn`, `core.cljc`, `interface.cljc`); mover funciones y tests sin modificarlos; reescribir requires de los consumidores; quitar las funciones de la interface de session; registrar el componente en los tres archivos de configuración; corregir citas en docs.
- **Dependencias:** watermark no debe depender de session; los consumidores dependen de watermark.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, los dos `test_jvm.sh` y `bb test-python`, más el grep de Done When.

**FUTURO**
- Un humano decide la resolución de las ambigüedades 1 a 4 y la lista de proyectos de la 5.
- Un nodo ejecutor produce el código, los tests movidos y el commit (closeout_evidence: tests, commit).

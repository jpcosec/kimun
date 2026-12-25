## REFORMULACION
- **Propósito:** que los archivos del lenguaje se evalúen una sola vez, en `kimun.declaration`, y que `kimun.session` aplique las ops resultantes en vez de volver a evaluarlos con sus propias reglas.
- **Resultado:** `load-sources!` y `ensure-vocab!` usan `declaration`; `say-results` aplica las ops por archivo; `keep-functions` guarda funciones de comandos y hooks; se borran el evaluador de archivos de session y su caché de vocabularios en disco; `parity_test.cljc` pasa a `applied_test.cljc`.
- **Repo:** kimun, rama `refactor/session-aplica`.
- **Límites:** `eval!` sigue con sus macros; publicación y almacén quedan fuera.

## AMBIGUEDADES
1. "read-sources devuelve los resultados de todos los archivos evaluados, vocabularios primero, en modo estricto o tolerante". No define qué diferencia hay entre estricto y tolerante ni cuál es el valor por defecto. Obligaría a inventar la semántica de ambos modos.
2. "la opción :after-load recibe lo que un handler o un hook declara cuando corre". No dice el formato de lo declarado ni cómo se distingue un handler de un hook. Obligaría a inventar el contrato.
3. "un resultado sin funciones propias se comparte en el caché de evaluación aunque se pasen consultas". No define "funciones propias" ni qué significa "pasar consultas" en este contexto. Obligaría a inventar la condición de caché.
4. "omite los vocabularios ya cargados". No dice cómo se detecta que un vocabulario ya está cargado (por nombre, por hash, por sesión). Obligaría a elegir el criterio.
5. "la base de la sesión dice lo mismo que los archivos de este proyecto". No fija qué cuenta como "lo mismo" (igualdad exacta de ops, de datos, de orden). Obligaría a inventar la comparación de `applied_test`.
6. "19 archivos inválidos dan el mismo error en los dos lados". No se listan esos archivos ni se define qué es "el mismo error" (tipo, mensaje, posición).

## DRY-RUN
- **Lecturas previstas:** `components/declaration`, `components/session` (`load-sources!`, `ensure-vocab!`, `open`, `reload!`), `components/project-session` (opción `:eval-cache`), `parity_test.cljc`, `view_test.cljc` y el borrador `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`.
- **Cambios previstos:** añadir a `declaration` el resultado por archivo, el conversor a ops de `graph.db/transact` y `:after-load`; cambiar `session` para aplicar ops y guardar funciones; eliminar el evaluador de archivos y la caché de vocabularios; renombrar y reescribir el test de paridad como `applied_test.cljc`; ajustar `view_test.cljc`.
- **Dependencias:** `depends_on` vacío; la referencia principal es el borrador de análisis.
- **Validaciones futuras:** `bb lint`, `scripts/test_jvm.sh`, `clojure -M:poly check`, y comprobación manual de las condiciones de "Done When" en `applied_test` y `view_test`.

## FUTURO
- Un humano debe definir la semántica de los modos estricto y tolerante, el formato de `:after-load` y la lista de los 19 archivos inválidos antes de implementar.
- Un humano debe aprobar el borrado de la caché de vocabularios en disco.
- El cierre (`closeout_evidence`: tests y commit) y la actualización de `status`, `summary` y `tags` corresponden al ejecutor o al coordinador, no a esta revisión.

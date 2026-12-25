## REFORMULACION

- **Propósito:** que `kimun.declaration` sea el único evaluador del lenguaje de declaraciones, también en `eval!`. Hoy `session` conserva una copia de los macros, así que `eval` y los archivos aceptan cosas distintas.
- **Resultado:** `declaration/interactive` crea un contexto sci con los macros de `declaration` y sin archivo. Cada forma que declara entrega su op a `:after-load`, que en `session` es `say!`. Esa función aplica la op en la base de la sesión, guarda la función resultante y devuelve lo que la base conserva. Se borran `session-impl-fns`, `vocab-macros-src` y `make-sci-session`.
- **Repo:** `kimun`, rama `refactor/eval-con-declaration`.
- **Límites:** dentro, `components/declaration`, `components/session` (`eval!`, `open`, consultas), sus tests y el borrador de análisis. Fuera, la carga de archivos (ya integrada en 286070d1), Datomic y los lectores de la base en otros componentes.

## AMBIGUEDADES

1. "los handlers perdieron en 286070d1 dos formas de declarar": no se nombran esas dos formas, así que no se sabe qué casos debe cubrir `view_test.cljc`.
2. "declaration/interactive crea un contexto sci": no se indica si ese namespace ya existe ni dónde vive, porque la ruta no coincide con `components/declaration`.
3. "def-relation equivale a relation": no se dice si `def-relation` existe hoy como macro o si hay que crearlo.
4. "acepta proposiciones consultadas y nodos escritos como mapa": no se define el formato del mapa ni qué es un "hook".
5. "say!: la aplica en la base de la sesión": no se fija la firma de `say!` ni cómo se guarda "la función que trae".
6. "eval rechaza lo mismo que un archivo": solo se listan dos casos (ruta fuera del proyecto, `:reason` en blanco). Queda sin definir el resto de reglas de rechazo.
7. "una sesión sin escrituras las rechaza": no se define cómo se detecta una sesión sin escrituras.
8. "bb oracle" y `applied_test.cljc`: no se describe qué comprueba el oráculo ni si `applied_test.cljc` ya existe.
9. "los lectores de la base en otros componentes" frente a "las consultas" dentro de `session`: no se traza la frontera entre ambos.
10. "con los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra": esos rituales y el borrador `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md` no están en el input. Solo consta `current_node: ritual-execution`, y `pills` y `atoms` están vacíos.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** el TaskDoc; `components/declaration`; `components/session` (`eval!`, `open`, consultas); los tests asociados y el borrador de análisis.
- **Cambios previstos:** crear `declaration/interactive` con contexto sci; hacer que `eval!` delegue en `declaration`; añadir `say!` en `session`; borrar `session-impl-fns`, `vocab-macros-src` y `make-sci-session`; ajustar `view_test.cljc` y `applied_test.cljc`; actualizar el borrador.
- **Dependencias:** `task-test-de-paridad-entre-los-dos-evaluadores-de-declaraciones` y `task-todo-comando-pasa-por-el-servicio-con-flujo-y-un-turno-de-ejecucion` deben estar cerrados antes.
- **Validaciones futuras:** `bb lint`, `bb arch`, `scripts/check_poly.sh`, `scripts/test_jvm.sh`, `bb test`, `bb test-python`, `bb oracle`. Además, `closeout_evidence` exige `tests` y `commit`.

## FUTURO

- Decidir qué dos formas de declarar hay que restaurar en los handlers.
- Crear o confirmar la rama `refactor/eval-con-declaration`.
- Redactar el commit y ejecutar el cierre del ritual.
- Actualizar el contenido del borrador de análisis.
- Fijar la semántica de `def-relation` y del hook, si el humano lo decide así.

## REFORMULACION

- **Propósito:** tener un único evaluador del lenguaje de declaraciones. Hoy cada archivo se evalúa dos veces al abrir un proyecto, con implementaciones que difieren en casos borde.
- **Resultado:** `kimun.declaration` evalúa; `session` convierte resultados en ops, los transacta y guarda las funciones. `session/repl.cljc` queda solo con `help-entries`.
- **Repo:** kimun (task.code, estado draft).
- **Límites:** dentro, `components/declaration`, `components/session`, sus llamadores y los tests de `repl.cljc`. Fuera, Datomic, los lectores de la base en otros componentes y la sintaxis de las declaraciones.

## AMBIGUEDADES

1. "Pasos 2 a 5 del borrador": el borrador `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md` no está en el input, así que los pasos del Implementation Path no pueden verificarse.
2. "los mismos casos": el test de paridad (dependencia) no se describe, así que no se sabe qué casos conservar.
3. "casos borde" en que "difieren" las implementaciones: no se indica cuál comportamiento sobrevive. Forzaría elegir uno por mi cuenta.
4. "sus llamadores": no se enumeran, así que el alcance de cambios en llamadores es indefinido.
5. "evalúa cada archivo una vez": no hay criterio observable concreto para comprobarlo en Done When.
6. "evaluate-file conserva :run y :reason y recibe las consultas por parámetro": no se define qué consultas ni su forma.

## DRY-RUN

Hipotético, sin ejecutar nada:

- **Lecturas:** la tarea; el borrador de docs (no disponible); `components/declaration`, `components/session`, `session/repl.cljc` y sus llamadores; los dos tests de dependencia.
- **Cambios previstos:** firma de `evaluate-file`; `load-sources!` y `ensure-vocab!` pasan a `read-project` más ops; `eval!` usa macros de declaration; borrado del evaluador en `repl.cljc`; reemplazo del test de paridad.
- **Dependencias:** `task-test-de-paridad-entre-los-dos-evaluadores-de-declaraciones` y `task-todo-comando-pasa-por-el-servicio-con-flujo-y-un-turno-de-ejecucion` deben estar resueltas antes.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, `bb test-python`, `bb oracle`, más la comprobación de Done When.

## FUTURO

- **Decisión humana:** si una declaración puede consultar la base mientras se carga (el tercer paso del borrador).
- **Decisión humana:** qué implementación de los casos borde es la canónica.
- **Producto de otro nodo:** el borrador de análisis referenciado y el cierre de los dos tests de dependencia.

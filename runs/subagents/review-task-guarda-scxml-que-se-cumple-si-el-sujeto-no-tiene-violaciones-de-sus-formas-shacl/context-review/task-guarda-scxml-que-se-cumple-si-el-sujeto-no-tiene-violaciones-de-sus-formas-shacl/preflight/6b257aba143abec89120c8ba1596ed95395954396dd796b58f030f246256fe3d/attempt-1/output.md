REFORMULACION
- Propósito: que una transición de la máquina SpecLifecycle (scxml) se bloquee si el sujeto tiene violaciones SHACL de las formas que lo apuntan, de modo que `kimun next <id> --advance --event implement` se niegue sin repetir reglas en Datalog.
- Resultado: nueva forma de condición `(scxml/cond t "conforms")` que pasa si ningún resultado `sh:Violation` tiene `:focus` igual al sujeto; si falla, `:blocked` lista las formas (`:nonconforming`); si no hay juicio disponible, `:cond-error`. Incluye opts opcionales en `transition`/`on-retract`, cableado en `session.cljc`, tests y una frase en docs/v2/17-estandares.md.
- Repo: kimun (`components/scxml`, `components/session`, `bases/cli`, `docs`).
- Límites: no combinar SHACL con Datalog en una transición; no tocar `ops/sdk/scxml.cljc`; `detector.cljc` queda sin opts a propósito (transiciones con esta guarda bloqueadas con `:cond-error`); evaluate.cljc solo si hace falta para nombrar formas.

AMBIGUEDADES
1. "Si el nodo es un agregado..." no aplica; sin ambigüedad aquí. Ambigüedad real: "solo si hace falta para que el mensaje nombre las formas" (Scope). Obliga a decidir si el mensaje ya nombra formas vía `:why {:nonconforming ...}` o si hay que modificar evaluate.cljc; no está resuelto cuál es el caso.
2. "`:source-shape` sin repetir y ordenados" (Implementation 1). No se define qué es el orden (alfabético por IRI, por nombre corto) ni si `:source-shape` es IRI completa o etiqueta; habría que inventarlo.
3. "la función lanza (por ejemplo, falta el adaptador semántico)" (Implementation 1). No se indica qué excepciones/tipos se capturan ni si cualquier `Throwable` cuenta como error.
4. "Se juzga el grafo tal como está antes de la transición" (Implementation 1). No queda claro si el "antes" incluye cambios pendientes de la propia sesión en curso o solo el estado persistido.
5. "el nombre del sujeto" (Implementation 1). No se especifica si la comparación de `:focus` es contra el IRI, el id corto `t`, o el nombre canónico; obligaría a inventar la normalización.
6. Validación "bb test kimun.session" y "bb lint" se listan sin definir qué cubren tests nuevos de session; no hay test de session previsto en Implementation/Tests.
7. "Done When" exige `bb test kimun.scxml` en verde, pero el test de evaluate (que es el que prueba el bloqueo end-to-end) no figura como condición de cierre.
8. Dependencia: `depends_on` apunta a `task-exponer-validate-shapes-...`; no está claro si esa tarea ya está cerrada o si `validate-shapes` ya está inyectado como `:extra-fns`; el texto lo da por hecho.

FUTURO
- Decidir si la tarea `task-exponer-validate-shapes-...` está completa antes de empezar (humano/planificador).
- Decidir el criterio de orden e identidad de `:source-shape` y del nombre del sujeto (decisión de diseño).
- Confirmar si el cierre exige el test de evaluate además de machine_test (decisión del dueño de la tarea).
- Un nodo ejecutor produce los cambios de código y tests; un humano revisa el resultado.

DRY-RUN (hipotético, sin ejecutar)
- Lecturas: `machine.cljc` (read-cond, check-machine, transition, on-retract), `interface.cljc`, `session.cljc` (query-fns, scxml-transition, scxml-on-retract), `detector.cljc`, `evaluate.cljc`, `docs/v2/17-estandares.md`, tests existentes de machine y evaluate.
- Cambios previstos: añadir rama `"conforms"` en read-cond; añadir evaluación con `:shape-results` en el evaluador; añadir arity con opts en transition/on-retract; pasar `validate-shapes` desde query-fns; actualizar fila SCXML del doc 17; añadir casos en machine_test y evaluate_test.
- Dependencias: `validate-shapes` inyectado vía `:extra-fns`; adaptador pySHACL para evaluate_test (con salto si falta).
- Validaciones futuras: `bb lint`, `bb test kimun.scxml`, `bb test kimun.cli.commands.evaluate-test`, `bb test kimun.session`.

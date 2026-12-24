## REFORMULACION

- **Propósito:** un único evaluador del lenguaje de declaraciones. Hoy cada archivo se evalúa dos veces con implementaciones que difieren en casos borde.
- **Resultado:** `kimun.declaration` evalúa; `session` convierte sus resultados en ops, las transacta y guarda las funciones. Sin macros ni `expand-*` en `session`, `session/repl.cljc` solo con `help-entries`, y un test de paridad sustituido por tests del evaluador único.
- **Repo:** kimun. Componentes `declaration` y `session`, sus llamadores y `repl.cljc`.
- **Límites:** fuera Datomic, los lectores de otros componentes y la sintaxis de declaraciones. Depende de dos tareas previas.

## AMBIGUEDADES

1. "Cambia lo que ya ve un proyecto, por confirmar con el dueño: declare read y los paquetes pasan a mostrar las proposiciones de funciones auxiliares importadas". No está decidido si ese cambio se acepta.
2. "con --no-reading o eval se rechazan archivos que hoy session acepta". Falta saber si ese rechazo es aceptable.
3. "El paso de load-sources! espera que el dueño decida si una declaración puede consultar la base mientras se carga". Bloquea ese paso.
4. "Pasos 2 a 5 de la sección 'Orden' del borrador". El borrador no está en el input, así que los pasos son inaccesibles.
5. "recibe por parámetro las funciones de consulta (query-fns de session)". No se define la firma ni qué funciones entran.
6. "Los llamadores son los que usan load-sources!, open, reload!, ensure-vocab! o eval! de session". No se enumeran, así que el conjunto a migrar se tiene que inferir.
7. "los mismos casos". No se listan los casos del test de paridad a conservar.

## DRY-RUN

Hipotético, sin ejecutar nada:

- **Lecturas:** `components/declaration`, `components/session`, `session/repl.cljc`, el test de paridad, los llamadores listados, y el borrador referenciado.
- **Cambios previstos:**
  - `evaluate-file` aplica las cuatro diferencias de conducta y recibe las funciones de consulta por parámetro.
  - `load-sources!` y `ensure-vocab!` pasan a `read-project` más ops.
  - `eval!` usa los macros de `declaration`.
  - Se borra el evaluador de `session/repl.cljc`.
  - El test de paridad se reemplaza por tests del evaluador único.
- **Dependencias:** las dos tareas de `depends_on` deben estar cerradas.
- **Validaciones:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, `bb test-python`, `bb oracle`.

## FUTURO

- Un humano debe decidir si las declaraciones pueden consultar la base durante la carga.
- Un humano debe confirmar los cambios visibles para el proyecto (`declare read`, paquetes, rechazos con `--no-reading` o `eval`).
- Otro nodo debe producir o recuperar los pasos 2 a 5 del borrador.

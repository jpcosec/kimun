## REFORMULACION

- **Propósito:** que la transición `implement` de SpecLifecycle se bloquee si el sujeto tiene violaciones SHACL de sus formas, sin repetir esas reglas en Datalog.
- **Resultado:** una guarda `(scxml/cond t "conforms")` que se cumple si ningún `sh:Violation` tiene como foco el sujeto. Si falla, `:blocked` nombra las formas; si no hay juicio posible, `:cond-error`.
- **Repo:** kimun. Toca `components/scxml`, `components/session`, `bases/cli` (solo si hace falta) y `docs/v2/17-estandares.md`.
- **Límites:** no combina SHACL y Datalog en una misma transición, no modifica `ops/sdk/scxml.cljc` y depende de `task-exponer-validate-shapes-y-operational-value-a-los-comandos-de-plugin-con-kimun-check-context`.

## AMBIGUEDADES

1. "ningún resultado con :severity "sh:Violation" tiene :focus igual al nombre del sujeto": no se define cómo se compara el foco (IRI, nombre canónico o `ns:nombre`) con el nombre del sujeto.
2. ":nonconforming [formas]… los :source-shape sin repetir y ordenados": no se fija el tipo de identificador de forma (keyword, IRI o string), y de ello dependen el orden y el mensaje.
3. "evaluate.cljc solo si hace falta para que el mensaje nombre las formas": el Implementation Path no lo menciona, así que no se sabe si hace falta.
4. "Se juzga el grafo tal como está antes de la transición": no dice cómo aplica esto a `on-retract`, que retira en lugar de transicionar.
5. "(:results (validate-shapes))": la firma de `validate-shapes` no aparece en el input; no se sabe si admite cero argumentos ni la forma exacta de su resultado. Tampoco consta el estado de la tarea de la que depende.
6. "con pySHACL y salto si falta el adaptador": no se indica el mecanismo de salto ni dónde vive el proyecto de prueba.
7. Cierre: "Done When" pide `bb lint` y `bb test kimun.scxml`; "Validation" añade `evaluate-test` y `kimun.session`. No queda claro cuál es la condición de cierre.
8. Input incompleto: `pills`, `atoms` y `files` del TaskDoc están vacíos, y no llegan los rituales del Board ni el contenido de los archivos nombrados.

## DRY-RUN

- **Lecturas:** TaskDoc; `machine.cljc`, `interface.cljc`, `session.cljc`, `evaluate.cljc`, `detector.cljc`, `docs/v2/17-estandares.md`, `machine_test.cljc`, `evaluate_test.cljc`. `ops/sdk/scxml.cljc` solo como contexto.
- **Cambios previstos:** rama `"conforms"` en `read-cond`; sin hallazgo en `check-machine`; `opts` opcional en `transition` y `on-retract`; `session.cljc` pasa `:shape-results`; `detector.cljc` sin cambios (las transiciones con esta guarda quedan en `:cond-error`); tests nuevos; una frase en la fila SCXML del doc 17.
- **Dependencias:** `validate-shapes` expuesta por la tarea previa y el adaptador pySHACL.
- **Validaciones futuras (no ejecutadas):** `bb lint`, `bb test kimun.scxml`, `bb test kimun.cli.commands.evaluate-test`, `bb test kimun.session`.

## FUTURO

- Un ejecutor decide si `evaluate.cljc` entra o no, según el alcance real del mensaje.
- Un humano fija el criterio de cierre (ambigüedad 7) y confirma el estado de la tarea dependiente.
- Un humano decide si `detector.cljc` debe pasar `opts` o dejar `:cond-error` a propósito.
- Un nodo ejecutor produce el commit y la evidencia de cierre.
- Si se quiere un bundle completo, alguien debe aportar rituales, átomos y archivos nombrados.

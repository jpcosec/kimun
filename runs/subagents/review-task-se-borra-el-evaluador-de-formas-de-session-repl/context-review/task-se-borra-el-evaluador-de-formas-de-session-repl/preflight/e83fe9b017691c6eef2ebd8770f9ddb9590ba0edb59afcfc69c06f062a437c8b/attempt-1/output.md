REFORMULACION
- Propósito: eliminar el tercer evaluador de formas, session.repl, para que las formas de la sesión las evalúe solo session.
- Resultado: desaparecen session.repl y su interface; help-entries se mueve a donde session describe su SDK sin cambiar sus datos; los tests que usan eval-form/eval-forms pasan a la evaluación de la sesión; lo que solo comprobaba repl_test pasa a session_test.
- Repo: kimun (/home/jp/proyectos/kimun).
- Límites: dentro, session.repl, su interface y test, help-entries (usado por bases/service/sdk), tests de notation y views y el componente test-sdk que llaman a eval-form/eval-forms. Fuera, d-q, d-pull, el evaluador Datalog y el evaluador de declaraciones.

AMBIGUEDADES
1. "mover help-entries a donde session describe su SDK": no se indica el destino concreto ni el namespace. Obligaría a inventar la ubicación.
2. "lo que solo comprobaba repl_test y sigue siendo comportamiento de la sesión": no se identifica qué casos son esos. Obligaría a decidir cuáles pasan a session_test.
3. "pasar los tests ... a la evaluación de la sesión": no se define la firma de reemplazo de eval-form/eval-forms. Obligaría a inventar la API.
4. "sdk-catalog responde lo mismo que antes": no se especifica la comparación de referencia (qué salida se toma como antes). Obligaría a inventar el criterio de equivalencia.
5. "Validation" lista `scripts/test_jvm.sh`, `bb test`, `bb lint`, `clojure -M:poly check` sin indicar cuáles son obligatorios ni el orden. Obligaría a decidir el subconjunto.

DRY-RUN (hipotético, sin ejecutar)
- Lecturas: session.repl y su test, help-entries, bases/service/sdk, tests de notation, views y test-sdk que llaman a eval-form/eval-forms, y la definición de sdk-catalog.
- Cambios previstos: mover help-entries al namespace del SDK de session (datos intactos); reescribir los tests que usan eval-form/eval-forms para usar la evaluación de session; migrar a session_test los casos de repl_test que describen comportamiento vigente; borrar session.repl y su interface.
- Dependencias: los tests de notation, views y test-sdk dependen del reemplazo de eval-form/eval-forms; sdk-catalog depende de la nueva ubicación de help-entries.
- Validaciones futuras: scripts/test_jvm.sh, bb test, bb lint, clojure -M:poly check; comprobar que sdk-catalog produce la misma salida que antes y que ningún caso de comportamiento vigente desaparece.

FUTURO
- Decidir el namespace destino de help-entries y la firma de reemplazo de eval-form/eval-forms (decisión humana o del nodo de diseño).
- Fijar la salida de referencia de sdk-catalog para comparar.
- Listar los casos de repl_test a migrar.
- Ejecutar el borrado y las validaciones (nodo ejecutor).

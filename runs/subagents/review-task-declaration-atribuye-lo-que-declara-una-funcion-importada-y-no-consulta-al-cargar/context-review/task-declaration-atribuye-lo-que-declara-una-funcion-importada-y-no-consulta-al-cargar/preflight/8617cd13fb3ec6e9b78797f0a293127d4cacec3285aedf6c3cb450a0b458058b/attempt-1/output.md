## REFORMULACION

- **Propósito:** que una declaración no consulte la base durante la carga, y que un proyecto existente vea lo que hoy se pierde en `kimun.declaration`.
- **Resultado:** lo que declara una función importada queda en el archivo que la llama, con la línea de la forma que la llama. Las definiciones heredan `:how` y `:by` del ns. Una consulta durante la carga produce `:declare/query-at-load` con archivo y línea.
- **Repo:** kimun, rama `refactor/evaluador-unico`. Ámbito: `components/declaration` (core.cljc, project_test.cljc), el test de paridad de `components/project-session` y el borrador `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`. Fuera: `components/session`.
- **Límites:** no toca `components/session`, que es del evaluador único.

## AMBIGUEDADES

1. "`sci/parse-next` y `sci/eval-form` dentro de un `eval-string+`". No se define `eval-string+` ni si ya existe; obligaría a inventar su firma y su comportamiento sobre el namespace.
2. "La variable dinámica `*evaluating*` tiene ese estado". No se dice dónde se declara ni cómo se enlaza; habría que inventar su ámbito.
3. "`home` la usa para mandar al archivo que llama". No se indica el mecanismo de envío; habría que inventarlo.
4. "after-load para rechazar cada consulta". No se explica qué es `after-load` ni cómo se conecta con el error.
5. "las relaciones" como referencia para `:ns-how` y `:ns-by`. No se sabe si esos campos ya existen en el estado; habría que inventar su forma.
6. "el error de seis consultas durante la carga". No se listan las seis formas; habría que inventar los casos de prueba.
7. "Validation" cita `clojure -M:poly check` y `scripts/test_jvm.sh`. No hay criterio de paso ni se confirma que `parity_test.cljc` exista con ese nombre.
8. "lo que hoy se pierde". No se define qué debe mostrar un proyecto existente ni si hay migración.

## DRY-RUN

- **Lecturas previstas:** la tarea, `components/declaration/core.cljc`, `project_test.cljc`, el test de paridad de `project-session` y el borrador de análisis.
- **Cambios previstos:** en `core.cljc`, registrar `:form-line` en el estado del archivo, evaluar forma por forma, enlazar `*evaluating*` durante la carga, resolver `home` y `after-load`, y propagar `:ns-how`/`:ns-by` a las definiciones. En los tests, añadir los casos de archivo, línea y autor, y los de error. En el borrador, ajustar el análisis.
- **Dependencias:** biblioteca `sci`, la rama `refactor/evaluador-unico` y la existencia de los campos de estado de las relaciones.
- **Validaciones futuras:** `bb lint`; `scripts/test_jvm.sh kimun.declaration kimun.project-session kimun.source-reading`; `clojure -M:poly check`.

## FUTURO

- Un nodo ejecutor implementa el cambio en `core.cljc` y los tests, y produce la evidencia de tests y commit.
- Un humano decide la forma exacta del error `:declare/query-at-load` y el alcance de la migración para proyectos existentes.
- Un humano o el evaluador único decide los cambios en `components/session`.

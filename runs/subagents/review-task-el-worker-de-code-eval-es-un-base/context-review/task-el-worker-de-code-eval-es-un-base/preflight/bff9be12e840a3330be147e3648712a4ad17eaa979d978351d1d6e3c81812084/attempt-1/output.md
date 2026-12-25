REFORMULACION

- **Propósito:** Eliminar la anomalía de que el proceso de code eval arranque desde `-main` dentro de `command`, que en Polylith debe ser un base; y retirar la fachada `command/errors.cljc` y las descripciones con bricks inexistentes.
- **Resultado:** `code_mode_worker` y su test salen de `components/` para vivir en un base chico con el `-main`; los projects y deps que lo cargan lo referencian; `command/errors.cljc` se borra y sus llamadas pasan a `errors` directo; existe un chequeo en `bb lint` que falla ante un docstring que cite un `kimun.*` inexistente, y los existentes se corrigen.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** Dentro: `code_mode_worker` y test, su lanzador, projects y deps, `command/errors.cljc`, docstrings. Fuera: protocolo del worker, aislamiento, límite de tiempo, comportamiento de code eval, renombrar bricks.

AMBIGUEDADES

1. **"la evaluación del pedido queda en un componente, donde ya viva algo parecido"** — no dice qué componente ni qué es "algo parecido"; obligaría a inventar la ubicación de la lógica de evaluación.
2. **"el jar del servicio lo sigue pudiendo lanzar"** — no indica si el jar debe incluir el base nuevo en su build ni cómo se verifica; obligaría a suponer la configuración del uber-jar.
3. **"Un chequeo en bb lint que falle cuando un docstring cite un namespace kimun.*"** — no define cómo distinguir un namespace inexistente de uno válido (¿índice de namespaces, resolución de requires, lista de bricks?); obligaría a inventar el mecanismo de detección.
4. **"code eval responde igual con servicio y sin él"** — no define qué es "responder igual" (mismo resultado, mismo formato de error, mismo tiempo); obligaría a fijar el criterio de equivalencia.
5. **"Borrar command/errors.cljc y llamar a errors directo"** — no indica si `errors` ya existe como brick ni dónde; obligaría a suponer el destino de las llamadas.

DRY-RUN

- **Lecturas previstas:** `components/command/src/.../code_mode_worker.clj*` y su test; los `deps.edn`/projects que lo referencian; `command/errors.cljc` y sus consumidores; grep de docstrings con `kimun.*`; `scripts/test_jvm.sh`, `scripts/check_poly.sh`, `bb.edn` (tareas lint/arch).
- **Cambios previstos:** crear base con `-main`; mover lectura/escritura de stdin/stdout ahí; mover la evaluación a un componente existente; actualizar projects y deps; borrar `command/errors.cljc` y reapuntar requires; añadir regla en `bb lint`; corregir docstrings afectados.
- **Dependencias:** la ubicación de la evaluación (ambigüedad 1) y el criterio de lint (ambigüedad 3) deben resolverse antes de editar.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`; comprobar que no quede `-main` bajo `components/`; ejecutar code eval con y sin servicio y desde el jar; probar que `bb lint` falle con un namespace citado inexistente y pase sobre el repo.

FUTURO

- Un humano debe decidir el componente destino de la lógica de evaluación y el mecanismo de detección de namespaces.
- Un ejecutor debe confirmar el criterio de "responde igual" con el dueño de la tarea.
- El nodo de ritual-execution (estado `draft`) debe generar el plan de cambios tras esas decisiones.

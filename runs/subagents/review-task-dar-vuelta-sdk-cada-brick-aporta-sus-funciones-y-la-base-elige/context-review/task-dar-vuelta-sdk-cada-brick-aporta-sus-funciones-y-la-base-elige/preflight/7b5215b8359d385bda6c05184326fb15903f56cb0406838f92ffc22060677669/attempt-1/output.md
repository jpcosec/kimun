## REFORMULACION

- **Propósito:** que `sdk` deje de depender de los bricks del dominio. Cada grupo de funciones pasa a vivir en el componente dueño de su operación, para que `poly test` no arrastre casi todo el repo ante cualquier cambio.
- **Resultado:** `sdk` recibe grupos `{:name, :catalog, :fns}`, rechaza nombres repetidos y arma `sdk-catalog` con los incluidos. `project-session/open` recibe los grupos por argumento. Cada base declara los grupos que ofrece. Un test compara el catálogo de cli con el anterior.
- **Repo:** `/home/jp/proyectos/kimun`, rama `refactor/sdk-por-grupos` sobre `main`, con las tareas de partición de rdf, models y pkg ya cerradas.
- **Límites:** no cambiar qué hace una función del SDK, su nombre, su firma ni su texto de ayuda.

## AMBIGUEDADES

1. "los componentes que reciben un grupo, bases y projects": no se enumeran los componentes afectados, así que el alcance real debe inferirse.
2. "si eso forma un ciclo, va al participante de más arriba": no se define "más arriba" en el grafo de dependencias.
3. "http, los que usan sus rutas": no se dice cómo identificar qué grupos usa cada ruta de http.
4. "una función que recibe el contexto de la sesión": la forma de ese contexto no está descrita.
5. "compara el catálogo completo de cli con el de antes": no se indica dónde ni cuándo se captura la línea base, ni cómo se compara una firma.
6. "se anota cuántos bricks lleva cada project": no se dice dónde ni en qué formato anotarlo.
7. "sdk no requiere ningún componente del dominio": no se define qué cuenta como dominio.

## DRY-RUN

- **Lecturas:** `components/sdk`, `project-session`, las bases, los projects y las salidas de las tres tareas previas.
- **Cambios previstos:** definir el contrato de grupo en `sdk`; agregar la unión con rechazo de duplicados; cambiar `project-session/open` para recibir grupos; declarar grupos por base; mover cada grupo a `kimun.<brick>.interface.sdk`; ajustar las dependencias de los projects.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y el test de catálogo de cli.
- **Nada se ejecuta en esta revisión.**

## FUTURO

- Capturar la línea base del catálogo de cli antes de tocar código.
- Decidir la ubicación de cada grupo si surge un ciclo.
- Escribir el código, el test y la anotación de bricks por project.
- Confirmar que las tres tareas previas están efectivamente cerradas.

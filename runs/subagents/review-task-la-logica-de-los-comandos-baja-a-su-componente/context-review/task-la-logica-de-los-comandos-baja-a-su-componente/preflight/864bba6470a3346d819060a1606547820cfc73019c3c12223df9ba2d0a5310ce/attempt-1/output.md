## REFORMULACION

- **Propósito:** Que cada comando de la CLI solo lea argumentos, llame a un componente y arme la respuesta, de modo que la lógica viva en el componente dueño de su tema. Forma parte del orden Polylith pedido por JP.
- **Resultado:** Los comandos graph, models, code, stores, evaluate, direct, include, fields, sparql, edit y search quedan delgados. Su lógica se mueve a componentes y el original se borra. Los tests siguen a la función.
- **Repo:** kimun, rama `refactor/comandos-delgados`.
- **Límites:** No cambian nombres, opciones, salida ni códigos de salida. No se toca el servicio. Depende de `task-los-comandos-salen-de-la-cli-a-un-componente-command`.

## AMBIGUEDADES

1. "lo de graph y evaluate va al componente dueño de su tema": no dice qué componente es ese. Para ubicarlo habría que inventar el destino.
2. "según la tabla de la sección 1 de docs/v2/drafts/diseno-servicio-y-cli.md": la tabla no está en el input. No puedo confirmar los destinos del resto de comandos.
3. "comprobando cada destino contra los bricks de hoy": no se listan los bricks existentes. No puedo verificar qué componente existe.
4. "abre procesos ni edita texto por su cuenta": no se identifica qué comando hace eso. Habría que suponer cuál es (probablemente edit o search) y qué cuenta como "proceso".
5. "comprobado con el test que ya existe": el test no está nombrado. No sé qué verifica la lista de comandos y su ayuda.
6. "los tests siguen a la función": no se dice dónde están hoy los tests ni a qué componente deben ir.

## DRY-RUN

- **Lecturas previstas:** la tabla de la sección 1 del documento de diseño; los comandos listados y su código actual; los componentes existentes; el test de lista de comandos y ayuda.
- **Cambios previstos:** por cada comando, mover la lógica a su componente dueño y dejar en la CLI solo lectura de argumentos, llamada y formato. Borrar el original. Mover los tests junto con la función movida.
- **Dependencias:** la tarea `task-los-comandos-salen-de-la-cli-a-un-componente-command` debe estar cerrada antes.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y el test de lista de comandos y ayuda sin cambios.

## FUTURO

- Un humano decide el componente dueño de graph y evaluate, y confirma el resto de destinos según la tabla del documento.
- Un humano decide si la lógica de edit y search que abre procesos o edita texto entra en el componente o queda fuera del alcance.
- Otro nodo verifica que la tarea previa esté cerrada antes de ejecutar.

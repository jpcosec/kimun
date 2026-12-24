## REFORMULACION

- **Propósito:** que cada comando de la CLI solo lea argumentos, llame a un componente y arme la respuesta.
- **Resultado:** la lógica de graph, models, code, stores, evaluate, direct, include, fields, sparql, edit y search pasa a su componente dueño. El original se borra y los tests siguen a la función.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), rama `refactor/comandos-delgados`.
- **Límites:** no cambian nombres, opciones, salida ni códigos de salida. El servicio queda fuera. Depende de `task-los-comandos-salen-de-la-cli-a-un-componente-command`.
- **Nota:** el encargo anuncia rituales, pills, átomos y archivos, pero solo llegó el TaskDoc. No puedo verificar esos elementos.

## AMBIGUEDADES

1. "la tabla nombra sdk como destino": la tabla de `docs/v2/drafts/diseno-servicio-y-cli.md` no llegó. El destino de cada comando tendría que inventarse.
2. "los componentes dueños de su lógica": ningún componente está nombrado. Habría que inventar el mapa comando→componente, incluidos sparql, edit y search.
3. "los tests siguen a la función" y "con el test que ya existe": no se nombra ningún test. No sé cuál comprueba la lista de comandos y su ayuda.
4. "Ningún comando recorre el grafo, abre procesos ni edita texto por su cuenta": no se dice qué comandos hacen hoy cada cosa, así que el alcance del criterio se infiere.
5. "bb lint", "bb test" y "scripts/test_jvm.sh": no se indica cuál es la ejecución canónica ni si las tres deben pasar.
6. "files: []", "pills: []", "atoms: []": el encargo prometía esos elementos. Con listas vacías no puedo cruzar los cambios con otros documentos.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** el TaskDoc; la sección 1 de `docs/v2/drafts/diseno-servicio-y-cli.md`; el código de cada comando listado y de su componente candidato; los tests que cubren la lista y la ayuda de comandos.
- **Cambios previstos:** por comando, identificar la lógica de grafo, procesos o edición de texto; moverla a una función del componente dueño; dejar en el comando solo parseo, llamada y formato; borrar el original; mover los tests junto a la función.
- **Dependencias:** que la tarea padre esté cerrada y que la rama exista.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y el test existente de lista y ayuda sin cambios.

## FUTURO

- Un nodo produce el mapa comando→componente dueño y el destino de graph y evaluate según la tabla.
- Un humano decide la ejecución canónica (bb o JVM) y qué test cubre la lista y la ayuda.
- Un humano decide si el commit va en la rama y si el cierre se registra como evidencia.

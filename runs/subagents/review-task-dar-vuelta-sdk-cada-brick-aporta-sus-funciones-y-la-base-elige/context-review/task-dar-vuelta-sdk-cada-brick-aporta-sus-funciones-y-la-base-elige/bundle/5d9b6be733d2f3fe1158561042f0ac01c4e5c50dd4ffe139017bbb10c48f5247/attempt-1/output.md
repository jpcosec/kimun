## REFORMULACION
- **Propósito:** que `sdk` deje de conocer las funciones del dominio y que cada grupo de funciones viva con su componente dueño, para que el repo sea un Polylith ordenado.
- **Resultado:** `sdk` junta los grupos `{:name, :catalog, :fns}` que recibe, rechaza nombres repetidos y arma `sdk-catalog` solo con los incluidos. `project-session/open` recibe los grupos por argumento. Cada base declara sus grupos. Los projects quedan con los bricks que alcanzan sus bases.
- **Repo:** kimun, rama `refactor/sdk-por-grupos` sobre `main`, con los tres tasks de partición (`rdf`, `models`, `pkg`) como dependencias.
- **Límites:** no cambiar el comportamiento, nombre, firma ni texto de ayuda de ninguna función del SDK.

## AMBIGUEDADES
1. "rutas" no define qué grupos usa `http`: "http, los que usan sus rutas". Obligaría a inventar la correspondencia entre rutas y grupos.
2. "va al participante de más arriba" no define qué significa "más arriba" en el grafo de dependencias. Obligaría a inventar un criterio de desempate.
3. "un test compara el catálogo completo de cli con el de antes" no dice dónde se guarda la foto "antes". Obligaría a inventar la fuente de referencia.
4. "el contexto de la sesión" no dice qué contiene. Obligaría a inventar la forma de `:fns`.
5. "rechaza nombres repetidos" no dice cómo se rechaza (excepción, error de validación, nil). Obligaría a inventar el mecanismo.
6. "se anota cuántos bricks lleva cada project" no dice dónde se anota. Obligaría a inventar el destino.
7. El encargo menciona rituales del Board, pills, átomos y archivos nombrados, pero solo recibí el TaskDoc. Obligaría a asumir su contenido o a omitirlo.

## DRY-RUN
- **Lecturas previstas:** `components/sdk`, `components/project-session`, las bases y projects, y los `interface.sdk` existentes de rdf, models y pkg.
- **Cambios previstos:**
  - Definir el contrato del grupo y el agregado de `sdk`.
  - Mover las funciones a `kimun.<brick>.interface.sdk` de cada dueño.
  - Cambiar `project-session/open` para recibir grupos por argumento.
  - Declarar los grupos en cada base y ajustar las dependencias de los projects.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y el test de catálogo contra una foto previa.
- **Ejecución:** ninguna; esto es una descripción hipotética.

## FUTURO
- Un humano decide dónde va un grupo si hay ciclo.
- Un ejecutor produce el código, el test de catálogo y el recuento de bricks por project.
- Un humano confirma que las tres tareas de partición están cerradas antes de empezar.

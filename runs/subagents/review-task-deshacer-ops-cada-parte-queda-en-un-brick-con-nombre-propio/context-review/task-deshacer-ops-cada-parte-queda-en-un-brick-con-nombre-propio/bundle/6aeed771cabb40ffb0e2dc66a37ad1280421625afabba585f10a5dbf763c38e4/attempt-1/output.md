## REFORMULACION

- **Propósito:** eliminar el brick `components/ops` y repartir sus partes en bricks con nombre de función, según la guía de Polylith. Con ello se reduce el número de bricks de los projects cli, http y mcp (hoy entre 33 y 36).
- **Resultado:** `components/ops` no existe, ningún archivo vigente nombra `kimun.ops` y pasan `poly check` y las dos suites.
- **Repo:** kimun. El TaskDoc no lo nombra; lo tomo del entorno.
- **Límites:** dentro, mover y renombrar código, tests y referencias vigentes. Fuera, cambiar comportamiento, CLI, formato de respuestas, y los bricks runtime, ports y declare.

## AMBIGUEDADES

1. "el resto de ops.sdk" (Implementation Path): no se da nombre de brick para esa parte, así que habría que inventarlo.
2. "ops.declare → declaration-files" (Implementation Path) frente a "Fuera: … declare": no está claro si `ops.declare` entra en el alcance o si su mención es solo de nombre.
3. "ops.pdf va a pdf y ops.pkg a pkg" (Implementation Path): no se dice si esos bricks ya existen (habría que fusionar) o hay que crearlos.
4. "ningún archivo vigente" y "docs vigentes" (Done When / Scope): no define qué documentos cuentan como vigentes ni cómo tratar los archivos históricos.
5. "Los tests se mueven con su código" (Implementation Path): no se indica si los nombres de namespace en `scripts/test_jvm.sh` y en `bb test` también cambian.
6. El encargo pide actualizar las dependencias de cli, http y mcp, pero el TaskDoc no lo dice; solo fija que `poly check` pase.
7. Tu encargo menciona pills, átomos y archivos ligados, pero el input trae `pills: []`, `atoms: []`, `files: []` y `pointers: []`, y ningún ritual del Board. No hay nada que citar de esas fuentes.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** `components/ops` y sus tests; búsqueda de `kimun.ops` en código y docs; `deps.edn` y las definiciones de los projects cli, http y mcp.
- **Cambios previstos:** crear envelope, contrib, include, ingest, vocabulary, declaration-files, search, reference, project-writer y sdk; mover ops.pdf a pdf y ops.pkg a pkg; mover cada test con su código; actualizar dependencias de cli, http y mcp; eliminar `components/ops`.
- **Dependencias:** rdf y declare deben estar disponibles antes de vocabulary y declaration-files, que dependen de session y workspace-io.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y una búsqueda final de `kimun.ops` en archivos vigentes.

## FUTURO

- Un humano debe decidir si pdf y pkg ya existen o se crean (ambigüedad 3).
- Un humano debe decidir qué cuenta como doc vigente (ambigüedad 4).
- Un humano debe dar el nombre del brick para el resto de ops.sdk (ambigüedad 1).
- Un ejecutor futuro debe producir el commit y la evidencia de tests que pide `closeout_evidence`.

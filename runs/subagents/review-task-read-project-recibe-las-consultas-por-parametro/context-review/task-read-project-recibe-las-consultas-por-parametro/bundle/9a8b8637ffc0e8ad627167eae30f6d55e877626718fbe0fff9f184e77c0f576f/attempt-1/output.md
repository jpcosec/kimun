## REFORMULACION

- **Propósito:** permitir que `read-project` reciba consultas externas, para que `session` pueda usar `kimun.declaration` como evaluador único de handlers, hooks y recetas.
- **Resultado:** `read-project` acepta `:query-fns` (mapa símbolo→función), y los archivos evalúan con esas consultas en lugar de las vacías. Las palabras que declaran (`relation`, `at`, `files`, `generated`, `reading`) siempre ganan. Con `:query-fns` no se lee ni escribe el caché de evaluación.
- **Repo:** kimun, rama `refactor/evaluador-unico`, con foco en `components/declaration` (`core.cljc` y sus tests).
- **Límites:** fuera `session`, `read-project-affected` y el grafo de declaraciones. No decide si una declaración puede consultar la base durante la carga (decisión del dueño).

## AMBIGUEDADES

1. Input: "make-ctx recibe query-fns y las pone sobre ro-query-fns". No se da la firma ni el contenido de `kimun.declare.impl`; habría que inventar cómo se enlazan.
2. Input: "las consultas no se exportan como funciones auxiliares del archivo". No se define qué significa "exportar" aquí ni qué mecanismo lo evita.
3. Input: "con una consulta distinta y el mismo caché no se mezclan" (Done When) frente a "Con :query-fns no se lee ni se escribe el caché" (Implementation Path). Son contradictorios: no está claro si el caché participa con `:query-fns`.
4. Input: "terms, q, d-q y las demás". No se enumera el conjunto de símbolos válidos para `:query-fns`.
5. Input: "En project_test.cljc". Ese archivo no aparece en Scope ni en Validation; no se sabe dónde vive ni qué prueba.
6. Input: "Rituales del Board, pills ligadas, átomos ligados". Ninguno se incluye en el input, así que el bundle no tiene esas fuentes.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** `components/declaration/core.cljc`, sus tests, las definiciones de `ro-query-fns`, `ro-q`, `ro-dq`, `ro-dpull` en `kimun.declare.impl`, las opciones de `read-project` y `project_test.cljc`.
- **Cambios previstos:** `make-ctx` con `query-fns`; `q`, `d-q`, `d-pull` sustituyen a los `ro-*`; `evaluate-file` y `evaluate-seq` reciben las consultas; bypass del caché cuando hay `:query-fns`.
- **Dependencias:** `session` no cambia; el caché debe resolver la contradicción de la ambigüedad 3.
- **Validaciones futuras:** `bb lint`; `bb test kimun.declaration kimun.project-session.parity-test`; `scripts/test_jvm.sh` con los mismos namespaces.

## FUTURO

- Decidir la política de caché con `:query-fns` (ambigüedad 3). Lo decide un humano.
- Decidir si una declaración puede consultar la base durante la carga. Es del dueño, según el Scope.
- Fijar el conjunto de símbolos de `:query-fns` (ambigüedad 4).
- Un nodo ejecutor debe leer el código real de `core.cljc` y de `impl` antes de implementar.

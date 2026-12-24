## REFORMULACION

- **Propósito:** que los archivos evaluados por `kimun.declaration` puedan consultar una base externa, para que session use declaration como evaluador único de handlers, hooks y recetas.
- **Resultado:** `read-project` acepta `:query-fns`, un mapa de símbolo a función. `make-ctx` lo instala sobre `ro-query-fns` en el namespace del archivo, y `q`, `d-q` y `d-pull` reemplazan a `ro-q`, `ro-dq` y `ro-dpull`. Las palabras que declaran (`relation`, `at`, `files`, `generated`, `reading`) siempre ganan. Con `:query-fns` no se lee ni escribe el caché de evaluación. Sin `:query-fns`, el comportamiento no cambia.
- **Repo:** kimun, rama `refactor/evaluador-unico`, componente `declaration`.
- **Límites:** fuera de alcance session, `read-project-affected`, el grafo de declaraciones y la decisión de consultar la base durante la carga.

## AMBIGUEDADES

1. "read-project acepta :query-fns, un mapa de símbolo a función". No dice qué símbolos son válidos ni qué ocurre con claves desconocidas o ausentes. Obligaría a inventar el conjunto aceptado.
2. "terms, q, d-q y las demás responden solo con lo del archivo". "Las demás" no está enumerado. Sin la lista no se sabe qué símbolos sobrescribir.
3. "dos evaluaciones con consultas distintas y el mismo caché no se mezclan" frente a "Con :query-fns no se lee ni se escribe el caché de evaluación". Si con `:query-fns` no hay caché, no hay "mismo caché" que probar. Obligaría a inventar qué caché usa el test.
4. "En project_test.cljc, el handler de un comando". El archivo aparece solo en Done When. Scope nombra "components/declaration (core.cljc y sus tests)" y no dice si `project_test.cljc` está dentro del alcance ni dónde vive.
5. "evaluate-file y evaluate-seq las pasan desde las opciones de read-project". No se describe la firma de `read-project` ni cómo llegan las opciones hasta esas funciones.

## DRY-RUN

Hipotético; no se ejecuta nada.

- **Lecturas:** `components/declaration/core.cljc` y sus tests; `project_test.cljc`; las definiciones `ro-q`, `ro-dq`, `ro-dpull` y `ro-query-fns` en `kimun.declare.impl`.
- **Cambios previstos:** añadir `query-fns` a `make-ctx`; reenlazar `q`, `d-q` y `d-pull`; pasar las opciones por `evaluate-file` y `evaluate-seq`; omitir el caché cuando hay `:query-fns`; añadir tests de no mezcla y de regresión sin `:query-fns`.
- **Dependencias:** rama `refactor/evaluador-unico`; `kimun.declare.impl` existente.
- **Validaciones futuras:** `bb lint`; `bb test kimun.declaration kimun.project-session.parity-test`; `scripts/test_jvm.sh kimun.declaration kimun.project-session.parity-test`.

## FUTURO

- **Decisión humana (dueño):** si una declaración puede consultar la base mientras se carga.
- **Trabajo de otro nodo:** que session adopte `:query-fns`. La tarea dice que todavía no lo usa.
- **Fuera de este nodo:** cualquier cambio en `read-project-affected` o en el grafo de declaraciones, que la tarea deja igual.

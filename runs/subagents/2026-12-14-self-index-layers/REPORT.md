# kimun se indexa a sí mismo y responde ciclos y capas de su propio código

Corte del 2026-12-14. Etapa 3 (`plan-producto.md`): «que kimun se indexe a sí mismo y
responda ciclos y capas de su propio código». Ya existe desde `kimun/architecture.clj`
(declaración `in-ring` y `requires-ns` leídas de `src/kimun/**/*.cljc`) y el SDK
(`graph-cycles`, `graph-order`); faltaba la evidencia junta, sobre el repo entero.

## Lo medido

`self-index.txt`, en `main` (`0b90ada1`):

- `declare read` (sin `--declared-only`) sobre las declaraciones del repo: 7 archivos,
  68 relaciones, 459 proposiciones declaradas, 12 lecturas, **2 012 proposiciones leídas**,
  0 errores. El lector de `kimun/architecture.clj` cubre `src/kimun/**/*.cljc` (136 archivos).
- `(graph-cycles {:relation "kimun.architecture/requires-ns"})` → `[]`: ningún ciclo de
  dependencias entre namespaces.
- `(graph-order {:relation "kimun.architecture/requires-ns"})` → 23 capas; tamaños
  `[5809 26 27 16 10 9 3 1 2 1 4 4 2 2 1 1 1 7 2 1 1 1 1]`. La primera capa es enorme porque
  `graph-order` incluye todo nodo sin aristas salientes (los términos de los vocabularios);
  las 22 siguientes son los namespaces de kimun ordenados por dependencia.

## Qué queda de la etapa 3

`scripts/check_rings.clj` sigue siendo el gate de `bb lint`: además de los ciclos, comprueba la
regla de módulos (`kernel.<m>`, `lib.<n>`, `ops`, `face`), que un anillo no requiera hacia
afuera y los docstrings. kimun responde ciclos y capas del grafo de namespaces, pero no
reemplaza aún esas dos comprobaciones; la frase de la etapa queda cumplida en la mitad
«responde ciclos y capas» y pendiente en «reemplaza `check_rings`».

## Validación

Salida real en `self-index.txt` (tres comandos, exit 0). Sin cambios de código: la evidencia es
la corrida sobre el repo.

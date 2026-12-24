## REFORMULACION
- **Propósito:** partir componentes de Polylith que tienen varias responsabilidades (workspace-io, analysis, views, seen y plugin) para que cada uno trate de una sola cosa, según la auditoría de cortes de 2026-12-24.
- **Resultado:** desaparecen components/workspace-io, components/analysis, components/plugin y components/trees. Ningún componente resultante tiene más de dos interfaces. Los componentes fuera de alcance (action, base, markdown, notation, support, contract, project-session) no cambian.
- **Repo:** kimun, en una rama `refactor/partir-workspace-io` creada sobre la limpieza previa (`depends_on: task-borrar-los-bricks-y-funciones-que-nadie-usa-y-juntar-lo-repetido`).
- **Límites:** no cambiar comportamiento. Validar con `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh` y `bb test`.

## AMBIGUEDADES
1. "Dentro: puntos 2, 3, 6 y 10 de la auditoría": el documento referenciado no está en el input. Obligaría a inventar qué dice cada punto.
2. "seen solo con el puntero" (título): no se define "el puntero". Obligaría a inventar qué debe quedar en seen.
3. "views: model, traversal y graph a graph-model": no dice qué pasa con views una vez vaciado. El Done When no lo menciona.
4. "plugin pasa a llamarse session-command y trees, language-contract": no queda claro si son dos destinos o si trees se reparte en language-contract. Obligaría a inventar el mapeo.
5. "ningún componente que salga de ellos tiene más de dos interfaces": no define qué cuenta como interfaz en Polylith ni qué componentes son "los que salen". Obligaría a inventar el criterio de verificación.
6. "provider con él": no indica si provider es un componente destino o parte de text-edit.

## DRY-RUN
(Hipotético, sin ejecutar.)
- **Lecturas:** la auditoría, los `deps.edn`/`workspace` de Polylith, los namespaces de los componentes afectados y los consumidores de cada uno.
- **Cambios previstos:** mover namespaces según el mapeo de Implementation Path (activity→journal, author→git, files/grep→project-files, edit→text-edit, model/traversal/graph→graph-model, analysis/io→graph-analysis, search→search, ast-compact→ast-compact, eval-ro/eval-rw→project-session, write-project-file!→project-files). Actualizar requires y `deps.edn` de bases y proyectos. Eliminar los componentes vaciados.
- **Dependencias:** la limpieza previa debe estar integrada; el orden evita el ciclo graph-analysis↔views.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`. Comprobar con `ls` que los cuatro componentes no existen y contar interfaces por componente.

## FUTURO
- Un nodo auditor o un humano debe entregar el contenido de los puntos 2, 3, 6 y 10.
- JP debe decidir el mapeo exacto de plugin/trees y el destino de views y provider.
- JP debe confirmar si la limpieza previa ya está integrada en la base de la rama.
- Un humano debe definir el criterio de "dos interfaces" o aprobar el que use poly.

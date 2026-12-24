**REFORMULACION**
- **Propósito:** corregir los bricks de declare. Según JP, cada componente debe tener un nombre que diga qué es, sin capas técnicas. ops usa 21 bricks, y por eso cli, http y mcp llevan entre 33 y 36.
- **Resultado:** declare deja de agrupar once interfaces. Cada cosa pasa a ser su propio componente: declare.declare → declaration, gate y resolve → name-resolution, propositions → proposition, reading y reading-cache → source-reading, authoring → document-editor, generate → doc-generator, amend y propagate → amendment, declare.include → include. Los tests se mueven con su código y se actualizan referencias.
- **Repo:** kimun, rama refactor/partir-declare, basada en la de task-partir-ports-en-git-tree-sitter-datalevin-y-host.
- **Límites:** solo components/declare, sus tests y referencias. Sin cambios de comportamiento. Excluidos: runs, desk, docs/v2/drafts y bitacora.md.

**AMBIGUEDADES**
1. "Ningún componente que salga de declare tiene más de dos interfaces": no define cómo se cuenta una "interfaz" (¿namespace público, protocolo, función expuesta?). Obligaría a inventar el criterio de medición.
2. "gate y resolve a name-resolution" y "amend y propagate a amendment": fusionan piezas en un solo componente, contra "cada cosa es su propio componente". No dice si esas fusiones están permitidas ni cómo cumplen el criterio.
3. "todo menos runs, desk, docs/v2/drafts y bitacora.md": "referencias vigentes" no se define. Obligaría a decidir qué documentos cuentan como vigentes.
4. "Fuera: cambiar comportamiento": no dice si se conservan namespaces antiguos como alias de compatibilidad. Obligaría a decidir si hay alias.
5. "Rama refactor/partir-declare, sobre la de ports": el estado de la tarea de ports es "draft". No dice si la base ya está mergeada o si la rama se apila sobre una rama sin cerrar.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** namespaces y tests bajo components/declare; búsqueda de todas las referencias a `declare.*` en código, scripts y docs vigentes; configuración de workspace de Polylith.
- **Cambios previstos:** mover cada namespace a su componente con el nombre indicado, ajustar `ns`/`require`, mover tests junto a su código, actualizar bases y proyectos que dependan de declare.
- **Dependencias:** la rama de ports debe estar disponible como base.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y comprobar que ningún componente saliente tenga más de dos interfaces según el criterio que se fije.

**FUTURO**
- Un humano decide el criterio de "interfaz" y si se permiten las fusiones de gate/resolve y amend/propagate.
- Un humano decide si se mantienen alias de compatibilidad.
- Un humano decide cuándo empezar esta tarea, según el cierre de ports.
- Un ejecutor produce el commit y los resultados de validación.

REFORMULACION
- **Propósito:** eliminar el brick `components/runtime`, que corta por rol técnico, y repartir sus partes en bricks que nombren lo que son, según la guía de Polylith. Así se reduce el número de bricks de los projects cli, http y mcp (hoy entre 33 y 36).
- **Resultado:** `components/runtime` no existe y ningún archivo vigente nombra `kimun.runtime`.
- **Repo:** kimun, rama `refactor/sin-runtime` sobre `main` con ops ya repartido.
- **Límites:** reubicar código y tests, y actualizar referencias. No cambiar comportamiento. Quedan fuera runs, desk, docs/v2/drafts y bitacora.md.

AMBIGUEDADES
1. "declare junta varias cosas" (Rationale): no se indica a qué brick va `declare`. Habría que inventar su destino.
2. "runtime.plugins se parte en project-session (...) y plugin (...)": no asigna cada función a un brick (p. ej. "plugins de base", "sincronización incremental"). Habría que inventar la asignación.
3. "safe-data va a envelope": no define qué es safe-data ni su alcance. Habría que suponerlo.
4. "runtime.stores a seen": no dice si son todos los stores. Habría que suponerlo.
5. "Vigente es todo menos runs, desk, docs/v2/drafts y bitacora.md": no define "vigente" ni si incluye tests o documentación. Habría que decidir el conjunto de archivos a revisar.
6. "los projects http y mcp llevan solo los bricks que usan": no da el criterio de uso ni dice si cli también se ajusta. Habría que inferir dependencias.
7. "bb test" y "scripts/test_jvm.sh" (Validation): no fijan criterio de paso ni el resultado esperado de `clojure -M:poly check`. Habría que suponerlos.
8. `depends_on: task-deshacer-ops-...`: el input no confirma que esa tarea esté integrada en `main`. Habría que asumirlo.
9. "de donde saldrá con tree-sitter en la tarea de ports": no aclara si `runtime.pod` pasa a ports tal cual ahora. Habría que decidir el alcance.
10. Los namespaces de los bricks nuevos (project-session, plugin, envelope, workspace, document-fields, seen, ports) no se fijan como `kimun.<nombre>`. Habría que inferirlos.

DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** árbol y requires de `components/runtime`; reparto ya hecho de ops como referencia; definiciones de workspace y projects cli, http y mcp; búsqueda de `kimun.runtime` en archivos vigentes.
- **Cambios previstos:** crear los bricks nuevos; mover cada fuente con su test; actualizar requires y deps de los projects; borrar `components/runtime`; corregir referencias.
- **Dependencias:** rama `refactor/sin-runtime`; ops repartido; resolver antes las ambigüedades 1 a 4.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`; búsqueda de `kimun.runtime` sin resultados en vigentes; closeout con tests y commit.

FUTURO
- Un humano decide el destino de `declare` y la asignación de plugins, safe-data y stores.
- Un humano confirma que ops está en `main`.
- Un humano decide el alcance de pod y tree-sitter en la tarea de ports.
- El ejecutor futuro produce el commit y el reporte de tests.

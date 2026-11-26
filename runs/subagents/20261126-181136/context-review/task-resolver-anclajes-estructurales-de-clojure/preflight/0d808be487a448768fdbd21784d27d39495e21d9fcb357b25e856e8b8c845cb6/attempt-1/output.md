## REFORMULACION

El nodo debe implementar, en el proyecto kimun, la resolución de anclajes estructurales de Clojure: localizar definiciones de nivel superior `defn`, `defn-` y `defmacro` en archivos `.clj`/`.cljc`, por nombre y dentro de una ruta explícita, devolviendo rangos `[start,end)` y huellas compatibles con `declare anchors`. Debe añadir y fijar la gramática Tree-sitter de Clojure en `pods/treesitter`, reutilizar `parse-lang`, integrar la consulta `(at "src/foo.clj" {:defn "nombre"})`, confinar rutas al proyecto y cubrir movimiento, edición, borrado, duplicado y exclusiones mediante pruebas. Límites: no se especifican contratos exactos de API, representación de errores ni detalles de compilación/ejecución del pod; el nodo es una tarea de código ejecutable, no un agregado.

## AMBIGUEDADES

1. «dentro de una ruta explícita»: no define si es ruta de archivo, directorio base, allowlist o ruta relativa; obligaría a inventar su semántica y validación.
2. «(at "src/foo.clj" {:defn "nombre"})»: no fija si la ruta es relativa a la raíz del proyecto, ni el contrato de `at`, orden o claves admitidas; obligaría a inventar la API.
3. «duplicado y ... ambigüedad respectivamente»: no indica salida esperada —error, `nil`, diagnóstico— ni código de estado; obligaría a inventar el contrato de fallo.
4. «canon/digest sobre el texto exacto de la definición»: no define qué abarca el texto exacto ni la canonicalización; obligaría a inventar el algoritmo de huella.
5. «GRAMATICA-CLJ resuelta en 19a4e4f1»: remite a un artefacto/commit externo no descrito; obligaría a inventar cómo obtenerlo y verificarlo.
6. «Compilar el pod local del worktree y pasar su ruta a KIMUN_POD»: no especifica comando, nombre del pod ni formato de ruta; obligaría a inventar el procedimiento de build.
7. «Confinadas al proyecto»: no aclara raíz, symlinks, rutas absolutas ni `..`; obligaría a inventar la política de seguridad.
8. «metadatos opcionales» y «descartadas o citadas»: no enumera formas concretas ni tratamiento de reader conditionals; obligaría a inventar reglas sintácticas.
9. «Registrar resultados en ... REPORT.md»: no fija contenido mínimo ni formato de evidencia; obligaría a inventar el reporte.

## DRY-RUN

Lecturas hipotéticas: TaskDoc, `clojure_anchors.cljc`, `declared_anchors.cljc`, su test, implementaciones Markdown/Python, `Cargo.toml`/`Cargo.lock`, `declare anchors` y el artefacto `19a4e4f1`. Cambios previstos: dependencia y lock, registro del lenguaje, selector de formas raíz, integración `at`, pruebas de mover/editar/borrar/duplicar/exclusiones y `REPORT.md`. Dependencias: gramática disponible, compilación del pod, Git, `flock /tmp/kimun-bb.lock` y memcap 3. Validaciones futuras: tests unitarios, compilación del pod, ejecución con `KIMUN_POD`, comparación `--since`, huellas y revisión del reporte. Sin ejecutar nada.

## FUTURO

Un humano debe decidir los contratos de API, errores y canonicalización; otro nodo debe proveer la gramática fijada y la infraestructura de build/ejecución del pod; finalmente, un revisor valida la evidencia y el cierre.

## REFORMULACION

Tarea de código ejecutable (no agregado) del repo `kimun`. Propósito: entregar un corte verificable que resuelva anclajes estructurales de Clojure. Resultado: añadir al pod la gramática Tree-sitter de Clojure fijada en `Cargo.lock`; resolver `defn`, `defn-` y `defmacro` de nivel superior en `.clj`/`.cljc`, por nombre y dentro de una ruta explícita; conservar el contrato de rangos `[start,end)` y huellas de `declare anchors`; integrar en `declared_anchors.cljc` una forma `(at "src/foo.clj" {:defn "nombre"})`, reportando coincidencias múltiples como ambiguas; usar Git como fuente del antes para `--since` y el hash canónico del texto de la definición. Superficie: `clojure_anchors.cljc`, `declared_anchors.cljc` y su test. Límites: solo definiciones de nivel superior, ruta explícita, sin ampliar alcance. Depende de `task-open-owner-decisions-that-hold-work`.

## AMBIGUEDADES

1. `depends_on: task-open-owner-decisions-that-hold-work`: no se explicita si bloquea el inicio ni qué decisiones deben resolverse; obligaría a inventar el estado de desbloqueo.
2. `"Añadir al pod"`: no se identifica el pod, manifiesto ni ubicación; obligaría a inventar dónde declarar la dependencia.
3. `"la gramática Tree-sitter de Clojure fijada en Cargo.lock"`: faltan versión, origen y nombre del crate; obligaría a inventar el pin.
4. `"una forma (at "src/foo.clj" {:defn "nombre"})"`: no define sintaxis exacta, claves admitidas ni semántica de retorno; obligaría a inventar el contrato.
5. `"Usar Git como fuente del antes para --since"`: `--since` no está definido; obligaría a inventar comando, formato y resolución del commit.
6. `"el hash canónico del texto de la definición"`: no indica algoritmo ni normalización; obligaría a inventar el cálculo.
7. `"bajo flock y memcap"`: sin valores ni alcance; obligaría a inventar límites.
8. `"dentro de una ruta explícita"`: no aclara archivo, directorio ni recursión; obligaría a inventar la selección.
9. `"definiciones de nivel superior"`: no cubre metadata, reader macros ni formas anidadas; obligaría a inventar exclusiones.
10. `summary: ''` y `"_Explain why this task exists..."`: rationale ausente; obligaría a inventar el motivo.

## DRY-RUN

Lecturas: TaskDoc, `Cargo.lock`, archivos fuente/test citados, gramática y commit `19a4e4f1`, estado Git. Cambios previstos: dependencia del pod, `clojure_anchors.cljc`, integración en `declared_anchors.cljc`, pruebas. Dependencias: build del pod, descarga/compilación de gramática, `flock`/`memcap`. Validaciones futuras: mover, editar, borrar y duplicar una definición comprobando rango, huella, ausencia y ambigüedad; pruebas dirigidas; evidencia en `runs/subagents/`.

## FUTURO

`task-open-owner-decisions-that-hold-work` debe aportar o confirmar las decisiones pendientes. Un humano valida el cierre y la evidencia; otro nodo podrá consumir el contrato `(at ...)` resultante.

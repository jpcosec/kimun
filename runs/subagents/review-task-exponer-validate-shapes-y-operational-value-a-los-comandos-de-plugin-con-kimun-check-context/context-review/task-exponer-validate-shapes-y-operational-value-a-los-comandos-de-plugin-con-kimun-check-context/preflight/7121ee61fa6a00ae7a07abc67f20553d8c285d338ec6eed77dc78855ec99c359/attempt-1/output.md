## REFORMULACION
- **Propósito:** que un def-command de plugin pida el veredicto SHACL (`validate-shapes`, `operational-value`) y que `kimun check A --context C` juzgue un hecho contra el contexto de las formas, para que specIR deje de obtener `unknown`.
- **Resultado:** `validate-shapes` y `operational-value` en `gate/vocabulary-symbols`, con funciones inertes en `make-ctx`; `--context` pasado a `operational-value`; tests de def-command, de `check` con contexto y una frase en el doc 06.
- **Repo:** kimun (inferido de las rutas del input).
- **Límites:** fuera la guarda SCXML y `shape-violations`; no se cambian las funciones del SDK.

## AMBIGUEDADES
1. "validate-shapes (0 o 1 argumento) devuelve {:conforms true :results []}": el input no dice qué representa el argumento (¿grafo, contexto, id?). Obligaría a inventar la firma.
2. "operational-value (1 o 2) devuelve nil": el segundo argumento no se especifica. Obligaría a inventar su forma (¿mapa con `:context`?).
3. "Los tests que usan pySHACL se saltan si no está el adaptador": no define cómo se detecta el adaptador. Obligaría a inventar la condición de salto.
4. "bb lint y los tests tocados en verde": no hay lista cerrada, y Validation enumera otros comandos. Obligaría a decidir si los tests saltados cuentan como verdes.
5. "Una frase sobre --context" en el doc 06: no dice contenido ni ubicación. Obligaría a redactarla sin criterio.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** `gate.cljc` (`vocabulary-symbols`), `declare.cljc` (`make-ctx`), `evaluate.cljc` (`check-cmd`, `operational-value-in`), doc 06 y los dos archivos de test.
- **Cambios previstos:** dos símbolos en `vocabulary-symbols`; dos funciones inertes en `make-ctx` (`validate-shapes` → `{:conforms true :results []}`, `operational-value` → `nil`); `check-cmd` pasa `{:context C}` cuando hay `--context`; tests nuevos en `repl_plugins_test` (PersonShape, bob, age -3) y en `evaluate_test` (archivos de datos y de formas); una frase en el doc 06.
- **Dependencias:** `make-sdk-fns` como `:extra-fns`; `:context` ya soportado en `operational-value-in`; adaptador pySHACL para los tests de validación.
- **Validaciones futuras:** `bb lint`; `bb test kimun.cli.repl-plugins-test kimun.cli.commands.evaluate-test kimun.ops.operational-value-test`; `bb test kimun.declare`.

## FUTURO
- Un nodo ejecutor implementa los cambios y produce el commit y el reporte de tests.
- Otra tarea aparte cubre la guarda SCXML, según el alcance declarado.
- Un humano decide si el encargo se considera cerrado cuando los tests con pySHACL salten por falta de adaptador.

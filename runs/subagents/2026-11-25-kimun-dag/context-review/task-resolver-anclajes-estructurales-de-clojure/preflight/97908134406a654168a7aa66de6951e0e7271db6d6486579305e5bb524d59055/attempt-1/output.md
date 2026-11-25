## REFORMULACION

Leído solo este TaskDoc: el encargo es entregar un corte verificable del plan Kimun resolviendo anclajes estructurales de Clojure. El resultado esperado es incorporar al pod Tree-sitter la gramática sogaiu fijada en `Cargo.lock` y resolver `defn` de nivel superior por nombre en una ruta `.clj` explícita, respetando el contrato de rango existente. La validación prevista consiste en mover, editar, borrar y duplicar una definición y comprobar rango, huella, ausencia y ambigüedad. Repo: no declarado en el cuerpo; solo aparece la ruta del input bajo `kimun`. Límites: es una tarea `task.code`, no un agregado ni paquete no ejecutable; no se declaran archivos, referencias, dependencias ni átomos.

## AMBIGUEDADES

1. «Incorporar al pod Tree-sitter la gramática sogaiu fijada en Cargo.lock»: no se indica crate, ruta, versión ni API de integración; obliga a inventar dónde y cómo incorporarla.
2. «con el contrato de rango existente»: no se define el contrato ni dónde está; obliga a inventar su forma, campos y semántica.
3. «Resolver defn de nivel superior por nombre en ruta .clj explícita»: no se especifica interfaz, resolución de namespaces ni tratamiento de nombres cualificados; obliga a inventar el comportamiento esperado.
4. «verificar rango, huella, ausencia y ambigüedad respectivamente»: no se define «huella» ni qué constituye ambigüedad; obliga a inventar criterios de aceptación.
5. «Se conserva evidencia de esta prueba»: no se indica formato, ubicación ni responsable; obliga a inventar el mecanismo de evidencia.

## DRY-RUN

Lecturas hipotéticas: este TaskDoc, `Cargo.lock`, la gramática sogaiu y el contrato de rango. Cambios previstos: añadir/integrar la gramática, implementar la resolución de `defn` y añadir pruebas de mover, editar, borrar y duplicar. Dependencias: versión fijada en `Cargo.lock`, API del pod Tree-sitter y contrato de rango. Validaciones futuras: ejecutar esos cuatro escenarios y comprobar rango, huella, ausencia y ambigüedad, conservando evidencia. Nada de esto se ejecuta aquí.

## FUTURO

Un humano debe decidir el alcance exacto, la ubicación del repo y el formato de evidencia. Otro nodo debe aportar el contrato de rango, la ruta de `Cargo.lock` y la definición operativa de huella y ambigüedad.

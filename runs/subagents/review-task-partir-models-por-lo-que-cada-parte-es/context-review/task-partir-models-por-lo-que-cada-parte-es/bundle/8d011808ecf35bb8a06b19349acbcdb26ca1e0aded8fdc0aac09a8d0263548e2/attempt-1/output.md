## REFORMULACION

- **Propósito:** partir `components/models` en componentes cuyo nombre describa su contenido, sin cambiar comportamiento.
- **Resultado:** `components/models` deja de existir. Cada grupo pasa a su componente: marker, recipe, descriptor, compile y edit a `template`; selector, selector_cst y capture a `selector`; extract y noise a `extractor`; render, segments, validate y payload a `renderer`; projection a `typed-document`; subgraph a `document-model`; classes a `triple-class`; parse_contract a `parse-contract`. Los tests se mueven con su código, las referencias se actualizan y no hay alias de compatibilidad.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), rama `refactor/partir-models` sobre `main`.
- **Límites:** no cambiar comportamiento. No actualizar runs, desk, docs/v2/drafts ni bitacora.md.

## AMBIGUEDADES

1. "ningún componente que salga de él tiene más de dos interfaces". No dice si `kimun.<brick>.interface.<sub>` cuenta como interfaz aparte. Obligaría a inventar el criterio de conteo.
2. "se mueve la función que lo causa al brick dueño del tema y se anota". No identifica qué función, quién es el dueño del tema ni dónde se anota. Obligaría a inventar todo eso.
3. "docs vigentes (todo menos runs, desk, docs/v2/drafts y bitacora.md)". "Vigentes" no está definido. Obligaría a decidir qué documentos se actualizan.
4. "Los tests se mueven con su código" con `files: []`. No hay lista de tests. Obligaría a localizarlos sin referencia.
5. "current_node: ritual-execution" con `history`, `pills` y `atoms` vacíos. El input no trae rituales del Board, pero el encargo los menciona. Obligaría a asumir que no hay restricciones adicionales.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** el TaskDoc, el árbol de `components/models` y todas las referencias a esos namespaces en código, scripts, projects y docs fuera de exclusiones.
- **Cambios previstos:** crear los ocho componentes destino, mover fuentes y tests, reescribir namespaces y borrar `components/models`.
- **Dependencias:** rama creada desde `main`. Si un corte forma ciclo, hace falta decidir antes qué función mover.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh` y `bb test`. Además, comprobar que `components/models` no existe y que ningún componente nuevo tiene más de dos interfaces.

## FUTURO

- Decidir si las sub-interfaces cuentan en el límite de dos (ambigüedad 1).
- Decidir la función y el brick dueño si aparece un ciclo (ambigüedad 2).
- Definir qué documentos son vigentes (ambigüedad 3).
- Confirmar el ritual actual del Board y el cierre (ambigüedad 5).
- Producir el refactor, los tests y el commit: lo hace un ejecutor futuro.

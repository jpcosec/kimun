## REFORMULACION
Tarea de código ejecutable, no agregado, en `/home/jp/proyectos/kimun`. Propósito: implementar el mínimo del módulo Sosten: calcular certeza por nodo según anclas, consecuencia de un cambio por relaciones, cuenta por zona, re-ancla con motivo y visualización web. Resultado: namespace `kimun.plugins.support` con tests; certeza y cuenta en `views.cljc`; operaciones `certainty`, `consequences`, `reanchor!` en `sexpr_sdk.cljc`; aceptación de `:reason` en `declare.cljc`; endpoints y UI en `prototypes/kimun-web`. Límites: fuera hooks automáticos, persistir cambios con fecha, pesos por relación y limpieza.

## AMBIGUEDADES
1. «firme: todos sus apoyos iguales»: no aclara si “iguales” significa todos resueltos o iguales entre sí; obligaría a inventar la regla exacta de firme.
2. «calcula, sin guardar nada, la certeza… y la consecuencia» frente a «reanchor!… declara… una proposicion nueva»: obligaría a decidir si “sin guardar nada” excluye solo los cálculos o también la re-ancla.
3. «la misma relacion que tenia el ancla vieja (si hay varias, la primera por orden)»: no define el orden; obligaría a inventar el criterio de selección.
4. «POST /api/reanchor {node, at, reason, to?}» frente a «:to archivo»: no aclara qué ocurre si falta `to`; obligaría a inventar default o error.
5. «toda vista trae la cuenta de su zona»: “zona” y “toda vista” no están definidas; obligaría a inventar alcance y agrupación.

## DRY-RUN
Lecturas: esta tarea; `cambio-y-certeza.md`, `modulos.md`; `support`, `views`, `sexpr_sdk`, `declare`; bridge y web. Cambios previstos: plugin y tests; `view-data`; operaciones SDK y catálogo; `:reason`; endpoints; grafo, resumen Mire, inspector y DocumentView con tests. Dependencias: `declared-anchors/states`, `graph-db`, `declare-add!`, autor del bridge y tokens. Validaciones futuras: `bb lint`, tests Clojure, pytest del bridge, `npm test`, build y e2e.

## FUTURO
Otro ejecutor implementa y produce los resultados de las validaciones. Las APIs existentes y la especificación externa son entradas. El humano decide la aceptación final y, en la UI, el ancla nueva y el motivo.

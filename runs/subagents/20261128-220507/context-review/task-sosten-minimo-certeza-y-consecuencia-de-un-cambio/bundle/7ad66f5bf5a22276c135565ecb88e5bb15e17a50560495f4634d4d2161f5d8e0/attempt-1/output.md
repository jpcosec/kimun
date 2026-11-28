## REFORMULACION

Propósito: implementar en kimun el mínimo del módulo Sosten descrito en el spec externo: calcular certeza y consecuencia de un cambio sin persistir nada. Resultado: un namespace `kimun.plugins.support`, operaciones `certainty`, `consequences` y `reanchor!` en el SDK, `view-data` con certeza por nodo y cuenta de zona, endpoints en el bridge y UI en el grafo, resumen, inspector y `DocumentView`, con tests Clojure, pytest, vitest y e2e. Repo: `/home/jp/proyectos/kimun`; el spec de referencia vive en `/home/jp/proyectos/SLDB_1/sldb/docs/spec/mecanismos/`. Límites: fuera hooks automáticos, guardar cambios con fecha, pesos por relación y limpiar.

## AMBIGUEDADES

1. «toda vista trae la cuenta de su zona» y «en :looked, :certainty {:firm n :moved n :loose n :none n}»: no se define qué es una «zona»; obligaría a inventar su delimitación (documento, vista o grafo).
2. «las relaciones salientes y entrantes que no sean de ancla»: no indica qué relación o predicado identifica «de ancla»; obligaría a inventar ese criterio.
3. «la misma relacion que tenia el ancla vieja (si hay varias, la primera por orden)»: «por orden» no especifica clave, y la firma `reanchor!` no distingue ancla vieja de nueva; obligaría a inventar orden y selección.
4. «un ancla cambiada o rota»: «rota» no está definida; obligaría a decidir si equivale a `missing`.
5. «GET /api/certainty?ref= (opcional)»: no define forma de respuesta ni comportamiento sin `ref`; obligaría a inventar el contrato HTTP.
6. «el resumen Mire agrega la cuenta»: «Mire» no se describe en el input; obligaría a localizar o inventar el componente.

## DRY-RUN

Lecturas: TaskDoc, `cambio-y-certeza.md`, `modulos.md`, `src/kimun/plugins/{support,views,sexpr_sdk}.cljc`, `surface/declare.cljc`, resolución de anclas y `graph-db`, `bridge/server.py` y sus tests, y `prototypes/kimun-web/src`. Cambios previstos: crear `support.cljc` y su test; añadir certeza y cuenta en `views`; operaciones y catálogo en `sexpr_sdk`; aceptar `:reason` en `declare`; tres endpoints y tests; color, resumen, inspector y diálogo en la web. Dependencias: resolución existente de anclas, `graph-db`, pod treesitter, `bb`, pytest, npm/vitest y e2e. Validaciones futuras: lint, tests Clojure, pytest, `npm test`, build y e2e. Nada ejecutado.

## FUTURO

Un nodo ejecutor posterior implementará el plan y producirá los cambios y la evidencia de las validaciones. Un humano confirmará el alcance del módulo Sosten, revisará el spec externo y aceptará el resultado.

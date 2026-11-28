## REFORMULACION

Encargo: crear en kimun un exportador de una vista resuelta al spec YAML de specIR para cuatro notaciones (state, class, component, activity), mediante `view->spec` y el comando `kimun view export --view … --notation … --out …`, más endpoint `GET /api/view/export` en el bridge. Repo: kimun. Resultado: YAML que `sldb notations validate` acepte, comando que escribe archivo y bridge que sirve el YAML. Límite: no invocar specIR como CLI; solo escribir el spec. Nodo `task.code` ejecutable, no agregado.

## AMBIGUEDADES

1. “un namespace kimun.plugins.spec-export” frente a “test/kimun/plugins/spec_export_test.cljc”: ¿guion o guion bajo en namespace/archivo? Obliga a inventar la convención.
2. “(view->spec spec-o-vista notacion)” y “--view <nombre-o-spec-edn>”: no se define si recibe vista resuelta, EDN o nombre; “a partir de la vista resuelta” no describe su forma. Obliga a inventar el modelo de entrada.
3. “state -> data.states [{id,label}] y transitions [{from,to,on}] con on = rotulo de la relacion”: no se especifica de qué campos de la vista salen `id`, `label`, `from`, `to` ni el rótulo. Obliga a inventar el mapeo.
4. “class -> classes con relaciones; component -> nodes con contains desde :parent/nest; activity -> steps y flows”: estructuras incompletas. Obliga a inventar claves y jerarquía.
5. “spec YAML de specIR (id, title, type, version, data)”: no se fijan valores de `type`, generación de `id`, `title` ni `version`. Obliga a inventarlas.
6. “el comando … lo escribe” y “GET /api/view/export devuelve el YAML como texto”: no se definen parámetros del endpoint ni ruta/permisos de escritura. Obliga a inventarlos.
7. “Una notacion sin mapeo da error tipado export/unsupported”: no se define la forma del error. Obliga a inventarla.
8. “Validar en el test con sldb notations validate si sldb esta en PATH (saltar con aviso si no)” contradice “ambos YAML pasan sldb notations validate”. Obliga a decidir si el salto cuenta como éxito.
9. “src/kimun/plugins/sexpr_sdk.cljc”: no se indica qué cambio requiere. Obliga a inventarlo.
10. Referencia “docs/v2/drafts/diseno-vistas-y-grafo.md §3.4” no incluida. Obliga a asumir su contenido.

## DRY-RUN

Lecturas futuras: TaskDoc, modelos `diagram_specs/*.py`, ejemplos de spec2viz, código de resolución de vistas, registro de comandos y bridge. Cambios previstos: namespace exportador, comando CLI, SDK, test Clojure, endpoint y test Python. Dependencias: `task-notaciones-de-specir-en-kimun`, clj-yaml, sldb en PATH. Validaciones futuras: `bb lint`, test Clojure, pytest y `sldb notations validate`. Sin ejecutar.

## FUTURO

El humano resuelve las ambigüedades 1–10; el nodo dependiente aporta notaciones/vista; CI decide disponibilidad de sldb; aceptación humana valida el resultado conjunto.

REFORMULACION

Encargo ejecutable (`task.code`) en `/home/jp/proyectos/kimun`: portar a EDN las ocho notaciones builtin de spec2viz —activity, component, component-view-matrix, deployment, reflection, statechart, uml-class y uml-sequence— y añadir mindmap y hierarchy. Debe implementarse `kimun.plugins.notation` (resolución de notación y gramática `where`), carga opcional desde `kimun/notations/*.edn`, las funciones `(notations)` y `(render-view spec-o-vista notacion)` en `sexpr_sdk.cljc`, y el bridge (`GET /api/notations`, `POST /api/view` con `notation`). Resultado: una vista resuelta devuelve el JSON de `notation-contract.md` §11, con nodos, links, fragments y skipped. Límite: el dibujo en la web queda fuera.

AMBIGUEDADES

1. “carga opcional de notaciones del proyecto en kimun/notations/*.edn”: no fija la raíz de resolución ni el orden exacto de carga. Obligaría a inventar el directorio base y la precedencia.
2. “label con plantilla {campo}”: no define qué ocurre si falta el campo ni reglas de escapado. Obligaría a inventar el comportamiento ante campos ausentes.
3. “POST /api/view recibe {spec} o {view} mas notation opcional”: no dice qué hacer si llegan ambos o ninguno. Obligaría a inventar precedencia o error.
4. “nodo sin glifo es error tipado notation/no-glyph”: no especifica la forma del error ni si aborta toda la vista. Obligaría a inventar su representación.
5. “una vista (salida de view-data)”: el esquema exacto de `view-data` no está en este bundle. Obligaría a inventar campos como `:ref`, `:kind` o `:semantics` si el contrato y la tarea dependiente no los fijan.

DRY-RUN

Lecturas: TaskDoc, `notation-contract.md` §4–§6 y §11, YAMLs de spec2viz y `palettes/default.yml`, borrador `docs/v2/drafts/diseno-vistas-y-grafo.md`, salida de `task-vistas-como-query-con-jerarquia`, `sexpr_sdk.cljc`, tests de views y bridge. Cambios previstos: diez EDN, namespace de notación, SDK, tests y endpoints del bridge. Dependencias: contrato §11, task de view-data, pod de treesitter, `bb`, `memcap` y `pytest`. Validaciones futuras: lint, `notation-test`, `views-test` y pytest del bridge, sin ejecutar ahora.

FUTURO

`task-vistas-como-query-con-jerarquia` debe entregar la forma estable de `view-data`; otra tarea realizará el dibujo web. El humano decide la aceptación de la salida §11 y la fidelidad de las notaciones portadas.

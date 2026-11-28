## REFORMULACION

**Propósito:** portar a kimun las notaciones de specIR/spec2viz y resolver una vista con notación. **Resultado:** salida JSON conforme a `notation-contract.md §11`; diez notaciones EDN (ocho builtin más mindmap y hierarchy); `kimun.plugins.notation`; carga opcional de proyecto; SDK `(notations)` y `(render-view ...)`; endpoints del bridge. **Repo:** `/home/jp/proyectos/kimun`. **Límites:** incluye EDN, namespace, SDK, tests y bridge; excluye “el dibujo en la web (otra tarea)”. Es un nodo ejecutable `task.code`, no un agregado.

## AMBIGUEDADES

1. “render-view recibe como primer argumento un mapa … o un string o simbolo (nombre de vista declarada)”: no define cómo resolver una vista declarada ni qué error producir; obligaría a inventar registro, búsqueda y fallo.
2. “portadas de … notations/*.yml y palettes/default.yml”: no indica destino ni estructura EDN de la paleta ni cómo la referencian las notaciones; obligaría a inventar ese esquema.
3. “label con plantilla {campo}”: no especifica campo ausente, escapado ni texto literal; obligaría a inventar la semántica de plantilla.
4. “mas las claves de :semantics”: no fija precedencia si colisionan con `:id`, `:title`, `:kind` o `:types`; obligaría a inventar el orden de aplanado.
5. “un test compara … con la forma esperada”: “forma esperada” no está dada; obligaría a inventar el fixture exacto y su tolerancia.
6. “el bridge devuelve /api/notations con diez entradas”: no fija la forma JSON de cada entrada; obligaría a inventar claves y metadatos.

## DRY-RUN

Lecturas: este TaskDoc, `notation-contract.md`, los ocho YAML y la paleta, `view-data`, `sexpr_sdk.cljc`, bridge y tests existentes. Cambios previstos: diez EDN, namespace de resolución/gramática, carga de proyecto, SDK, `notation_test`, endpoints y test Python. Dependencias: `task-vistas-como-query-con-jerarquia` debe entregar `view-data`; contrato §11 estable; pod treesitter disponible. Validaciones futuras: los cuatro comandos de `Validation`, más comprobación manual de diez entradas en `/api/notations`. Sin ejecutar nada.

## FUTURO

Otro nodo entrega `view-data` y el dibujo web; un humano confirma el contrato §11, las decisiones de preflight y acepta la salida de las validaciones.

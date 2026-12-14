# `declare about` contra el índice de aristas de sldb sobre el desk de deskops

Corte del 2026-12-14. Tarea del drawer
`task-compare-declare-about-with-the-sldb-edge-index-on-the-desk` (creada el 2026-11-16,
«Comes after: task-readers-for-every-class-of-the-deskops-desk», que ya está hecho: los
lectores viven en `deskops/kimun/packages/deskops/{onto,readers}`). No se tocó ningún store
real ni el repositorio `SLDB_1`.

## Qué se comparó

Los dos lados leen el **mismo checkout** del desk de deskops
(`/mnt/ssd/proyectos/SLDB_1/deskops`, último commit `543585596`, 2026-12-13):

- **sldb**: el índice de aristas de su store (`.sldb/core/index.sqlite`, abierto en modo
  sólo lectura): tabla `documents` y filas `records` de tipo `semantic` (etiquetas), `sections`,
  `edges` (aristas por documento), `edges_model` y `edges_store`.
- **kimun**: `kimun declare read` (commit `e77f39a1`), que evalúa las declaraciones y corre los
  lectores del paquete `deskops/readers`. Es la misma información que consulta
  `declare about`, que devuelve las proposiciones donde aparece un término.

Números del lado kimun: 2 archivos de declaraciones, 195 relaciones, 1 748 proposiciones
declaradas, 21 patrones de lectura, **25 143 proposiciones leídas**, 0 errores de lectura.
Lado sldb: **2 417 documentos**, 52 634 aristas de documento, 564 de modelo y 68 del store.

El desk cambia a diario y el store es una foto de su última actualización. Para que la foto
coincida con los archivos se trabajó sobre una **copia** en `/tmp/deskops-cmp` (`.sldb`,
`.sldb_cache`, `desk/`, `kimun/`, `runs/`, `sldb/`), donde se corrió
`sldb stores update --prune-missing` (exit 0; dio de baja 20 documentos cuyo archivo ya no
existe) y `sldb edges check` (Edges OK). El `.sldb` real no se escribió.

## Resultado

| hecho | sldb | kimun | veredicto |
|---|---|---|---|
| documentos | 2 417 | 2 491 rutas | 2 417 comunes; 74 rutas que el store no registra (ver abajo) |
| clase del documento | 2 393 `has_document` | 2 417 con `type`/`isa` | 2 330 coinciden por nombre; 41 subtipos de tarea; 46 sólo con `isa` |
| secciones | 6 329 | 6 357 | 14 diferencias, todas en los 14 `RelationTypeDoc` |
| etiquetas | 42 557 | 2 140 | ninguna etiqueta de kimun falta salvo 6 normalizaciones; 9 740 derivadas por el modelo |
| Board: `contains` | 59 | 59 (`has-tasks` 47 + `has-pills` 7 + `has-rituals` 5) | **exacto** |
| Board: `composes` | 47 | 47 (`has-tasks`) | **exacto** |
| aristas escritas (`RelationDoc`) | 5 | 5 | **exacto** (tipo, origen y destino) |
| tipos de relación (fuente/destino) | 16, 14+14 | 16, 14+14 | **exacto**, incluidos los tipos de origen y destino |
| `references` | 1 236 | repartidas por campo | mismo contenido, kimun conserva el campo |
| `has_field` / `extends` | 411 / 32 | no es lectura por documento | metadatos del modelo, no del desk |
| `has_model` / `semantic_parent` | 28 / 37 | no lo lee | registro y jerarquía de etiquetas del store |

Cada diferencia, explicada:

1. **74 rutas que el store no registra.** 36 en directorios no modelados (`desk/drawer/**`,
   READMEs, planes) y 38 en directorios modelados pero con archivos creados o movidos después
   de la última actualización del store (10 en `desk/inbox`, 10 en `desk/materializations`, 18
   tareas y reviews). No es una diferencia de lectura: sldb solo conoce los documentos que
   registró. El detalle está en `documents.md`.

2. **41 tareas con el modelo específico en sldb y `TaskDoc` en kimun.** Para una tarea con
   `task_type: task.code`, sldb guarda el modelo `TaskCodeDoc`; kimun emite
   `type deskops.onto/TaskDoc` + `has-type task.code`. La información está en los dos lados
   (el lector la conserva como `has-type`), pero kimun no dice la subclase. Grupo:
   `TaskCodeDoc` 21, `TaskRefactorDoc` 11, `TaskAggregateDoc` 4, `TaskDocsDoc` 3,
   `TaskExternalDoc` 1, `TaskDebugDoc` 1. El `onto` **sí** declara esas subclases de `TaskDoc`.

3. **46 documentos con `isa` y sin `type`.** 19 `RelationTypeDoc` → `isa RelationType`,
   18 `RuleDoc` → `isa LifecycleRule`, 5 `RelationDoc` → `isa LifecycleRelation`, 4 `ViewDoc`
   → `isa View`. Esas cuatro clases **no están declaradas** en el paquete `deskops/onto`
   (no hay `rdf/type … rdfs/Class` para ellas); el `isa` apunta a términos que no son clase.
   Es un hallazgo para los paquetes de deskops, no para kimun: kimun lee lo que declaran los
   lectores. Detalle en `classes.md`.

4. **Secciones: 14 diferencias.** Los 14 archivos `sldb/relation_types/*.md` tienen 2
   encabezados cada uno y kimun los lee; el store los registra como tipos de relación y no les
   indexa secciones (la fila `sections` no existe para ellos). En el índice vigente **no** hay
   ningún caso de frontmatter contado como sección (se comprobó con `line_start` dentro del
   frontmatter: 0/14). Detalle en `sections.md`.

5. **Etiquetas.** En los 2 417 documentos, `tags` del store menos las etiquetas de kimun
   explica exactamente el conjunto extra: lo derivado por el modelo (`representation.markdown`
   y `source.document.markdown` en todos, más `type.*` y `workspace.desk.*`). Las 6 que kimun
   lee y el store no son la normalización del vocabulario del 2026-11-25:
   `workspace:desk` → `workspace.desk` (5 archivos de reviews) y `artifact:task` →
   `type.workflow.task` (1 tarea del drawer). Detalle en `tags.md`.

6. **Board: `contains` y `composes` coinciden exactamente.** `contains` es la unión de todos
   los campos de referencia del Board (47 tareas + 7 pills + 5 rituales = 59) y `composes` son
   solo las tareas (47). kimun emite `has-tasks`, `has-pills` y `has-rituals`, que suman lo
   mismo. El store solo pierde qué campo era.

7. **`references`: mismo contenido, distinto reparto.** sldb mete en una sola arista
   `references` todo valor de un campo declarado como referencia; kimun nombra el campo.
   Ejemplo verificado, `desk/tasks/task-borrar-la-migracion-…md`: 4 `references` en sldb =
   `depends-on` 1 + `uses` 2 + `at-node` 1 en kimun. En `ReviewDoc`, 1 008 `references` =
   1 008 `has-subject`. kimun además lee `files` como `touches` (5 en ese ejemplo), que sldb no
   pone en `references`. Detalle en `schema-edges.md` y `field-relations.md`.

8. **Lo que no es contenido del desk.** `has_field` y `extends` son el esquema de los modelos;
   `has_model` y `semantic_parent` son el registro del store y la jerarquía de etiquetas;
   `links_to` son los stores enlazados. kimun no los lee por documento y no pierde nada del
   desk. Los tipos de relación sí se comparan y coinciden (16/16), en `relation-types.md`.

9. **Las aristas escritas coinciden 5/5.** Los cinco `RelationDoc` del desk (lifecycle y el
   `supersedes` del átomo archivado) se leen con el mismo tipo, origen y destino
   (`relation-docs.md`).

## Hallazgos para el desk de deskops (fuera de kimun)

- Declarar `RelationType`, `LifecycleRule`, `LifecycleRelation` y `View` como clases en
  `deskops/onto` (o emitir la clase del `onto` en su lugar): hoy 46 documentos usan `isa` con
  términos sin declaración de clase.
- Decidir si los lectores de tareas emiten la subclase (`TaskCodeDoc`, …) además de
  `has-type`, o si `TaskDoc` + `has-type` es la representación acordada. sldb usa la subclase.
- El vocabulario de etiquetas con dos formas (`workspace:desk` / `workspace.desk`) convive en
  el desk: 6 documentos aún tienen la forma vieja y el store ya la normalizó.

## Límites

- La comparación se hizo sobre una copia del store en `/tmp/deskops-cmp`; el store real no se
  escribió (en `SLDB_1/deskops`, `git status` quedó como estaba). En la copia se dio de baja 20
  documentos cuyo archivo ya no existe; por eso el lado sldb tiene 2 417 documentos y no 2 437.
- El store real tenía 2 417 de 2 424 shards viejos (`sldb edges check`), y `sldb edges rebuild`
  en la copia escribió 0 shards: por eso se usa `index.sqlite` (`records`), que es el índice
  del store, y no `sldb edges show`. `sldb graph snapshot save` sólo exporta la columna
  estructural (`tagged_as`, `has_section`, `has_document`, `has_model`, `semantic_parent`) y
  omite `references`, `extends`, `has_field` y las aristas `relation_doc`; no sirve para esta
  comparación.
- Es una foto: el desk y su store siguen cambiando (último commit de deskops, 2026-12-13;
  último commit de kimun, `e77f39a1`, 2026-12-04). Repetir es correr los dos comandos de
  `sources.txt` sobre el mismo checkout.
- No se cambió código de kimun: no hay pruebas nuevas. Los invariantes se corrieron igual
  (`lint.txt`, 136 archivos de anillos y docstrings ok; `include-check.txt` limpio;
  `oracle.txt`, 14 filas y 0 desajustes).
- Dos corridas del script dan los mismos bytes en los once archivos (se ordenan los empates
  de los conteos; se verificó con `diff`).

## Reproducir

`sources.txt` tiene los comandos exactos. En corto:

```
# lado sldb (sólo lectura; la copia es la que se actualiza)
rsync -a --exclude .git ../deskops/ /tmp/deskops-cmp/
sldb stores update --store /tmp/deskops-cmp/.sldb --pythonpath /tmp/deskops-cmp --prune-missing
sldb edges check   --store /tmp/deskops-cmp/.sldb --local

# lado kimun (sólo lectura)
cd /tmp/deskops-cmp && /mnt/ssd/proyectos/kimun/bin/kimun --format json declare read > /tmp/deskops-kimun.json

# comparación
python3 compare_sldb_edges.py --store /tmp/deskops-cmp/.sldb \
    --kimun-json /tmp/deskops-kimun.json --out .
```

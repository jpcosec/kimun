# Las vistas de deskops como recetas de `declare generate`: el Board, desde el grafo

Corte del 2026-12-14. Tarea del drawer
`task-deskops-views-as-declare-generate-recipes` («Comes after:
task-readers-for-every-class-of-the-deskops-desk», ya hecho). Se trabajó sobre la **copia**
del desk en `/tmp/deskops-cmp` (store actualizado con `stores update` y sin los 20 documentos
cuyo archivo ya no existe, `edges check` OK); el repo `SLDB_1/deskops` no se tocó.

## Qué se generó

`board_view.clj` (copia en este directorio) es una declaración más del proyecto, bajo
`kimun/board_view.clj` de la copia. Declara una receta:

```clojure
(generated "desk/views/board-kimun.md" board-md)
```

`board-md` pregunta solo con el `ask` de las recetas: `(:about ask) "board-001"` da las tareas
del Board (`has-tasks`), y `(:about ask) t` de cada tarea da su nodo de ciclo de vida
(`at-node`), su estado (`has-status`) y su título (el primer encabezado `has-section` sin
`>`). Escribe una línea por tarea, ordenada por nodo, estado e id:

```
# Board (kimun)

- ritual-execution · draft · task-agents-md-sin-contradicciones · AGENTS.md sin contradicciones
...
```

Nada de la receta lee un archivo ni conoce un `sldb://`: solo proposiciones. El documento
generado es una materialización más, fuera de `kimun/` y borrable.

## Comparación con `deskops view board`

`deskops view board --root . --format json` sobre la misma copia da 41 tareas en la columna
`ritual-execution`; el Board leído por kimun lista 47. `diff.txt` (comparador en
`compare_board.py`):

- **41 comunes, 0 distintas**: para cada tarea que la vista de deskops puede renderizar, el
  nodo, el estado y el título coinciden.
- **6 solo en el generado**: exactamente las 6 referencias del Board a archivos de tarea que ya
  no existen (`task-borrar-las-referencias-de-reviewdoc-a-tareas-que-ya-no-existen-en-el-desk-…`,
  `task-deskops-doctor-no-marca-layout-viejo-…`, `task-fusionar-dos-desks-…`,
  `task-limpieza-masiva-de-desks-…`, `task-queue-job-set-…`, `task-verificar-y-arreglar-…`).
  La propia vista de deskops las lista en `errors` con «Board reference points to a missing task
  file». kimun las lee porque están escritas en el Board; nada las filtra, y el estado que lee
  es el del archivo (`draft`/`deferred`) porque ya no hay TaskDoc que diga otro.
- **0 solo en la vista**.
- La vista trae además 1 error de `atom-decisiones-de-jp-…` que no es un task y no entra en la
  comparación.

Esto cumple el Done When: los archivos generados coinciden con las vistas de deskops en todo lo
que deskops puede renderizar, y las 6 diferencias son las referencias rotas que deskops ya
declara como error.

## Dos corridas, los mismos bytes

- `generate-1.txt` / `generate-2.txt`: `declare generate` dos veces; sha256 del documento
  `b22ad33dc0bd0c75ac4ddd003a77285535c0f2d1a6836f49b374c56868073aad` en las dos
  (`sha256-run1.txt`, `sha256-run2.txt`).
- `check.txt`: `declare generate --check` después, exit 0, `:status :same`.

## Coste, y el corte que lo cerró

La primera versión pedía `(:about ask)` una vez por tarea (47 recorridos de 25 143
proposiciones): **~33 s** y por encima del límite de 10 s por receta, así que hubo que subir
`KIMUN_DECLARE_TIMEOUT_MS`. De esa medición salió un corte de kimun (evidencia en
`runs/subagents/2026-12-14-generate-ask-propositions/`): `ask` ahora ofrece `:propositions`, y
la receta indexa en una sola pasada. Corre **sin** la variable de entorno: el límite de 10 s
alcanza. El comando completo tarda ~21,5 s, pero eso es la lectura del proyecto (25 143
proposiciones), no la receta. Los bytes generados no cambian (`b22ad33d…`).

## No intentado

La vista de una tarea (`deskops view task`) no se generó: los lectores de deskops no leen como
proposiciones los campos `summary`, `rationale`, `goal`, `scope`, `implementation_path`,
`validation` ni `done_when` — solo los encabezados como `has-section` y algunos campos
(`has-status`, `depends-on`, `cites`, `uses`, …). Regenerar el documento completo exigiría leer
esos campos en los lectores (deskops), no una receta nueva. El Board sí es derivable entero.

## Validación

- `diff.txt`: 41/41 comunes sin diferencias; 6 explicadas.
- `sha256-run1.txt` = `sha256-run2.txt`; `check.txt` exit 0.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok. `include-check.txt`: limpio.
- Sin cambios en `src/` ni `test/` de kimun: no hay pruebas nuevas (la evidencia es la
  generación y la comparación).

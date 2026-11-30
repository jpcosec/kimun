FILE:desk/tasks/task-un-solo-parser-de-markdown-con-tree-sitter.md
---
sldb:
  by: agent
  at: '2026-11-30T17:35:23Z'
  authority: generated
  via: save_document_payload
id: task-un-solo-parser-de-markdown-con-tree-sitter
status: active
summary: ''
tags: []
current_node: ritual-testing
history:
- task_activates
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.refactor
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Un solo parser de Markdown con tree-sitter

## Rationale

_Explain why this task exists or the business driver behind it._

Respuesta del dueño 11 (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño»): solo tree-sitter; el parser propio se borra (principio 2: no reimplementar lo que ya existe). Hoy Markdown tiene dos caminos de lectura de bloques: el parser propio (kimun.lib.markdown.cst + kimun.lib.markdown.profile/parse, que es el que corre por defecto porque KIMUN_PARSER vale "native" si no se dice otra cosa) y la vista sobre el CST del pod (kimun.lib.markdown.cst-ast), elegidos en kimun.lib.markdown.ast. Además queda la deuda anotada en runs/subagents/2026-11-30-task-arboles-y-anclaje-genericos/REPORT.md (Desviaciones, punto 2): un localizador que ningún lenguaje ubica lo lee el primer lenguaje de la lista que sabe leerlo, y el kernel no debería depender del orden de la lista.

## Goal

_Describe the concrete result this task must produce._

Markdown se lee solo con el pod de tree-sitter (kimun.lib.markdown.cst-ast) y el parser de bloques propio se borra; el kernel deja de depender del orden del registro de lenguajes para un localizador sobre una ruta que ningún lenguaje acepta; la salida de bin/kimun declare anchors queda idéntica byte a byte.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Se borra el camino propio de bloques: src/kimun/lib/markdown/cst.cljc y test/kimun/lib/markdown/cst_test.cljc; kimun.lib.markdown.profile/parse (la entrada nativa; las reglas del perfil que cst-ast aplica después del parse se quedan en profile); en kimun.lib.markdown.ast se borran parse-native, *parser*, requested-parser, effective-parser y la lectura de KIMUN_PARSER: ast/parse siempre usa cst-ast. Lo que hoy usan de cst otros namespaces (kimun.lib.markdown.render, kimun.lib.markdown.profile, kimun.lib.analysis.ast-compact, kimun.lib.declare.authoring, kimun.lib.declare.reading, kimun.kernel.ports.treesitter) se reemplaza por la vista del pod; si es una utilidad pura sobre texto que no es parsear (por ejemplo partir líneas conservando \r), se mueve a un namespace de utilidades de kimun.lib.markdown con nombre propio y docstring, no se reimplementa un parser. El parser de inlines propio (kimun.lib.markdown.inline) queda: el pod da solo el CST de bloques (parse-block) y reemplazarlo no es parte de esta decisión. kimun.lib.markdown.blocks ya usa el pod y solo se ajusta si requería cst. (B) Sin pod: si el pod no está disponible (kimun.kernel.ports.treesitter/available? falso), leer Markdown da el error :markdown/parser-unavailable con la ruta buscada y cómo apuntar KIMUN_POD; no hay respaldo nativo. Las pruebas que leen Markdown corren con el pod (como ya corre CI, que hace bb pod). (C) La vista cst-ast tiene que dar el mismo AST neutral que daba el nativo en todo lo que lee este repo: si hoy difieren en algún bloque (cst-ast «adopta un bloque del pod solo donde el perfil lo segmenta igual»), se arregla cst-ast hasta que coincidan; las pruebas de ida y vuelta (test/kimun/lib/markdown/) siguen verdes; se borra el modo comparativo nativo/pod de las pruebas y se conserva lo que probaba como goldens del AST de cst-ast. (D) Deuda del orden de lenguajes: un mapa de lenguaje de kimun.kernel.trees.language admite la clave opcional :reads-unaccepted true; en un registro puede haberla a lo sumo en uno (dos -> :trees/bad-language, comprobado en check-all). kimun.kernel.anchoring.declared/translate, cuando la ruta no la acepta ningún lenguaje o el lenguaje que la acepta no ubica el localizador, prueba solo el lenguaje con :reads-unaccepted (si no hay, el ancla queda :inner/:unsupported como hoy sin lector), en lugar de recorrer la lista en orden. En kimun.lib.languages el lenguaje de Markdown lleva :reads-unaccepted true y el docstring deja de decir que el orden importa. Pruebas: el orden del registro invertido da el mismo resultado; dos lenguajes con la clave dan :trees/bad-language. (E) Docs: docs/v2/drafts/decisiones-pendientes.md no (lo actualiza el coordinador); docs/v2/04 o el documento que describa KIMUN_PARSER y el parser nativo, con nota fechada; README.md si nombra KIMUN_PARSER. FUERA: reemplazar el parser de inlines, cambiar el pod (Rust), cambiar la salida de anchors, AST o render, cualquier lectura de otros lenguajes.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree: el que crea `deskops dispatch start executor` desde main, con su rama (feat/sem en esta maquina). Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=<checkout principal>/pods/treesitter/target/release/pod-kimun-treesitter $HOME/bin/memcap 3 bb …`; Playwright sin flock. Antes de tocar nada se guarda en la evidencia la salida de bin/kimun declare anchors, la de (anchors) y el AST neutral (kimun.lib.markdown.ast/parse) de cada *.md del repo leído con el parser nativo y con el pod, con su sha256, y la lista de archivos donde difieren. Orden: (1) igualar cst-ast donde difiera; (2) deuda del orden de lenguajes; (3) borrar el camino nativo y recablear los usos de cst; (4) comparar de nuevo: declare anchors y (anchors) idénticos byte a byte a lo guardado, y el AST de cada *.md igual al nativo guardado. Nunca git stash (AGENTS.md). Ejecutar las pruebas cambiadas junto con unos veinte namespaces más antes de reportar. Evidencia en runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/: before/after de anchors y AST con sha256, la lista de diferencias corregidas y las salidas de las validaciones. REPORT.md lo escribe el coordinador. NOTA DE HOST (2026-12-01): <checkout principal> es el checkout de main del repo en la maquina donde corre la tarea; ninguna ruta depende de una maquina. memcap esta en $HOME/bin/memcap en ambas maquinas. Despacho: la tarea se ejecuta con `deskops dispatch start executor`, que crea el worktree y la rama; no se crea otro a mano. Aislamiento de namespaces de sci: basta con que la suite completa corra en un solo proceso (bb test), que ya mezcla todos los namespaces. ACLARACIONES (2026-12-01): (1) Equivalencia: el AST de cst-ast debe ser igual (=) al del parser propio en todo el corpus de pruebas y fixtures existentes; si un caso no se puede representar con el CST del pod, la tarea se detiene sin borrar el parser propio y lo reporta con el caso (no se inventa una equivalencia). (2) Las utilidades puras sobre texto van a kimun.lib.markdown.lines. (3) El documento a poner al dia es el que se encuentre con grep -rl KIMUN_PARSER docs/ (solo docs/v2, no archivos ni runs). (4) Precedencia del respaldo: si el lenguaje que acepta la ruta no ubica el localizador, o ninguno la acepta, se prueba el lenguaje que tenga :reads-unaccepted true. (5) Evidencia en runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/. (6) Corpus de equivalencia: todos los *.md bajo git del repo mas los fixtures de test/; los dos deben dar AST igual. (7) Como el registro admite a lo sumo un lenguaje con :reads-unaccepted (dos es :trees/bad-language), no hay orden entre varios. Donde las ACLARACIONES contradigan otra parte de la tarea, mandan las ACLARACIONES. DECISION DEL DUENO (2026-12-01, decision 13 de docs/v2/drafts/decisiones-pendientes.md): «usemos treesitter en todo lo que se pueda». Reemplaza a la ACLARACION 1: el AST de referencia pasa a ser el que da tree-sitter. Los bloques que hoy resuelve el parser propio y que se pueden rehacer desde el CST del pod (titulos setext, listas con 1), definiciones de enlace, lineas perezosas de cita) se rehacen desde el CST y deben dar el mismo AST que hoy. Donde tree-sitter empareja vallas de codigo distinto (los dos casos de runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/unrepresentable-cases.txt), manda tree-sitter: esos documentos cambian de AST, el cambio se lista en el REPORT por archivo y bloque, y el fixture freeform_divergences.md y sus pruebas se ajustan al AST nuevo diciendo por que. Ninguna otra diferencia de AST es aceptable: cualquier diferencia fuera de esos dos documentos detiene la tarea y se reporta. La captura de antes ya existe en ese directorio (ast-before.sha256, anchors-before.sha256); los .edn completos se regeneran con capture.clj. Toda comparacion 'igual al de antes' o 'igual al nativo guardado' de esta tarea rige con esa unica excepcion. Para mezclar namespaces de sci basta la suite completa en un proceso (bb test). check-all es kimun.kernel.trees.language/check-all y (anchors) es la op del SDK con ese nombre.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; idéntico byte a byte antes y después)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- test ! -e src/kimun/lib/markdown/cst.cljc && ! grep -rnE 'lib[.]markdown[.]cst([^-]|$)|KIMUN_PARSER' src test

## Done When

_Name the observable condition that makes the task complete._

kimun.lib.markdown.cst y el camino nativo no existen, Markdown se lee solo con el pod, el kernel no depende del orden del registro de lenguajes, declare anchors y (anchors) son idénticos byte a byte y el AST de cada *.md del repo es el de antes, salvo los dos documentos de la DECISION DEL DUENO (2026-12-01); suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/.

FILE:instruccion
Cold-bundle de la tarea task-un-solo-parser-de-markdown-con-tree-sitter: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; idéntico byte a byte antes y después)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- test ! -e src/kimun/lib/markdown/cst.cljc && ! grep -rnE 'lib[.]markdown[.]cst([^-]|$)|KIMUN_PARSER' src test


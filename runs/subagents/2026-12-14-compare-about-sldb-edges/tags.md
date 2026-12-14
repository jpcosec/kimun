# Etiquetas: `tagged_as` contra `tagged`

- documentos comunes con etiquetas leídas por kimun: 934
- etiquetas de kimun que sldb no tiene: 6 [('artifact:task', 1), ('workspace:desk', 5)]
- etiquetas de sldb que kimun no lee: 9740 (derivadas por el modelo)
- en 2417/2417 documentos, `tags` del store menos las de kimun explica exactamente el conjunto extra

Las extra son las derivadas por el modelo (representación, fuente, tipo y espacio de trabajo). Las que kimun lee y sldb no son normalizaciones del vocabulario de etiquetas (2026-11-25: `workspace:desk` → `workspace.desk`, `artifact:task` → `type.workflow.task`):

| ruta | etiqueta de kimun ausente en sldb | etiquetas de sldb |
|---|---|---|
| desk/drawer/tasks/task-e01-prueba-integral-multiagente-opsys-scion-ui-la-recibe-deskops-graph-ui-la-bota-de-su-drawer.md | artifact:task | board.tareas, representation.markdown, source.document.markdown, source:inbox, type.workflow.task, workspace.desk |
| desk/drawer/tasks/task-e01-prueba-integral-multiagente-opsys-scion-ui-la-recibe-deskops-graph-ui-la-bota-de-su-drawer.md | workspace:desk | board.tareas, representation.markdown, source.document.markdown, source:inbox, type.workflow.task, workspace.desk |
| desk/reviews/task-un-solo-vocabulario-de-tags-semanticos-en-deskops-padres-declarados-en-sldb-add-sin-duplicados-y-mig/evidence-atom-1.md | workspace:desk | representation.markdown, source.document.markdown, type.workflow.review, workspace.desk.runs |
| desk/reviews/task-un-solo-vocabulario-de-tags-semanticos-en-deskops-padres-declarados-en-sldb-add-sin-duplicados-y-mig/evidence-commit-1.md | workspace:desk | representation.markdown, source.document.markdown, type.workflow.review, workspace.desk.runs |
| desk/reviews/task-un-solo-vocabulario-de-tags-semanticos-en-deskops-padres-declarados-en-sldb-add-sin-duplicados-y-mig/evidence-materialization-1.md | workspace:desk | representation.markdown, source.document.markdown, type.workflow.review, workspace.desk.runs |
| desk/reviews/task-un-solo-vocabulario-de-tags-semanticos-en-deskops-padres-declarados-en-sldb-add-sin-duplicados-y-mig/evidence-tests-1.md | workspace:desk | representation.markdown, source.document.markdown, type.workflow.review, workspace.desk.runs |

| etiqueta derivada | documentos |
|---|---|
| representation.markdown | 2417 |
| source.document.markdown | 2417 |
| workspace.desk.runs | 1423 |
| type.workflow.review | 1159 |
| type.knowledge.materialization_contract | 389 |
| workspace.desk.materializations | 389 |
| type.workflow.run | 264 |
| workspace.desk.atoms | 250 |
| type.knowledge.atom | 249 |
| type.desk.inbox-note | 189 |
| workspace.desk.inbox | 189 |
| workspace.desk | 105 |
| board.tareas | 68 |
| type.workflow.task | 68 |
| type.workflow.pill | 29 |
| layer.topology | 24 |
| type.relation.type | 19 |
| layer.governance | 18 |
| type.rule | 18 |
| type.desk.repository | 7 |
| type.workflow.ritual | 7 |
| workspace.desk.registry | 7 |
| type.relation.instance | 5 |
| layer.presentation | 4 |
| system.spec2viz | 4 |
| type.view | 4 |
| type.workflow.role | 4 |
| type.workflow.runtime_profile | 4 |
| workspace.desk.roles | 4 |
| workspace.desk.runtimes | 4 |
| type.knowledge.crossroad | 1 |
| type.workflow.board | 1 |

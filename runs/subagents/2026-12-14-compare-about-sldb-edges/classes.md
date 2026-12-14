# Clase: `has_document` de sldb contra `type`/`isa` de kimun

sldb apunta modelo → documento; kimun, documento → `deskops.onto/<Modelo>` (`type`) y a veces una clase local (`isa`).

- coinciden por nombre: 2330 · discrepan: 41 · sin `type`: 46

| grupo | documentos |
|---|---|
| sldb `TaskCodeDoc` → kimun ('TaskDoc',) / isa ('Task',) | 21 |
| sldb `RelationTypeDoc` → kimun sin type / isa ('RelationType',) | 19 |
| sldb `RuleDoc` → kimun sin type / isa ('LifecycleRule',) | 18 |
| sldb `TaskRefactorDoc` → kimun ('TaskDoc',) / isa ('Task',) | 11 |
| sldb `RelationDoc` → kimun sin type / isa ('LifecycleRelation',) | 5 |
| sldb `TaskAggregateDoc` → kimun ('TaskDoc',) / isa ('Task',) | 4 |
| sldb `ViewDoc` → kimun sin type / isa ('View',) | 4 |
| sldb `TaskDocsDoc` → kimun ('TaskDoc',) / isa ('Task',) | 3 |
| sldb `TaskDebugDoc` → kimun ('TaskDoc',) / isa ('Task',) | 1 |
| sldb `TaskExternalDoc` → kimun ('TaskDoc',) / isa ('Task',) | 1 |

## Discrepancias

| ruta | modelo sldb | type kimun | clases kimun |
|---|---|---|---|
| desk/tasks/task-advance-y-el-cierre-toman-la-transicion-con-la-primitiva-de-sldb-y-se-borra-lifecycle-advance.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-agents-md-sin-contradicciones.md | TaskDocsDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-borrar-la-migracion-de-task-type-viejo-legacy-task-type-keys-y-migrate-task-types-y-sus-tests.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-cada-capacidad-del-cli-de-deskops-tiene-un-test-de-aceptacion-de-caja-negra-antes-de-mover-codigo.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-closeout-encola-un-solo-integrate-cuando-cierra-la-ultima-tarea-de-la-fase.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-deskops-lee-las-aristas-del-ciclo-de-vida-desde-el-store-enlazado-y-deja-de-copiarlas-donde-sldb-ya.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-deskops-se-instala-en-claude-code-y-otros-clientes-con-fastmcp-install.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-deskops-se-ordena-en-paquetes-por-capa-core-ops-runtime-operations-surfaces-con-contratos-de-imports.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-deskops-view-board-muestra-las-fases-del-dag-con-sus-tareas-y-su-estado.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-e1-refactor-deskops-ordenado-por-capas-con-lint-sin-codigo-muerto-ni-helpers-duplicados-y-sin-legacy.md | TaskAggregateDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-e2-pluginizacion-las-operaciones-como-herramientas-mcp-sobre-sldb-cli-generado-y-docs-que-salen-de-a.md | TaskAggregateDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-e3-responsabilidades-a-sldb-deskops-deja-de-envolver-sldb-y-declara-su-workflow-como-dato-que-sldb-e.md | TaskAggregateDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-e4-rediseno-del-testing-suite-nueva-por-capa-guardas-de-arquitectura-escenarios-del-workflow-y-tests.md | TaskAggregateDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-el-board-es-una-vista-calculada-sobre-las-tareas-y-deja-de-ser-un-documento-que-reescriben-todas-las.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-el-ci-de-deskops-vuelve-a-verde-y-baja-de-1h30-a-menos-de-20-minutos.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-el-cierre-toma-la-arista-task-completes-desde-el-nodo-real-de-la-tarea.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-el-cli-de-deskops-sale-de-fastmcp-generate-cli-y-el-cli-escrito-a-mano-queda-solo-para-bootstrap-e-i.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-el-estado-de-una-tarea-solo-cambia-tomando-una-arista-se-borran-los-if-de-estado-de-closure-py.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-el-frontmatter-se-lee-solo-por-sldb-y-se-eliminan-los-helpers-duplicados.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-el-prompt-de-una-tarea-es-una-vista-del-nucleo-un-solo-texto-sin-contradicciones.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-escenarios-del-workflow-escritos-para-fallar-hoy-cerrar-desde-ejecucion-con-tests-rojos-fuera-del-bo.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-guardas-de-arquitectura-que-fallan-en-el-ci-si-el-codigo-vuelve-a-desordenarse.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-identity-resuelve-repos-y-stores-con-catalog-store-y-store-links-de-sldb.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-integrate-por-lote-una-sola-integracion-por-desk-con-todo-lo-cerrado-pendiente-un-tip-una-suite-un-g.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-la-skill-deskops-workflow-es-el-skill-md-generado-por-fastmcp-mas-una-parte-corta-del-workflow-desde.md | TaskDocsDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-la-suite-de-deskops-baja-su-ram-por-worker-y-declara-en-que-maquina-y-con-cuantos-workers-corre.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-la-suite-vieja-se-retira-a-medida-que-cada-modulo-se-muda-a-su-capa.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-las-operaciones-de-deskops-se-definen-una-sola-vez-como-herramientas-mcp-en-una-extension-del-servid.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-los-docs-de-deskops-son-materializaciones-de-atomos-con-una-pagina-por-capa.md | TaskDocsDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-message-usa-sldb-inbox-y-transacciones.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-migrar-los-repos-que-consumen-deskops-a-la-version-refactorizada.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-ruff-configurado-un-commit-solo-de-formato-errores-arreglados-pre-commit-y-paso-de-ruff-en-el-ci.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-se-borra-el-codigo-muerto-y-cada-modulo-publico-dice-su-proposito.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-se-borra-la-copia-de-reglas-de-ciclo-de-vida-en-cada-desk-las-aplica-sldb-desde-el-paquete-enlazado.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-se-retira-deskops-atoms-split.md | TaskRefactorDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-suite-de-tests-nueva-por-capa-escenarios-del-nucleo-operacion-con-repos-git-temporales-y-contrato-de.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-supersede-resolved-by-y-retire-son-aristas-declaradas-del-ciclo-de-vida.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-toda-compuerta-de-cierre-y-de-activacion-es-una-clausula-de-ruledoc-con-severidad-que-declara-el-wor.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-traderbot-y-sldb-migran-sus-task-type-viejos-con-deskops-desk-update-apply.md | TaskExternalDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-un-solo-texto-por-rito-next-actions-y-nombres-de-nodo-salen-del-ritualdoc-y-se-borra-task-lifecycle.md | TaskCodeDoc | TaskDoc | Task, deskops.onto/TaskDoc |
| desk/tasks/task-verificar-fastmcp-call-generate-cli-inspect-e-install-contra-sldb-mcp-con-una-extension-de-deskops.md | TaskDebugDoc | TaskDoc | Task, deskops.onto/TaskDoc |

## Sin `type` (kimun usa `isa`)

| ruta | modelo sldb | clases kimun |
|---|---|---|
| desk/lifecycle/closeout-task_completes.md | RelationDoc | LifecycleRelation |
| desk/lifecycle/execution-task_activates.md | RelationDoc | LifecycleRelation |
| desk/lifecycle/rule-activation-task-aggregate.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-activation-task-code.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-activation-task-debug.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-activation-task-decision.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-activation-task-docs.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-activation-task-external.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-activation-task-refactor.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-adr-owner-receipt.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-adr-supersedes.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-alert-implicit-code.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-alert-pill-graduation.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-task-aggregate.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-task-code.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-task-debug.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-task-decision.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-task-docs.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-task-external.md | RuleDoc | LifecycleRule |
| desk/lifecycle/rule-closeout-task-refactor.md | RuleDoc | LifecycleRule |
| desk/lifecycle/testing-task_hands_to_closeout.md | RelationDoc | LifecycleRelation |
| desk/lifecycle/testing-task_returns_to_execution.md | RelationDoc | LifecycleRelation |
| desk/lifecycle/type-task_activates.md | RelationTypeDoc | RelationType |
| desk/lifecycle/type-task_completes.md | RelationTypeDoc | RelationType |
| desk/lifecycle/type-task_hands_to_closeout.md | RelationTypeDoc | RelationType |
| desk/lifecycle/type-task_returns_to_execution.md | RelationTypeDoc | RelationType |
| desk/supersessions/supersedes-atom-pron-queda-archivado-y-la-puerta-al-store-es-la-api-de-sldb-atom-sldb-absorbe-kgdb-un-sustrato-con-dos-capas-internas.md | RelationDoc | LifecycleRelation |
| desk/supersessions/type-supersedes.md | RelationTypeDoc | RelationType |
| deskops/data/views/board.md | ViewDoc | View |
| deskops/data/views/drawer.md | ViewDoc | View |
| deskops/data/views/inbox.md | ViewDoc | View |
| deskops/data/views/task.md | ViewDoc | View |
| sldb/relation_types/applies_to_source.md | RelationTypeDoc | RelationType |
| sldb/relation_types/applies_to_target.md | RelationTypeDoc | RelationType |
| sldb/relation_types/composes.md | RelationTypeDoc | RelationType |
| sldb/relation_types/contains.md | RelationTypeDoc | RelationType |
| sldb/relation_types/extends.md | RelationTypeDoc | RelationType |
| sldb/relation_types/has_document.md | RelationTypeDoc | RelationType |
| sldb/relation_types/has_field.md | RelationTypeDoc | RelationType |
| sldb/relation_types/has_model.md | RelationTypeDoc | RelationType |
| sldb/relation_types/has_section.md | RelationTypeDoc | RelationType |
| sldb/relation_types/names.md | RelationTypeDoc | RelationType |
| sldb/relation_types/references.md | RelationTypeDoc | RelationType |
| sldb/relation_types/semantic_equivalent.md | RelationTypeDoc | RelationType |
| sldb/relation_types/semantic_parent.md | RelationTypeDoc | RelationType |
| sldb/relation_types/tagged_as.md | RelationTypeDoc | RelationType |

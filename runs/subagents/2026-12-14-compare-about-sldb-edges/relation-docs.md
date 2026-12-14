# Aristas escritas (`RelationDoc`)

sldb guarda cada RelationDoc como arista tipada; kimun lee el archivo del RelationDoc y emite `relation-source`, `relation-target` y `relation-type`.

| relation_doc | tipo | origen | destino | en kimun |
|---|---|---|---|---|
| closeout-task_completes | task_completes | ritual-closeout | ritual-closeout | sí |
| execution-task_activates | task_activates | ritual-execution | ritual-testing | sí |
| supersedes-atom-pron-queda-archivado-y-la-puerta-al-store-es-la-api-de-sldb-atom-sldb-absorbe-kgdb-un-sustrato-con-dos-capas-internas | supersedes | atom-pron-queda-archivado-y-la-puerta-al-store-es-la-api-de-sldb | atom-sldb-absorbe-kgdb-un-sustrato-con-dos-capas-internas | sí |
| testing-task_hands_to_closeout | task_hands_to_closeout | ritual-testing | ritual-closeout | sí |
| testing-task_returns_to_execution | task_returns_to_execution | ritual-testing | ritual-execution | sí |

sldb: 5 · kimun: 5 · faltan en kimun: 0 []

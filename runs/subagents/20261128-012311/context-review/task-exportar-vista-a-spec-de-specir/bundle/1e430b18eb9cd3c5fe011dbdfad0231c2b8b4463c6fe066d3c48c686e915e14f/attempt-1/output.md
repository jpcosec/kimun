## REFORMULACION

Encargo: crear en kimun un exportador de vistas resueltas al spec YAML que consume specIR, sin reimplementar renderers. Resultado esperado: `(view->spec spec-o-vista notacion)` para `state`, `class`, `component` y `activity`; comando `kimun view export --view <...> --notation <n> --out <archivo.yml>`; SDK `(export-spec ...)`; endpoint bridge que devuelve el YAML; y tests que validen con `sldb notations validate`. Repo: `/home/jp/proyectos/kimun`; se leen modelos/ejemplos de `/home/jp/proyectos/SLDB_1` solo como referencia. Límites: namespace `kimun.plugins.spec-export`, sin invocar specIR desde kimun, sin envolver otro CLI, `--out` confinado a la raíz.

## AMBIGUEDADES

1. «el comando CLI en el grupo de plugins de src/kimun/plugins/core_plugins.cljc (o donde viven los comandos declarativos)»: el «o» delega la ubicación; obligaría a inventar el archivo/mecanismo declarativo.
2. «sldb notations validate si sldb esta en PATH (saltar con aviso si no)» frente a «sldb esta en PATH en esta maquina... el test lo ejecuta de verdad»: no queda claro si el test debe omitir o fallar si falta; obligaría a inventar la política de skip.
3. «id = nombre de la vista o 'kimun-view'»: no define cuándo aplica el fallback; obligaría a inventar la condición.
4. «title = doc de la vista o label del foco»: mismo problema de precedencia.
5. «GET /api/view/export?view=... o POST con {spec, notation}»: no aclara si se exigen ambos o basta uno; obligaría a inventar superficie mínima.
6. «Las claves exactas requeridas salen de los modelos de sldb... el ejecutor los lee y los cumple»: traslada la especificación al ejecutor sin contrato fijado; obligaría a inventar el mapeo exacto si los modelos no bastan.
7. «su test» (bridge) no nombra archivo; obligaría a inventar ubicación/nombre.

## DRY-RUN

Lecturas: TaskDoc, dependencia `task-notaciones-de-specir-en-kimun`, `core_plugins.cljc`, `sexpr_sdk.cljc`, modelos `diagram_specs/*.py` y ejemplos de spec2viz. Cambios previstos: nuevo `src/kimun/plugins/spec_export.cljc`, registro CLI/SDK, `test/kimun/plugins/spec_export_test.cljc`, bridge `server.py` y test pytest. Dependencias: resolución vía `render-view`, clj-yaml, sldb en PATH. Validaciones futuras: lint, test Clojure, pytest, `sldb notations validate --help` y validación real de YAML. Sin ejecutar nada.

## FUTURO

Otro nodo debe cerrar `task-notaciones-de-specir-en-kimun`; un humano decide ubicación definitiva del comando, política de skip y alcance GET/POST.

## REFORMULACION

El nodo es una tarea ejecutable (`task.code`), no un agregado. Encarga crear en el repo `/home/jp/proyectos/kimun` una exportación de la vista resuelta al spec YAML de specIR para `state`, `class`, `component` y `activity`. Debe producir: namespace `kimun.plugins.spec-export`, comando `kimun view export --view <nombre-o-spec-edn> --notation <n> --out <archivo.yml>`, función SDK `export-spec`, entrada en `sdk-catalog`, endpoint del bridge `GET /api/view/export` —o `POST` con `{spec, notation}`— que responde `text/yaml`, y tests Clojure/Python. El YAML debe pasar `sldb notations validate`. Límites: no llamar a specIR como CLI; `--out` queda confinado a la raíz del proyecto; una notación sin mapeo produce error tipado `export/unsupported` con `{:notation}`.

## AMBIGUEDADES

1. “La entrada es la misma de render-view (un spec o el nombre de una vista)”: no define qué es “un spec” —EDN, mapa, ruta o EDN serializado—; obligaría a inventar su forma y transporte.
2. “title = doc de la vista o label del foco” e “id = nombre de la vista o 'kimun-view'”: no fija precedencia ni qué es “foco”; obligaría a inventar la regla de fallback.
3. “saneado a [a-z0-9-]”: no detalla mayúsculas, acentos, vacíos ni colisiones; obligaría a inventar el algoritmo exacto.
4. “GET /api/view/export?view=<nombre>&notation=<id>, o POST con {spec, notation}”: no aclara si deben existir ambos métodos o basta uno; obligaría a inventar el contrato HTTP.

## DRY-RUN

Lecturas: `render-view` y su salida §11; `core_plugins.cljc`, `sexpr_sdk.cljc` y convenciones de tests; modelos `diagram_specs/{state,class_diagram,component,activity}.py` y ejemplos de `spec2viz`; `bridge/server.py` y sus tests. Cambios previstos: `spec_export.cljc` con mapeo y saneado; registro CLI; `export-spec` y catálogo SDK; tests Clojure; endpoint y tests Python. Dependencias: `clj-yaml`, forma real de la vista resuelta, `sldb` en PATH y bridge existente. Validaciones futuras: `bb lint`, test Clojure con `bb`, `pytest` del bridge y `sldb notations validate --help`, seguido de validación real de los YAML generados. Sin ejecutar nada.

## FUTURO

El nodo dependiente `task-notaciones-de-specir-en-kimun` debe aportar los identificadores de notación aceptados. Otro ejecutor realizará las validaciones; un humano decidirá aceptación, cierre y cualquier ampliación de alcance.

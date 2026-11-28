# task-exportar-vista-a-spec-de-specir — informe del ejecutor

> El harness no dejó escribir este archivo al ejecutor; el coordinador lo guarda con el texto de su reporte final, en forma resumida y sin cambiar hechos.

## Archivos
- `src/kimun/plugins/spec_export.cljc` (nuevo): convierte la salida de `render-view` en un spec de specIR. Mapeo de notaciones: statechart→state, uml-class→class, component→component, activity→activity; las demás dan `:export/unsupported`. Incluye ids saneados con sufijo de colisión y un emisor YAML mínimo.
- SDK `(export-spec spec-o-vista notacion)` y su entrada en el catálogo.
- CLI `kimun view export --view NOMBRE|EDN --notation ID [--out ARCHIVO]`. El EDN se lee con `edn/read-string` sin evaluarlo, y `--out` queda confinado a la raíz del proyecto (`core_plugins.cljc`, `cli/main.cljc`).
- Errores `export/*` en `session.cljc` y `errors.cljc`. Las rutas `GET` y `POST /api/view/export` del bridge responden `text/yaml`. El cliente expone `exportSpec`.
- Tests: `spec_export_test.cljc` (6 tests), uno del bridge y uno de vitest.

## Forma del spec
Sigue los modelos `diagram_specs` de sldb, que no admiten claves extra.
- Todos los tipos: `version` es el string `"1"`.
- state: `entity` es el title. `initial` es el foco, o el primer nodo sin entradas, o el primer nodo. `transitions` lleva `on` igual a `relation_type`.
- component: `nodes` y `edges`, con `kind` según el glifo.
- class: `classes`. Una herencia que forma ciclo se baja a association; una realización que no apunta a una interfaz se baja a dependency.
- activity: `next`, `branches`, decisiones, y un `end` sintético.

## Validación
- `bb lint`: ok, 135 archivos.
- spec-export-test: 6 tests, 28 aserciones.
- Corrida mixta de 23 namespaces: 149 tests, 1609 aserciones, 0 fallas.
- Bridge: 14 tests. Vitest: 46 tests. `include check`: exit 0.
- Los YAML de state, component, class y activity, y el archivo que escribe el CLI, pasan `sldb notations validate` con exit 0. sldb se ejecutó de verdad.
- Mutaciones: 9, y cada una hizo fallar al menos un test.

## Desvíos (aceptados por el coordinador)
1. El YAML no usa clj-yaml: los anillos lo prohíben en `kimun.plugins.*` (`scripts/check_rings.clj:19`). Se escribe con un emisor propio que pone todos los escalares entre comillas, y un test comprueba que se relee igual con clj-yaml.
2. Una ref que empieza con dígito recibe el prefijo `_`, porque así lo exige el `Identifier` de class.
3. Una vista sin nodos da `:export/empty`.
4. `--out` es opcional.

## Límites
- `initial`, `start` y `end` salen de una heurística, porque view-data no expone semantics.
- En statechart, `on` casi siempre vale `transitions_to`: falta decidir de dónde sale el evento.
- Las aristas salen ordenadas por su id (un hash), no por el orden de declaración.
- class no exporta packages, atributos ni métodos.

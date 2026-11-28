REFORMULACION

El nodo debe hacer explícitas las reglas de proyección en Kimun (`/home/jp/proyectos/kimun`): `render-view`, `export-spec` y `preview` declararán `{:rules :conserves :check}` y la pérdida medida; `export-spec` se validará releyendo el YAML y comparando nodos/relaciones; `view-data` declarará `:looked` y motivos de vacío; la web mostrará esa información. Es una tarea de código, no un paquete agregado. Límites explícitos: solo las superficies enumeradas en Scope; no se declara fuera de alcance.

AMBIGUEDADES

1. «con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra»: el input visible solo contiene TaskDoc e instrucción; faltan rituales, pills, átomos y archivos. Obligaría a inventar su contenido, estado o enrutado.
2. «Dentro: resources/kimun/notations/*.edn ...»: Scope solo enumera lo incluido, no lo excluido. Obligaría a inventar qué queda fuera.
3. «render-view, export-spec y preview devuelven una declaracion de proyeccion {:rules :conserves :check} y lo que se perdio medido»: no fija un esquema común de `:lost` para las tres salidas. Obligaría a inventar forma y unidades.
4. «una lectura de spec en un namespace de surface (anillo que admite clj-yaml)»: no nombra archivo/namespace exacto. Obligaría a elegir uno.

DRY-RUN

Lecturas previstas: TaskDoc, `docs/v2/principios.md`, EDN de notaciones, `notation.cljc`, `spec_export.cljc`, `surface/generate.cljc`, `views.cljc`, `sexpr_sdk.cljc`, bridge, vistas JSX y tests. Cambios previstos: añadir `:projection` a notaciones; devolver `:projection`/`:lost` en `render-view`; crear `export-check` con roundtrip YAML; cabecera `X-Kimun-Lost` y `POST /api/view/check`; `:projection` en preview; `:looked`/`:empty-reason` en `view-data`; textos en web y tests. Dependencias: clj-yaml, bridge, pod treesitter y toolchain npm. Validaciones futuras: los cuatro comandos listados (lint, tests Clojure, pytest, npm/e2e), sin ejecutarlos.

FUTURO

Otro nodo o el Board debe aportar rituales, pills, átomos y archivos del cold-bundle; un humano decidirá textos UX y aceptará el cierre.

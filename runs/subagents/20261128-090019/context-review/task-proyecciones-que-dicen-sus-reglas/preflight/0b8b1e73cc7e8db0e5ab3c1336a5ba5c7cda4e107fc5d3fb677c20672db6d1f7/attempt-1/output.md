## REFORMULACION
Nodo ejecutable `task.code` (no agregado) en `/home/jp/proyectos/kimun`. Propósito: aplicar los principios 2 y 8 para que las proyecciones declaren sus reglas, lo que conservan y cómo comprobarse, y para que las respuestas distingan “no hay” de “no se miró”. Resultado: `render-view`, `export-spec`, `preview` y `view-data` exponen `:projection`/`:looked` con pérdidas medidas; `export-check` comprueba ida y vuelta del YAML; bridge y web muestran esa información. Límites: los archivos listados en Scope, lectura YAML permitida con `clj-yaml` en `kimun.surface.*`; no ampliar a otras superficies ni cambiar contratos ajenos.

## AMBIGUEDADES
1. “render-view, export-spec y preview devuelven una declaracion de proyeccion {:rules :conserves :check}”: solo se detalla la forma de `export-spec`; obliga a inventar el esquema exacto de `render-view` y `preview`.
2. “:projection {:rules "notation-contract §4-§6 con la notacion <id>" :conserves :part}”: no se define el valor de `:check` para las notaciones; obliga a inventarlo.
3. “:lost {:skipped-links n :nodes-without-glyph 0} con los skipped medidos”: no dice cómo medir `skipped-links` ni si `nodes-without-glyph` siempre vale 0; obliga a definir el cálculo.
4. “reconstruye pares (origen, relacion, destino) por los ids del spec”: no especifica correspondencia entre ids, vista y dirección; obliga a inventar el algoritmo.
5. “la cabecera X-Kimun-Lost con el conteo”: el check devuelve nodos y edges perdidos; obliga a decidir qué se cuenta.
6. “preview ... :check :origin-per-block”: no se define la forma de esa comprobación; obliga a inventarla.
7. “para un foco doc:, :empty-reason ...”: no cubre otros modos de `:looked`; obliga a inventar su comportamiento.
8. “la web lo muestra”: no fija textos ni presentación salvo ejemplos; obliga a decidir copy y formato.

## DRY-RUN
Lecturas previstas: principios, notaciones EDN, `notation.cljc`, `spec_export.cljc`, `surface/generate.cljc`, `views.cljc`, `sexpr_sdk.cljc`, bridge, JSX y tests citados. Cambios: añadir `:projection` a EDN y respuestas; implementar `export-check`, lector YAML y cabecera; añadir `:looked`/`:empty-reason`; ajustar UI y tests. Dependencias: contrato de notación, `clj-yaml`, endpoints bridge y utilidades de test. Validaciones futuras: `bb lint`, tests Clojure indicados, pytest del bridge, npm test/build/e2e; no ejecutadas aquí.

## FUTURO
Otro nodo debe aportar o confirmar `docs/v2/principios.md` y “notation-contract §4-§6”; un humano decide esquemas exactos, copy de UI y aceptación final. Los nodos de validación ejecutarán lint, tests, build y e2e.

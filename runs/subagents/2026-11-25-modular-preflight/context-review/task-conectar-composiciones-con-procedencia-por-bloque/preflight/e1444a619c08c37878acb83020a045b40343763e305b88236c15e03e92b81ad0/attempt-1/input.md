FILE:desk/tasks/task-conectar-composiciones-con-procedencia-por-bloque.md
---
sldb:
  by: agent
  at: '2026-11-25T05:38:09Z'
  authority: generated
  via: save_document_payload
id: task-conectar-composiciones-con-procedencia-por-bloque
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-previsualizar-recetas-de-kimun
- task-conectar-documento-y-anchorings-a-kimun
pills: []
files:
- src/kimun/surface/generate.cljc
- src/kimun/cli/commands/declare.cljc
- test/kimun/surface/generate_test.cljc
- test/kimun/cli/generate_test.cljc
- prototypes/kimun-web/src/projections/blockProvenance.js
- prototypes/kimun-web/src/components/CompositionsWorkbench.jsx
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Conectar Composiciones con procedencia por bloque

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Conectar Composiciones con procedencia por bloque

## Scope

_State what is in scope and what is out of scope._

Extender recetas (generated path recipe) y la vista Composiciones para procedencia por bloque: (1) en kimun.surface.generate aceptar que una receta devuelva una String (compatible) o un vector no vacio de bloques [{:id string :text string :anchor opcional-(at ...)}] con :id unico no vacio; ensamblar el texto final con una unica funcion pura compartida `assemble-blocks` (`(str/join "\n\n" (map #(str/replace (:text %) #"[\r\n]+$" "") blocks))` + `"\n"`) usada tanto en `declare generate` como en `declare preview`, e incluir `:blocks [{:id :text :origin {:path :locator :status :lines}}]` (`:origin nil` cuando el bloque no declara `:anchor`) en `declare preview` / `kimun_declare_preview`; (2) en prototypes/kimun-web crear `src/projections/blockProvenance.js` puro y conectar `CompositionsWorkbench.jsx` para navegar de cada bloque con `:origin` a su archivo y rango en `Anchorings`.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. En kimun.surface.generate implementar validacion de bloques (:declare/bad-recipe ante :id duplicado/vacio o :anchor invalido), `assemble-blocks` compartido y resolucion de `:origin` (con :status y :lines via declared-anchors). 2. Exponer `:blocks` en `declare preview` / `kimun_declare_preview` manteniendo `declare generate` identico byte a byte. 3. En prototypes/kimun-web implementar `src/projections/blockProvenance.js` y conectar `CompositionsWorkbench.jsx` + bridge. 4. Probar automatizadamente (Clojure + Vitest) dos anclajes del mismo archivo, un anclaje reutilizado en dos bloques distintos y un bloque sintetico sin `:anchor`.

## Validation

_List the checks required before this task can close._

- bb lint, bb test completo con pod available, bb oracle y bin/kimun include check limpios (bajo flock + memcap 3)
- cd prototypes/kimun-web && npm test && npm run build (probando 2 anclajes del mismo archivo, 1 reutilizado, 1 bloque sin origen y igualdad preview vs generate)
- Evidencia en runs/subagents/YYYY-MM-DD-composiciones-procedencia/REPORT.md

## Done When

_Name the observable condition that makes the task complete._

Preview y generate comparten assemble-blocks con igualdad exacta de bytes, los bloques exponen procedencia y saltan al rango correcto en Anchorings, y pasan bb test y npm test.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-conectar-composiciones-con-procedencia-por-bloque: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.


FILE:desk/tasks/task-aplicar-astryx-y-mostrar-codigo.md
---
sldb:
  by: agent
  at: '2026-11-25T05:37:23Z'
  authority: generated
  via: save_document_payload
id: task-aplicar-astryx-y-mostrar-codigo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-migrar-navegacion-web-a-react-y-xstate
pills: []
files:
- prototypes/kimun-web/src/styles/tokens.css
- prototypes/kimun-web/src/code/clojureHighlight.js
- prototypes/kimun-web/src/components/CodeViewer.jsx
- prototypes/kimun-web/src/demo.js
- prototypes/kimun-web/src/projections.js
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Aplicar Astryx y mostrar código

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Aplicar Astryx y mostrar código

## Scope

_State what is in scope and what is out of scope._

En prototypes/kimun-web: (1) incorporar tokens visuales en src/styles/tokens.css tomando como referencia de solo lectura /mnt/ssd/proyectos/SLDB_1/sldb/surface/src/styles/paper-tokens.css (sin importar rutas fuera del repo) y alinear el layout tipo IDE de Astryx, (2) crear modulo puro src/code/clojureHighlight.js (tokenizacion Clojure + numeracion de lineas + calculo de lineas resaltadas para un rango [start, end]) y componente modular src/components/CodeViewer.jsx, y (3) agregar un documento .clj de demo en src/demo.js con un anclaje de rango fijo y un bloque en src/projections.js que salte a el.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Copiar/adaptar tokens de papel/superficie a prototypes/kimun-web/src/styles/tokens.css e importarlos en style.css. 2. Crear src/code/clojureHighlight.js puro y src/components/CodeViewer.jsx para renderizar archivos .clj en modo lectura con sintaxis, numeros de linea y resaltado de rango. 3. Agregar un nodo .clj en src/demo.js, una regla de anclaje con rango de lineas de ejemplo y su bloque en src/projections.js. 4. Escribir tests unitarios en src/code/__tests__/clojureHighlight.test.js y validar en Vitest + build + Playwright.

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test (incluyendo src/code/__tests__/clojureHighlight.test.js sobre tokens Clojure y rangos de linea)
- cd prototypes/kimun-web && npm run build
- Prueba Playwright verificando vista Documento (.clj con sintaxis y lineas), rango resaltado en Anchorings y salto desde Composiciones al origen .clj; evidencia en runs/subagents/YYYY-MM-DD-astryx-codigo/REPORT.md

## Done When

_Name the observable condition that makes the task complete._

prototypes/kimun-web aplica tokens.css, muestra el .clj modularmente con CodeViewer + clojureHighlight cubierto por npm test, npm run build pasa y REPORT.md registra las pruebas.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-aplicar-astryx-y-mostrar-codigo: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.


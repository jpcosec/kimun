---
sldb:
  by: agent
  at: '2026-12-01T16:54:36Z'
  authority: generated
  via: save_document_payload
id: task-templates-por-anillo-contrato-uniforme-de-proyecciones-y-kimun-pkg-new
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-manifiesto-pkg-edn-resolver-topologico-por-anillo-y-verificador-pkg-check
- task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Templates por anillo, contrato uniforme de proyecciones y kimun pkg new

## Rationale

_Explain why this task exists or the business driver behind it._

Hoy cada proyeccion o motor inventa su propio formato de salida y carece de plantilla estandar con pruebas minimas por anillo. Diseno: docs/v2/drafts/diseno-anillos-templates-y-paquetes.md §2.

## Goal

_Describe the concrete result this task must produce._

Formalizar contratos ejecutables y suites de prueba minimas para los anillos 1-4, unificar el contrato de salida {:data :projection :lost :looked :empty-reason} en todas las proyecciones de Anillo 3, y proveer el generador kimun pkg new --ring <1|2|3|4> <id>.

## Scope

_State what is in scope and what is out of scope._

DENTRO: (1) Descriptores de contrato ejecutables por anillo: Anillo 1 (carga limpia, doble compilacion determinista, isomorfismo RDF salvo :lost), Anillo 2 (protocolo sync!/query/verify/reset! + prueba de reconstruccion desde db), Anillo 3 (descriptor {:id :requires-ontologies :rules :keeps :project :read-back :check-roundtrip} + determinismo, grafo vacio con :looked/:empty-reason, :lost explicito y check-roundtrip), Anillo 4 (ops.envelope + :quarantine? y :retire-when). (2) Alinear lib.views, lib.analysis (node-link), lib.notation (SpecIR) y lib.models al contrato uniforme de Anillo 3 sin romper salidas existentes consumidas por web/CLI. (3) Generador SDK/CLI "kimun pkg new --ring <1|2|3|4> <id>" que emite pkg.edn, esqueleto y tests del anillo que pasan "kimun pkg check" recien creados. FUERA: cambiar el Anillo 0 cerrado.

## Implementation Path

_Outline the expected implementation route or affected surface._

Definir contrato/suite ejecutable por anillo; adaptar lib.views, lib.analysis.io, lib.notation.spec_export y lib.models al sobre comun {:data :projection :lost :looked :empty-reason}; implementar generador pkg new en src/kimun/ops/ y src/kimun/face/cli/commands/ con pruebas e2e del scaffolding para anillos 1..4.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- bb oracle
- bin/kimun pkg check
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build

## Done When

_Name the observable condition that makes the task complete._

Los contratos ejecutables de los anillos 1-4 validan sobre los modulos existentes, las proyecciones de Anillo 3 exponen salida uniforme con :lost/:looked/:empty-reason, y kimun pkg new genera esqueletos validos que pasan pkg check y sus tests minimos.

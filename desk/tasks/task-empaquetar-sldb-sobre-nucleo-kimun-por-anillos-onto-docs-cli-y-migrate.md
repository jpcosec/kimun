---
sldb:
  by: agent
  at: '2026-12-01T16:54:48Z'
  authority: generated
  via: create_document
id: task-empaquetar-sldb-sobre-nucleo-kimun-por-anillos-onto-docs-cli-y-migrate
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-resolucion-automatica-de-namespaces-por-ambito-y-unificacion-del-anillo-1
- task-templates-por-anillo-contrato-uniforme-de-proyecciones-y-kimun-pkg-new
- task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Empaquetar SLDB sobre nucleo Kimun por anillos (onto, docs, cli y migrate)

## Rationale

_Explain why this task exists or the business driver behind it._

Validar el paso definitivo de SLDB sobre el nucleo Kimun sin mezclar su ontologia, proyecciones de documentos y formatos legacy heredados en un solo bloque monolitico. Diseno: docs/v2/drafts/diseno-anillos-templates-y-paquetes.md §5.

## Goal

_Describe the concrete result this task must produce._

Empaquetar SLDB como la primera suite real multi-anillo externa sobre el nucleo Kimun: sldb/onto (Anillo 1), sldb/docs (Anillo 3), y sldb/cli + sldb/migrate (Anillo 4 en cuarentena), pasando kimun pkg check, contratos por anillo y evaluacion contra el corpus sintetico de SLDB.

## Scope

_State what is in scope and what is out of scope._

DENTRO: (1) Paquete sldb/onto (Anillo 1, pkg.edn :ring 1): clases, propiedades y formas SHACL base de SLDB expresadas sobre dcterms/prov/skos con resolucion por ambito (:vocab). (2) Paquete sldb/docs (Anillo 3, pkg.edn :ring 3): proyecciones de documentos y exportacion semantica con salida uniforme {:data :projection :lost :looked :empty-reason} y round-trip verificado contra el corpus sintetico de evaluacion de SLDB_1. (3) Paquetes sldb/cli y sldb/migrate (Anillo 4, pkg.edn :ring 4): comandos/caras sobre ops.envelope y migrador marcado con :quarantine? true + :retire-when para formatos heredados sldb_kgdb_semantic_export v1/v2 y KnowledgeNode. (4) Verificacion completa con kimun pkg check, bateria de contratos de Anillo 1/3/4 y suite de pruebas SLDB/Kimun. FUERA: borrar el repositorio SLDB_1 o retirar comandos de deskops en uso antes de validar la migracion.

## Implementation Path

_Outline the expected implementation route or affected surface._

Generar estructura inicial con kimun pkg new por anillo; definir sldb/onto en Anillo 1 y cargar antes de sldb/docs; implementar proyecciones sldb/docs usando lib.models.projection y contrato de Anillo 3; envolver migrador legacy en Anillo 4 :quarantine? true; ejecutar corpus sintetico de SLDB_1 y kimun pkg check.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- bb oracle
- bin/kimun pkg check

## Done When

_Name the observable condition that makes the task complete._

sldb/onto, sldb/docs, sldb/cli y sldb/migrate existen como paquetes validos por anillo, pasan kimun pkg check y sus contratos minimos de anillo, y el round-trip sobre el corpus sintetico de evaluacion reporta cero perdidas no catalogadas.

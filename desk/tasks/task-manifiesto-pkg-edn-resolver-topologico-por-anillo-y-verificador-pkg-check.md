---
sldb:
  by: agent
  at: '2026-12-01T16:54:25Z'
  authority: generated
  via: save_document_payload
id: task-manifiesto-pkg-edn-resolver-topologico-por-anillo-y-verificador-pkg-check
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Manifiesto pkg.edn, resolver topologico por anillo y verificador pkg check

## Rationale

_Explain why this task exists or the business driver behind it._

Cada formato o extension de kimun necesita un manifiesto uniforme con reglas de anillo y orden de carga (ontologias antes que plugins/proyecciones) para evitar dependencias cruzadas, colisiones y dispersion de paquetes. Diseno: docs/v2/drafts/diseno-anillos-templates-y-paquetes.md.

## Goal

_Describe the concrete result this task must produce._

Definir el esquema pkg.edn, el resolvedor topologico por anillos (1 -> 2 -> 3 -> 4) con tres origenes explicitos (bundled, kimun/packages/*, kimun.lock.edn), formalizar los 18 vocabularios compilados de resources/kimun/vocab/ como paquetes de Anillo 1, y exponer kimun pkg check integrado con scripts/check_rings.clj.

## Scope

_State what is in scope and what is out of scope._

DENTRO: (1) Esquema pkg.edn (:id :ring :version :default-prefix :iri :requires :provides :quarantine? :sha256) y validacion de invariantes (monotonia ring <= N, :quarantine? solo en anillo 4, capacidades acordes al anillo). (2) Cargador/resolvedor topologico que inicializa Anillo 1 antes que Anillo 2, 3 y 4, con carga perezosa desde bundled, kimun/packages/* y kimun.lock.edn fijado por sha256. (3) Manifiestos pkg.edn para los 18 vocab.* compilados bajo resources/kimun/vocab/ sin alterar sus hashes/IDs existentes. (4) Operacion SDK (pkg-check) y subcomando CLI "kimun pkg check", mas verificacion de manifiestos en scripts/check_rings.clj. FUERA: resolver lexico de namespaces (tarea siguiente), scaffolding pkg new y templates ejecutables de proyeccion (tarea siguiente).

## Implementation Path

_Outline the expected implementation route or affected surface._

Definir modulo de manifiestos y resolvedor en src/kimun/lib/ o src/kimun/ops/, cablear comando CLI en src/kimun/face/cli/commands/, agregar pkg.edn para los 18 vocab.* en resources/kimun/vocab/, y extender scripts/check_rings.clj con pruebas unitarias de ciclos, violacion de anillo y orden topologico.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- bb oracle
- bin/kimun pkg check

## Done When

_Name the observable condition that makes the task complete._

pkg.edn y el resolvedor topologico cargan los 18 vocabularios como paquetes Anillo 1 en orden 1->2->3->4, rechazan violaciones de anillo o ciclos, y bb lint, bb test, bb oracle y bin/kimun pkg check pasan en verde.

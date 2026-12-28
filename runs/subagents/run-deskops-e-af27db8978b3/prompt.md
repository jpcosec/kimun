# Tarea task-la-bateria-de-lenguajes-mide-shacl-y-owl-rl-en-los-niveles-representa-y-conserva-el-significado para executor

Agente: deskops-e-af27db8978b3
Rama: deskops/deskops-e-af27db8978b3
Copia de trabajo: .worktrees/deskops-e-af27db8978b3
run_dir: runs/subagents/run-deskops-e-af27db8978b3

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T15:40:46Z'
  authority: generated
  via: create_document
id: task-la-bateria-de-lenguajes-mide-shacl-y-owl-rl-en-los-niveles-representa-y-conserva-el-significado
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/bateria-lenguajes-formales.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/agente-nuevo/2026-12-28-quinta-corrida.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# La batería de lenguajes mide SHACL y OWL RL en los niveles representa y conserva el significado

## Rationale

_Explain why this task exists or the business driver behind it._

kimun languages deja 24 de 30 filas en untested. Cuatro de ellas (SHACL y OWL RL, niveles 1 y 2) no esperan ninguna capacidad nueva ni decisión: kimun ya compila los vocabularios vocab.sh y vocab.owl y ya tiene los oráculos (pyshacl, owlrl, rdflib); solo falta escribir el caso mínimo que el borrador docs/v2/drafts/bateria-lenguajes-formales.md define en §4.4 y §4.5. El nivel 3 de ambos sí espera al motor (E3) y sigue untested. Es la parte del nodo L3 del plan que se puede hacer hoy.

## Goal

_Describe the concrete result this task must produce._

kimun languages corre de verdad SHACL nivel 1 y 2 y OWL RL nivel 1 y 2: el grafo de formas y el de axiomas del caso mínimo quedan escritos como proposiciones (nivel 1) y vuelven con el mismo significado según el oráculo (nivel 2: mismo reporte de validación de pyshacl sobre lo que vuelve; mismas deducciones de owlrl sobre lo que vuelve, con el control de mundo abierto del borrador). El resultado es el que dé, passed o failed con la diferencia; el nivel 3 de ambos sigue untested y DELEGATED, con su razón.

## Scope

_State what is in scope and what is out of scope._

Dentro: los casos de SHACL y OWL RL en resources/kimun/battery/, sus comprobaciones en el componente language-battery, tests con un control negativo por nivel, y la ayuda y docs/v2/06-superficies-y-cli.md si cambian los números que citan. Fuera: el nivel 3 de cualquiera de los dos, compilar formas o axiomas a consultas del motor, arreglar lo que la batería encuentre (se informa y se agrega al informe, no se corrige aquí), los otros formalismos, y cambiar los casos de RDF, SKOS o SPARQL.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/bateria-lenguajes-formales.md §2, §4.4, §4.5 y §8, y cómo están hechos los casos de RDF y SKOS en components/language-battery y resources/kimun/battery/. Tests primero, con su control negativo: una vuelta que pierde una restricción de una forma (SHACL) o un axioma (OWL) hace fallar el nivel 2. Mismo criterio de honestidad que el resto de la batería: una fila es passed solo si todas sus comprobaciones se sostuvieron en esa corrida contra un oráculo nombrado; un caso que no da lo esperado es failed con la diferencia y no se ajusta; las razones en texto no citan rutas del repo ni nodos del plan.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.language-battery kimun.cli kimun.vocabulary kimun.rdf kimun.shacl kimun.semantic-engine kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

kimun languages contesta las cuatro filas con passed o failed y su detalle, el resumen baja a 20 untested, y cada nivel nuevo tiene un control negativo que falla cuando debe.

## Contexto

References:
- docs/v2/drafts/bateria-lenguajes-formales.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/agente-nuevo/2026-12-28-quinta-corrida.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.

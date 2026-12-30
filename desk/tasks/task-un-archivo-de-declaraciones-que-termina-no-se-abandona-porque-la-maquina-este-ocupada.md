---
sldb:
  by: agent
  at: '2026-12-30T16:17:22Z'
  authority: generated
  via: create_document
id: task-un-archivo-de-declaraciones-que-termina-no-se-abandona-porque-la-maquina-este-ocupada
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# Un archivo de declaraciones que termina no se abandona porque la máquina esté ocupada

## Rationale

_Explain why this task exists or the business driver behind it._

run-limited espera 10.000 ms de reloj por archivo. Con la máquina cargada (45 a 60 en 6 núcleos) legos vio tres veces en un día declare/timeout en archivos sanos, uno de ellos dcterms de kimun, y un proyecto no abrió. KIMUN_DECLARE_TIMEOUT_MS sube el plazo, pero solo lo leen los comandos declare: al abrir una sesión no se usa.

## Goal

_Describe the concrete result this task must produce._

El plazo de evaluar un archivo corta un bucle sin fin y no mide la velocidad de la máquina: un archivo que termina no se abandona por carga, y el plazo declarado por el usuario vale también al abrir el proyecto.

## Scope

_State what is in scope and what is out of scope._

run-limited en components/declaration cuenta tiempo de CPU en vez de reloj, con un tope de reloj holgado para lo que se queda esperando sin gastar CPU. KIMUN_DECLARE_TIMEOUT_MS vale en todos los caminos que evalúan declaraciones o lectores: abrir la sesión, recargar, source-reading y las recetas. Fuera de alcance: detener de verdad el hilo abandonado.

## Implementation Path

_Outline the expected implementation route or affected surface._

En la JVM, CPU del hilo por ThreadMXBean. En Babashka no hay ManagementFactory, pero ProcessHandle/current .info .totalCpuDuration sí funciona (probado con bb 1.13.231) y acota por arriba la CPU del hilo. Puntos que no leen la variable: project-session/core.cljc cerca de la línea 203 y source-reading/project.cljc línea 29.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tests que fallan en main y pasan con el cambio: un archivo que tarda más que el plazo en reloj sin gastar esa CPU se evalúa bien; un bucle sin fin se corta con declare/timeout en bb y en la JVM; la variable vale al abrir un proyecto. bb lint y bb test verdes.

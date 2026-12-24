REFORMULACION
- Propósito: que `bb test` deje de correr suites de componentes que Babashka no puede cargar (desde c505d600 Babashka solo ejecuta la CLI cliente), manteniendo la cobertura completa en la JVM.
- Resultado: `bb test` corre los tests de los bricks de projects/cli y los que comprueban scripts y empaquetado; la suite completa corre en `scripts/test_jvm.sh`; CI y documentos reflejan esa separación.
- Repo: kimun (/home/jp/proyectos/kimun).
- Límites: no cambiar código de componentes, no borrar tests, no quitar `bb lint`, `bb arch`, `bb oracle`, `bb test-python` ni `bb release`. Fuera de alcance: el resto de tareas de bb.edn.

AMBIGUEDADES
1. "los que comprueban scripts y empaquetado" y "los de projects/kimun/test que ejecutan scripts de bb (lint, architecture, versions)": cita: "los tests de esos bricks y los de projects/kimun/test que ejecutan scripts de bb (lint, architecture, versions)". Obligaría a inventar qué criterio separa un test "que ejecuta scripts de bb" de uno que no, y si `versions` cuenta como empaquetado.
2. "el job test conserva lint, bb test, test-python, oracle, el adaptador semántico, el envoltorio Python y el paquete": cita: "Quitar del job test los pasos que ya nadie use". Obligaría a inventar qué significa "ya nadie use" y cómo medirlo.
3. "ON=bb de scripts/test_jvm.sh usa la misma selección": cita: "ON=bb de scripts/test_jvm.sh usa la misma selección". No se define si ON=bb debe ejecutar exactamente lo mismo que `bb test` o solo un subconjunto con el mismo criterio.
4. "la cantidad de tests de scripts/test_jvm.sh no baja": cita: "la cantidad de tests de scripts/test_jvm.sh no baja". No se indica cómo se contará ni con qué línea base.
5. "bb test no carga ningún componente que no esté en projects/cli": cita: "bb test no carga ningún componente que no esté en projects/cli". Los tests de scripts/empaquetado pueden cargar código fuera de projects/cli; la regla es contradictoria con el punto 1 salvo que se defina.

DRY-RUN (hipotético, sin ejecutar)
- Lecturas: bb.edn (tarea test), scripts/project_paths.clj, projects/cli/deps.edn, scripts/test_jvm.sh y scripts/test_jvm.clj, .github/workflows/ci.yml, docs/v2/03, 08, 19, README y docs/operacion-agentes.md.
- Cambios previstos: la tarea test pasa a seleccionar bricks obtenidos de project_paths.clj más los tests de scripts/empaquetado; ON=bb reutiliza esa selección; ci.yml separa job test (lint, bb test, test-python, oracle, adaptador, envoltorio, paquete) y job jvm; los documentos se actualizan.
- Dependencias: Babashka instalado; Clojure CLI para `poly check`; Python para `test-python`; Datomic Local no requerido en bb.
- Validaciones futuras: `bb test`; `scripts/test_jvm.sh`; `bb lint`; `clojure -M:poly check`; `bb test-python`; comparación del conteo de tests antes y después; CI en verde.

FUTURO
- Decidir qué tests de scripts/empaquetado entran en `bb test` (decisión humana).
- Definir la lista de pasos de CI "que ya nadie use" (decisión humana).
- Ejecutar el cambio y medir el conteo base de tests de `test_jvm.sh` (trabajo de un ejecutor).
- Confirmar el estado verde del job test en CI (resultado de ejecución posterior).

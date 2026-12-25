## REFORMULACION
- **Propósito:** que la sesión guarde su db una sola vez y publique directo en graph-store, eliminando EngineStore.
- **Resultado:** sin EngineStore ni make-memory-engine; la sesión guarda almacén (o nada), marca y actividades; se borra engine.cljc; pasan los casos vigentes de engine_test, publication_test y engine_multiprocess_test; las líneas de src bajan; primera apertura y reapertura no empeoran más de 0,3 s frente a main.
- **Repo:** kimun (según el entorno; el input no lo nombra).
- **Límites:** dentro, engine.cljc y su interfaz, session.cljc, project-session, journal, motores de engines.edn, tests y docs/v2. Fuera, formato en disco, lectores ajenos de `(:db @state)` y contratos DerivedEngine de package-contract.

## AMBIGUEDADES
1. "project-session (elegir y abrir el almacén, reabrir, actualizar)": no dice el criterio para elegir el almacén. Habría que inventar la regla de selección.
2. "Los motores con nombre se van": no dice qué hacer con entradas existentes en engines.edn (ignorar, avisar o migrar). Habría que inventar ese comportamiento.
3. "Lo que solo existe en la sesión sigue sin publicarse": no define qué datos son "solo sesión". Habría que inventar la frontera.
4. "los casos vigentes de engine_test…": no indica qué casos son vigentes. Habría que inventar el subconjunto.
5. "--engine memory, database y auto… y los avisos siguen respondiendo igual": no define qué hace auto ni qué son los avisos. Habría que inventar la respuesta esperada.
6. "Con el paquete, primera vez y reapertura no empeoran más de 0,3 s contra main": no define "el paquete" ni el método de medición. Habría que inventar el benchmark.
7. "la cifra en el reporte": no indica qué reporte ni en qué formato. Habría que inventar ruta y formato.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** engine.cljc e interfaz, session.cljc, project-session, journal, carga de engines.edn, los tres suites de test, docs/v2 y diseno-database-datomic.md.
- **Cambios previstos:** estado de sesión con almacén opcional, marca y actividades; retirar el protocolo de once métodos, sus dos implementaciones, make-memory-engine y los motores con nombre; conservar los errores de d-transact!; borrar engine.cljc; ajustar tests y docs.
- **Dependencias:** graph-store como destino único; package-contract sin cambios.
- **Validaciones futuras:** scripts/test_jvm.sh, bb test, bb lint, clojure -M:poly check; conteo de líneas de src frente a main; medición de primera apertura y reapertura.

## FUTURO (decide otro nodo o un humano)
- Elegir el tratamiento de engines.edn y el criterio de selección del almacén.
- Fijar el umbral de reducción de líneas y el método de benchmark.
- Ejecutar el cambio y producir el commit y la evidencia de cierre.

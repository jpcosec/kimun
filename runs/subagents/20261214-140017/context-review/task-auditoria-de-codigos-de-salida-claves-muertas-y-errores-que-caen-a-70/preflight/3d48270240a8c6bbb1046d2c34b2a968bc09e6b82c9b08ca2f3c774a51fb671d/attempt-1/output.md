REFORMULACION
En el repo `/home/jp/proyectos/kimun`, esta tarea ejecutable (no agregado) audita los códigos de salida de `kimun.face.errors`. Propósito: que todo tipo de error elevado en `src/` tenga un exit deliberado en `exit-by-type`/`exit-by-namespace`/`exit-by-name`, y retirar namespaces sin productor (`edges`, `find`, `index`, `links`, `query`, `route`, `sections`, `store`). Resultado: `errors.cljc`, tabla 06 §1, tests de exits y auditoría sin tipos fuera de exits deliberados; `exit-by-namespace` sin claves muertas. Límites: IN `src/kimun/face/errors.cljc`, `docs/v2/06-superficies-y-cli.md` §1 y tests de exits; OUT cambiar envelope, renombrar tipos de error y tocar `graph bad-object-kind` del residente.

AMBIGUEDADES
1. "Decidir por familia (action, amend, datalog, db, datalevin, ...) si es rechazo (3), dependencia/capacidad (7) o error interno (70)." No define familias completas, criterios ni qué es dependencia/capacidad; obliga a inventar la clasificación de cada tipo.
2. "un script de auditoria que recorre los tipos elevados en `src/` no encuentra ninguno fuera de los exits deliberados" No indica si el script es entregable, su ruta o algoritmo; obliga a inventar su ubicación y contrato.
3. "auditoria hecha el 2026-12-14: 211 tipos, los que caen a 70 se listan con ese script" No adjunta la lista ni el script; obliga a inventar el conjunto exacto o a regenerarlo.
4. "OUT: cambiar el envelope, renombrar tipos de error, tocar `graph bad-object-kind` del residente." No identifica archivo/símbolo del residente; obliga a inventar el límite.
5. "bin/kimun include check" No define invocación/alcance; obliga a inventar cómo ejecutarlo.

DRY-RUN
Lecturas: TaskDoc, `errors.cljc`, 06 §1, `errors_exit_test.cljc`, `result-summary.md` y referencia `b0cdb100`. Cambios previstos: enumerar tipos con el `grep` indicado; evaluar `exit-for`; clasificar familias; retirar claves muertas; actualizar mapas, tests y tabla. Dependencias: `exit-for`, fixtures de test y documentación. Validaciones futuras: `bb test`, `bb lint`, `bin/kimun include check` y auditoría de tipos elevados. Sin ejecutar nada.

FUTURO
Un humano aprueba la política de clasificación y el cambio de contrato 06 §1. Otro nodo/ejecutor posterior produce la salida de las validaciones. No es ambigüedad.

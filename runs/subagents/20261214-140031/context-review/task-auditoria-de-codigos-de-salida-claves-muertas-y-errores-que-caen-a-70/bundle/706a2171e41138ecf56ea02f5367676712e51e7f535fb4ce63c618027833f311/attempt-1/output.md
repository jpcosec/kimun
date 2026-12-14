## REFORMULACION

El encargo es una auditoría de los códigos de salida de `kimun`: lograr que todo tipo de error elevado en `src/` tenga un código deliberado mediante `exit-by-type`, `exit-by-namespace` o `exit-by-name`; retirar de `errors.cljc` y de `docs/v2/06-superficies-y-cli.md` §1 las claves sin productor; y mantener al día los tests de exits. Resultado observable: `bb test` verde, `bb lint` y `bin/kimun include check` correctos, sin tipos elevados fuera de los exits deliberados y sin claves muertas. Límites: no cambiar el envelope, no renombrar tipos de error y no tocar `graph bad-object-kind` del residente.

## AMBIGUEDADES

1. «auditoria hecha el 2026-12-14: 211 tipos, los que caen a 70 se listan con ese script»: no se incluye el listado ni el resultado de esa auditoría; obligaría a inventar qué 211 tipos existen y cuáles caen a 70.
2. «El contrato de 06 §1 los presenta como 3 o 5»: no se aclara la relación entre esos valores y la clasificación pedida (3, 7 o 70); obligaría a inventar la regla de correspondencia.
3. «Decidir por familia (action, amend, datalog, db, datalevin, ...) si es rechazo (3), dependencia/capacidad (7) o error interno (70)»: no fija criterios de decisión por tipo; obligaría a inventar el juicio semántico de cada error.
4. «un script de auditoria que recorre los tipos elevados en `src/`»: no se especifica si debe añadirse al repo, su ubicación ni su formato; obligaría a inventar un entregable no listado.
5. Los archivos referenciados (`errors_exit_test.cljc`, `result-summary.md`, `b0cdb100`) no aparecen en el bundle; obligaría a suponer su contenido y estado actual.

## DRY-RUN

Un ejecutor futuro leería `errors.cljc`, `06-superficies-y-cli.md`, el test de exits y el resumen referenciado; enumeraría los tipos elevados con el `grep` indicado; evaluaría `exit-for` para cada uno; clasificaría por familia; editaría las tablas y los tests; y ejecutaría `bb test`, `bb lint` y `bin/kimun include check`. Dependencias: acceso al repo y a los archivos referenciados; sin ejecución aquí.

## FUTURO

Un humano debe ratificar la clasificación 3/7/70 y el cambio de contrato en 06 §1. Otro nodo o el repositorio debe aportar el inventario completo y los archivos referenciados. La validación final la producen las ejecuciones de `bb` y `bin/kimun`.

## REFORMULACION

- **Propósito:** eliminar código muerto y consolidar lo repetido en kimun (Polylith), según los puntos 1, 4, 5, 7 y 8 de la auditoría, sin cambiar comportamiento.
- **Resultado:** borrar `parse-contract`, `triple-class`, `analysis.query` y `workspace-io.clj-edit` con sus tests; corregir el párrafo de docs/v2/04 que nombra `parse-contract`; dejar `git` como único componente que ejecuta git; dejar los constructores de respuesta solo en `envelope`; dejar `out` solo para escribir la salida; dejar `sha256` y `utf8-bytes` solo en `host`; quitar de cada interface las funciones de la lista 7, salvo las de protocolos de contract. Criterio: `poly check` sin avisos 207 y ninguna función de la lista 7 en una interface.
- **Repo:** kimun, rama `refactor/sin-codigo-muerto` sobre `main`.
- **Límites:** fuera `workspace-io.provider`, el protocolo `WorkspaceIO`, `session`, `query`, `graph` y `datalevin`. Depende de `task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige`.

## AMBIGUEDADES

1. "puntos 1, 4, 5, 7 y 8 de la auditoría": la auditoría no está en el input; obligaría a inventar qué pide cada punto.
2. "Se quitan de cada interface las funciones de la lista 7": la lista no aparece; habría que inventar sus nombres.
3. "salvo las de protocolos de contract": no se define qué funciones cuentan como protocolos.
4. "Rama refactor/sin-codigo-muerto sobre main con sdk por grupos": no se explica qué agrupación exige ni cómo afecta a la rama.
5. "poly check no da avisos 207": no se sabe si 207 es un código, un conteo o un umbral.
6. "corrige el párrafo de docs/v2/04": no se dice qué debe decir el párrafo corregido.
7. "Los constructores de respuesta quedan solo en envelope" y "out solo escribe la salida": no se identifican los constructores ni qué llamadores deben cambiar.
8. "ningún componente fuera de git lanza git": no se dice si scripts o host cuentan. Tampoco qué reemplaza a los usos de `sha256` y `utf8-bytes` que queden fuera de host.
9. "Antes de borrar cada cosa se comprueba con git grep": no se indica qué hacer si aparece un uso.

## DRY-RUN

Hipotético, sin ejecutar nada:

- **Lecturas:** el TaskDoc; la auditoría; docs/v2/04; las definiciones de los cuatro elementos a borrar, de `sha256`, `utf8-bytes`, `git`, `envelope` y `out`; `git grep` en kimun/packages, python, scripts y tests.
- **Cambios previstos:** crear la rama desde `main`; borrar los cuatro elementos con sus tests; editar el párrafo de docs/v2/04; mover las invocaciones de git a `git`; mover los constructores a `envelope`, la escritura a `out`, y `sha256`/`utf8-bytes` a `host`; retirar la lista 7 de las interfaces salvo protocolos de contract.
- **Dependencias:** la tarea de `depends_on` debe estar cerrada.
- **Validaciones futuras:** `clojure -M:poly check`; `bb lint`; `scripts/test_jvm.sh`; `bb test`; `git grep` sin usos residuales; commit, según `closeout_evidence` (tests, commit).

## FUTURO

- Un humano debe decidir qué hacer con los usos que aparezcan en `git grep` y si se mantienen o se reubican.
- La auditoría y la lista 7 deben producirse o entregarse por otro nodo o por un humano.
- Un humano decide si el número 207 es el criterio de éxito de `poly check` y si la tarea previa está lo bastante cerrada para empezar.

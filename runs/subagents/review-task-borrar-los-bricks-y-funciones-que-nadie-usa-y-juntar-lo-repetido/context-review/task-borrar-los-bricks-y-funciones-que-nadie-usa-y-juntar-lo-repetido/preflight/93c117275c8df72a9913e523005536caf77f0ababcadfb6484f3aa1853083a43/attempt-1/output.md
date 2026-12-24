## REFORMULACION

- **Propósito:** eliminar bricks y funciones de interface sin uso en el repo Polylith de kimun, y dejar cada responsabilidad en un solo lugar.
- **Resultado:** borrar `parse-contract`, `triple-class`, `analysis.query` y `workspace-io.clj-edit` con sus tests; corregir el párrafo de `docs/v2/04` que nombra `parse-contract`; mover las funciones indicadas a sus componentes únicos; que `git` sea el único componente que ejecuta git; y que `poly check` no dé avisos 207.
- **Repo:** `/home/jp/proyectos/kimun`, rama `refactor/sin-codigo-muerto` desde `main`.
- **Límites:** no tocar `workspace-io.provider` ni el protocolo `WorkspaceIO`, ni `session`, `query`, `graph` o `datalevin`. Sin cambios de comportamiento. Comprobar con `git grep` antes de cada borrado.

## AMBIGUEDADES

1. "puntos 1, 4, 5, 7 y 8 de la auditoría": el contenido de la auditoría no está en el input. Para saber qué cortar habría que inventar esos puntos.
2. "Se quitan de cada interface las funciones de la lista 7": la lista no aparece. No se sabe qué funciones eliminar.
3. "salvo las de protocolos de contract": no se identifican cuáles son. Habría que inventar la frontera.
4. "poly check no da avisos 207": no está claro si 207 es un código, un total de avisos o un número que debe quedar en cero.
5. "Los constructores de respuesta quedan solo en envelope" y "out solo escribe la salida": no se dice qué constructores ni qué funciones de `out` se mueven.
6. "sha256 y utf8-bytes quedan solo en host": no se dice si los usos externos se reemplazan por llamadas a host o se eliminan.
7. "Antes de borrar cada cosa se comprueba con git grep": no se define qué hacer si el grep encuentra un uso (migrarlo o conservarlo).
8. "se corrige el párrafo de docs/v2/04 que nombra parse-contract": el texto del párrafo no está en el input. Habría que redactarlo sin fuente.
9. "sdk por grupos": el significado no está definido.
10. `depends_on: task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige`: el input no indica si esa tarea está cerrada, y la rama y el orden de trabajo dependen de ello.

## DRY-RUN

- **Lecturas:** el archivo de la tarea; `docs/v2/drafts/auditoria-bricks-2026-12-24.md`; `docs/v2/04`; la configuración Polylith (bases, components, interfaces); y `git grep` de cada símbolo a borrar en `kimun/packages`, `python`, `scripts` y `tests`.
- **Cambios previstos:** crear la rama desde `main`; borrar los cuatro elementos con sus tests; corregir el párrafo de `docs/v2/04`; mover constructores de respuesta a `envelope` y dejar `out` solo con escritura; mover `sha256` y `utf8-bytes` a `host`; quitar de las interfaces las funciones de la lista 7, salvo las de contract; concentrar las llamadas a git en `git`.
- **Dependencias:** la tarea anterior debe estar cerrada, y la auditoría debe existir en la ruta indicada.
- **Validaciones futuras:** `clojure -M:poly check` (sin avisos 207), `bb lint`, `scripts/test_jvm.sh`, `bb test`, y `git grep` sin usos residuales. La evidencia de cierre pide `tests` y `commit`.

## FUTURO

- Que la tarea de SDK previa quede cerrada (la produce otro nodo).
- Que JP revise y haga el merge de `refactor/sin-codigo-muerto` a `main` (decisión humana).
- Que un ejecutor corra esta tarea una vez resueltas las ambigüedades.
- Que se registren los tests y el commit como evidencia de cierre.

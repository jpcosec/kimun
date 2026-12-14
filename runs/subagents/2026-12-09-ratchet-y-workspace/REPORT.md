# Trinquete de caras y lib, workspace en ops y presupuesto por cocientes (2026-12-09)

## Lint (commit 8d00876c y este)

- Una cara solo puede requerir `kimun.ops.*`, `kimun.face.*` y `kimun.kernel.base.err` (el
  vocabulario de errores). Los cruces del día quedaron en `pending-crossings`: 70 en 18 caras;
  tras este paso, 49 en 11. Una entrada que ya no se usa es una violación.
- `lib-deps` congela las aristas lib→lib. El ciclo real (medido con los requires, no con
  texto) es de 5 módulos: declare→pkg→rdf→session→declare y rdf→typing→declare. Antes reporté
  "12 de 15" con un regex que contaba menciones en docstrings: era falso.
- Verificado con namespaces de prueba: un require nuevo de cara a lib, una arista lib nueva y
  una arista congelada sin uso fallan.

## Workspace

`kimun.ops.workspace` recibe del residente toda la lógica de espacio de trabajo: firmas de
archivos (Merkle sobre `[mtime len]`), grafo de declaraciones, sesiones por clave, sync después
de un comando, recarga y sync tras `declare add`, caché de `declare read`, y `eval-in-session`.
`face/cli/resident.cljc` (715 → 383 líneas) queda con socket, despacho y sobres, y sin requires
de kernel/lib.

## Presupuesto

Con la máquina cargada (load 9.5, Chrome headless de otra sesión) todos los tiempos se duplican,
incluida la lectura en frío que no cambió: los presupuestos en segundos son frágiles.
`desk_budget.py` agrega cocientes dentro de la misma corrida: `edit_query/query_warm` ≤ 1.6
(medido 1.06 bajo carga) y `edit_read/resident_warm` ≤ 3.0 (1.6–2.5: `declare read` tras una
edición reconstruye su sobre entero; deuda abierta).

## Validación

`bb lint` limpio; `bb test face.cli.resident face.cli.declare face.cli.main face.cli.client ops.`:
93 tests, 877 asserts, 0 fallas.

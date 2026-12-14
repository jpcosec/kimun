## REFORMULACION

Encargo: producir `docs/v2/18-superficie-para-consumidores.md`, contrato estable de la superficie de kimun para 5 consumidores (deskops, pron, graph_ui, specIR, spec2viz), mapeando cada punto de entrada sldb inventariado a su equivalente kimun (CLI/HTTP/MCP/plugin/wrapper Python), con contrato de envelope y exit-codes, tipos de error, garantías de compatibilidad explícitas y no-garantías. Registrar el documento en la tabla de autoridad de `docs/v2/README.md` y actualizar la fila RS2 de `docs/v2/12-ecosistema-y-pendientes.md`. Resultado observable: 18 cubre los 5 consumidores con equivalentes o gaps explícitos, README lo registra y la fila 12 deja de decir "sin empezar". Repo: `kimun`. Límites: solo documentación; fuera wrapper Python, cambios de consumidores y "D-G". Es una TaskDoc ejecutable por un futuro ejecutor, no un paquete agregado.

## AMBIGUEDADES

1. "D-G" — "OUT: ... consumer code changes, D-G." No se define; obligaría a inventar qué decisiones o entregables excluye.
2. "preparacion.md" — "Read inventory + preparacion.md in runs/research/2026-11-15/reemplazo-sldb/." No figura en `references`; obligaría a inventar su existencia, ruta y contenido.
3. "the semantic table" — "Owner 2026-12-12 ratified semantic table". No se incluye ni referencia; obligaría a inventar la tabla ratificada.
4. "estability class (estable/alpha/ninguna)" — no hay criterios para asignar clase; obligaría a inventar la definición de cada clase.
5. "all 5 consumers' inventoried entry points" — el inventario no está en el input; obligaría a asumir sus entradas y conteos.
6. "bin/kimun include check" — no se especifica comando ni criterio de éxito; obligaría a inventar la invocación.
7. "deskops graph missing --root ." — no se indica qué debe faltar ni por qué valida este documento.
8. "12 RS2 row status note" / "authority table" — formato y columnas no definidos; obligaría a inventar la estructura de ambas tablas.
9. "Python-wrapper entry" frente a "OUT: Python wrapper implementation" — tensión sobre si el mapeo debe documentar el wrapper.

## DRY-RUN

Lecturas previstas: inventario en `runs/research/2026-11-15/reemplazo-sldb/`, `preparacion.md`, `docs/v2/README.md`, `docs/v2/12-...`, `docs/v2/18` (nuevo), y grep en `src` (`face/cli`, `face/http`, `face/mcp`, `ops/ingest`, `lib/pkg`, `packages/sldb/*`). Cambios: crear 18 con tablas por consumidor/operación/equivalente/clase; añadir fila en README; actualizar fila 12. Dependencias: inventario disponible, tabla semántica ratificada, código localizable. Validaciones futuras: include check, `deskops graph missing --root .`, spot-checks grep por tester.

## FUTURO

Un humano/owner debe definir "D-G", criterios de estabilidad y aprobar la tabla semántica. Otro nodo ejecutará el wrapper Python. El tester ejecuta las validaciones y confirma el cierre.

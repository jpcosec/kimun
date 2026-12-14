## REFORMULACION

**Propósito:** fijar el contrato estable de superficie de kimun (RS2) para quien hoy importa sldb en proceso, escrito contra el uso real inventariado y no contra la API de sldb.
**Resultado:** `docs/v2/18-superficie-para-consumidores.md` (nuevo) con tablas por consumidor —deskops, pron, graph_ui, specIR, spec2viz—, equivalente en kimun, clase de estabilidad (estable/alpha/ninguna), envelope y códigos de salida, y no-garantías; fila en la tabla de autoridad de `docs/v2/README.md`; nota de estado en la fila RS2 de `12-ecosistema-y-pendientes.md`.
**Repo:** `/home/jp/proyectos/kimun`.
**Límites:** fuera el envoltorio Python (tarea siguiente), cambios en consumidores y D-G. Es una tarea documental: su "ejecución" es redactar/verificar y las validaciones son comprobaciones, no código.

## AMBIGUEDADES

1. `status: draft` y "Done When: 18 exists … 12 RS2 row no longer says sin empezar" frente a `README`: "**contrato de superficie para consumidores (`RS2`, 2026-12-12)**" y `12`: "**Hecho el 2026-12-12:** el contrato está escrito". ¿Redactar o verificar? Obliga a inventar el estado real del entregable.
2. Validación "deskops graph missing --root ." cita un comando inexistente: el propio `18` dice "**no hay grupo `graph`** (`bin/kimun graph` → `cli/usage`, exit 6)". Obliga a inventar la comprobación efectiva.
3. "Read inventory + preparacion.md in runs/research/2026-11-15/reemplazo-sldb/" — ese inventario no está en el bundle. Obliga a inventar su contenido o a asumir que las citas de `18` bastan.
4. `references` incluye `7d4a098323b58859393d4223fa2c74aabef336ee`, no presente. Obliga a inventar qué fija ese commit.
5. "Every mapping cites code (file:line)" frente a un `18` que ya cita líneas: no hay paso que re-verifique cada cita contra `src/`. Obliga a decidir si se revalida o se acepta lo escrito.

## DRY-RUN

**Lecturas:** TaskDoc; `18`, `README`, `12`; inventario y `preparacion.md`; `src/kimun/face/cli/main.cljc`, `routes.cljc`, `mcp.cljc`, `ops/ingest.cljc`, `lib/pkg/resolver.cljc`.
**Cambios previstos:** crear/ajustar `18` (tablas §1–§4, envelope §5, no-garantías §7); añadir fila en `README`; actualizar fila RS2 en `12`.
**Dependencias:** `bin/kimun`, pod tree-sitter, existencia del inventario; comando de validación número 2 pendiente de corrección.
**Validaciones futuras:** `bin/kimun include check`; grep spot-checks del tester; sustituir la validación inválida por una comprobación real de citas.

## FUTURO

- Otro nodo implementa el envoltorio Python (§6) y consume este contrato.
- El dueño decide sobre los gaps marcados "ninguna".
- El tester ejecuta los spot-checks; el coordinador registra el commit.

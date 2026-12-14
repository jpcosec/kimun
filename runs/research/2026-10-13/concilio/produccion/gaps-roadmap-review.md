# Fe de Erratas: Revisión de Huecos y Roadmap de Producción

**Fecha:** 2026-10-13  
**Documento afectado:** `runs/research/2026-10-13/concilio/produccion/gaps-roadmap-review.md`  
**Autor:** Agente AGY  
**Propósito:** Rectificación documental y retiro de referencias inexactas o inexistentes.

---

## 1. Rectificación de Autoridad y Alcance

El contenido previo de este documento contenía propuestas analíticas, clasificaciones y términos inferidos que **no constituyen autoridad normativa**, no representan decisiones tomadas por el owner ni reflejan consenso del proyecto. La única autoridad documental vigente está definida en [`docs/v2/README.md`](file:///home/jp/proyectos/kimun/docs/v2/README.md) y los principios normativos de [`docs/v2/14-juego-del-lenguaje.md`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md).

---

## 2. Inventario de Referencias Inexactas o Inexistentes

En la versión anterior se citaron erróneamente rutas y conceptos que no existen en el repositorio:

1. **Documentos inexistentes en `docs/v2/`:**
   - `docs/v2/02-modelo-de-datos.md` (no existe en este repositorio; la autoridad de modelos de datos y núcleo reside en [`docs/v2/00-nucleo.md`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md) y [`docs/v2/14-juego-del-lenguaje.md`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md)).
   - `docs/v2/08-herramientas.md` (no existe en este repositorio; el herramental se describe en [`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md) y notas operacionales).

2. **Rutas de código fuente inexactas:**
   - Referencias a `kimun/core/*` (por ejemplo, `kimun.core.node`, `kimun/core/node.cljc`, `kimun/core/include.cljc`, `kimun/core/store_cache.cljc`, `kimun/core/revision.cljc`). Las rutas reales del codebase en `src/kimun/` no corresponden a esa estructura modular.

3. **Decisiones y formatos no aprobados:**
   - Mención de un supuesto `"format 5"` o cambios resueltos de formato de store como si fuesen decisiones tomadas o vigentes. En el repositorio el formato documentado es el formato 4 (`store.edn`), y cualquier cambio de formato o evolución del store depende de decisiones abiertas (como D0) y no está resuelto ni tipificado.

4. **Atribuciones de diseño e hitos:**
   - Términos como "definición operacional de producción", subdivisiones de fases arbitrarias y criterios DoR/DoD presentados como requerimientos del proyecto eran construcciones hipotéticas del agente y carecen de validez prescriptiva.

---

El informe anterior queda reemplazado por esta fe de erratas para preservar la veracidad e integridad del concilio.

# Postura AGY: Acuerdo Operativo de Cierre hacia Producción

**Fecha:** 2026-10-13  
**Autor:** Agente AGY  
**Ubicación:** [`runs/research/2026-10-13/concilio/produccion/postura-agy.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/postura-agy.md)  
**Insumos revisados:** [`spec-final-candidato.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/spec-final-candidato.md), [`roadmap-produccion.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/roadmap-produccion.md), [`control-calidad.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/control-calidad.md), [`cross-review-pi.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/cross-review-pi.md), [`producto-operacion-review.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/producto-operacion-review.md), [`spec-kernel-review.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/spec-kernel-review.md) y documentación autoritativa de `docs/v2/`.

---

## 1. Declaración de Principios y Metodología

1. **Autoridad documental estricta:** La jerarquía se rige por [`docs/v2/README.md`](file:///home/jp/proyectos/kimun/docs/v2/README.md). Ninguna síntesis de worker tiene valor prescriptivo ni puede crear decisiones del dueño por inferencia.
2. **Cero invención de rutas o contratos:** Toda cita remite a rutas reales del repositorio (namespaces bajo `src/kimun/{kernel,host,surface,cli}/` y documentos canónicos `docs/v2/00` a `14`).
3. **Distinción explícita:** Se catalogan taxativamente:
   - **[BACKLOG]**: Dependencias explícitas fijadas en [`docs/v2/12-ecosistema-y-pendientes.md §1`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L18).
   - **[OWNER GATE]**: Decisiones reservadas al dueño ([`drafts/preguntas-abiertas.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/preguntas-abiertas.md), [`drafts/capa-g-dudas.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/capa-g-dudas.md), alcance de GA).
   - **[PROPUESTA]**: Secuencia y criterios de ingeniería deducidos para viabilizar el trabajo.
   - **[EVIDENCIA]**: Verificación mediante pruebas o registros requeridos para cerrar tareas.

---

## 2. Resolución de los Cinco Puntos Específicos

### 2.1 Orden de M1 / P1
- **[BACKLOG]**: En [`12 §1`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L28), la tarea M1 dice textualmente: *«M1 depende de P1 (desacople de surface/docs.cljc) y K1 (identidad de nodos según D0)»*.
- **[PROPUESTA] (Desacople entre Especificación e Implementación):**
  - **Especificación (Spec 16):** Es puramente conceptual y formal (descriptor EDN, gramática de selectores, separación anclaje vs. generación de [`14 §18`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L450)). Puede redactarse de forma independiente **sin esperar a P1 ni a D0**.
  - **Implementación (`M1-impl` en código):** Requiere respetar la dependencia explícita: **P1 debe implementarse antes de `M1-impl`** para que la lógica de modelos no se siga acoplando al resolver monolítico de [`src/kimun/surface/docs.cljc`](file:///home/jp/proyectos/kimun/src/kimun/surface/docs.cljc). K1 es prerrequisito adicional para la persistencia definitiva de instancias.
- **Conclusión de acuerdo:** *Diseño de Spec 16 en paralelo/inmediato; refactor P1 previo al código de M1.*

### 2.2 Relación K8 / K2a
- **[BACKLOG]**: En [`12 §1`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L28), K8 indica *«Alinear con K2a»* y K2a indica *«depende de alinear con K8»*.
- **[PROPUESTA] (Coordinación de Formato de Rutas):**
  - K8 resuelve la ambigüedad de colisiones por stem ([`docs/v2/13-include.md §1`](file:///home/jp/proyectos/kimun/docs/v2/13-include.md)) introduciendo nombres cualificados por ruta relativa y alias no ambiguos.
  - K2a necesita saber cuál es la clave canónica de ruta para organizar el árbol Merkle de lo trackeado (`source-path -> source-sha -> parse-digest`).
  - No hay ciclo bloqueante si se formaliza primero la especificación de nombres de K8 como entrada de diseño de K2a.
- **Conclusión de acuerdo:** *Especificar contrato de nombres cualificados (K8) como paso previo a codificar la estructura de entradas del árbol Merkle en K2a.*

### 2.3 Relación S1 / K3 (y el rol de K6)
- **[BACKLOG]**: En [`12 §1`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L30), K3 (documentos genéricos) y S1 (divergencias Markdown) no tienen dependencias cruzadas entre sí.
- **[PROPUESTA] (Desacople técnico y precedencia de K6):**
  - K3 requiere la noción de perfil genérico (proveniente del diseño de M1/Spec 16), pero es agnóstico del parser: puede parsear mediante el parser nativo ([`src/kimun/surface/markdown/ast.cljc`](file:///home/jp/proyectos/kimun/src/kimun/surface/markdown/ast.cljc)) o mediante tree-sitter pod ([`src/kimun/host/treesitter.cljc`](file:///home/jp/proyectos/kimun/src/kimun/host/treesitter.cljc)). Por tanto, **K3 no depende de S1**.
  - Respecto a S1: conmutar el parser predeterminado de `native` a `treesitter` exige previamente tener implementado el digest compuesto del contrato de parse (**K6**), para evitar invalidaciones espurias o diagnósticos erróneos de drift ([`cross-review-pi.md §B`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/cross-review-pi.md)).
- **Conclusión de acuerdo:** *K3 desacoplado de S1. K6 es prerrequisito técnico recomendado antes de activar tree-sitter como default en S1.*

### 2.4 Política de Transición: Rebuild vs. Upgrade
- **[CONTRATO VIGENTE]**: [`docs/v2/10-escala.md §11`](file:///home/jp/proyectos/kimun/docs/v2/10-escala.md) establece que el formato 4 se obtiene mediante `include build --rebuild`, y que `stores upgrade` no convierte 3→4 en sitio. La decisión 18 ([`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md)) ampara que los stores no desplegados de kimun pueden regenerarse desde fuentes.
- **[OWNER GATE]**: Los documentos **no** contienen una decisión sobre si el futuro formato de store (post-D0/K2a) tendrá migrador en sitio (`upgrade`) o si exigirá rebuild obligatorio para usuarios externos. No se puede asumir ni decretar una opción como hecho consumado.
- **[PROPUESTA] (Doble carril operativo):**
  - *Fase de desarrollo / concilio:* Se opera bajo **rebuild reproducible** desde fuentes (`bin/kimun include build --rebuild`), que garantiza estado limpio y no acumula deuda de migración prematura mientras los únicos datos sean locales/desk.
  - *Definición para Producción GA:* El dueño debe fijar mediante ADR en `05` si kimun garantiza migración in-place (`stores upgrade`) entre revisiones de producción y cuál es la política de retención ante corrupción o cambios de layout.

### 2.5 Alcance de Primer Release Local frente a la Capa G
- **[CONTRATO VIGENTE]**: [`docs/v2/00-nucleo.md`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md) define a kimun como organizador de conocimiento formalizado en proposiciones `(R A B)` con trazabilidad a fuentes. Sin embargo, la decisión 43 ([`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md)) y [`docs/v2/12-ecosistema-y-pendientes.md §1`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L32) desacoplan la capa de datos/documentos de la capa de grafo (`kimun.graph.*`).
- **[OWNER GATE]**: Decidir si el hito comercial/operativo "Producción / v2.0" requiere obligatoriamente la Capa G o si se admite un esquema de dos entregables consecutivos.
- **[PROPUESTA] (Secuencia por Etapas de Madurez):**
  1. **Release Local Base (S/M):** Enfocado en la capa de datos y documentos robusta: Store estable Merkle por ruta (K2a), CLI/HTTP con envelope seguro ([`producto-operacion-review.md §1–§2`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/producto-operacion-review.md)), modelos Spec 16, persistencia atómica con before-image (F25/C1) y distribución local reproducible.
  2. **Release Kimun Completo (S/M/G):** Integración formal de la capa G (G1, G2, licencias K7) una vez resuelta **D-G** y formalizada la semántica de mundos y verdad/soporte.
- **Conclusión de acuerdo:** *Adoptar la separación en dos releases como propuesta de trabajo sujeta a confirmación final del dueño.*

---

## 3. Integración de Hallazgos Técnicos de Pi y Claude

La postura de AGY valida e incorpora las precisiones de los otros análisis de concilio:

1. **Precisiones de Kernel y Store (Pi):**
   - **Árboles en CAS vs. Caché:** Reconocer que en formato 4, solo los documentos con ancla externa y sin `:inline` van a `<store>/cache/`; los documentos sin archivo y los `:inline` retienen su árbol en el CAS ([`cross-review-pi.md §A.1`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/cross-review-pi.md)).
   - **Anclas externas `orphan` (F2):** Registrar como gap concreto que `kernel/anchor.cljc` exige posición para todo nodo `:sign` no `:span`, mientras que `surface/docs.cljc` omite colocar `:sign/:external`, generando orfandad artificial ([`cross-review-pi.md §C.8`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/cross-review-pi.md)).
   - **Impacto de K2a/K2b en adaptadores de host:** Incluir explícitamente la adaptación de `LazyMaps` ([`src/kimun/kernel/ports.cljc`](file:///home/jp/proyectos/kimun/src/kimun/kernel/ports.cljc), [`src/kimun/host/lazy.cljc`](file:///home/jp/proyectos/kimun/src/kimun/host/lazy.cljc)) y `ObjectCache` ([`src/kimun/host/fs_store.cljc`](file:///home/jp/proyectos/kimun/src/kimun/host/fs_store.cljc)) ante el cambio de mmaps por ruta.
2. **Precisiones de Superficie y Operación (Claude):**
   - **Envelope Versionado:** Incorporar `:schema-version` en la salida de comandos para proteger a los consumidores CLI/HTTP de roturas de contrato ([`producto-operacion-review.md §1`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/producto-operacion-review.md)).
   - **Seguridad HTTP:** Reconocer lo ya implementado (bind loopback, bearer token en tiempo constante, OPTIONS exento, serialización interna de escrituras en [`src/kimun/surface/http.cljc`](file:///home/jp/proyectos/kimun/src/kimun/surface/http.cljc)) y acotar lo faltante a límites de cuerpo, timeouts y rechazo estricto de binds abiertos sin token.
   - **Toolchain explícito:** Declarar formalmente en documentación que el bundle requiere runtime Python 3 para adapters ([`docs/v2/11-adaptadores.md`](file:///home/jp/proyectos/kimun/docs/v2/11-adaptadores.md)) y toolchain Rust/Cargo para quien compile el pod de tree-sitter.

---

## 4. Criterios Verificables de Cierre (Definition of Done)

Para evitar cierres meramente documentales, toda tarea hacia producción debe satisfacer:

1. **Evidencia estricta en repositorio:** Conforme a [`AGENTS.md`](file:///home/jp/proyectos/kimun/AGENTS.md), ninguna tarea se da por cerrada sin el log de ejecución pasando en `runs/subagents/<run>/validation.log` respaldado por un commit con trailer `Co-Authored-By`.
2. **Gates de Integridad:**
   - `bb lint`: cero ciclos y docstrings completos.
   - `bb test`: suite de pruebas unitarias y de integración en verde.
   - `bb oracle`: verificación canónica independiente en Python en verde.
3. **Cierre de Fallas de Superficie (F25 / C1):**
   - Prueba unitaria con inyección de error de I/O que verifique que el filesystem y el store no quedan en estado inconsistente o con commits fantasmas ([`src/kimun/cli/commands/fields.cljc`](file:///home/jp/proyectos/kimun/src/kimun/cli/commands/fields.cljc) y [`src/kimun/cli/commands/docs.cljc`](file:///home/jp/proyectos/kimun/src/kimun/cli/commands/docs.cljc)).
4. **Hermeticidad de Release:**
   - `release.edn` con SHA-256 congelados para los pods empaquetados y verificación de build reproducible en CI sin descargas no fijadas.

---

## 5. Propuesta de Acuerdo Compacto para Cierre del Concilio

Se propone elevar al concilio y al dueño el siguiente consenso estructurado:

```
ACUERDO COMPACTO DEL CONCILIO DE PRODUCCIÓN:

1. GATES DEL DUEÑO (PAUSAS OBLIGATORIAS):
   - Gate D0: Definir modelo de identidad (lugar vs. hash vs. híbrido) antes de K1/K2b.
   - Gate D-G: Definir verdad/soporte y representación contextual antes de G1.
   - Gate PROD-0: Confirmar si GA abarca dos entregables (S/M local primero, G después).

2. TRABAJO INMEDIATO DESBLOQUEADO (EJECUCIÓN SIN ESPERAR D0 NI D-G):
   - Redacción formal de Spec 16 (Modelos M1).
   - Especificación y codificación de K8 (nombres cualificados en include).
   - Implementación de F25/C1 (atomicidad transaccional y before-image en CLI).
   - Refactor P1 (desacople de surface/docs.cljc y reglas de import rings).
   - Digest compuesto de parse K6 (previo a conmutar el default de S1).

3. POLÍTICA DE DATOS:
   - Mantener reconstrucción limpia vía `include build --rebuild` durante desarrollo.
   - Tratar la migración formal entre formatos como definición pendiente para GA.

4. DISCIPLINA DE REPORTE:
   - Citar siempre rutas reales bajo src/kimun/ y docs/v2/.
   - Registrar evidencia comprobable en runs/subagents/ antes de reclamar progreso.
```

# Nota de Conciliación: Acuerdo Pi – AGY hacia Producción

**Fecha:** 2026-10-13  
**Autor:** Agente AGY  
**Ubicación:** [`runs/research/2026-10-13/concilio/produccion/reconciliacion-agy.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/reconciliacion-agy.md)  
**Insumos contrastados:** [`postura-pi.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/postura-pi.md) y [`postura-agy.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/postura-agy.md).

---

## 1. Consenso Real

La comparación entre `postura-pi.md` y `postura-agy.md` revela una convergencia total en el diagnóstico técnico y la arquitectura de ejecución:

1. **M1 / P1 (Desacople Spec vs. Código):** Ambas posturas acuerdan que el diseño formal de Spec 16 (M1 spec) no tiene dependencias y debe redactarse ya; mientras que la implementación en código (`M1-impl`) debe ejecutarse necesariamente después de P1 (partición de [`src/kimun/surface/docs.cljc`](file:///home/jp/proyectos/kimun/src/kimun/surface/docs.cljc)) y K1 (post-D0).
2. **K8 / K2a (Nombres como Insumo de Formato):** Ambas posturas descartan un bloqueo cíclico de código; coinciden en que la definición de nombres por ruta relativa y alias (K8) es un insumo de diseño que debe cerrarse antes de congelar e implementar la estructura del árbol Merkle en K2a.
3. **S1 / K3 y K6 (Desacople de Parsers):** Ambas posturas confirman que K3 (documentos genéricos) no depende de S1 (divergencias Markdown), sino del perfil genérico (Spec 16) y del digest contractual de caché (K6). Asimismo, ambas coinciden en que K6 debe anteceder a cualquier cambio de predeterminado en S1 (`KIMUN_PARSER=treesitter`).
4. **Rebuild vs. Upgrade (Pragmatismo Transicional):** Ambas posturas sostienen que durante el desarrollo actual y la transición de formatos rige el `rebuild` reproducible desde fuentes (`bin/kimun include build --rebuild`, amparado por decisión 18 en [`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md)). Ambas rechazan decretar "upgrade obligatorio" o "solo rebuild" como política definitiva para GA, reconociéndolo como un **Owner Gate**.
5. **Alcance de Primer Release (Fase S/M local):** Ambas posturas recomiendan al dueño estructurar la salida a producción en dos etapas: un primer corte enfocado en la base local (S/M: kernel, store, CLI/HTTP, atomicidad F25/C1) y un segundo release para el razonamiento contextual formal (G1, G2, K7), sujeto a la decisión de alcance GA del dueño (**PROD-0**).
6. **Inviolabilidad de Gates del Dueño:** Ambas posturas respetan que D0 (identidad de nodos), D-G (semántica de verdad/soporte de G) y PROD-0 (alcance de GA) son decisiones reservadas al dueño y no pueden asumirse como resueltas.

---

## 2. Errores Factuales a Corregir: Cita Exacta de `12 §1`

Para evitar que recomendaciones de secuencia sean leídas erróneamente como dependencias normativas fijadas en el backlog, se corrige y ratifica la cita textual estricta de la tabla de [`docs/v2/12-ecosistema-y-pendientes.md §1`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L18):

| Tarea en `12 §1` | Cita Textual de Dependencias en Backlog | Clasificación Rigurosa |
|---|---|---|
| **M1** | `— (spec); implementación ← P1, K1` | Contrato: spec libre; código dependiente de P1 y K1 |
| **K8** | `—; alinear con K2a` | Backlog no tiene arista `K8 → K2a`; es coordinación de diseño |
| **K2a** | `alinear con K8` | Backlog no exige K8 como prerequisito rígido; es alineación |
| **K3** | `—` | Backlog no tiene dependencias para K3 (no depende de S1 ni K2a) |
| **S1** | `—` | Backlog no tiene dependencias para S1 |
| **K6** | `—` | Backlog no tiene dependencias para K6 |
| **P1** | `—; archivos disjuntos salvo kimun.surface.docs: coordinar` | Backlog no fija dependencias para P1 |
| **C1** | `—; más F25` | F25 no figura como tarea separada en la tabla, sino como nota al pie de C1 |

> [!IMPORTANT]
> Las relaciones `K6 → S1-default`, `K8 (diseño) → K2a`, `M1-spec (perfil) → K3` y `F25 como tarea separada` son **propuestas de ingeniería analítica compartidas**, no aristas graficadas en el texto de `12 §1`.

---

## 3. Matices y Desacuerdos Menores

No existen desacuerdos de fondo. Los únicos matices radican en el énfasis de entregables:
1. **Puertos y Adaptadores de Host (Aporte de Pi):** Pi subraya con acierto que K2a/K2b impacta directamente en `LazyMaps` ([`src/kimun/kernel/ports.cljc`](file:///home/jp/proyectos/kimun/src/kimun/kernel/ports.cljc), [`src/kimun/host/lazy.cljc`](file:///home/jp/proyectos/kimun/src/kimun/host/lazy.cljc)), `ObjectCache` ([`src/kimun/host/fs_store.cljc`](file:///home/jp/proyectos/kimun/src/kimun/host/fs_store.cljc)) y `commit-tx!`. AGY acepta e incorpora estos componentes como parte explícita de la tarea de store base K2a.
2. **Gates Operativos de Superficie (Aporte de Claude/AGY):** Se ratifica la necesidad de incorporar los gates de `producto-operacion-review.md §9` (envelope con `:schema-version`, prueba de fallo inyectado F25, límites en HTTP y toolchain explícito). Pi consulta si `:schema-version` puede añadirse de inmediato: se conviene que puede introducirse ya como campo opcional/progresivo sin esperar a M1.

---

## 4. Recomendación de Secuencia Compartida

Sin alterar el principio de que "no hay prioridades de producto" (`12 §1`), se propone ejecutar el trabajo en la siguiente secuencia lógica:

```mermaid
flowchart TD
    subgraph Fase0["0. Gates del Dueño (Pausas)"]
        D0["Gate D0: Identidad"]
        DG["Gate D-G: Semántica G"]
        P0["Gate PROD-0: Alcance GA"]
    end

    subgraph FaseA["A. Contratos y Desacople (En paralelo hoy)"]
        M1S["M1 Spec: 16-modelos-como-subgrafos.md"]
        K8S["K8: Especificación de nombres cualificados y alias"]
        P1["P1: Partición de surface/docs.cljc + Regla de anillos"]
        K6["K6: Digest compuesto en host/store_cache.cljc"]
        F25["F25/C1: Atomicidad CLI con test de fallo inyectado"]
        DOC1["DOC1: Actualización de autoridad y referencias"]
        T01["T01: Manifiesto C01–C28 Wittgenstein"]
    end

    subgraph FaseB["B. Store Base Merkle"]
        K2a["K2a: Merkle por ruta + Adaptación LazyMaps/ObjectCache"]
    end

    subgraph FaseC["C. Identidad y Reducción (Post-D0)"]
        K1["K1: IDs por lugar y nuevo oráculo"]
        K2b["K2b: Retiro de mmaps e índices redundantes"]
        S2["S2: Anchors por rango CST y normalización"]
    end

    subgraph FaseD["D. Motor de Modelos"]
        M1I["M1-impl: Selector EDN y clases inmutables"]
        K3["K3: Ingesta genérica (perfil Spec 16 + digest K6)"]
        M2["M2: Regeneración de desk include"]
    end

    subgraph FaseE["E. Grafo Contextual (Post-D-G)"]
        G1["G1: Capa G reescrita contextual con why"]
        K7["K7: Licencias de ruteo cross-context"]
        G2["G2: Consultas Datalog"]
    end

    K8S --> K2a
    P1 --> M1I
    D0 --> K1
    K1 --> K2b
    K2a --> K2b
    K1 --> M1I
    M1S --> M1I
    M1S --> K3
    K6 --> K3
    DG --> G1
    D0 --> G1
    M1I --> G1
    T01 --> G1
    G1 --> K7
    G1 --> G2
```

---

## 5. Texto de Acuerdo Compartido Propuesto

Se eleva para adopción definitiva del concilio la siguiente declaración unificada:

```
ACUERDO COMPARTIDO DEL CONCILIO PI - AGY (2026-10-13):

1. GATES DEL DUEÑO:
   - D0, D-G y PROD-0 son decisiones exclusivas del dueño y no se presumen resueltas.
   - El trabajo de código dependiente (K1, K2b, S2, G1, K7, G2, G3) permanece pausado
     hasta que las decisiones se registren formalmente en docs/v2/05-estado.md.

2. TRABAJO INMEDIATO DESBLOQUEADO (FASE A):
   - Redacción formal inmediata de la especificación de modelos (Spec 16 / M1 spec).
   - Especificación del contrato de nombres cualificados y alias (K8).
   - Refactor de desacople P1 (partición de surface/docs.cljc y anillo kimun.graph.*).
   - Digest contractual compuesto de parse K6 en host/store_cache.cljc.
   - Implementación de atomicidad CLI F25/C1 con pruebas de fallo de I/O inyectado.
   - Saneamiento documental DOC1 y manifiesto Wittgenstein T01.

3. POLÍTICA DE DATOS Y TRANSICIÓN:
   - Durante la fase de desarrollo, la transición entre cambios de formato se realiza
     mediante reconstrucción limpia desde fuentes (`bin/kimun include build --rebuild`).
   - La política de migración formal para GA (upgrade in-place vs. rebuild con backup)
     queda tipificada como decisión abierta para la especificación del nuevo formato.

4. ALCANCE Y RELEASES:
   - Se propone al dueño formalizar dos etapas de release:
     (a) Release Local Base (S/M): store Merkle, modelos Spec 16, CLI/HTTP seguro y gates de CI.
     (b) Release Kimun Completo (S/M/G): capa de grafo contextual integrada tras resolver D-G.

5. VERIFICACIÓN Y EVIDENCIA:
   - Ninguna tarea se da por cerrada sin log verificable en runs/subagents/<run>/validation.log,
     suite `bb test` y `bb oracle` en verde, y commit con trailer conforme a AGENTS.md.
```

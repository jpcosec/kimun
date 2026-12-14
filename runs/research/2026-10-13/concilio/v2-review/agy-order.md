# Revisión de Arquitectura y Orden de Trabajo de docs/v2 — kimun

**Autor:** Antigravity (agy)  
**Fecha:** 2026-10-13  
**Modalidad:** Solo lectura (sin tests/suites, sin comandos pesados, sin cambios de producto).  
**Fuentes analizadas:**  
- Tabla de autoridad y lectura: [`docs/v2/README.md`](file:///home/jp/proyectos/kimun/docs/v2/README.md)
- Núcleo normativo: [`docs/v2/00-nucleo.md`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md)
- Orden filosófico y sustrato: [`docs/v2/01-orden-filosofico.md`](file:///home/jp/proyectos/kimun/docs/v2/01-orden-filosofico.md), [`docs/v2/02-sustrato-computacional.md`](file:///home/jp/proyectos/kimun/docs/v2/02-sustrato-computacional.md)
- Superficies y escala: [`docs/v2/04-superficie-markdown.md`](file:///home/jp/proyectos/kimun/docs/v2/04-superficie-markdown.md), [`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md), [`docs/v2/06-superficies-y-cli.md`](file:///home/jp/proyectos/kimun/docs/v2/06-superficies-y-cli.md), [`docs/v2/07-modelos-como-nodos.md`](file:///home/jp/proyectos/kimun/docs/v2/07-modelos-como-nodos.md), [`docs/v2/10-escala.md`](file:///home/jp/proyectos/kimun/docs/v2/10-escala.md), [`docs/v2/11-adaptadores.md`](file:///home/jp/proyectos/kimun/docs/v2/11-adaptadores.md), [`docs/v2/13-include.md`](file:///home/jp/proyectos/kimun/docs/v2/13-include.md)
- Dirección vigente y backlog: [`docs/v2/14-juego-del-lenguaje.md`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md), [`docs/v2/12-ecosistema-y-pendientes.md`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md)
- Bitácora y borradores de diseño: [`docs/v2/drafts/sesion-2026-10-08-09.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/sesion-2026-10-08-09.md), [`docs/v2/drafts/preguntas-abiertas.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/preguntas-abiertas.md), [`docs/v2/drafts/fuentes-identidad.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/fuentes-identidad.md), [`docs/v2/drafts/capa-g-dudas.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/capa-g-dudas.md)
- Insumos de revisión externa: [`docs/reviews/wittgenstein-superset/`](file:///home/jp/proyectos/kimun/docs/reviews/wittgenstein-superset/README.md) (propuestas P1–P5, hallazgos F01–F26, respuesta de Claude)
- Código relevante: `src/kimun/kernel/*`, `src/kimun/surface/*`, `src/kimun/host/*`, `src/kimun/cli/*`.

---

## 1. Objetivo arquitectónico de kimun v2

Kimun define su identidad en [`docs/v2/00-nucleo.md`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md) y [`docs/v2/14-juego-del-lenguaje.md`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md):
> **Kimun es un motor AST-first para tratar texto, código y otros artefactos estructurados como conocimiento, donde el conocimiento consiste en proposiciones `(R A B)` contextualmente justificadas.**

El giro copernicano acordado en la sesión de diseño del 2026-10-08/09 abandona la concepción de kimun como un "almacén content-addressed que guarda todo el texto duplicado" y lo divide en **tres capas con reglas disjuntas** ([`14 §19`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L446-L464)):
1. **Caché (recomputable y borrable):** Árboles sintácticos, posiciones, bloques del CST, campos extraídos e índices derivados (Datalog, vectores). Se recalcula a demanda desde `archivo + clase/parser` y se verifica contra el hash raíz.
2. **Store estable (base del producto):** No guarda contenido. Almacena anchors y huellas del ambiente para detectar mutaciones y reconciliar cuando la KB queda desactualizada respecto al entorno físico. Su tamaño debe ser significativamente menor que el corpus indexado.
3. **Grafo (paquete aparte sobre la base, `kimun.graph.*`):** Clases, modelos (separando lectura/anclaje de escritura/generación), contextos $W_i$, hechos `(R A B)` y su evaluación lógica y semántica.

---

## 2. Decisiones bloqueantes del owner (D0 y D-G)

El backlog prohíbe taxativamente implementar código que dependa de decisiones abiertas reservadas exclusivamente al dueño ([`AGENTS.md`](file:///home/jp/proyectos/kimun/AGENTS.md), [`docs/v2/drafts/preguntas-abiertas.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/preguntas-abiertas.md)).

```mermaid
flowchart TD
    D0["D0 (Owner): ¿Identidad = Lugar?<br/>(Estructural para S, Semántico para M/G)"]
    DG["D-G (Owner): ¿Ejes en Capa G?<br/>(Sentido vs Verdad/Soporte)"]
    
    D0 --> K1["K1: Kernel IDs por lugar<br/>Hash = Verificación"]
    D0 --> K2b["K2b: Retiro de trie mmap por IDs<br/>y 3 aristas redundantes"]
    D0 --> S2["S2: Parser M fase 3<br/>Anclas CST por IDs de nodo"]
    D0 --> G1["G1: Rediseño Capa G"]
    
    DG --> G1
    G1 --> G2["G2: Motor Datalog"]
    G1 --> G3["G3: Embeddings multilingües"]
    G1 --> K7["K7: Licencia de inferencia contextual"]
```

### 2.1 Decisión D0: Identidad vs Hash
- **Cuestión:** ¿Se adopta para todo el kernel el principio "la identidad es el lugar en el espacio estructural (S) o semántico/contextual (M/G); el hash solo detecta mutaciones"? ([`14 §21`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L489-L521), [`00 §3.3`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md#L37-L38), decisión 46 de [`05`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L123)).
- **Opciones en pugna:**
  - *(a) IDs taxonómicos puros:* Eliminar el CAS como identidad de todo objeto.
  - *(b) P2 de Codex ([`fuentes-identidad.md §5`](file:///home/jp/proyectos/kimun/docs/v2/drafts/fuentes-identidad.md#L45)):* Conservar el CAS para deduplicación por digest de blobs y contenido atómico, agregando una capa de ocurrencias estructurales S y símbolos/hechos contextuales M/G con IDs propios.
- **Qué bloquea D0:** Bloquea **K1**, **K2b**, **S2** y **G1**. Todo trabajo de kernel que intente tocar cómo se direccionan nodos o cómo se propaga la sucesión (`replace-op`, ver hallazgo F07 de Codex) está paralizado hasta la respuesta a D0.

### 2.2 Decisión D-G: Ejes de Verdad, Soporte y Sentido en G
- **Cuestión:** Cómo formalizar la justificación de hechos en la capa G ([`drafts/capa-g-dudas.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/capa-g-dudas.md), [`00 §4.2`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md#L43-L44)).
- **Opciones en pugna:**
  - *(a) Literal del owner:* Sentido (`sinnvoll`, `sinnlos`, `unsinnig`) $\times$ Verdad (`anclado` o `derivado`). No existe la categoría "propuesto"; kimun es formalización y anclaje estricto desde sources (tipo Lean).
  - *(b) P4 de Codex / Matiz 1 de Claude ([`respuesta-claude.md:42-53`](file:///home/jp/proyectos/kimun/docs/reviews/wittgenstein-superset/respuesta-claude.md#L42-L53)):* `anclado / derivado` expresa el eje de *soporte/justificación epistémica*, mientras se conserva un valor operacional de verdad (`TRUE / FALSE / UNKNOWN`), necesario para el falso explícito y el razonamiento deductivo sin fuente directa.
- **Qué bloquea D-G:** Bloquea **G1** (reescritura del Spec 15 archivado) y todo lo que cuelga de él (**G2**, **G3**, **K7**).

---

## 3. Mapa de dependencias concreto y secuencia de trabajo

Integrando las tareas de [`docs/v2/12-ecosistema-y-pendientes.md §1`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L19-L43), las propuestas de inclusión de Wittgenstein (`proposals/05-roadmap-and-gates.md`) y los hallazgos analíticos de la revisión conciliar (`agy-pendientes.md`), la secuencia de trabajo viable se estructura en **6 fases estrictas**:

```mermaid
flowchart TD
    subgraph Fase0 ["Fase 0: Decisiones del Owner"]
        D0["D0: Identidad"]
        DG["D-G: Verdad/Sentido"]
    end

    subgraph Fase1 ["Fase 1: Contratos, Blindaje CLI y Nombres"]
        T01["T01: Manifest Wittgenstein C01-C28"]
        DOC1["DOC1: Reconciliación editorial (14, 01, 05, 06)"]
        K8["K8: Nombres cualificados por ruta"]
        K6["K6: Digest de contrato parse/selector"]
        F25["F25/C1: Atomicidad CLI y before-image en FS"]
        S1_diff["S1: Cerrar 3% fuzz CST en Markdown"]
    end

    subgraph Fase2 ["Fase 2: Desacople Estructural"]
        SPLIT["Partición de kimun.surface.docs<br/>(base resolver vs typed docs)"]
        P1["P1: kimun.graph.* paquete aparte<br/>+ anillo en bb lint"]
        M1_spec["M1 (Spec 16): Anclaje vs Generación,<br/>perfiles y herencia"]
    end

    subgraph Fase3 ["Fase 3: Kernel e Identidad (Post-D0)"]
        K1["K1: IDs por lugar y hash de verificación"]
        K2["K2: Store Estable Integrado<br/>(Merkle por ruta + sin mmap IDs ni 3 aristas)"]
        S1_act["S1: Activar KIMUN_PARSER=treesitter default"]
        S2["S2: Anclas CST por IDs de nodo"]
    end

    subgraph Fase4 ["Fase 4: Modelos y Documentos Gobernados"]
        M1_impl["M1: Motor de modelos y herencia Clojure"]
        K3["K3: Ingesta sin modelo bajo perfil genérico"]
        M2["M2: Regenerar modelos del desk (.kimun/)"]
        K4_K5["K4/K5: Packfiles 4KB y GC de inalcanzables"]
    end

    subgraph Fase5 ["Fase 5: Capa G (Post-DG)"]
        G1["G1: Spec e implementación Capa G<br/>(Wi, matrices booleanas, justificación)"]
        K7["K7: Licencia de inferencia contextual"]
        G2["G2: Evaluador Datalog in-process"]
        G3["G3: Embeddings sobre anchors"]
    end

    subgraph Fase6 ["Fase 6: Ecosistema y Publicación"]
        C2["C2: Cliente Python y HTTP"]
        T14["T14: Release reproducible (sha256 pods, v2.0.0-alpha.1)"]
    end

    %% Enlaces entre fases
    Fase0 -.-> Fase3
    Fase0 -.-> Fase5
    
    K8 --> K2
    K6 --> S1_act
    F25 --> K2
    S1_diff --> S1_act
    
    SPLIT --> P1
    P1 --> M1_spec
    M1_spec --> M1_impl
    
    K1 --> K2
    K1 --> S2
    S1_act --> S2
    
    K2 --> M1_impl
    M1_impl --> K3
    M1_impl --> M2
    K2 --> K4_K5
    
    D0 --> G1
    DG --> G1
    T01 --> G1
    M1_impl --> G1
    G1 --> K7
    G1 --> G2
    G1 --> G3
    K2 --> G3
    
    P1 --> C2
    K2 --> C2
    C2 --> T14
```

### Detalle de la secuencia por dependencias

1. **Fase 1 — Contratos, blindaje CLI y normalización (Paralelo hoy, cero riesgo de kernel):**
   - **T01:** Manifest formal C01–C28 con fixture y política `required/deferred/excluded`.
   - **DOC1:** Reconciliación textual completa de contradicciones entre `01`, `05`, `06` y `14`.
   - **K8:** Implementar nombres cualificados por ruta (`a/README.md` y `b/README.md` no colisionan; el stem pasa a ser alias).
   - **K6:** Implementar digest de contrato de parse/selector (`grammar + profile + normalization + selector + class`). Base para evitar falsos reportes de desactualización.
   - **F25 (desacoplado de C1):** Blindar la CLI de mutaciones (`fields set`, `docs update-typed`): verificar before-image en filesystem, preparar staging temporal, commit en store y rename atómico en disco.
   - **S1 (análisis):** Cerrar el ~3 % de divergencia del CST en Markdown libre en `cst-ast.cljc`.

2. **Fase 2 — Desacople arquitectónico previo a cambios de formato:**
   - **Partición de `kimun.surface.docs`:** Extraer las funciones de caché y resolución de archivos (`doc-tree`, `source-of`, `cached-tree?`) hacia un módulo de sustrato base; reservar la extracción/renderizado de modelos para el grafo.
   - **P1:** Crear el namespace `kimun.graph.*` (modelos, aristas semánticas, capa G) e imponer la regla de anillo en `scripts/check_rings.clj` (`bb lint`).
   - **M1 (Spec):** Redactar Spec 16 definiendo formalmente los modelos de anclaje (lectura), modelos de generación (escritura), sintaxis EDN y jerarquía `derive`/`isa?`.

3. **Fase 3 — Kernel e Identidad (Requiere decisión D0 del Owner):**
   - **K1:** Reestructuración de IDs del kernel: IDs estructurales para S, IDs contextuales para M/G, hash como verificador de mutación. Resolución explícita del borrado estructural y acotamiento de sucesión (elimina efecto colateral de F07). Especialización de resolución para anclas `:external` (resuelve F2).
   - **K2 (Unificación K2a + K2b):** Store estable con Merkle por ruta sobre lo trackeado (apoyado en K8); plan del build fuera del CAS (a caché o suprimido); retiro definitivo del trie mmap por IDs internos y de las 3 aristas redundantes por documento.
   - **S1 (Conmutación):** Activar `KIMUN_PARSER=treesitter` como default (blindado por K6).
   - **S2:** Anclas CST por rangos de bytes e IDs de nodo tree-sitter (habilitado por K1 y S1).

4. **Fase 4 — Modelos gobernados y regeneración del Desk:**
   - **M1 (Implementación):** Motor de modelos sobre tree-sitter.
   - **K3:** Documentos sin modelo registrados con el perfil genérico tree-sitter.
   - **M2:** Regeneración de los modelos del desk (`desk/models/*.edn`) y repoblación de `kimun.include.edn`. `bb desk` vuelve a operar con dogfooding activo.
   - **K4 / K5:** Packfiles de 4 KB y recolección de basura (GC) de objetos inalcanzables.

5. **Fase 5 — Capa G (Requiere decisiones D0 y D-G del Owner):**
   - **G1:** Rediseño e implementación del spec de la capa G: hechos `(R A B) @ W_i`, sentido y verdad/soporte, matrices booleanas por contexto.
   - **K7:** Licencia de inferencia y ruteo entre contextos (separada del alcance de búsqueda física).
   - **G2:** Motor de consulta Datalog in-process (evaluador semi-naive en Clojure).
   - **G3:** Embeddings multilingües sobre anchors.

6. **Fase 6 — Ecosistema y Publicación:**
   - **C2:** Cliente Python y endpoints HTTP de `graph_ui`.
   - **T14:** Pipeline de release verificado: fijación de sha256 para pods en `release.edn`, tag git `v2.0.0-alpha.1` y verificación de distribución.

---

## 4. Contradicciones detectadas entre documentos normativos, backlog y código

| # | Documento A | Documento B / Código | Conflicto / Contradicción | Impacto |
|---|---|---|---|---|
| **C1** | [`01 §4.1:68`](file:///home/jp/proyectos/kimun/docs/v2/01-orden-filosofico.md#L68) (Autoridad 1)<br/>«El pool es la fuente de verdad. Ningún formato externo es autoridad.» | [`14 §2:71-85`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L71) (Autoridad 2) y [`00 §6.1`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md#L61)<br/>«La autoridad se parte por clase: bytes $\to$ el archivo; estructura $\to$ pool; hechos $\to$ pool.» | Choque directo en la regla máxima de verdad. Aunque `01` tiene una nota en el preámbulo, el principio 1 de §4 no ha sido editado. | Alta confusión conceptual para nuevos agentes. |
| **C2** | [`01 §4.3:72`](file:///home/jp/proyectos/kimun/docs/v2/01-orden-filosofico.md#L72) y [`05:78`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L78) (Decisión 1)<br/>«La identidad de un nodo es su contenido: dos signos idénticos son el mismo nodo.» | [`14 §21:489`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L489) y [`00 §3.3`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md#L37)<br/>«El signo no es el símbolo. La identidad depende del lugar contextual; el hash solo detecta mutaciones.» | Contradicción ontológica sobre el identificador de nodo en el kernel. Bloquea el refactor de K1. | Crítica (requiere la decisión D0 del dueño). |
| **C3** | [`14 §5:101-105`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L101)<br/>«afirmación = :status observed/confirmed/rejected/retracted» | [`05:101`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L101) (Decisión 24 en revisión) y [`capa-g-dudas.md:9-14`](file:///home/jp/proyectos/kimun/docs/v2/drafts/capa-g-dudas.md#L9-L14)<br/>«No existe propuesto ni afirmación por actor; ejes son sentido y verdad.» | `14 §5` figura como vigente en su texto, pero fue desautorizado por el owner en `capa-g-dudas.md`. | Bloquea la redacción del spec de G1. |
| **C4** | [`14 Q13/P15:389`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L389)<br/>«idioma fijo (español) + plantilla por relación en el vocabulario» | [`05:115`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L115) (Decisión 38)<br/>«embeddings sin idioma fijo ni plantilla; modelo multilingüe; dog/perro/hund misma vecindad» | Contradicción explícita en la especificación de embeddings. | Confusión en la tarea G3. |
| **C5** | [`06 §1:82`](file:///home/jp/proyectos/kimun/docs/v2/06-superficies-y-cli.md#L82) y docstring de `stores.cljc:64`<br/>«stores check … abre por replay» | [`store.cljc:372-381`](file:///home/jp/proyectos/kimun/src/kimun/kernel/store.cljc#L372-L381) y [`10 §6:141`](file:///home/jp/proyectos/kimun/docs/v2/10-escala.md#L141)<br/>`open` en formato $\ge 2$ lee cabezas sin replay; solo `verify` ejecuta replay completo. | Discrepancia directa entre la documentación CLI y la implementación del kernel. | Riesgo operacional de usar `check` esperando validación exhaustiva. |
| **C6** | [`12 §1:23, 46`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L23) (Backlog)<br/>K2a se lista paralelizable sin dependencias (`—`), y K8 separado («alinear con K2a»). | [`surface/include.cljc:152-158`](file:///home/jp/proyectos/kimun/src/kimun/surface/include.cljc#L152-L158) (Código)<br/>Archivos homónimos (`a/README.md` y `b/README.md`) colisionan inmediatamente por stem. | Un Merkle por ruta no puede indexar rutas si los documentos se identifican por stem plano. | Inversión de dependencias (K8 debe preceder a K2a). |
| **C7** | [`12 §1:25`](file:///home/jp/proyectos/kimun/docs/v2/12-ecosistema-y-pendientes.md#L25) (Backlog)<br/>K3 figura paralelizable sin dependencias (`—`). | [`14 §18.1, §18.5`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L397) y [`04 §11.2`](file:///home/jp/proyectos/kimun/docs/v2/04-superficie-markdown.md#L160)<br/>Requiere perfil por store y tree-sitter estable. | No existe sintaxis de perfiles en `store.edn` y tree-sitter sigue con ~3 % de divergencia en fuzz. | Imposibilidad técnica de implementar K3 sin M1 y S1. |
| **C8** | [`AGENTS.md:50-53`](file:///home/jp/proyectos/kimun/AGENTS.md#L50-L53) (Lectura paso 6)<br/>Instruye leer `desk/tasks/Board.md` como fuente de trabajo activo. | [`desk/tasks/Board.md:1-60`](file:///home/jp/proyectos/kimun/desk/tasks/Board.md#L1-L60)<br/>Lista 7 tareas de sldb v1 (la mitad inactivas) y omite las 15 tareas reales de `12 §1`. | Desconexión operativa: induce a agentes a tomar tareas obsoletas o cerradas. | Deuda operacional crítica para agentes. |
| **C9** | [`docs/faq.md:27`](file:///home/jp/proyectos/kimun/docs/faq.md#L27) y [`README.md:66`](file:///home/jp/proyectos/kimun/README.md#L66)<br/>El desk se construye desde `desk/models/*.edn`. | [`kimun.include.edn:14`](file:///home/jp/proyectos/kimun/kimun.include.edn#L14) y [`AGENTS.md:50-53`](file:///home/jp/proyectos/kimun/AGENTS.md#L50-L53)<br/>Los modelos del desk fueron borrados el 2026-10-09; el include está vacío. | Citas documentales a archivos eliminados. | Desconcierto al ejecutar `bb desk`. |

---

## 5. Criterios para declarar "Listo" (Definition of Done)

Para evitar la ilusión de completitud basada en métricas parciales, se establecen criterios verificables por capa:

### 5.1 En Documentación y Contratos (Cierre de Fase 1)
- **DOC1 cerrado:** `01`, `05`, `06` y `14` consolidados sin notas de adenda contradictorias.
- **T01 cerrado:** Manifest Wittgenstein C01–C28 publicado con clasificación exhaustiva y fixtures asociados.
- **`AGENTS.md` y `FAQ` saneados:** Eliminada la referencia a `Board.md` y corregida la descripción del desk vacío.

### 5.2 En Sustrato Documental y Store Estable (Cierre de Fases 1 a 3)
- **Atomicidad CLI (F25):** Comprobada mediante prueba de estrés/fallo inyectado: un fallo de I/O en disco durante `fields set` o `docs update-typed` cancela la transacción en el CAS sin dejar revisiones huérfanas; una edición externa concurrente en disco es detectada por before-image y aborta la mutación.
- **Normalización de rutas (K8):** Dos archivos `doc-a/README.md` y `doc-b/README.md` se indexan sin colisión en el store; el nombre corto actúa como alias desambiguable.
- **Digest de contrato en caché (K6):** `cache/docs/<key>.edn` indexa con `sha256(fingerprint, class, contract-digest)`. Si se altera la gramática o normalización del parser, el resolver no entrega árboles viejos ni acusa falso `:stale?` externo.
- **Store Estable reducido (K2):** El store en disco de un repositorio de 500 documentos es menor que el peso del texto plano que indexa (plan fuera del CAS, sin mmaps redundantes por IDs internos).
- **Borrado de caché inocuo:** Borrar íntegramente `<store>/cache/` permite que `docs list` o `docs show` reconstruyan exactamente el mismo hash raíz desde el archivo físico sin mutar la historia ni acusar drift.

### 5.3 En Superficie M y Modelos (Cierre de Fase 4)
- **Parser CST al 100%:** `KIMUN_PARSER=treesitter` activo por defecto, con paridad de AST contra el parser nativo en todo el corpus y sin divergencias en fuzzing de Markdown libre.
- **Spec 16 implementado:** Modelos de anclaje (selectores estructurales sobre CST) y de generación (proyecciones de texto) operando por separado con herencia de clases Clojure (`derive`/`isa?`).
- **Desk operativo:** Modelos del desk regenerados (M2), `kimun.include.edn` poblado y `bin/kimun include check` limpio.

### 5.4 En Capa G (Cierre de Fase 5)
- **Aislamiento contextual estricto:** Dos hechos idénticos en forma sintáctica en contextos $W_1$ y $W_2$ conservan procedencias disjuntas; una consulta en $W_1$ jamás accede a premisas de $W_2$ sin arista de proyección o equivalencia promovida ($K7$).
- **Trazabilidad de justificación:** Toda respuesta a una consulta Datalog o deducción lógica devuelve su árbol de justificación (`why`) hasta los grafemas NFC del documento source anclado.
- **Pruebas negativas:** Satisfacción completa de los fixtures negativos de Codex (símbolos homónimos descontextualizados rechazados, tramos `unsinnig` cortando deducción).

### 5.5 En Calidad y Distribución (Cierre de Fase 6)
- **Validación continua:** `bb lint` (anillos y docstrings), `bb test` y `bb oracle` (9/9 IDs canónicos) en verde.
- **Release reproducible:** Binarios compilados con pods asociados, digests sha256 fijados en `release.edn` y tag oficial en git (`v2.0.0-alpha.1`).

---

## 6. Temas sin prioridad y riesgos de ejecutar fuera de orden

### 6.1 Temas sin prioridad (o expresamente diferidos)
1. **Paridad Node / TypeScript:** Diferida formalmente al drawer de UI (decisión 14 de [`05`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L91)). El CLI Babashka es el host definitivo.
2. **Evaluador anclado de pron / derivados v1 (S4/S5):** Archivados en `docs/archive/v2/09-evaluador-anclado.md`. No deben reimplementarse en v2.
3. **Migración de consumidores de sldb v1:** Congelada (decisión 18 de [`05`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md#L95)). `deskops`, `pron`, `legos`, `TraderBot` continúan en v1; kimun no los migra durante la fase alpha.
4. **Interfaces gráficas (UIs):** `graph_ui`, `kbsurfaces`, `sldb-ui` se integran vía HTTP (`kimun serve`). No deben desviar esfuerzo de ingeniería del kernel/grafo.
5. **Packfiles binarios (K4) y GC (K5):** Optimizaciones secundarias de almacenamiento. El paso a formato 4 ya redujo el store de 28 MB a 2,5 MB; no justifican retrasar K1 o M1.

### 6.2 Riesgos críticos de ejecutar fuera de orden

| Acción fuera de orden | Causa del fallo | Consecuencia directa |
|---|---|---|
| **Implementar K1, K2b o G1 antes de D0 / D-G** | Modificar el kernel asumiendo una semántica de identidad o verdad que el owner puede vetar. | Trabajo descartable masivo, reescritura de tests y rotura de contratos de hashing. |
| **Implementar Merkle por ruta (K2a) antes de K8** | Intentar armar un trie jerárquico por rutas usando el sistema actual de nombres planos por stem. | Colisión catastrófica ante archivos homónimos (`a/README.md` vs `b/README.md`); refactor duplicado del Merkle. |
| **Conmutar tree-sitter en S1 antes de K6** | Cambiar el parser sin digest de contrato en el índice de caché. | Falsos diagnósticos de archivo modificado (`:stale? true`); invalidación silenciosa o inconsistencias en `doc-tree`. |
| **Mover modelos a `kimun.graph.*` (P1) sin partir `docs.cljc`** | `kimun.surface.docs` contiene a la vez resolución de caché documental y lógica de modelos tipados. | Violación de anillos de dependencia (`03 §1`); ciclos de dependencias entre la base documental y el grafo. |
| **Comenzar la Capa G (G1/G2) sin cerrar M1 y T01** | Intentar extraer triples sin tener los selectores sobre CST ni el catálogo C01–C28 de Wittgenstein. | Construcción de un motor desconectado de los documentos o herencia de bugs históricos de W1/W2. |
| **Mantener mutaciones CLI sin resolver F25** | El CLI persiste commits en CAS antes de escribir físicamente en disco. | Desincronización silenciosa entre la autoridad del archivo y el store ante caídas de proceso o fallos de filesystem. |

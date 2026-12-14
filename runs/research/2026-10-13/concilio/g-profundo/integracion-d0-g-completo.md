# Integración D0 y G: Identidad como Lugar, Bipolaridad de Hechos y Arquitectura de Kimun Completo

**Fecha:** 2026-10-13  
**Autor:** Agente AGY (en coordinación con Pi y el concilio de G profundo)  
**Ubicación:** [`runs/research/2026-10-13/concilio/g-profundo/integracion-d0-g-completo.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/integracion-d0-g-completo.md)  
**Insumos revisados:** [`pi-d0.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/pi-d0.md), [`agy-g-tractatus-corregido.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/agy-g-tractatus-corregido.md), [`README.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/README.md), [`docs/v2/14-juego-del-lenguaje.md §21`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L550), [`docs/v2/00-nucleo.md`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md), [`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md) y texto del *Tractatus* (ed. Valdés Villanueva, 2007).

---

## 1. Principios Directores Fijados por el Dueño

El dueño ha establecido tres directrices arquitectónicas no negociables:
1. **D0 Resuelto en el Principio:**  
   *«Hash no es identidad, es estado»* ([`docs/v2/14 §21`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L550)). La identidad de un nodo es su **lugar** (estructural para S/documentos, semántico/contextual para M y G). El hash es el atributo que expresa el estado contingente del contenido y permite auditar mutaciones.
2. **Bipolaridad Estricta en G y Semántica de la Ausencia:**  
   *«En G solo hay True/False, lo no sabido no está mapeado.»* Se elimina `UNKNOWN` como valor ontológico. Lo que el sistema no sabe **no habita la base de hechos**; una salida de consulta `:unmapped` es un **diagnóstico de cobertura** (la base de conocimiento no contiene una aserción sobre esa coordenada en ese mundo), nunca un tercer valor de verdad veritativo-funcional.
3. **Kimun Completo sin Fragmentación:**  
   El Spec y el Roadmap deben cubrir **Kimun completo** (Capas S, M y G unificadas), descartando propuestas de releases parciales desarticuladas.

---

## 2. Explicación en Castellano: Qué es un CAS y Por Qué Kimun no lo es

### 2.1 ¿Qué es un CAS (Content-Addressed Storage)?
Un CAS («almacenamiento direccionado por contenido», como Git o IPFS) es un sistema donde el **nombre o identificador único de un objeto es una huella criptográfica (hash)** calculada a partir de los bytes de su contenido:
- Si dos personas en dos carpetas distintas escriben exactamente el mismo texto `"Acróbata"`, el CAS genera un único identificador `H("Acróbata") = 7a8f...` y almacena un solo bloque.
- Si en ese texto se cambia un solo punto por una coma, el identificador pasa a ser `H("Acróbata,") = 3b2c...`. Para el CAS, el objeto anterior no fue editado: nació un objeto completamente nuevo y no hay noción intrínseca de que sea el mismo texto en el mismo archivo.

### 2.2 ¿Por qué Kimun NO es una base de datos direccionada por contenido?
Porque Kimun es un sistema de gestión de conocimiento que rastrea documentos, modelos y proposiciones en el mundo real:
1. **La identidad es el lugar:** En un corpus de conocimiento, que el párrafo 3 del documento A diga lo mismo que el párrafo 8 del documento B no significa que sean la misma entidad. Son **dos ocurrencias distintas en dos lugares distintos**.
2. **La mutación preserva la identidad:** Si un autor corrige una errata en la sección `Resumen` de un documento, la sección sigue siendo la misma entidad (`id = doc.md#Resumen`), pero su **estado de contenido cambió** (`hash_1 -> hash_2`). En un CAS puro, el nodo pierde su identidad y se convierte en otro objeto, obligando a reconstruir todas las aristas y perdiendo el historial causal.
3. **El borrado debe ser transparente:** Si un archivo o sección desaparece, en Kimun no desaparece silenciosamente una clave de hash: se detecta que el lugar estructural quedó huérfano y **se declara formalmente una pérdida de soporte** ([`14 §21`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L550)).
4. **El rol legítimo del hash en Kimun:** El hash se conserva, pero no como nombre ni como puntero relacional; funciona como **sello de estado** (para verificar integridad, detectar ediciones concurrentes y alimentar la reconciliación) y, si se desea, como optimización de almacenamiento físico de blobs en disco bajo el host.

---

## 3. Consecuencias Concretas de D0 y Ambigüedades Restantes

### 3.1 Impacto Directo en el Código del Kernel
El principio *«hash no es identidad, es estado»* supera las decisiones iniciales 1, 3 y 4 de [`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md) y exige refactorizar:

| Componente | Código Actual (CAS puro) | Contrato Objetivo Post-D0 |
|---|---|---|
| **Identidad de Nodos** | [`src/kimun/kernel/node.cljc:80`](file:///home/jp/proyectos/kimun/src/kimun/kernel/node.cljc#L80): `node-id = H(canonical-bytes)` | El ID es una tupla o clave de **lugar** (e.g. URI, path relativo, stem+sección). El hash se persiste como atributo `:state` o `:content-state`. |
| **Aristas y Referencias** | [`src/kimun/kernel/edge.cljc:75`](file:///home/jp/proyectos/kimun/src/kimun/kernel/edge.cljc#L75): `:from` y `:to` son hashes de nodos. | `:from` y `:to` apuntan a IDs de lugar. La evidencia registra `:ref-state` (el hash en el momento del enlace) para auditar drift. |
| **Resolución de Anclas** | [`src/kimun/kernel/anchor.cljc:69`](file:///home/jp/proyectos/kimun/src/kimun/kernel/anchor.cljc#L69): vinculada a existencia de hash en CAS. | Resuelve por lugar: si el lugar existe y su estado coincide $\rightarrow$ `:intact`; si el lugar existe pero el estado difiere $\rightarrow$ detecta mutación; si el lugar no existe $\rightarrow$ `:orphan` declarado. |
| **Cierre y Verificación** | [`src/kimun/kernel/store.cljc:445`](file:///home/jp/proyectos/kimun/src/kimun/kernel/store.cljc#L445): cierre acíclico por hashes. | El recorrido se basa en identidades de lugar; la verificación (`verify`) valida que el `:state` del almacenamiento concuerde con el contenido físico. |
| **Oráculo Canónico** | [`scripts/canon_oracle.py`](file:///home/jp/proyectos/kimun/scripts/canon_oracle.py) y `bb oracle`. | El oráculo valida la función de digest del estado, no la generación de identificadores globales. |

### 3.2 Ambigüedad Semántica Restante para el Dueño (Movimientos y Renombres)
Una vez fijado que la identidad es el lugar y el hash es el estado, queda una disyuntiva de modelado que debe ser decidida por el dueño:
> **¿La identidad de lugar sobrevive al renombre o movimiento de un archivo/sección?**
- **Opción A (Identidad Posicional / Taxonómica Pura):**  
  El ID es la coordenada estricta (`path/file.md#seccion`). Si el archivo se renombra o se mueve a otra carpeta, su ID anterior se declara **borrado** (pérdida de soporte), y en el nuevo destino nace un ID nuevo. El hash idéntico permite a las herramientas de reconciliación sugerir que se trata de la misma entidad y reanclar aristas con un actor.
- **Opción B (Identidad Duradera con Localizador Mutable):**  
  El nodo recibe un identificador lógico estable (e.g. ULID o clave nominal acuñada), y el path/sección es su atributo de localización (`:locator`). Un renombre muta el `:locator` sin romper la identidad ni las aristas que apuntan a él.

---

## 4. Capa G en Kimun Completo: Bipolaridad y Ausencia de Mapeo

### 4.1 Bipolaridad Estricta: True / False
Conforme a la instrucción del dueño y a las proposiciones TLP 1.12, 2.06, 4.023 y 4.25:
- Los hechos mapeados en el grafo contextual representan proposiciones con soporte empírico evaluadas en un mundo $W_i$.
- **True:** El estado de cosas se da en la realidad contextual (hecho positivo, TLP 2.06).
- **False:** El estado de cosas no se da en la realidad contextual (hecho negativo afirmado en las fuentes, TLP 2.06).
- **Lo no sabido:** No reside en el mapa. La ausencia de coordenada en el grafo modela **falta de aserción en este contexto**. Ante una consulta, el motor no devuelve un pseudo-valor veritativo `UNKNOWN`, sino el diagnóstico de cobertura: `{:result :unmapped, :context W_i}`.

### 4.2 Alternativas de Implementación para la Estructura de Hecho
> [!NOTE]
> La forma exacta de la tupla de hecho en la Capa G **es una alternativa de diseño e implementación abierta**, no una decisión tomada. Se identifican dos opciones candidatas:
- **Alternativa 1 (Hecho con Atributo de Polaridad):**  
  El hecho se indexa bajo la relación base canónica y lleva un atributo booleano de valor veritativo:  
  `{:relation R, :subject A, :object B, :truth true|false, :evidence trace}`
- **Alternativa 2 (Proposición con Operador de Negación en la Sintaxis):**  
  La proposición en sí misma encapsula la negación lógica en su forma simbólica, y el hecho se afirma con verdad sobre esa proposición:  
  `{:proposition (R A B), :truth true, :evidence trace}` vs. `{:proposition (~ (R A B)), :truth true, :evidence trace}`.

---

## 5. Preguntas Reales No Resueltas tras el Tractatus para el Dueño

Habiendo quedado cerrada por el dueño la semántica de la ausencia (ausencia de mapeo, sin `UNKNOWN`), restan tres cuestiones genuinas derivadas del *Tractatus* y la lógica formal:

### Pregunta 1: Representación y Canonicalización de la Falsedad: `~(R A B)` vs. `(R A B)` con `truth = false`
- **Fundamento TLP:** TLP 4.0621 establece que *«a la negación "~" en la realidad nada le corresponde; las proposiciones p y ~p tienen sentido opuesto, pero les corresponde una y la misma realidad»*. Y TLP 5.512 señala que la negación invierte el sentido sin crear un objeto nuevo.
- **Dilema de diseño:**  
  ¿Cómo debe canonicalizarse e indexarse un hecho negativo en el grafo G de Kimun?
  - ¿Como la relación atómica canónica `(R A B)` con un atributo de verdad `truth = false`? (Ventaja: misma clave de coordenada para hechos positivos y negativos; simplifica la detección de contradicciones en $W_i$).
  - ¿O como una expresión proposicional compuesta `(~ (R A B))` con `truth = true`? (Ventaja: encaja naturalmente con sintaxis de S-expresiones y motores Datalog que unifican predicados negados `(not (R A B))`).

### Pregunta 2: Independencia de Sentido / Admisibilidad (*Sinn*) frente a Verdad/Falsedad (*Wahr/Falsch*)
- **Fundamento TLP:** TLP 4.022 y 4.061 sostienen que el sentido (*Sinn*) de una proposición es a priori e independiente de los hechos empíricos: una proposición debe tener sentido antes de poder ser verdadera o falsa. Si carece de sentido (*unsinnig*, TLP 5.4733), ni siquiera ingresa al espacio lógico de evaluación.
- **Dilema de diseño:**  
  ¿Cómo se gobierna la máscara sintáctica de sentido / admisibilidad ($S_i$) en Kimun?
  - ¿Es una función puramente de la **Capa M (Spec 16)** (donde las definiciones de clases y selectores dictan qué relaciones son admisibles entre qué tipos antes de que cualquier hecho sea instanciado)?
  - ¿O debe persistirse en la **Capa G** como una matriz/capa explícita $S_i$ por contexto $W_i$, de modo que el grafo mismo verifique admisibilidad antes de evaluar verdad?

### Pregunta 3: Condición de Mapeo de un Hecho como FALSO
- **Fundamento TLP:** TLP 2.06 afirma que el no-darse de estados de cosas constituye hechos negativos (*negative Tatsachen*).
- **Dilema de diseño:**  
  En una base de conocimiento documental gobernada por fuentes primarias:
  - ¿Un hecho se mapea como `False` **únicamente si existe una aserción textual explícitamente negativa en la fuente** (con su span correspondiente demostrando que el texto niega la relación)?
  - ¿O se admiten hechos `False` generados por **inferencia analítica de exclusión** (por ejemplo, si el modelo M define que una relación funcional es unívoca $A \xrightarrow{R} B$, y una fuente afirma $A \xrightarrow{R} C$, ¿se infiere y persiste que $A \xrightarrow{R} B$ es falso)?

---

## 6. Arquitectura de Kimun Completo (S, M y G Integrados)

Atendiendo la corrección de que el Spec y el Roadmap deben abarcar **Kimun entero** como un solo producto indivisible, la arquitectura canónica queda estructurada en tres capas solidarias:

```mermaid
graph TD
    subgraph CapaS["Capa S: Persistencia y Sustrato Computacional"]
        S1["Fuentes en Filesystem (Ambiente autoridad)"]
        S2["Store Estable Merkle por Ruta (K2a)"]
        S3["Identidad por Lugar y Estado como Hash (K1 post-D0)"]
        S4["Transaccionalidad Atómica y Before-Image (F25/C1)"]
    end

    subgraph CapaM["Capa M: Estructura y Proyecciones"]
        M1["Modelos Tipados Spec 16 (Anclaje vs. Generación)"]
        M2["Documentos Genéricos por Perfil de Store (K3)"]
        M3["Caché de Proyecciones Recomputable con Digest (K6)"]
    end

    subgraph CapaG["Capa G: Grafo Contextual y Razonamiento"]
        G1["Mundos y Contextos W_i (Particiones del espacio lógico)"]
        G2["Hechos Bipolares (R A B) con Verdad True/False"]
        G3["Trazabilidad Causal Total hasta Anclas (Why / Provenance)"]
        G4["Licencias de Ruteo e Inferencia Cross-Context (K7)"]
        G5["Consultas Datalog Contextuales (G2)"]
    end

    S1 --> S2
    S2 --> S3
    S3 --> S4
    S3 --> M1
    S4 --> M1
    M1 --> M2
    M1 --> M3
    S3 --> G1
    M1 --> G1
    G1 --> G2
    G2 --> G3
    G3 --> G4
    G4 --> G5
```

---

## 7. Coordinación del Concilio: Solicitud de Revisión a Pi

> [!IMPORTANT]
> **Aviso para Pi ([`pi-d0.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/pi-d0.md)):**  
> Se solicita a Pi revisar este documento [`integracion-d0-g-completo.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/integracion-d0-g-completo.md) por exactitud:
> 1. Verificar la congruencia de las consecuencias de D0 en el Kernel (Sección 3) frente a su análisis en `pi-d0.md`.
> 2. Validar que la formulación de las tres preguntas restantes para el dueño (Sección 5: representación de `~(R A B)` vs `truth=false`, independencia de *Sinn*, y condición de falsedad) recoja con fidelidad las necesidades del sustrato de kernel y de grafo.
> 3. Dejar observaciones o concordancias en un archivo cruzado en este mismo directorio `g-profundo/`.

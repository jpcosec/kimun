# Auditoría de `spec-final-candidato.md` (§1, §3–4 y Capa G)

**Fecha:** 2026-10-13  
**Autor:** Agente AGY (en coordinación con Pi)  
**Ubicación:** [`runs/research/2026-10-13/concilio/g-profundo/auditoria-spec-g.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/auditoria-spec-g.md)  
**Objeto auditado:** [`runs/research/2026-10-13/concilio/produccion/spec-final-candidato.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/produccion/spec-final-candidato.md) (§1, §2 fila G, §3, §4, §12).  
**Insumos de contraste canónicos:**  
- Instrucciones del dueño (2026-10-13): hash no es identidad sino estado; en G solo hay True/False y lo no sabido no está mapeado; spec/roadmap cubren Kimun completo.  
- [`pi-tractatus-completo.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/pi-tractatus-completo.md) (lectura de los 526 aforismos de TLP).  
- [`revision-pi-tractatus.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/revision-pi-tractatus.md) (control de calidad exegético).  
- [`decision-gates-pi.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/decision-gates-pi.md) (dictamen y filtrado de gates de D-G).  
- Contratos normativos: [`docs/v2/00-nucleo.md`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md), [`docs/v2/14-juego-del-lenguaje.md §§18–21`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L450-L550), [`docs/v2/05-estado.md`](file:///home/jp/proyectos/kimun/docs/v2/05-estado.md), [`docs/v2/drafts/capa-g-dudas.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/capa-g-dudas.md).

---

## 1. Veredicto General

El documento `spec-final-candidato.md` ha incorporado recientemente correcciones valiosas (como la adopción en §1.2 del objetivo de Kimun completo y en §3.1 de la explicación en castellano de CAS). Sin embargo, en sus secciones §2, §4 y §12 **aún arrastra mezclas conceptuales, mantiene preguntas que el dueño ya respondió y omite contratos formales indispensables** para que la Capa G sea implementable en código sin inventar semántica durante el desarrollo.

---

## 2. Falsas Afirmaciones y Conceptos a Corregir en el Spec

### 2.1 Colapso de Proposición Falsa, Negación `~p` y Hecho Negativo (§4.2)
- **Defecto en el Spec (§4.2:68):** Trata la disyuntiva de falsedad diciendo simplemente *"si se mapea la proposición base (R A B) con verdad False o si se mapea su negación explícita ~(R A B) como proposición verdadera"*.
- **Corrección rigurosa:** El spec confunde tres planos que el *Tractatus* distingue rigurosamente:
  1. **La proposición con verdad `False` (TLP 4.25):** Juicio semántico de no concordancia con la realidad.
  2. **La proposición negativa `~p` (TLP 4.0621, 5.5151):** Expresión en el simbolismo cuyo sentido es opuesto a `p`, pero que comparte con ella una y la misma realidad. Al signo «$\sim$» no le corresponde ningún objeto en el mundo.
  3. **El hecho negativo (TLP 2.06: *negative Tatsache*):** Correlato ontológico objetivo en la realidad: el no darse efectivo de un estado de cosas.
- **Exigencia:** El spec debe aclarar que TLP 5.5151 no prohíbe expresar la falsedad mediante un hecho negativo, pero subraya que la proposición negativa se forma indirectamente a partir de la positiva. En Kimun, la decisión es **representacional**: si la identidad del hecho en el grafo incluye la forma/sentido de la proposición (distinguiendo la aserción de `p` falsa de la de `~p` verdadera) o si se indexa la coordenada canónica base con atributo veritativo booleano.

### 2.2 Falsa Confusión entre Bivalencia y Mundo Cerrado (§4.2)
- **Defecto en el Spec (§4.2):** Presenta la regla del dueño (*«True/False, lo no sabido no se mapea»*) como si emanara directamente del Tractatus como una sola pieza teórica.
- **Corrección rigurosa (Pi §2, Pi §9):**  
  - En el *Tractatus*, la realidad está fijada ontológicamente de forma completa (TLP 1.12: la totalidad de los hechos fija lo que es y todo lo que no es el caso).
  - La base de conocimiento de Kimun es un **mapa finito, parcial y construido incrementalmente a partir de fuentes documentales**.
  - Por tanto, la bivalencia de las proposiciones con sentido (TLP 4.023) rige **dentro de los hechos mapeados**. La ausencia de una coordenada en el mapa es una **decisión representacional de ingeniería** (un mapa finito que no asume mundo cerrado ni introduce un tercer valor veritativo ontológico `UNKNOWN`). El spec debe formularlo con esa precisión.

### 2.3 Estado Real del Paquete `kimun.graph.*` (§2 tabla fila G)
- **Defecto en el Spec (§2:38):** Fila G rotulada como persistencia *"paquete lógico kimun.graph.* encima de la base"*.
- **Corrección:** La decisión 43 fija un paquete aparte, pero hoy en código la superficie y el grafo siguen acoplados en el mismo artefacto monolítico. El refactor de desacople y la regla de imports en `bb lint` corresponden a la tarea **P1**. Debe presentarse como arquitectura objetivo, no como estado de persistencia vigente.

---

## 3. Preguntas ya Respondidas por el Dueño que Deben Retirarse del Spec

Para evitar atascos circulares, deben eliminarse de §4 y §12 las siguientes dudas que ya fueron zanjadas:

1. **Ausencia de Mapeo vs. Mundo Cerrado / Negation as Failure (§4.2):**  
   - *Estado:* **TOTALMENTE RESPONDIDA.** El dueño instruyó expresamente: *«lo no sabido simplemente no está mapeado»*. No cabe volver a plantear si la ausencia se evalúa como False por omisión o si requiere un valor `UNKNOWN`. La salida de consulta ante una coordenada ausente en el contexto es un **diagnóstico de cobertura (`:unmapped`)**, no un valor de verdad.
2. **Ubicación del Sentido y Admisibilidad (*Sinn* vs. *Wahrheit*) (§4.2):**  
   - *Estado:* **RESUELTA EN CONTRATOS NORMATIVOS.** La disyuntiva "¿el sentido vive en M o en G?" está zanjada por [`00 §1.2, §4.1`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md) y [`14 §3–4, §8`](file:///home/jp/proyectos/kimun/docs/v2/14-juego-del-lenguaje.md#L470):
     - El sentido es **estrictamente contextual**: toda proposición pertenece a un contexto $W_i$, y el contexto fija el álgebra de $R$ y el sentido de $A$ y $B$ (`00 §1.2`).
     - El vocabulario admisible del contexto ($L_i$) se declara formalmente como un **documento `source` en EDN** (`14 §4`).
     - La clase (Capa M) aporta el tipado estructural y el perfil (`14 §18`).
     - La matriz $S_i$ es un **índice derivado recomputable** (`14 §8`), no un dato persistido con autoridad.
   - *Acción:* Retirar la pregunta de si la admisibilidad vive en M o G; el reparto de responsabilidades ya está fijado en la arquitectura.
3. **Falsedad Textual vs. Derivada (§4.2):**  
   - *Estado:* **REPRESENTABLE SIN GATE.** Un hecho negativo puede originarse por declaración directa en una fuente (anclaje con span) o por derivación formal a partir de reglas/modelos. Ambas alternativas son soportadas por el modelo de evidencia (`:evidence` vs. `:derivation`, `02 §3.2`). Lo que queda pendiente es únicamente la política de autoridad (ver §4.2 abajo).

---

## 4. Decisiones Pendientes que SÍ Requieren al Dueño (Gates Reales)

Habiendo purgado los falsos dilemas, solo quedan tres decisiones auténticas reservadas al dueño:

### 4.1 Gate D-G (Semántico): ¿La Identidad del Hecho Incluye la Forma/Sentido de la Proposición?
- **Fundamento TLP:** TLP 4.0621 establece que $p$ y $\sim p$ tienen sentido opuesto aunque compartan una y la misma realidad; TLP 5.5151 indica que la proposición negativa se forma a partir de la positiva.
- **La decisión del dueño:**  
  ¿La identidad canónica de un hecho en el grafo preserva la forma proposicional sintáctica (distinguiendo formalmente «$p$ con verdad falsa» de «$\sim p$ con verdad verdadera»), o la identidad se colapsa a la relación atómica base `(R A B)` con un valor booleano de polaridad?
  - *Impacto:* Afecta la detección de contradicciones en $W_i$ (`00 §4.4`) y el cálculo de identidad canónica de hechos compartidos entre fuentes (`00 §1.4`).

### 4.2 Gate D-G (Autoridad): Fuerza de la Falsedad Derivada frente a Fuentes Primarias
- **Fundamento Normativo:** [`00 §4.2–§4.3`](file:///home/jp/proyectos/kimun/docs/v2/00-nucleo.md): *«sentido y verdad son cuestiones distintas... ningún motor confiere autoridad por sí mismo; registrar una afirmación no basta para establecerla»*.
- **La decisión del dueño:**  
  Cuando un hecho falso se deriva por exclusión lógica o inferencia de un motor (sin un span textual directo que lo niegue): ¿se considera automáticamente establecido en el contexto $W_i$, o requiere un acto formal de afirmación/promoción por un actor humano?

### 4.3 Gate D0 (Ciclo de Vida): Supervivencia de la Identidad de Lugar ante Rename / Move
- **Fundamento Normativo:** [`docs/v2/drafts/ids-desde-matrix.md`](file:///home/jp/proyectos/kimun/docs/v2/drafts/ids-desde-matrix.md) y [`pi-d0.md §5`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/pi-d0.md).
- **La decisión del dueño:**  
  Habiendo fijado que el hash no es identidad sino estado, si un archivo o sección se renombra o mueve:
  - *(Opción Posicional pura):* El ID se declara borrado (pérdida de soporte) y en el destino nace un ID nuevo (asistido por el hash de estado para reanclaje).
  - *(Opción Nominal con Locator):* El nodo tiene un ID lógico duradero, y el path es un atributo mutable (`:locator`) que se actualiza sin romper aristas.

---

## 5. Requisitos de G que Faltan en el Spec para ser Implementable

Para que la especificación pase de "candidata" a "lista para implementación", deben redactarse los siguientes contratos concretos que hoy están ausentes:

### 5.1 Especificación del Documento `source` de Contexto ($L_i$)
- Hoy `spec-final-candidato.md §4` habla de "contextos $W_i$" sin definir su sintaxis.
- **Falta especificar:** Esquema EDN canónico de un contexto:
  ```clojure
  {:kimun.context/id :context/culinario
   :kimun.context/parent :context/botanica
   :kimun.context/admissible-relations #{:relation/ingrediente-de :relation/propiedad-de}
   :kimun.context/axes {:relation/propiedad-de {:domain :class/vegetal :range :class/propiedad}}
   :kimun.context/rules [...]}
  ```
- Debe especificarse cómo se versiona y trackea en el store como documento de autoridad.

### 5.2 Estructura de Datos Canónica del Hecho en la Capa G
- **Falta especificar:** La tupla formal de hecho evaluado en reposo (EDN):
  - Identificador canónico del hecho.
  - Contexto pertenencia (`:context W_i`).
  - Proposición (`(R A B)` o forma normalizada).
  - Valor de verdad (`:truth true|false`).
  - Cadena causal de soporte (`:evidence` con span de grafemas NFC a fuente, o `:derivation` con motor, versión y premisas).
  - Estado de afirmación (`:asserted-by :actor` o `:derived-by :engine`).

### 5.3 Contrato de Interfaz y Diagnóstico del Evaluador de Consultas
- **Falta especificar:** Salida estructurada de la función de evaluación `(eval-query context proposition)`:
  - `{:result :true, :why [...]}` $\rightarrow$ hecho afirmado positivamente con soporte.
  - `{:result :false, :why [...]}` $\rightarrow$ hecho afirmado negativamente con soporte.
  - `{:result :unmapped, :coverage :no-assertion}` $\rightarrow$ la coordenada no está mapeada en $W_i$.
  - `{:result :unsinnig, :reason :out-of-context-vocabulary}` $\rightarrow$ la proposición viola los ejes o el vocabulario admisible $L_i$.
  - `{:result :conflict, :candidates [...]}` $\rightarrow$ contradicción explícita no resuelta en $W_i$.

### 5.4 Contrato de Licencias de Ruteo Cross-Context (K7)
- Conforme a `00 §1.3` y `12 §1 (K7)`:
  - **Falta especificar:** Esquema de correspondencias inter-contextuales: cómo una regla formal autoriza proyectar una conclusión desde $W_1$ hacia $W_2$ sin permitir inferencias espurias por coincidencia de strings.

### 5.5 Integración de Capas: Desacople P1 y Anillos de Lint
- **Falta especificar:** Frontera estricta en el código Clojure:
  - La base (Kernel S y Modelos M) **nunca importa namespaces de `kimun.graph.*`**.
  - `kimun.graph.*` depende de los puertos de la base para leer anclas, estados y revisiones.
  - Regla formal a añadir en `scripts/check_rings.clj` para impedir ciclos o dependencias invertidas.

---

## 6. Síntesis y Recomendaciones de Edición para el Spec

1. **Reescribir §1.2 y §12:** Asegurar que todo el texto apunte a **Kimun completo**; eliminar cualquier referencia a releases parciales S/M desvinculadas de G.
2. **Reescribir §4.2:** Retirar las preguntas sobre ausencia = False / mundo cerrado. Separar conceptualmente la bivalencia lógica de la incompletitud del mapa finito. Incorporar TLP 5.5151 para distinguir la proposición negativa `~p` del hecho negativo de TLP 2.06.
3. **Incorporar en §4.3 los contratos de implementación:** Añadir la especificación del documento EDN de contexto $L_i$, la estructura del hecho con soporte y los códigos de retorno del evaluador (`:true`, `:false`, `:unmapped`, `:unsinnig`, `:conflict`).
4. **Conservar como únicos gates de G:**
   - (a) Si la identidad del hecho incluye el sentido de la proposición (`~p:true` vs `p:false`).
   - (b) La autoridad de hechos derivados frente a afirmaciones de actores humanos (`00 §4.2–§4.3`).
   - (c) El ciclo de vida de IDs ante renombres (D0).

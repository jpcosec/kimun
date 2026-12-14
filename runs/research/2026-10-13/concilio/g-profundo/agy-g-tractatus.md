# Análisis Profundo de G: El Tractatus, Matrix/WiGame y la Bipolaridad de los Hechos

**Fecha:** 2026-10-13  
**Autor:** Agente AGY  
**Ubicación:** [`runs/research/2026-10-13/concilio/g-profundo/agy-g-tractatus.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/agy-g-tractatus.md)  
**Eje asignado:** Inspección de `matrix-shrdlu-spec/specs`, `paper_v2` y `TractatusKnowledgeMachine` del repositorio [`/home/jp/proyectos/wittgenstein`](file:///home/jp/proyectos/wittgenstein); contraste de la distinción V/S con el texto primario del *Tractatus Logico-Philosophicus* completo; análisis de la suficiencia de TRUE/FALSE y semántica de la ausencia.

---

## 1. Criterios Fijados por el Dueño y Reglas de Trabajo

Conforme a la instrucción del dueño del 2026-10-13:
1. **Hash no es identidad; expresa estado/cambio** (alineado con la revisión de D0 de Pi en [`pi-d0.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/pi-d0.md)).
2. **En G solo hay True / False; lo no sabido no está mapeado.** No se introduce `UNKNOWN` como tercer valor de verdad sin justificación ni sin distinguir la ausencia de dato.
3. **Revisión profunda del Tractatus completo antes de cerrar D-G.**
4. **Spec y Roadmap deben cubrir Kimun completo**, no releases parciales desligadas.

---

## 2. Hechos Textuales del Tractatus Logico-Philosophicus

A partir del texto canónico del *Tractatus* (contrastando la edición [1922/2007] del EPUB local y las transcripciones de referencia), se identifican los siguientes pasajes numerados axiales:

### 2.1 Ontología: Mundo, Hechos y Estados de Cosas
- **TLP 1:** *«Die Welt ist alles, was der Fall ist.»*  
  (El mundo es todo lo que es el caso / lo que acaece).
- **TLP 1.1:** *«Die Welt ist die Gesamtheit der Tatsachen, nicht der Dinge.»*  
  (El mundo es la totalidad de los hechos, no de las cosas).
- **TLP 1.12:** *«Denn, die Gesamtheit der Tatsachen bestimmt, was der Fall ist und auch, was alles nicht der Fall ist.»*  
  (Pues la totalidad de los hechos determina lo que es el caso y también **todo lo que no es el caso**).
- **TLP 2:** *«Was der Fall ist, die Tatsache, ist das Bestehen von Sachverhalten.»*  
  (Lo que es el caso —el hecho— es el darse efectivo de estados de cosas).
- **TLP 2.06:** *«Das Bestehen und Nichtbestehen von Sachverhalten ist die Wirklichkeit. (Das Bestehen von Sachverhalten nennen wir auch eine positive, das Nichtbestehen eine negative Tatsache).»*  
  (El darse y no darse efectivo de estados de cosas es la realidad. Al darse efectivo lo llamamos **hecho positivo**; al no darse, **hecho negativo**).
- **TLP 2.061:** *«Die Sachverhalte sind von einander unabhängig.»*  
  (Los estados de cosas son independientes entre sí).

### 2.2 Semántica y Lógica: Figuración, Sentido y Bipolaridad
- **TLP 2.1:** *«Wir machen uns Bilder der Tatsachen.»*  
  (Nos hacemos figuras de los hechos).
- **TLP 2.18:** *«Was jedes Bild... mit der Wirklichkeit gemein haben muss, um sie überhaupt... richtig oder falsch — abbilden zu können, ist die logische Form, das ist, die Form der Wirklichkeit.»*  
  (Lo que toda figura debe tener en común con la realidad para poder figurarla... es la forma lógica).
- **TLP 2.222:** *«In der Übereinstimmung oder Nichtübereinstimmung seines Sinnes mit der Wirklichkeit besteht seine Wahrheit oder Falschheit.»*  
  (En la concordancia o no concordancia de su sentido con la realidad consiste su verdad o falsedad).
- **TLP 4.022:** *«Der Satz zeigt seinen Sinn. Der Satz zeigt, wie es sich verhält, wenn er wahr ist. Und er sagt, dass es sich so verhält.»*  
  (La proposición muestra su sentido. Muestra cómo están las cosas si es verdadera, y dice que las cosas están así).
- **TLP 4.023:** *«Die Wirklichkeit muss durch den Satz auf ja oder nein fixiert sein. Dazu muss sie durch ihn vollständig beschrieben werden.»*  
  (**La realidad tiene que quedar fijada por la proposición de modo que sólo quepan dos alternativas: sí o no.** Para ello, la proposición tiene que describir la realidad por completo).
- **TLP 4.0621:** *«Dass aber die Zeichen „p” und „~p” das gleiche sagen können, ist wichtig. Denn es zeigt, dass dem Zeichen „~” in der Wirklichkeit nichts entspricht.»*  
  (Al signo de negación no le corresponde ningún objeto en la realidad; la negación es una operación lógica sobre la polaridad de la proposición).
- **TLP 4.25:** *«Ist der Elementarsatz wahr, so besteht der Sachverhalt; ist der Elementarsatz falsch, so besteht der Sachverhalt nicht.»*  
  (Si la proposición elemental es verdadera, el estado de cosas se da; si es falsa, el estado de cosas no se da).

### 2.3 La Tripartición Categorial: Sinnvoll, Sinnlos, Unsinnig
- **Proposiciones con Sentido (*Sinnvoll*):** Tienen sentido porque describen un estado de cosas posible en el espacio lógico y dividen el espacio en dos posibilidades polares (Wahr/Falsch).
- **TLP 4.46 / 4.461 (*Sinnlos* — Tautología y Contradicción):**  
  *«Tautologie und Kontradiktion sind sinnlos... Die Tautologie lässt der Wirklichkeit den ganzen logischen Raum; die Kontradiktion füllt den ganzen logischen Raum und lässt der Wirklichkeit keinen Punkt.»*  
  Las tautologías ($p \lor \neg p$) y contradicciones ($p \land \neg p$) no dicen nada del mundo empírico, carecen de sentido contingente, pero **no son absurdas** (TLP 4.4611: *«gehören zum Symbolismus»*); son casos límite de la combinación lógica.
- **TLP 5.4733 (*Unsinnig* — Pseudoproposiciones / Sinsentido):**  
  *«...wenn er keinen Sinn hat, so kann das nur daran liegen, dass wir einigen seiner Bestandteile keine Bedeutung gegeben haben.»*  
  Una formulación es *unsinnig* cuando sus signos carecen de función lógica o violan la sintaxis lógica combinatoria; no describe un estado de cosas en el espacio lógico.

---

## 3. Inspección de Fuentes de Matrix / WiGame

En el repositorio `/home/jp/proyectos/wittgenstein`, la formalización de Matrix se despliega en tres niveles:

### 3.1 `paper_v2/sections/02_philosophical_foundation.md` y `03_proposed_representation.md`
- **Modelo de Contexto $W_i$:** Se postula una partición del mundo $W_i = V_i \odot S_i$ sobre un espacio lógico de coordenadas $L_i$.
- **Capa $S_i$ (Máscara de Sentido):** Matriz booleana que define si el cruce de coordenadas es admisible (*sinnvoll*). Si $S_i = 0$, la relación es *unsinnig* (fuera de categoría, e.g., "las hojas rugosas de una zanahoria" en un espacio donde la zanahoria es una raíz).
- **Capa $V_i$ (Matriz de Verdad):** Matriz booleana de las relaciones afirmadas en la realidad.
- **Operación de Proyección Operativa:** $W_i^* = V_i \odot S_i$. Un hecho inyectado fuera de la máscara de sentido es estructuralmente invisible.

### 3.2 `TractatusKnowledgeMachine` (SSOT de Átomos)
- En `atoms/Filosofia/Tractatus_y_Ontologia/Triparticion_Wittgensteiniana_Sinnvoll_Sinnlos_Unsinnig.md`:
  - Se vincula $S_i = 1$ a *sinnvoll* y $S_i = 0$ a *unsinnig*.
  - Se asocia *sinnlos* a la eliminación de la diagonal tautológica $(W_i \otimes W_i^T) - \mathbf{I}$.
- En `atoms/Isomorfismo_Tractatus_Algebra/04_Forma_Logica_como_Matriz_Si.md`:
  - Se define la forma lógica (TLP 2.033, 2.18) como la matriz $S_i$ que restringe la combinatoria a priori antes de evaluar la verdad empírica.
- En `atoms/Computacion/Modelos_Datos_MEEL/WiGame_Contexto_y_Desambiguacion.md`:
  - Un WiGame es una tupla $(\text{ejes}, \text{relación})$ bajo un contexto local $W_i$, con cierre reflexivo-transitivo y árbol de contextos.

### 3.3 `matrix-shrdlu-spec/specs/matrix.md` y el Código Real
- En `matrix-shrdlu-spec/matrix/src/operational_model/core/truth_value.py`:
  ```python
  class TruthValue(str, Enum):
      TRUE = "true"
      FALSE = "false"
      UNKNOWN = "∅"
  ```
- En `matrix-shrdlu-spec/matrix/src/operational_model/core/fact.py`:
  - Todo `Fact` encapsula una `Proposition` con un `truth: TruthValue` y un diccionario de `evidence`.
- En `matrix-shrdlu-spec/specs/matrix.md:16`:
  - Serialización YAML de mundos: `Vi{1/0/∅}`, `Si{V/L/U}`.

---

## 4. Comparación Epistémica: ¿Basta TRUE/FALSE? ¿Qué Significa Ausencia?

### 4.1 La Corrección del Dueño
El dueño ha instruido categóricamente:  
> **«En G solo hay True/False, lo no sabido no está mapeado.»**

### 4.2 La Concordancia Estricta con el Tractatus
El análisis textual del *Tractatus* confirma con absoluta pureza la postura del dueño frente a las derivas de Matrix:

1. **La Verdad es Intrínsicamente Bipolar (TLP 4.023, 4.25):**  
   Wittgenstein no concibe grados intermedios de verdad ontológica. La proposición elemental es una figura de la realidad: o bien el estado de cosas se da en el mundo (Wahr / True / hecho positivo), o bien el estado de cosas no se da en el mundo (Falsch / False / hecho negativo, TLP 2.06). La realidad queda fijada a *«ja oder nein»*.
2. **Lo No Sabido No es un Valor de Verdad:**  
   En la lógica de predicados y en la ontología tractariana, el desconocimiento de un observador, la falta de datos en un corpus o la ausencia de ingestión no alteran la naturaleza de la proposición. El valor `UNKNOWN` inventado en `truth_value.py` es una contaminación de lógica trivalente de bases de datos relacionales (tipo SQL `NULL` o Kleene logic) que **no tiene cabida en una máquina de conocimiento tractariana**.
3. **Semántica de la Ausencia:**  
   - Si una proposición $(R\ a\ b)$ pertenece al espacio lógico admisible ($S_i = 1$) pero **no ha sido afirmada como verdadera ni como falsa**, simplemente **no está mapeada en el conjunto de hechos del contexto $W_i$**.
   - La ausencia de una coordenada en el grafo de hechos significa: **ausencia de juicio / no afirmado en este mundo**.
   - Ante una consulta sobre $(R\ a\ b)$, el motor evaluador no devuelve un valor de verdad `UNKNOWN`, sino un diagnóstico epistémico de la base de conocimiento: *«no mapeado / no afirmado en $W_i$»*.
   - Por tanto: **TRUE y FALSE bastan para todos los hechos mapeados.**

---

## 5. Errores de Traducción Detectados en las Propuestas de Matrix

Al contrastar los documentos y el código de Matrix con el texto primario de Wittgenstein, se constatan cuatro desvíos conceptuales graves:

### Error 1: Cosificación de `UNKNOWN` como Tercer Valor de Verdad
- **En Matrix:** `TruthValue.UNKNOWN = "∅"` se trata como un valor en pie de igualdad con `TRUE` y `FALSE` dentro de los hechos (`fact.py`).
- **En el Tractatus:** TLP 4.023 exige fijar la realidad a sí o no. El desconocimiento es ausencia de figura o ausencia de información en el sujeto, no una propiedad del mundo. Proyectar `UNKNOWN` en la ontología destruye el principio de bipolaridad tractariano.

### Error 2: Confusión de Uniformidad Empírica con Tautología (*Sinnlos*)
- **En `paper_v2/sections/03_proposed_representation.md:23`:**  
  El autor afirma textualmente:  
  *«the properties 'vegetable' and 'food' are true for all objects containing our $W_i$, that is, they are tautological under the Tractatus definition and are therefore meaningless (sinnlos)»*.
- **En el Tractatus:** **Esto es un error filosófico mayúsculo.**  
  Para Wittgenstein (TLP 4.46), una tautología es una verdad analítica formal a priori derivada exclusivamente de la combinación de operadores de verdad ($p \lor \neg p$). Que todas las verduras mapeadas en una verdulería sean alimentos es una verdad contingente empírica o una inclusión taxonómica; **jamás es una tautología en sentido tractariano**. Calificar una columna uniforme de unos en una matriz de datos como *sinnlos* demuestra una incomprensión de TLP 4.461–4.462.

### Error 3: Tratamiento de *Unsinnig* como Relleno de Ceros Matriciales
- **En Matrix:** Si una zanahoria no tiene hojas rugosas, se marca en la matriz $S_i$ con un cero o $\emptyset$, y se afirma algebraicamente que la celda es *unsinnig*.
- **En el Tractatus:** TLP 5.4733 señala que una proposición es *unsinnig* cuando sus signos no tienen función o significado asignado en el lenguaje. Si sabemos qué es una zanahoria y qué es tener hojas rugosas, la proposición "la zanahoria tiene hojas rugosas" no es una aberración sintáctica inaccesible: es empíricamente falsa en botánica, o bien viola las restricciones de tipo de un modelo formal. Convertir las restricciones de tipos de datos en la categoría tractariana de absurdo metafísico es una extrapolación excesiva de Matrix.

### Error 4: Indistinción entre Hecho Negativo y Ausencia de Hecho
- **En Matrix:** No se separa formalmente el registro de un hecho negativo comprobado (la negación explícita con evidencia, TLP 2.06) de la simple falta de una aserción en el corpus.

---

## 6. Consecuencias de Diseño para Kimun y la Capa G

De la resolución del dueño y la lectura canónica se desprenden los siguientes principios directores para la arquitectura de G:

1. **Modelo de Hechos Bipolar:**
   - La estructura de un hecho en `kimun.graph` es estrictamente `(fact (R a b) polarity evidence-trace)` donde `polarity ∈ {:true, :false}`.
   - Un hecho `:true` modela un estado de cosas positivo ($V_i = 1$).
   - Un hecho `:false` modela un estado de cosas negativo ($V_i = 0$, negación con soporte directo en la fuente, TLP 2.06).
2. **Espacio Lógico y Ausencia:**
   - Una relación $(R\ a\ b)$ que no ha sido afirmada como `:true` ni como `:false` simplemente **no existe en el índice de hechos del contexto**.
   - No se almacenan tuplas con valor "desconocido". El evaluador de consultas distingue entre:
     - `(eval (R a b) W_i) => {:result :true, :why trace}` (hecho positivo afirmado con soporte).
     - `(eval (R a b) W_i) => {:result :false, :why trace}` (hecho negativo afirmado con soporte).
     - `(eval (R a b) W_i) => {:result :unmapped}` (la proposición no está afirmada en $W_i$; lo no sabido no está en el mapa).
3. **Spec y Roadmap para Kimun Completo:**
   - Conforme a la instrucción del dueño, el roadmap de terminación no debe fragmentarse en "release local sin G" como si fuesen productos disjuntos. La especificación debe describir **Kimun completo**: Persistencia Estable (S), Modelos y Proyecciones (M), y Grafo Contextual Bipolar Trazable (G) como una sola arquitectura unificada.

---

## 7. Preguntas que Realmente Quedan al Dueño

Sin tomar decisiones unilaterales ni inventar contratos, se elevan al dueño las siguientes cuestiones estructurales sobre la capa G:

1. **Representación de Hechos Negativos en Fuentes:**  
   ¿Kimun admitirá hechos negativos explícitos (e.g. un texto que afirma "X no es dependiente de Y", generando `(R X Y)` con polaridad `false` y su span de anclaje), o Kimun opera primariamente sobre aserciones positivas dejando la falsedad a la inferencia de inconsistencias de modelo?
2. **Evaluación de Consultas sobre lo No Mapeado:**  
   Cuando una consulta evalúa una proposición $(R\ a\ b)$ dentro de un contexto $W_i$ y la coordenada no existe en el mapa: ¿el contrato del evaluador debe devolver `:unmapped` (distinguiéndolo formalmente de `:false`), o se aplica semántica de mundo cerrado contextual dentro del juego de lenguaje?
3. **Frontera del Evaluador G:**  
   ¿El evaluador contextual de proposiciones $(R\ a\ b)$ en mundos $W_i$ se implementa directamente como un módulo in-process en Clojure (`kimun.graph.evaluator`) o se preserva la opción de un protocolo desacoplado con un motor externo?

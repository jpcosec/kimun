# Análisis de G: Bivalencia Tractariana, Semántica de la Ausencia y Representación de la Falsedad

**Fecha:** 2026-10-13  
**Autor:** Agente AGY (revisión integrada tras la cross-review de Pi en [`revision-pi-tractatus.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/revision-pi-tractatus.md))  
**Ubicación:** [`runs/research/2026-10-13/concilio/g-profundo/agy-g-tractatus-corregido.md`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/agy-g-tractatus-corregido.md)  
**Fuentes primarias y locales contrastadas:**  
- *Tractatus Logico-Philosophicus*, edición en español con traducción, introducción y notas de Luis M. Valdés Villanueva, Editorial Tecnos / Alianza Editorial (ed. 2007).  
- Transcripción canónica en alemán: `wittgenstein/Matrix/Old/tractatus/truth_machine/tractatus_tree_de.json` (526 nodos; `structure_source: tractatus_formatted.md`, `text_source: TLP.json`).  
- Repositorio [`/home/jp/proyectos/wittgenstein`](file:///home/jp/proyectos/wittgenstein): `paper_v2/sections/`, `TractatusKnowledgeMachine/atoms/` y `matrix-shrdlu-spec/specs/matrix.md`.

---

## 1. Separación Estricta de los Cuatro Planos de Análisis

Para evitar confusiones entre principios filosóficos, notas de intérpretes, modelos computacionales heredados y decisiones de diseño de Kimun, el análisis se organiza en cuatro planos:

1. **Plano 1 (Texto primario de Wittgenstein):** Proposiciones originales en alemán y su traducción canónica por numeración decimal.
2. **Plano 2 (Comentarios y notas editoriales):** Exégesis de la tradición analítica (particularmente las notas de Valdés Villanueva sobre Frege, Russell y la bivalencia semántica).
3. **Plano 3 (Modelo computacional de Matrix / WiGame):** Implementación en Python de matrices $W_i = V_i \odot S_i$, `TruthValue` y `SenseValue`.
4. **Plano 4 (Arquitectura y propuesta para Kimun):** Contrato objetivo para el Kernel (S), Modelos (M) y Grafo contextual (G) en Clojure.

---

## 2. Plano 1: Hechos Textuales del Tractatus Logico-Philosophicus

### 2.1 Ontología del Mundo y de los Hechos
- **TLP 1.1:** *«Die Welt ist die Gesamtheit der Tatsachen, nicht der Dinge.»*  
  (El mundo es la totalidad de los hechos, no de las cosas).
- **TLP 1.12:** *«Denn, die Gesamtheit der Tatsachen bestimmt, was der Fall ist und auch, was alles nicht der Fall ist.»*  
  (Pues la totalidad de los hechos determina lo que es el caso y también **todo lo que no es el caso**).
- **TLP 2.06:** *«Das Bestehen und Nichtbestehen von Sachverhalten ist die Wirklichkeit. (Das Bestehen von Sachverhalten nennen wir auch eine positive, das Nichtbestehen eine negative Tatsache).»*  
  (El darse y no darse efectivo de estados de cosas [*Sachverhalt*] es la realidad. Al darse efectivo de estados de cosas lo llamamos también **hecho positivo**; al no darse efectivo, **hecho negativo** [*negative Tatsache*]).
- **TLP 2.061:** *«Die Sachverhalte sind von einander unabhängig.»*  
  (Los estados de cosas son independientes entre sí).

### 2.2 Semántica, Proposiciones y Bivalencia
- **TLP 2.1:** *«Wir machen uns Bilder der Tatsachen.»*  
  (Nos hacemos figuras [*Bilder*] de los hechos).
- **TLP 2.18:** *«Was jedes Bild... mit der Wirklichkeit gemein haben muss... ist die logische Form...»*  
  (Lo que toda figura debe tener en común con la realidad... es la forma lógica).
- **TLP 2.222:** *«In der Übereinstimmung oder Nichtübereinstimmung seines Sinnes mit der Wirklichkeit besteht seine Wahrheit oder Falschheit.»*  
  (En la concordancia o no concordancia de su sentido con la realidad consiste su verdad o falsedad).
- **TLP 4.022:** *«Der Satz zeigt seinen Sinn... Er sagt, dass es sich so verhält.»*  
  (La proposición muestra su sentido. Dice que las cosas están así).
- **TLP 4.023:** *«Die Wirklichkeit muss durch den Satz auf ja oder nein fixiert sein. Dazu muss sie durch ihn vollständig beschrieben werden. Der Satz ist die Beschreibung eines Sachverhaltes.»*  
  (La realidad tiene que quedar fijada por la proposición de modo que sólo quepan dos alternativas: **sí o no**. Para ello, la proposición tiene que describir la realidad por completo).
- **TLP 4.0621:** *«Dass aber die Zeichen „p” und „~p” das gleiche sagen können, ist wichtig. Denn es zeigt, dass dem Zeichen „~” in der Wirklichkeit nichts entspricht. Das Auftreten der Verneinung in einem Satze ist noch kein Merkmal seines Sinnes (~~p = p). Die Sätze „p” und „~p” haben entgegengesetzten Sinn, aber es entspricht ihnen eine und dieselbe Wirklichkeit.»*  
  (Es importante que los signos «p» y «~p» puedan decir lo mismo. Pues esto muestra que **al signo «~» en la realidad nada le corresponde**. El que en una proposición aparezca la negación no es todavía una marca característica de su sentido ($\sim\sim p = p$). Las proposiciones «p» y «~p» tienen sentido opuesto, pero les corresponde una y la misma realidad).
- **TLP 4.25:** *«Ist der Elementarsatz wahr, so besteht der Sachverhalt; ist der Elementarsatz falsch, so besteht der Sachverhalt nicht.»*  
  (Si la proposición elemental es verdadera, el estado de cosas existe; si la proposición elemental es falsa, el estado de cosas no existe).

### 2.3 Negación y Hechos Negativos en TLP 5.5151
- **TLP 5.5151:** *«Muss das Zeichen des negativen Satzes mit dem Zeichen des positiven gebildet werden? Warum sollte man den negativen Satz nicht durch eine negative Tatsache ausdrücken können? (Etwa: Wenn „a” nicht in einer bestimmten Beziehung zu „b” steht, so könnte das ausdrücken, dass aRb nicht der Fall ist.) Aber auch hier wird ja der negative Satz nur mittelbar durch den positiven gebildet. Der positive Satz muss die Existenz des negativen voraussetzen und umgekehrt.»*  
  (¿Debe formarse el signo de la proposición negativa con el signo de la positiva? ¿Por qué no habría de poder expresarse la proposición negativa mediante un **hecho negativo**? [Por ejemplo: si «a» no está en una determinada relación con «b», esto podría expresar que aRb no es el caso]. Pero también aquí la proposición negativa se forma sólo indirectamente a partir de la positiva. La proposición positiva tiene que presuponer la existencia de la negativa y viceversa).
- En TLP 5.5 / 5.502, Wittgenstein formaliza la negación como la aplicación de la operación de verdad $N(\bar{\xi})$ sobre proposiciones elementales, confirmando que la negación opera en el ámbito lógico del simbolismo y no introduce objetos nuevos.

### 2.4 Sinnvoll, Sinnlos y Unsinnig
- **Proposiciones con Sentido (*Sinnvoll*):** Tienen sentido porque trazan una partición posible en el espacio lógico y pueden ser verdaderas o falsas.
- **TLP 4.46 / 4.4611 (*Sinnlos* — Tautología y Contradicción):**  
  *«Tautologie und Kontradiktion sind sinnlos... Tautologie und Kontradiktion sind aber nicht unsinnig; sie gehören zum Symbolismus...»*  
  Carecen de contenido empírico contingente, pero son combinaciones veritativas legítimas en los límites del simbolismo lógico.
- **Loci de *Unsinnig* (Sinsentido / Pseudoproposiciones):**  
  En TLP, *unsinnig* no se define en 5.4733 (que sólo habla de expresiones sin sentido por falta de significado asignado), sino en:
  - **TLP 4.003:** *«Die meisten Sätze und Fragen... sind nicht falsch, sondern unsinnig.»* (La mayoría de las proposiciones filosóficas no son falsas, sino sinsentidos).
  - **TLP 4.1272:** *«unsinnige Scheinsätze»* (pseudoproposiciones que confunden conceptos formales con conceptos propios).
  - **TLP 6.53:** Demostrar que a ciertos signos de una formulación no se les ha dado significado lógico.

---

## 3. Plano 2: Clarificación Teórica: Bivalencia Semántica vs. Ausencia de Mapeo

Tras la revisión de Pi ([`revision-pi-tractatus.md §2–§3`](file:///home/jp/proyectos/kimun/runs/research/2026-10-13/concilio/g-profundo/revision-pi-tractatus.md)), es imperativo distinguir cuatro conceptos que no deben colapsarse:

1. **La verdad o falsedad de una proposición:** Es una relación semántica de concordancia o no concordancia con la realidad (TLP 2.222, 4.25).
2. **La negación formal $\sim p$:** Es una operación lógica en el simbolismo que invierte el sentido de la proposición positiva (TLP 4.0621, 5.5151).
3. **El hecho negativo (*negative Tatsache*):** Es el correlato ontológico objetivo en la realidad: el no darse efectivo de un estado de cosas (TLP 2.06).
4. **La ausencia de mapeo en el grafo:** Es una condición representacional de ingeniería en un sistema de información finito e incompleto.

### Bivalencia Lógica vs. Mundo Cerrado
- En el *Tractatus*, la realidad está fijada ontológicamente de forma completa por la totalidad de los hechos (TLP 1.12), y toda proposición con sentido es bivalente (TLP 4.023: fija a sí o no). En ese sentido teórico puro, el universo tractariano es completo.
- En Kimun, la base de conocimiento es un **grafo finito, parcial y construido a partir de fuentes documentales**. La decisión del dueño (*«lo no sabido no está mapeado»*) no es una tesis metafísica sobre el mundo, sino una **decisión representacional**:
  - Los hechos afirmados en el sistema tienen polaridad bivalente (`True` o `False`).
  - Lo que el sistema no ha registrado **no está mapeado**. La consulta emite un diagnóstico de cobertura (`:unmapped`), sin inventar un tercer valor ontológico de verdad ni asumir falsedad por omisión.

---

## 4. Plano 3: Diferencias Conceptuales de Matrix / WiGame

En el repositorio `/home/jp/proyectos/wittgenstein`, la formalización matricial presenta divergencias que fundamentan por qué Kimun no adopta su modelo directamente:

1. **Adopción de `TruthValue.UNKNOWN`:**  
   En `matrix/src/operational_model/core/truth_value.py`, Matrix definió `UNKNOWN = "∅"`, almacenándolo en el campo `truth` de la clase `Fact` (`fact.py`). La decisión del dueño para Kimun descarta explícitamente esta convención: la falta de información no se reifica como un valor de verdad de la proposición.
2. **Tratamiento de la Analiticidad como Tautología:**  
   En `paper_v2/sections/03_proposed_representation.md:23`, se describe una relación universal dentro de un contexto (e.g. `vegetable ⇒ food`) como "tautológica bajo la definición del Tractatus y por tanto sinnlos". En sentido tractariano estricto, una tautología (TLP 4.46) se deriva de la pura combinación de funciones de verdad ($p \lor \sim p$), no de axiomas o relaciones semánticas entre predicados. No obstante, dentro del cálculo particular de ese contexto $W_i$, la relación opera analíticamente.
3. **Máscara Sintáctica $S_i$ frente a *Unsinnig*:**  
   Matrix modela el sinsentido mediante una máscara booleana $S_i$ sobre coordenadas inadmisibles (`04_Forma_Logica_como_Matriz_Si.md`, `06_Absurdo_Unsinnig_como_Violacion_Sintactica.md`), filtrando operaciones inválidas mediante producto Hadamard $W_i^* = V_i \odot S_i$.

---

## 5. Plano 4: Propuesta e Implementación en Kimun

### 5.1 Estado de las Decisiones del Dueño
- **D0 Resuelto:** La identidad de un nodo es su lugar; el hash es su atributo de estado de contenido.
- **Bivalencia y Ausencia en G:**
  - Los hechos mapeados tienen valor veritativo `True` o `False`.
  - Lo que no se sabe **no está mapeado** en el grafo de hechos.
  - La respuesta de consulta ante una coordenada ausente en el contexto $W_i$ es el diagnóstico de cobertura `{:result :unmapped}`, nunca un tercer valor de verdad.

---

## 6. Preguntas Reales No Resueltas tras el Tractatus para el Dueño

Habiendo retirado las cuestiones ya resueltas (mundo cerrado y ausencia), restan dos preguntas técnicas de canonicalización y semántica formal que dependen de la decisión del dueño:

### Pregunta 1: Representación y Canonicalización de la Falsedad: `~(R A B)` vs. `(R A B)` con `truth = false`
Conforme a TLP 4.0621 (*«al signo "~" en la realidad nada le corresponde»*) y TLP 5.5151 (*«la proposición positiva tiene que presuponer la existencia de la negativa y viceversa; ¿por qué no habría de expresarse una proposición negativa mediante un hecho negativo?»*):
> **¿Cómo debe canonicalizarse y representarse un hecho negativo en el almacenamiento de Kimun?**
- **Alternativa A (Tupla canónica con atributo de verdad):**  
  La relación se almacena siempre en su forma atómica base `(R A B)`, y el hecho se califica mediante un atributo booleano de verdad (`truth = false` o `truth = true`).  
  *Consecuencia:* Existe una única clave canónica por coordenada relacional; simplifica la detección de contradicciones y el cierre de estados.
- **Alternativa B (Operador de negación en la expresión proposicional):**  
  La proposición contiene el operador de negación en su propia sintaxis formal `(~ (R A B))`, y el hecho se afirma como verdadero respecto a esa proposición negativa.  
  *Consecuencia:* Permite componer fórmulas complejas y encaja con la tradición de expresiones S, pero exige reglas de canonicalización para evitar claves redundantes ($\sim\sim p \equiv p$).

### Pregunta 2: Independencia de Sentido / Admisibilidad (*Sinn*) frente a Verdad/Falsedad (*Wahr/Falsch*)
Conforme a TLP 4.022 y 4.061, una proposición debe tener sentido antes de poder ser evaluada como verdadera o falsa; las formulaciones inadmisibles (*unsinnig*, TLP 4.003) no constituyen proposiciones en el espacio lógico:
> **¿Dónde y cómo debe residir el control de admisibilidad sintáctica ($S_i$) en la arquitectura de Kimun?**
- **Alternativa A (Gobernado en la Capa M vía Spec 16):**  
  La admisibilidad es una función exclusiva del tipado de modelos: las clases y selectores de M definen qué relaciones son válidas entre qué tipos. Lo que viola el modelo no puede ser ingestrado ni instanciado; la Capa G asume que todo lo que ingresa tiene sentido a priori.
- **Alternativa B (Máscara o Capa de Contexto $S_i$ explícita en Capa G):**  
  Cada contexto $W_i$ en la Capa G retiene su propia definición de espacio lógico admisible ($S_i$), verificando la admisibilidad de las proposiciones durante la inferencia y el ruteo de consultas entre contextos.

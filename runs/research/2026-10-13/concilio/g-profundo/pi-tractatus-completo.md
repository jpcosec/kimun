# Lectura estructurada del Tractatus completo (526 aforismos) — implicancias y límites para G

Autor: Pi. Eje D0/D-G (revisión profunda). Solo lectura; no edité docs/código/spec/roadmap ni
informes ajenos. Fuente alemana: `wittgenstein/Matrix/Old/tractatus/truth_machine/
tractatus_tree_de.json` (526 nodos; provenance en cabecera: `structure_source:
tractatus_formatted.md`, `text_source: TLP.json`), comparada con el EPUB español (Valdés
Villanueva, 2007). Este archivo cierra el eje y sintetiza `revision-pi-tractatus.md`.
Toda consecuencia para kimun va marcada **[interpretación kimun]**; los números son del TLP.

## 1. Grupo 1 — «El mundo es todo lo que es el caso» (7 nodos)

Centrales: **1.1** (el mundo es la totalidad de los *hechos*, no de las cosas), **1.12** (la
totalidad de los hechos determina lo que es el caso y también **lo que no es el caso**), **1.13**
(los hechos en el espacio lógico son el mundo).
**[interpretación kimun]** G es un grafo de hechos/proposiciones, no de cosas: un término solo
cuenta por su lugar en proposiciones. **Límite:** TLP piensa el mundo como totalidad cerrada; la
KB de kimun es un mapa parcial e incremental — la completitud de TLP es metafísica, no un requisito
de enumeración (ver §9).

## 2. Grupo 2 — Hecho, estado de cosas, figura, forma lógica (79 nodos)

Centrales: **2** (lo que es el caso, el hecho, es el *darse* de estados de cosas), **2.01/2.0272**
(Sachverhalt = configuración de objetos), **2.06** (el darse y no-darse es la realidad; hecho
positivo / **hecho negativo**), **2.061** (los estados de cosas son independientes), **2.1/2.11**
(nos hacemos figuras; la figura presenta la situación en el espacio lógico, el darse y no-darse),
**2.18** (forma lógica), **2.21/2.222** (la figura concuerda o no: verdadero/falso), **2.224**
(de la figura sola no se ve si es V o F).
**[interpretación kimun]** hay que distinguir tres niveles: `Tatsache` (hecho), `Sachverhalt`
(estado de cosas) y `Sachlage` (situación); y el hecho negativo (2.06) es el **no-consistir**, un
componente de la realidad, no un valor. **Límite:** la independencia de estados de cosas (2.061) no
se traslada sin más a contextos con reglas (implicaciones, taxonomías).

## 3. Grupo 3 — «El pensamiento es la figura lógica de los hechos» (3.1–3.5)

Centrales: **3.1** (en la proposición el pensamiento se expresa perceptiblemente), **3.2** (el
pensamiento se expresa con elementos del signo proposicional), **3.32** (el signo es lo perceptible
del símbolo), **3.3** (solo la proposición tiene sentido; **solo en el contexto de la proposición
tiene Bedeutung un nombre**), **3.4** (la proposición determina un lugar en el espacio lógico),
**3.5** (el signo proposicional aplicado y pensado es el pensamiento).
**[interpretación kimun]** la unidad de sentido es la proposición, no el nombre aislado: G debe
expresar hechos `(R A B) @ W_i`, no términos sueltos. El símbolo es una **posición** (lugar
contextual), el signo es lo perceptible → refuerza «hash = estado, ID = lugar» y P2 («todo es
contextual»). **Límite:** el espacio lógico de TLP es único y total; kimun lo **parte** en contextos
`W_i` locales, con ruteo explícito.

## 4. Grupo 4 — «El pensamiento es la proposición con sentido» (4.001–4.5)

Centrales: **4.001** (la totalidad de las proposiciones es el lenguaje), **4.003** (la mayoría de
las proposiciones filosóficas son **unsinnig**, no falsas), **4.01** (la proposición es figura y
modelo de la realidad), **4.022** (la proposición *muestra* su sentido y *dice* que las cosas están
así), **4.023** (la realidad queda fijada por la proposición a **sí o no**), **4.06** (solo por ser
figura puede ser V o F), **4.0621** (`p` y `~p` tienen sentido **opuesto** pero les corresponde
**una y la misma realidad**; al signo `~` no le corresponde nada), **4.0641** (la negación determina
un lugar lógico *fuera* del de la negada), **4.25** (elemental V ⇔ el Sachverhalt se da; F ⇔ no se
da), **4.4/4.5** (la proposición expresa sus condiciones de verdad; forma general del enunciado).
**[interpretación kimun]** True/False es propiedad de la **proposición con sentido**, no de la
realidad; la negación es una **operación** sobre proposiciones (no una entidad); y una falsedad
explícita no es lo mismo que una ausencia. **Límite y matiz central:** la bivalencia de 4.023/4.25
es **semántica** (toda proposición con sentido es V o F) y **no** implica que el mapa de kimun deba
ser finito ni completo (§9). Este es el bloque axial que el dueño citó; no sesga la lectura, pero
tampoco agota el Tractatus.

## 5. Grupo 5 — «La proposición es función de verdad de las elementales» (5.01–5.5)

Centrales: **5.01** (las elementales son los argumentos de verdad), **5.1/5.2/5.3** (todas las
proposiciones son resultados de operaciones de verdad; hay relaciones internas), **5.4** (no hay
«objetos lógicos» ni constantes lógicas), **5.5/5.502** (la negación es la operación `N(ξ)` que
niega todos los valores), **5.5151** (¿por qué no expresar la proposición negativa mediante un
**hecho negativo**?; aun así la negativa se forma indirectamente de la positiva y ambas se
presuponen), **5.6** (los límites de mi lenguaje son los límites de mi mundo).
**[interpretación kimun]** G debe construirse sobre **hechos elementales** y cerrarse bajo
operaciones de verdad; no hay tercer valor; las relaciones `R` no son objetos sino posiciones.
**Límite:** el TLP deja **programático** qué es una proposición elemental (5.55–5.5571); kimun debe
fijar su vocabulario `L_i` (documento `source`) porque el texto no lo hace por él.

## 6. Grupo 6 — Forma general, lógica, matemática, límite (6.001–6.5)

Centrales: **6.001** (todo enunciado es aplicación sucesiva de `N`), **6.1** (las proposiciones de
la lógica son **tautologías**), **6.12/6.2** (a priori; la matemática, ecuaciones/esquemas),
**6.3** (fuera de la lógica todo es accidente), **6.4** (todas las proposiciones tienen el mismo
valor), **6.5** (a una respuesta inexpresable corresponde una pregunta inexpresable: el enigma).
**[interpretación kimun]** tautología y contradicción son *sinnlos* (4.461) y **no deben entrar al
mapa como hechos**; la lógica no aporta contenido. **Límite:** lo ético/estético y el sentido del
mundo (6.4x) quedan **fuera del decir**; G formaliza lo decible, no lo que solo se muestra.

## 7. Grupo 7 — «De lo que no se puede hablar, hay que callar» (1 nodo)

Central: **7**. Es la frontera del decir; no un teorema sino el límite de todo el edificio.
**[interpretación kimun]** G debe modelar **lo que se puede decir** (hechos anclados y derivados) y
marcar el borde: no intentar formalizar el sentido del mundo ni la ética como hechos.

## 8. Síntesis de `revision-pi-tractatus.md` (control de calidad)

- **Atribución:** *unsinnig* es de 4.003, 4.1272 y 6.53 — **no** de 5.4733 (que dice «keinen
  Sinn»). La cita de 4.4611 es literal.
- **Bivalencia ≠ mundo cerrado:** 4.023/4.25 (semántica) y 1.12/2.06 (ontología completa) son
  planos distintos; «no mapeado» es decisión representacional de kimun.
- **No colapsar** (i) proposición falsa, (ii) `~p`, (iii) hecho negativo (2.06), (iv) ausencia.
  4.25 los correlaciona para la elemental; 4.0621 da sentidos opuestos; 2.06 es el lado ontológico.
- **Preguntas ya contestadas:** ausencia = no sabido / no mapeado; **no volver a preguntar** si
  ausencia = False ni asumir mundo cerrado.
- **Sobreafirmaciones retiradas:** título «errores de traducción» para desacuerdos conceptuales;
  «contaminación SQL/Kleene»; «error filosófico mayúsculo» sobre una inclusión analítica del modelo;
  contraejemplo «zanahoria» (es cruce de categorías, y el propio repo lo define como violación
  sintáctica); llamar «canónica» a una arquitectura propuesta.

## 9. Matiz: TLP **no** implica un mapa finito y completo

El Tractatus afirma que la realidad es la totalidad de los hechos (1.12, 2.06) y que toda
proposición con sentido es V o F (4.023, 4.25). De ahí **no** se sigue que kimun deba enumerar todos
los hechos ni que su mapa sea finito: (a) la completitud tractariana es **ontológica**, no
epistémica; (b) la totalidad de las proposiciones elementales no está dada y queda programática
(5.55–5.5571); (c) el propio TLP admite el no-decir (6.4x, 7). Por eso **[interpretación kimun]**:
una proposición ausente del mapa es **no establecida / no afirmada**, no un tercer valor de verdad,
y el mapa no se lee como mundo cerrado. La bivalencia rige **dentro** de los hechos mapeados; la
incompletitud es del mapa, no del mundo.

## 10. ¿Hace falta otra pregunta al dueño?

- **Ausencia = False:** ya contestada («lo no sabido simplemente no está mapeado»). **No se
  vuelve a preguntar.**
- **Sí hace falta una pregunta, distinta:** cómo se representa una **falsedad explícita**. El TLP
  dice que `p` falsa y `~p` verdadera comparten realidad pero tienen **sentido opuesto** (4.0621) y
  que la negación es derivada del positivo (5.5151, 5.5/5.502). ¿La identidad de un hecho incluye
  la **forma/sentido** de la proposición (distinguir «`p` falsa» de «`~p` verdadera») o se colapsa a
  un booleano? ¿Se reifican **hechos negativos** como hechos propios (2.06) o quedan fuera del
  modelo? Es decisión representacional de kimun, no la fija el Tractatus.
- **D0 (sin cambios):** sigue abierta la **única ambigüedad semántica** ya señalada en `pi-d0.md
  §5` — si un ID de lugar **sobrevive a un rename/move** (posicional vs nominal). Ausencia y falsedad
  no se mezclan con esto.

Guardado.

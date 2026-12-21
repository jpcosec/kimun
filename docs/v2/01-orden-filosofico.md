---
estado: vigente
posee: objeto persistido, capas S/M/G y garantías
fuentes: [00-nucleo.md, principios.md]
al: 2026-12-21
---

# SLDB v2 — Orden filosófico

> De dónde se decanta la arquitectura. Este documento no describe mecanismos;
> describe qué es el objeto que se persiste y qué garantías tiene sentido pedirle.
> El sustrato que lo construye está en `02-sustrato-computacional.md`.

> Dónde vive cada cosa hoy: núcleo en `00-nucleo.md` y `principios.md`; identidad y continuidad
> en `14 §21`; autoridad por clase de hecho en `14 §2` y `§19`; estado en `05-estado.md §1`.

---

## 1. Es una base de datos sobre lenguaje, no sobre documentos

El objeto de kimun no es el documento. La unidad no es el documento sino **el lenguaje estructurado a
cualquier escala**: documento, sección, párrafo, oración, símbolo. La representación debe
*poder* llegar hasta la unidad más básica —símbolos y gramática por el lado estructural,
hecho y relación por el lado semántico— sin obligar a materializarla.

Un documento pasa a ser una de las muchas formas de indexar ese lenguaje.

## 2. Signo y símbolo (Tractatus)

El sustrato conceptual es el de Matrix / Tractatus Knowledge Machine:

- **Signo**: el medio perceptible. Un texto, un token, un bloque de Markdown, una
  celda de PDF. Un hecho puede expresarse con muchos signos.
- **Símbolo**: el signo *dentro de un espacio lógico*, en un contexto suficientemente
  determinado para distinguirlo de otros. "El cielo es azul" es un símbolo; las frases
  A, B, C, Z que lo expresan son signos.
- **Hecho**: una relación entre símbolos que es verdadera o falsa *respecto de la
  realidad* dentro de un contexto `W_i`.

La consecuencia arquitectónica es directa: **el nodo es el símbolo, no el signo**. El
grafo no tiene un nodo "el cielo es azul en el texto A"; tiene un nodo "el cielo es azul"
que A, B, C y Z referencian. Muchos signos → un símbolo. Un nodo está indexado por
distintos árboles.

## 3. S / M / G como capas del modelo persistido

El ecosistema Hum ya define la trinidad (`SMG_DEFINITIONS.md`); la trinidad es el modelo de lo que kimun lee y sintetiza:

| Capa | Qué contiene | Qué es en el kernel |
|---|---|---|
| **S** — Surface | signos: texto, spans, árboles sintácticos concretos, anclajes a lo externo | nodos de superficie + árboles-índice de documento |
| **M** — Meaning | símbolos: proposiciones en forma canónica, forma lógica | nodos de significado + `binding` desde S |
| **G** — Graph | hechos validados en un contexto `W_i`; triples; matrices de verdad/sentido | nodos de hecho + `projection` desde M |

S, M y G no son tres almacenes que se exportan entre sí: son tres clases de nodo y tres
familias de índice sobre el mismo sustrato (las declaraciones y lo que se lee de las fuentes).

## 4. Principios

1. **La realidad vive en las fuentes; kimun ve, sintetiza y genera.** Ningún formato externo
   (Markdown, Lisp, YAML, PDF) es autoridad por sí mismo: se lee hacia las declaraciones y se
   proyecta desde ellas (`00-nucleo.md`, `principios.md`).
2. **La identidad de un nodo es semántica.** Dos signos idénticos son el mismo nodo; dos símbolos
   con la misma forma canónica son el mismo símbolo. El hash detecta mutaciones, no identifica
   (`14 §21`). La identidad *a través de ediciones* no es identidad: es **sucesión**, y se
   registra, no se adivina.
3. **Los árboles son índices.** Documento, sección, taxonomía, árbol sintáctico, contexto
   `W_i`: todos son conjuntos de aristas. Un nodo tiene un padre *por árbol*, no un padre global.
4. **Lo derivado es reconstruible y no tiene autoridad.** Índices, caches, embeddings,
   proyecciones, parses lingüísticos: todo se recalcula desde las fuentes.
5. **Lo determinista es canónico; lo que sale de un motor es proyección; lo que afirma
   alguien es transacción.** Fronteras de grafema/palabra/oración (Unicode UAX #29) y
   markup son deterministas. Sintaxis, morfología y extracción de hechos dependen de un
   motor y una versión. Una relación afirmada por un humano o un agente tiene autor.
6. **La herramienta sabe sus límites, y los límites se declaran.** No todo lenguaje
   estructurado interesa como dato. La clase de direccionabilidad de un nodo
   (`structural`, `opaque` o `external`) **la declara cada caso o modelo**; no se deriva
   de su `kind` ni hay un a priori. El árbol es recursivo: un bloque puede tener adentro
   otro lenguaje, y adentro de ese otro más (un Markdown con un bloque Python con un
   docstring en Markdown…), y todo es grafo de la misma forma. Que un nodo sea opaco es
   una decisión del modelo: el bloque se conserva entero, se ancla entero y su contenido
   es texto. Si el modelo declara bajar, el contenido se vuelve a parsear con su
   gramática y sus partes son nodos que se operan y se anclan (`04` §7.1).

## 5. Qué garantías tiene sentido pedir

La reversibilidad del modelo canónico sobre las superficies **se va a romper**, y el
diseño debe asumirlo en vez de prometerla:

- **Dentro de S**: `texto ↔ árbol sintáctico concreto` es reversible por construcción
  (cada byte pertenece a un nodo). Garantía fuerte.
- **S → M**: es un *mapeo bajo contexto*, determinista dado `(signo, W_i, motor)`, pero
  el mismo signo mapea a símbolos distintos en contextos distintos ("gift" en inglés y
  alemán). Garantía condicional, con evidencia.
- **M → S**: **nunca es una inversa.** Un símbolo tiene N signos; elegir uno es generar
  (*deconversion*), no invertir. No hay garantía de round-trip, por diseño.
- **M → G**: consolidación validada (sinnvoll / sinnlos / unsinnig). Un hecho en G
  conserva vínculo indestructible con su origen en S.

La garantía que sí se puede sostener, y que sustituye a "round-trip exacto", es:

> **Reversible en S, trazable a través de S → M → G, generativo de vuelta.**

Lo que hay que exigir en lugar de reversibilidad es **transparencia** ("qué está anclado
en qué") y **detección de mutaciones**. Ambas se obtienen comparando hashes de lo anclado contra la fuente (`git` a nivel de archivo,
anclas dentro del archivo): de forma exacta, sin heurísticas.

## 6. Dónde termina la tokenización

Por debajo del párrafo, el árbol deja de servir como estructura única: oraciones,
sintaxis y menciones **no anidan** con el markup (un énfasis puede cruzar dos oraciones;
una entidad puede estar partida por un `Strong`). Son jerarquías superpuestas sobre la
misma secuencia de caracteres.

La respuesta es *stand-off annotation*: la hoja canónica es la secuencia de símbolos de
un párrafo, y todo lo demás —markup inline, oraciones, tokens, sintaxis, menciones,
hechos— son capas de spans tipados sobre ella. Por eso "es solo tokenización" es cierto
en la base y falso en el borde: la base es una secuencia con offsets; el trabajo está en
(a) el emisor inverso-correcto por formato, (b) el modelo estructural neutro entre
formatos (referencia: el AST de pandoc, con `Raw` como escotilla), y (c) la sucesión de
nodos a través de ediciones.

## 7. Bucle autopoiético

Los estados de anclaje `drifted` y `orphan` (ver `02`) son exactamente los eventos que
el ciclo D de SMG (G/M → S) debe convertir en registros nuevos en S: preguntas, tareas,
alertas. La detección de mutaciones no es solo integridad; es la señal que cierra el
bucle de mantenimiento del conocimiento.

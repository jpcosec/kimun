---
estado: vigente
posee: principios, contrato objetivo y decisiones del modelo (borrador estable 2026-10-08)
fuentes: [principios.md, 00-nucleo.md]
al: 2026-12-21
---

# kimun — El grafo como juego del lenguaje: principios y autoridad

> **Corrección del dueño, 2026-11-14 — dirección vigente para la frontera S–M.**
> Kimun cumple una función de sistema nervioso en un sistema autopoiético de conocimiento:
> sensoriza documentos y código, detecta mutaciones de topología y, eventualmente, acciones,
> para permitir regulación y otras acciones. Merkle es el mecanismo de sensorización.
> La identidad del nodo **no es el hash ni su anclaje estructural en la topología**.
> Debe permitir identificar las topologías marcadas y seguir sus cambios en el tiempo,
> con niveles de abstracción. Su definición y representación técnica siguen por elaborar;
> esto sustituye la propuesta de §21 «identidad = lugar» y no aprueba CAS, UUID ni otra codificación.
> Las verificaciones requeridas son: (1) lo marcado no cambió respecto de la huella registrada,
> afirmación que deja de sostenerse ante una mutación; (2) si se incorpora marcar ejecuciones,
> verificar la verdad del resultado. El contrato preciso de ejecuciones queda por especificar.
> El trabajo actual está entre **S (texto como signo) y M (desacople estructural/semántico)**;
> solo con esa base se aborda G, el conocimiento. Esta corrección no fija una lógica de verdad de G.
> Revisión solicitada al concilio: `runs/research/2026-11-14/concilio/`.

> **Precisión posterior del dueño, 2026-11-14 — unidad, relaciones y heartbeat.**
> La unidad es un **nodo con identidad propia**, un espacio mínimo donde convergen varias
> dimensiones. Su valor proviene de las relaciones que pueden declararse sobre ella:
> jerárquicas, horizontales, métricas y/o recursivas (herencia, temporales, secuenciales).
> El sistema está concebido para trabajar con LLMs: cada unidad tiene sentido relacional
> discreto, semántico y estructural, además de **embeddings continuos**.
> **Autopoiesis y VSM aplican al sistema, no a la unidad**; la unidad permite recursión.
> Queda retirada como definición general la propuesta del concilio que exigía a cada unidad
> ser una elaboración/pregunta con ciclo propio de revisión.
> El dueño propone un **daemon cuya única función es el heartbeat para recalcular señales**:
> un momento de autopercepción. El sistema es asíncrono: mutaciones, señales externas y
> respuestas a acciones provocadas internamente pueden activar respuestas.
> La representación de identidad, relaciones y embeddings, y los contratos operativos del
> heartbeat y de activación, siguen por especificar; esta dirección no implica implementación.

> **Aclaración del dueño, 2026-11-14 — dos etapas.** «Realidad y hecho son cosas
> distintas»: **(1) anchoring; (2) el hecho detectado**. El valor de verdad
> de una proposición está en su relación con la realidad. El dueño propone
> representar una proposición como `(R A B)`, donde `R` relaciona hechos `A`
> y `B`; esa recursión es el modelo de kimun, no una transcripción literal
> del *Tractatus*. Zettelkasten orienta la separación entre referencia a la
> fuente y ficha direccionable que participa en una red de vínculos. La huella
> comprueba vigencia del anchor; no fija por sí sola la verdad del hecho.
> La separación conceptual de D0 queda aclarada. Siguen por especificar la
> identidad positiva y continuidad de los nodos y el contrato entre etapas.
> Lectura cruzada: `runs/research/2026-11-14/concilio/brief-d0-dos-etapas.md`
> y los tres informes `d0-dos-etapas-{claude,agy,pi}.md`.

> **Contrato S–M.** D0 no es una pregunta pendiente al dueño: las tres notas de arriba ya fijan las
> premisas, y el concilio derivó de ellas el contrato de identidad y continuidad para S–M
> (`§21`; completo en `runs/research/2026-11-15/concilio/d0-contrato-sintesis.md`). Sus reglas son
> inferencias del concilio, no texto del dueño. Donde este documento dice que algo «espera a `D0`»,
> léase: espera a `K1`, su implementación. La base de la recursión de `(R A B)` y la lógica de
> verdad siguen siendo de G.

> **Alcance de autoridad.** Fija lo que kimun es y ordena el documento separando **contrato objetivo**,
> **estado implementado** y **decisiones abiertas (`D0`, `D-G`)**. **Revisa** `01 §4` (autoridad por
> clase) y `12 §3` (wittgenstein como productor y evaluador de la capa G, no almacén).
> Donde otro documento diga lo contrario, este gana (`docs/v2/README.md`). Límite declarado por el
> dueño: motor AST-first para tratar texto, código y otros archivos como conocimiento; conocimiento =
> colección de proposiciones `(R A B)`; Clojure.
>
> Insumos: spikes R1 (Datalog en bb), R2 (tree-sitter como pod) y R3 (`16-modelos-como-subgrafos.md`),
> `wittgenstein/matrix-shrdlu-spec/specs/{SPEC,matrix,grounding,provenance}.md` y
> `docs/v2/tests/wittgenstein-manifest.md`.

> **Cómo leer este documento (reordenado por tema, DOC1 / F18).**
> Se conservan las secciones numeradas `## 1.`–`## 21.` para mantener válidas las citas del
> repositorio y de los tests, pero se agrupan en **seis temas** según su estatuto:
>
> | tema | secciones | qué contiene |
> |---|---|---|
> | **I. Principios y arquitectura de tres capas** | `§1`, `§16`, `§19`, `§2` | Principios rectores `P1–P15`, integración de `P13–P15`, separación caché / ambiente / grafo y autoridad por clase S / M / G |
> | **II. Documentos, clases, anclaje vs. generación** | `§18`, `§9`, `§7` | Clases e instancias, modelos como tipos de subgrafo (especificados en `16`) y anchors |
> | **III. Identidad del nodo y frontera S–M (`D0`)** | `§21` | Contrato S–M derivado por el concilio (2026-11-15); implementación pendiente (`K1`) |
> | **IV. El juego del lenguaje en la capa G (`D-G`)** | `§3`, `§4`, `§5`, `§6`, `§8`, `§11` | Contextos `W_i`, recursión `(R A B)` y jerarquía, sentidos × verdad, conflicto lógico, evaluación en dos etapas y protocolo de motores; `§5` y `proposed` en revisión (`D-G`) |
> | **V. Estado implementado vs. contrato objetivo** | `§12`, `§13`, `§14`, `§15` | Decisiones con estrato, dueño y evidencia, etapas, promesas y revisiones a otros docs |

---

# Tema I — Principios rectores y arquitectura de tres capas (`§1`, `§16`, `§19`, `§2`)

## 1. Principios rectores

Son del dueño; el resto del documento los despliega. Reúne los principios `P1–P12`
y `P14–P15`, conciliados con las decisiones `34–38`. Los números de principio no se reutilizan.

- **P1 — Juego del lenguaje.** El grafo es una estructura simbólica evaluable sobre un mundo de
  conocimiento. Evalúa "su realidad" contra principios rectores que llegan por **instrucción** al
  grafo o por **ingesta de documentos marcados como `source`**. *(Estrato: Contrato objetivo.)*
- **P2 — Todo es contextual** (para el dueño, "el principio 1 de todo": rige sobre los demás). No
  hay hechos ni símbolos universales: toda KB está circunscrita a un contexto `W_i`. Los contextos
  son **ruteables** entre sí por proyecciones y equivalencias promovidas, nunca por coincidencia de
  cadenas. *(Estrato: Contrato objetivo.)*
- **P3 — `(R A B)` por conveniencia, con jerarquía.** Representamos todo como `(R A B)`, pero `R`,
  `A` y `B` son instancias de árboles jerárquicos (la recursión del dueño en `2026-11-14` modela
  proposiciones donde `R` relaciona hechos `A` y `B`, no como transcripción literal del *Tractatus*).
  Las propiedades algebraicas de `R` (transitiva, conmutativa, biyectiva…) **dependen del
  contexto**: `comparte` es transitiva en "el agua comparte liquidez con la bencina" y no lo es
  en "Juan comparte con Pedro". *(Estrato: Contrato objetivo.)*
- **P4 — Sin contradicciones dentro de un contexto.** La estructura no admite errores lógicos
  internos (categorías de sentido). Si dos fuentes chocan en un mismo contexto, queda **marcado
  como conflicto lógico** y el sistema pide desambiguación: contextos distintos, o una fuente
  equivocada. Nunca se resuelve en silencio. *(Estrato: Contrato objetivo.)*
- **P5 — Anchors con hash.** Los punteros del grafo sobre la base documental son *anchors*; cada
  uno lleva la huella del source evaluado. Si el source cambia, la huella deja de sostener vigencia
  y lo derivado o anclado entra en reconciliación. (Sobre su relación con la identidad, ver `§21` y `D0`.)
  *(Estrato: Parcialmente implementado: anclas declaradas con `declare anchors` y git para el nivel de archivo; la verificación en G es Contrato objetivo.)*
- **P6 — Indexación estructural completa.** El documento se indexa estructuralmente
  (tree-sitter), delimitando qué de la estructura se ancla (`§18`). Sobre ese anclaje
  emergen las clasificaciones y proyecciones semánticas. **El LLM no inventa: archiva.**
  *(Estrato: Mecanismo CST/bloques implementado en S1/S2; anclaje completo espera K1/D0 y M1.)*
- **P7 — Evaluar en dos etapas y justificar.** Una proposición se evalúa contra la KB recorriendo
  el grafo (consulta) y por álgebra booleana sobre matrices por contexto (`§8`). Toda respuesta puede
  trazarse hasta su justificación. *(Estrato: Contrato objetivo, Etapa C.)*
- **P8 — Anchors de evaluación.** Un anchor puede ser una referencia textual, o una evaluación
  "en código" o "en prompt" sobre el texto. El tipado de documentos es flexible: encuentra la
  sección que interesa en documentos de largos distintos; la estructura de interés es una
  **abstracción sobre el AST**, no el AST crudo. *(Estrato: Contrato objetivo; selectores especificados en `16-modelos-como-subgrafos.md`.)*
- **P9 — Matrices binarias por contexto.** Cada `W_i` de `(R A B)` se materializa para evaluar como
  matrices booleanas por relación (`A × B`), nunca `p×p` global: las operaciones booleanas
  (producto, cierre) salen casi instantáneas, y con GPU más. Sigue siendo un grafo sobre texto.
  *(Estrato: Contrato objetivo, Etapa C.)*
- **P10 — Modelo = tipo de subgrafo estable.** La noción de "modelo" de SLDB deja de ser una
  plantilla dura única para leer y escribir y pasa a separarse en modelos de **anclaje** y
  de **generación** como clases con herencia y selectores estructuralmente estables sobre el AST
  (`§18`, desarrollado en `16-modelos-como-subgrafos.md`). Qué es estable lo proponen motores o
  clustering y lo promueve una decisión registrada. *(Estrato: Contrato objetivo especificado en M1; v1 template sigue implementado como caso especial hasta migrar.)*
- **P11 — No todo es igual de indexable.** Lo menos estructurado se indexa, pero cuesta más
  (motores). Los embeddings sobre anchors dan una ubicación continua / pseudo-estable de
  co-ocurrencia, útil a escala; **co-ocurrencia ≠ `(R A B)`**. *(Estrato: Contrato objetivo.)*
- **P12 — Tierra firme.** Primero la capa S funcionando bien; después una arquitectura sostenible;
  al final completar. Se aprovecha lo que existe y está probado (si el grafo resulta ser Datalog
  sobre Clojure, bienvenido). Clojure da inmutabilidad, herencia (`derive`/`isa?`) y homoiconicidad
  para instrucciones declarativas. *(Estrato: Principio rector operativo vigente.)*
- **P14 — Hechos comprimidos en vocabulario interpretable.** Un hecho puede serializarse en forma
  compacta no gramatical siempre que un humano o un LLM la entiendan y se **reconstruya
  determinísticamente** en el idioma original. El diccionario corto es **otro grafo**, operable
  como cualquier grafo y **diferenciable por contexto** `W_i` (decisión 36). La huella canónica se
  calcula siempre sobre los ids canónicos, nunca sobre la forma comprimida (`identidad ≠ almacenamiento`).
  *(Estrato: Contrato objetivo.)*
- **P15 — Todo hecho se mapea a `(R A B)` y admite embedding multilingüe.** Todo hecho se proyecta
  a una o varias formas `(R A B)` y su embedding persistido se calcula sobre una verbalización
  determinista de la forma canónica rendida con los signos de su contexto, **sin idioma fijo ni
  plantilla declarada**, mediante un modelo **multilingüe** (decisión 38: que `dog`, `perro` y `hund`
  caigan en la misma vecindad es un test exigido al modelo, no algo fijado por kimun). Clave de
  caché del derivado: `(id del hecho, motor, versión)` (decisión 37). *(Estrato: Contrato objetivo;
  corrige la hipótesis inicial de una plantilla fija.)*

## 16. Integración de P13–P15 e implicaciones de escritura (adenda 2026-10-08 integrada)

> **Estado de la adenda `§16`.** Sus principios `P14` y `P15` están en `§1` y su desarrollo normativo en `§4`
> (P14 / decisión 36) y `§7` (P15 / decisión 38). Esta sección fija las implicaciones de escritura.

- **Transversales de primera clase (decisión 34):** pack mínimo de autodescripción de kimun
  para cubrir texto, código y otros datos: clase de datos, procedencia (`source`/tier), contexto
  `W_i` y kimun mismo. Quien afirma pertenencia puede ser un selector o un actor (el humano
  conserva autoridad máxima, decisión 35). *(Contrato objetivo.)*
- **Vocabulario compacto por contexto (`P14`, decisión 36):** regla local a cada contexto `W_i`, no
  global ni por store; los diccionarios viven como grafos. *(Contrato objetivo.)*
- **Embeddings multilingües (`P15`, decisión 38):** reemplaza explícitamente el borrador de `Q13`
  ("idioma fijo + plantilla por relación en el vocabulario"); no hay idioma fijo ni plantilla en el
  vocabulario. *(Contrato objetivo.)*
- **Implicaciones para la escritura (decisiones 33 y 37):** la unidad de escritura es la **acción**
  (registro de actividades de `journal`); lo persistido son declaraciones, no árboles derivados ni
  índices; los índices (`Datalog`, vectores, búsqueda) son cachés derivadas, y la compresión de
  almacenamiento (`P14`) nunca altera las huellas sobre la forma canónica. *(Contrato objetivo.)*

## 19. Caché, ambiente y grafo

Principio del dueño. Kimun separa **tres capas** con reglas distintas:

| capa | contiene | regla |
|---|---|---|
| **caché** | árboles concretos, bloques, campos extraídos, índices (`Datalog`, vectores, búsqueda) | **derivado**: se recalcula desde fuente + contrato y se puede borrar sin perder conocimiento |
| **ambiente** | los archivos y su estructura anclada (texto, código y, a futuro, datos) | **no se copia**: git dice qué archivo cambió; dentro de un archivo solo importa lo anclado (`declare anchors`) |
| **grafo** (paquete aparte, sobre la base) | modelos (anclaje y generación), clases y herencia, capa G (hechos, contextos) y todo lo que vive **solo** en el grafo | **es el conocimiento**; se ancla al ambiente a través de las huellas |

Reglas normativas:

1. Hay cosas que viven **solo en el grafo** y cosas que **se leen del texto**; cada una se lee de su
   lugar. La huella comprueba si lo leído del texto sigue vigente.
2. Los hashes existen para **detectar mutaciones sin guardar el contenido**: si el ambiente cambió,
   se sabe y se reconcilia; no se guarda una copia verbatim «por si acaso». Borrar una caché exige
   registrar el contrato de parse/selector que la produjo, para distinguir cambio de fuente de
   cambio de parser o gramática.
3. El grafo es un **paquete aparte** de la base de kimun: la base no depende de modelos ni de G; el
   grafo depende de la base (decisión 43).

## 2. Capas y autoridad

La autoridad **se parte por clase** (decisión 21).
Leído junto con `§19` y la aclaración de **dos etapas (`2026-11-14`)**, distingue el soporte del signo
(capa **S**), la estructura indexable (capa **M**) y el hecho afirmado en contexto (capa **G**):

| capa | qué es | autoridad | dónde vive | reconstruible / verificación |
|---|---|---|---|---|
| **S** bytes | el texto tal cual | **el archivo**; git es su historia | el archivo; kimun guarda como mucho un ancla externa `{:locator :sample :fingerprint}` | no aplica: es la fuente |
| **M** estructura | árbol de posiciones y proyecciones estructurales (etapa 1: *anchoring*) | **la caché verificable**, por determinismo bajo contrato de parse | se recomputa del archivo | sí, por parse determinista verificable contra la huella (identidad: `§21`) |
| **G** hechos | `(R A B) @ W_i` (etapa 2: *hecho detectado*) con procedencia y sentido × verdad (`§5`) | **el paquete del grafo** + documentos `source` de decisiones humanas | grafo (nodos/aristas con evidencia) + índice booleano por contexto (derivado) | lo proyectado sí (motores); lo afirmado humanamente se reconstruye desde documentos de decisión |

Regla que lo resume: **canónico ≠ persistido.** Un parse determinista es canónico *y* reconstruible;
no hay que guardarlo completo, hay que poder verificarlo. La huella comprueba vigencia
del anchor en la etapa 1 (**anchoring**); no fija por sí sola la verdad del hecho en la etapa 2 (`§5`, `§21`).

---

# Tema II — Documentos, clases, anclaje vs. generación (`§18`, `§9`, `§7`)

## 18. Clases, instancias e indexación (2026-10-08)

Principio del dueño (decisiones 41–42); gobierna los modelos (actualiza `§9`). Detalle de diseño en `docs/v2/16-modelos-como-subgrafos.md` (**Spec 16 / `M1`**,
redactado en Etapa A; implementación dependiente de `P1` y `K1`):

1. **Todo documento es instancia de una clase.** No hay documentos sin clase.
   - **Documento genérico:** su clase es la estructura que da tree-sitter, cortada a una granularidad
     declarada (perfil de indexación por tipo de archivo). Ejemplo en código: clases, funciones y
     variables globales, no variables locales. *(Estado implementado: `K3` cerrado en `076be35b` y
     `43d9db6d` (`runs/subagents/2026-11-14-K3/`, `2026-11-14-K3-untrack/`) registra documentos sin
     modelo bajo `generic/md` con `untrack|delete` y resolución conjunta con tipados; perfiles finos
     por tipo de archivo y código especificados en Spec 16 / `M1`.)*
   - **Documento gobernado:** instancia de una clase común (un modelo); de una clase salen muchos
     documentos. *(Modelos de subgrafo: Spec 16.)*
2. **Lo que no calza se resuelve por herencia**, no forzando el árbol: `documento.resumen.resumen_tecnico`
   hereda de `resumen` y agrega lo suyo. La jerarquía es un dato (Clojure
   `derive`/`isa?`) e inmutable. *(Estado: diseñado en Spec 16 `M1`, con fixtures en `test/fixtures/models/spec16_examples.edn`.)*
3. **Una clase cambiada es otra clase.** Las clases son inmutables: la clase con que se clasificó un
   documento sigue existiendo, y el documento sigue siendo instancia suya hasta que se reclasifique
   explícitamente. No hay "texto viejo" que recuperar: el documento se lee bajo el contrato con el que
   se escribió. Spec 16 proyecta esta misma inmutabilidad al descriptor de anclaje/generación.
4. **No todo el texto se indexa.** Lo que se infiere de *modelo + contexto* (fórmulas de cortesía,
   "se despide atentamente Juanito Pérez", azúcar estilístico) se queda en el archivo y **no entra al
   grafo**. Indexar es elegir qué de la estructura es conocimiento; no es meter el árbol entero en un
   zapato chino. *(Contrato objetivo; desarrollado en Spec 16.)*
5. **Dónde se define cada cosa:**
   - la **granularidad del perfil** por tipo de archivo se define **por proyecto**;
   - **qué es estructura y qué es contenido o azúcar** (cuándo un bloque extra amerita subclase, se
     indexa como contenido de un campo, o se ignora) se define **por documento**. *(Contrato objetivo.)*
6. **Registro por documento:** su anchor (ruta + fingerprint), la clase de la que es
   instancia y el hash raíz de lo indexado. El árbol concreto, los bloques y los valores de los campos
   son **caché** recomputable con `archivo + clase` y verificable contra el hash raíz.
7. **Dos modelos distintos: anclaje y generación.** El template de v1 hacía las dos cosas a la vez
   (extraer y renderizar); en kimun se separan (`16-modelos-como-subgrafos.md`).
   - **Modelo de anclaje (lectura):** selector sobre la estructura de un source; ancla lo que es
     conocimiento. Lo que no selecciona no entra al grafo.
   - **Modelo de generación (escritura)** (antes "composición"): cómo se produce un texto desde el
     grafo. Un documento puede tener un modelo de anclaje y varios de generación (carta formal,
     resumen, JSON…), y no tienen por qué coincidir. La herencia aplica a cada uno por separado.
   - El round-trip estricto de v1 (extraer y renderizar idéntico) deja de ser obligación: era
     consecuencia de usar un solo template para las dos direcciones. *(Contrato objetivo en Spec 16.)*
8. **El azúcar se observa en el nodo, no se declara.** Un nodo es azúcar:
   - **en anclaje**, porque no hay nada anclado a él;
   - **en generación**, porque es una fórmula sobre el AST desde el que se genera, o un string fijo.
   No hace falta marcar documentos ni subclases para "ignorar" un párrafo. *(Nota abierta con `D0`:
   la frase inicial «dos documentos idénticos tienen los mismos nodos» reflejaba CAS puro por contenido;
   con la corrección de `§21`/`2026-11-14`, la igualdad de contenido detecta identidad/reutilización
   de hash sin zanjar por sí sola la identidad del nodo ni si dos ocurrencias son un nodo o dos.)*
9. **Documentos `source` y documentos `generado`s.** La autoridad depende de la dirección:
   - **source (anclado):** el archivo es la verdad; solo entran los nodos con algo
     anclado (`§18.6`, `§18.8`).
   - **generado:** la verdad son los **datos de la instancia** (valores de campos, relaciones) más su
     modelo de generación; el archivo es una proyección regenerable. Los datos de la instancia se declaran; el
     árbol del archivo es salida de la generación, no se registra. *(Hallazgo `F10`: el desk se trata como `source` salvo donde exista una instancia durable independiente en el grafo.)*

## 9. Modelos como tipos de subgrafo (P10; integrado con §18 y Spec 16)

> **Estado:** lo formulado originalmente aquí fue precisado por `§18` (clases inmutables, herencia,
> anclaje ≠ generación) y detallado en el spec de diseño objetivo **`docs/v2/16-modelos-como-subgrafos.md` (`M1`)**.
> Conviene distinguir tres estratos:

- **Contrato objetivo (`M1`, `16-modelos-como-subgrafos.md`, depende de `P1` y `D0`/`K1` para implementarse):**
  - Un modelo se separa en **modelo de anclaje** y **modelo de generación**. Cada modelo es una clase
    inmutable en el árbol `models` (herencia con Clojure `make-hierarchy` / `derive` / `isa?`, `§18.2–3`).
  - **Lenguaje de selección (`R3`):** el spike `R3` fijó
    **selectores EDN puros evaluados sobre el substrato tree-sitter / AST** (sin esperar a Datalog
    para anclaje de modelos). Los selectores producen hechos de clasificación/anclaje sobre
    subgrafos estables; qué subgrafos emergen por descubrimiento (clustering / CHIC / SIA) y cómo se
    promueven pertenece a la Etapa C.
  - Las marcas `⸢rev•campo⸥`, `render` y traits son azúcar de generación y la «receta por bloque»
    de `04` deja de ser deuda estructural al pasar a selector EDN.
- **Pendiente:** el descubrimiento automático (`CHIC`/`SIA`) requiere la capa G y vive en
  Etapa C; la regeneración del desk (`M2`) espera la implementación de `M1`.

## 7. Anchors (P5, P8, P13, P15)

| tipo | forma | invalidación / estado |
|---|---|---|
| **externo** | `{:locator :sample :fingerprint}`; el fingerprint es `<alg>:<hex>` de los bytes | fingerprint ≠ hash actual ⇒ el documento está desactualizado (`§21`: detecta mutación, no define identidad) |
| **estructural** | posición en un árbol de documento, u hoja + `[start end]` en grafemas NFC (decisión 32; `02 §4`) | hoja igual ⇒ vigente; hoja cambiada ⇒ mutación o ausencia (`§21`). **Abierto `D0`:** hasta `K1` la igualdad sigue por hash, y los chunks en code points (`wittgenstein`) se mapean a grafemas NFC en la frontera (`S2`) |
| **de evaluación** | derivado con aristas `derived` hacia expresión e inputs; motores `sci`, `shell:CMD` (opt-in), `llm:` | diseño en `drafts/diseno-evaluador-anclado.md` |

Reglas vigentes y frontera de revisión:

- **Recalcular tiene granularidad de hoja/nodo anclado.** Solo lo que cuelga de hojas cambiadas pierde
  vigencia de anclaje; un hecho sobre una hoja intacta conserva anclaje válido mientras no cambie su
  propio anchor ni el contrato (`§18.3`). Un anclaje perdido pasa a reconciliación (`orphan` → `drifted`),
  **nunca se descarta ni se sobreescribe en silencio**. *(Nota `D0`: en la arquitectura objetivo la
  continuidad del ID no depende del hash; el hash comprueba vigencia — etapa 1 anchoring.)*
- **Transversales (`P13`, decisión 34):** cada árbol transversal (empezando por el pack mínimo de
  autodescripción) mantiene su propio Merkle para acotar el recálculo por dominio. *(Contrato objetivo.)*
- **Embeddings sobre anchors (`P15`, decisión 38):** se calculan sobre una verbalización determinista
  de la forma canónica rendida con los signos de su contexto (`§4`, `P14`), con modelo **multilingüe**,
  **sin idioma fijo ni plantilla declarada**; clave de caché `(id del hecho, motor, versión)`
  (decisión 37). Además, los nodos contemplan embeddings continuos junto a sus relaciones discretas
  (`2026-11-14`). *(Contrato objetivo, Etapa C.)*
- **Unidad de anclaje (`Q9`, decisión 32):** hoja + grafemas NFC; las referencias de `wittgenstein` en
  code points se traducen al entrar. *(Contrato objetivo, `S2`.)*
- **Salida de prompts LLM (`decisión 31` — EN REVISIÓN bajo `D-G`):** el borrador del `2026-10-08`
  marcaba todo resultado de prompt como `:status :proposed` con versión `modelo + hash del prompt +
  parámetros` y políticas de promoción automática ("harness"). **Está en revisión** (`docs/v2/drafts/capa-g-dudas.md`):
  bajo la dirección del dueño no existe la categoría «propuesto» como eje de verdad, y los signos de
  una salida de LLM siguen requiriendo contraste y decisión humana cuando aspiran a afirmación
  verificada (`el LLM no decide verdad`).

---

# Tema III — Identidad del nodo, frontera S–M y contrato `D0` (`§21`)

## 21. El hash detecta mutaciones; no es identidad (2026-10-09; actualizado el 2026-11-14 y el 2026-11-15) — D0: contrato S–M derivado

> **Estado: contrato S–M derivado por el concilio (`D0`, decisión 46, 2026-11-15); no hay
> pregunta pendiente al dueño.** Esta sección integra la corrección inicial del `2026-10-09`,
> las tres precisiones del dueño del `2026-11-14` (`cabecera`) y el contrato que el concilio
> derivó de ellas. **Sigue sin aprobar CAS, UUID ni otra codificación como identidad**: el
> formato del id es una decisión técnica del equipo, dentro de las propiedades que fija el
> contrato. Contrato completo, casos e inferencias:
> `runs/research/2026-11-15/concilio/d0-contrato-sintesis.md`. Fuentes:
> `docs/v2/drafts/fuentes-identidad.md` y `runs/research/2026-11-14/concilio/`.

Distinción base confirmada (separa cuatro funciones que el diseño content-addressed puro mezclaba):

| cosa | qué es | para qué |
|---|---|---|
| **ID del nodo** | identidad propia del nodo, acuñada en el acto de marcarlo (contrato `D0`, abajo) | identificar las topologías marcadas y seguir su continuidad en el tiempo con niveles de abstracción; soportar vínculos |
| **content** | lo que el nodo dice / expresa | el conocimiento |
| **hash (Merkle)** | huella criptográfica del content o proyección | **sensorizar el ambiente**: comprobar si lo marcado cambió respecto de la huella registrada |
| **embedding** | ubicación semántica continua en un espacio multilingüe | vecindad, co-ocurrencia y búsqueda aproximada junto a relaciones discretas (`§1 P11, P15`) |

Qué quedó **zanjado por el dueño (`2026-10-09` y `2026-11-14`)**:

1. **La identidad del nodo no es el hash ni su anclaje estructural en la topología.** La dirección del
   `2026-11-14` **sustituye** expresamente la propuesta anterior de `§21` («identidad = lugar»). El
   hash Merkle es únicamente el mecanismo de **sensorización**: comprueba vigencia del anchor y deja
   de sostener la afirmación cuando ocurre una mutación, sin constituir la identidad del nodo.
2. **Dos etapas conceptualmente separadas (`2026-11-14`):** «Realidad y hecho son cosas distintas»:
   **(1) anchoring** y **(2) el hecho detectado**. La huella comprueba la vigencia del anchor; no fija
   por sí sola la verdad del hecho ni la continuidad del nodo. Zettelkasten orienta la separación entre
   referencia a la fuente y ficha direccionable que participa en una red de vínculos.
3. **La unidad es un nodo con identidad propia, no una unidad autopoiética:** en la unidad convergen
   varias dimensiones (sentido relacional discreto —jerárquico, horizontal, métrico y/o recursivo— y
   **embeddings continuos**). **Autopoiesis y VSM aplican al sistema nervioso completo, no a cada
   unidad** (queda retirada la propuesta del concilio que exigía a cada unidad ser una
   elaboración/pregunta con ciclo propio); la unidad permite recursión.
4. **Regulación y daemon de heartbeat (dirección `2026-11-14`, no implementada):** el dueño propone un
   daemon asíncrono cuya única función es el **heartbeat para recalcular señales** (mutaciones, señales
   externas o respuestas a acciones internas). Si se incorpora marcar ejecuciones, debe verificarse la
   verdad del resultado (contrato aún por especificar).
5. **Transparencia ante ruptura de anchor estructural (`2026-10-09`):** un anchor estructural que se
   rompe es **un borrado o una mutación**. Si es borrado, no se conserva falsamente un anclaje que ya
   no apunta a nada (el conocimiento que dependía de él puede perdurar en otra capa o revisión, pero se
   **declara** con transparencia que su soporte estructural se rompió). Si es mutación, el hash la
   detecta. Un símbolo nuevo nace en el contexto de su documento; ascenderlo de contexto o declararlo
   `equivalent` es curaduría explícita.
**Contrato de identidad y continuidad en S–M (`D0`, derivado por el concilio el `2026-11-15`).**
Las reglas son **inferencias del concilio** a partir de lo zanjado arriba; ninguna es texto del
dueño. Resumen (reglas `I1–I13`, casos y contraste de lecturas en
`runs/research/2026-11-15/concilio/d0-contrato-sintesis.md`):

| | qué es | ¿identidad de nodo? |
|---|---|---|
| **realidad** | el documento, la sección, la función | no entra al grafo |
| **unidad** | el **hecho detectado**: que se marcó una topología y se la sigue | sí, propia; nace al marcarla y no cambia |
| **anclaje** | la referencia vigente de la unidad a la realidad: localizador + contrato de lectura | no; la unidad tiene anclajes sucesivos |
| **observación** | la afirmación fechada de lo leído (huella, proyección); deja de sostenerse ante una mutación | no en S–M: es un evento registrado sobre la unidad |

1. **Una observación nueva no es una unidad nueva.** Editar, reformatear o releer dan
   observaciones de la misma unidad. Cada lectura es una observación con su fecha, aunque lea
   lo mismo: «no cambió» y «no se leyó» son distintos.
2. **Mientras el anclaje resuelve, un cambio es una mutación de esa unidad.**
3. **La ausencia no termina una unidad.** Cuando el anclaje deja de resolver, el sensor informa
   `missing` y la unidad sigue, sin anclaje vigente; un montaje que desaparece un instante no
   la mata. Cerrarla (el borrado, que «se declara») o re-anclarla en otro lugar son
   declaraciones, con actor y evidencia, que nombran lo que pasó en medio.
4. **Una unidad no se bifurca ni se funde.** Copiar, dividir y fusionar crean unidades nuevas,
   unidas a las anteriores por linaje declarado. Dos marcas son dos unidades aunque lo leído
   sea idéntico (resuelve la tensión de `§18.8`), y lo mismo en dos fuentes son dos unidades;
   unirlas entre contextos es una **proyección declarada**, no `equivalent` por defecto.
5. **El sensor no distingue editar de reemplazar** (poner otra cosa sin relación bajo el mismo
   localizador). Por defecto es una mutación; el reemplazo se declara. Vale en cada nivel: lo
   reemplazado es la extensión marcada (archivo, sección, campo).
6. **El sensor propone; el cierre, la continuidad y la proyección entre contextos se declaran.**
7. **El id** es único en el sistema que lo acuña, nunca reutilizado, opaco al contenido, a la ruta
   y a la coordenada de una relación, y estable de por vida. Direccionar **valores** por hash
   sigue siendo válido; lo que no puede es servir de identidad de una unidad.

Qué queda **pendiente tras `D0`**, y nada de ello es una pregunta al dueño sobre identidad:

- **Implementación (`K1`)**: llevar el contrato a las declaraciones y al sensor: unidades con id
  propio acuñado al marcarlas (único, nunca reutilizado, opaco a contenido y ruta), estados
  `anchored|mutated|ambiguous|missing` con candidatos propuestos (kimun no decide continuidad),
  cierre y traslado declarados con actor y razón, y linaje declarado para copiar, dividir y
  fusionar. Las decisiones de cada unidad son **inferencias del concilio/equipo**, no palabras del
  dueño. `M1` y las anclas como extremo de aristas esperan a `K1`.
- **Alcance sobre `01 §4` y las decisiones de `05`**: se revisa al implementar `K1`, en lo que toca
  a unidades.
- **Diseño de G, no de S–M**: la base de la recursión de `(R A B)` (un store finito no puede
  cumplir a la vez «todo hecho es un trío», «sus términos son siempre hechos» y «sin ciclos»),
  si en G una observación pasa a ser un nodo (en S–M no lo es), y la lógica de verdad y sentido (`D-G`). Registrado sin regla
  adoptada en el anexo A de la síntesis.
- **Contratos operativos aparte**: marcado de ejecuciones y activación del heartbeat, que el
  dueño dejó por especificar.

---

# Tema IV — El juego del lenguaje en la capa G (`§3`, `§4`, `§5`, `§6`, `§8`, `§11`)

> **Alcance temporal de todo este tema:** la capa G (`G1–G3`, `15-capa-g.md` pendiente de reescritura)
> es **Contrato objetivo bloqueado** por `D0`, `D-G`, `M1` y `T01` (ya cerrada). Sus capacidades fueron
> inventariadas y acotadas en `docs/v2/tests/wittgenstein-manifest.md` (`C01–C28`, hoy `0` implementadas).
> El trabajo activo de kimun antes de `D0` está en la frontera **S–M**.

## 3. Contextos (P2)

- Un contexto `W_i` es un nodo `:fact/:context` y un ámbito-índice sobre el grafo (`atom-w-i-context-node-and-index`).
  Todo hecho nombra su `W_i`; no existe hecho ni símbolo sin contexto (`P2`). *(Contrato objetivo; el
  kernel actual admite aristas globales sin obligar contexto aún, hallazgo `F02`/`F22`.)*
- **Contexto por defecto:** cada documento `source` abre su propio `W_i`. Contextos más finos
  (sección, párrafo) o más gruesos (un corpus) se declaran por instrucción. *(Contrato objetivo.)*
- **Ruteo entre contextos y licencia de inferencia (`K7`, `F22`):** una consulta cruza mundos solo
  por proyecciones y equivalencias **promovidas** (`equivalent` o `projection`, nunca por igualdad de
  cadenas de texto ni por mero alcance de búsqueda sobre stores enlazados o tags globales).
  *(Contrato objetivo; `K7` separa licencia de inferencia del alcance de búsqueda `find`.)*
- **Consecuencia de P4:** la contradicción lógica se evalúa dentro de un `W_i`; al proyectar o unir
  contextos aparece conflicto entre fuentes y se pide desambiguación (`§6`), nunca fusión silenciosa.

## 4. `(R A B)` con jerarquía (P3, P14)

- Una proposición se modela como `(R A B)`, donde `R` relaciona hechos `A` y `B`, admitiendo
  **recursión** como modelo propio de kimun (`2026-11-14`, no transcripción literal del *Tractatus*).
- `R`, `A` y `B` son términos (`:symbol/:term`) situados en **árboles de taxonomía** (`make-hierarchy`
  / `derive` / `isa?`), serializables en EDN y heredables por contexto. *(Contrato objetivo; la semántica actual
  de tags en `surface.semantic` es un subconjunto plano en S/M, `12 §3`.)*
- Las **propiedades algebraicas de `R` se declaran por contexto** como hechos del juego:
  `(property comparte transitive) @ W_i`. El evaluador aplica cierre transitivo o simétrico solo
  donde esa propiedad vale en `W_i`. *(Contrato objetivo.)*
- El **vocabulario admisible** (`L_i`) y el diccionario compacto por contexto (`P14`, decisión 36) se
  declaran como datos EDN en el mismo grafo/documentos `source` (homoiconicidad). *(Contrato objetivo.)*
- `:symbol/:proposition {:form …}` admite formas anidadas y conectivos lógicos (`if`, `and`, `or`, `not`,
  `iff`, `xor`; `F03`, manifiesto `wittgenstein`). *(Contrato objetivo.)*

## 5. Verdad y sentido — EN REVISIÓN (`D-G`)

Hoy el triple del kernel es `{:subject :predicate :object :context}` sin ejes separados de sentido y
verdad (`12 §3`). Esta sección distingue explícitamente la **dirección del dueño** del **borrador de
octubre puesto en revisión**:

- **Dirección vigente del dueño (`D-G`, `docs/v2/drafts/capa-g-dudas.md` y `2026-11-14`):**
  - El valor de verdad de una proposición está en su **relación con la realidad**: se separa el eje de
    **sentido** (estructural/categorial: `sinnvoll` / `sinnlos` / `unsinnig` según el juego del
    lenguaje) del eje de **verdad / soporte** respecto de las **dos etapas (`2026-11-14`)**:
    **(1) anchoring** (comprobado por huella/anchor sobre el source) y **(2) el hecho detectado**
    (su relación con la realidad y su verificación cuando involucra ejecuciones o inferencias).
  - La huella Merkle comprueba vigencia del anchor en la etapa 1; **no fija por sí sola la verdad del
    hecho** en la etapa 2.
  - **No existe la categoría ontológica «propuesto»** en el modelo de verdad del dueño.
- **Formulación del 2026-10-08 actualmente EN REVISIÓN (`D-G` — decisiones 24 y 31, NO implementar como contrato cerrado):**
  - El borrador inicial modelaba la afirmación en la evidencia de arista `projection` con
    `:status ∈ #{observed confirmed rejected retracted}` (tiers `observed > confirmed > inferred >
    statistical`, donde `statistical` nunca deduce) y derivaba `V ∈ #{TRUE FALSE UNKNOWN}` y
    `S ∈ #{sinnvoll sinnlos unsinnig}` por `(hecho, W_i)`, exigiendo transacción con actor para
    pasar de `UNKNOWN` a `TRUE`.
  - Su compatibilidad con el eje **sentido × verdad** (`anclado` / `derivado` / `operacional` y
    retractación con mantenimiento de pruebas AND/OR, hallazgos `F04` y `F17`) permanece abierta en
    **`D-G`** (`preguntas-abiertas.md`, `capa-g-dudas.md`, insumo de `G1`).
- **Principio firme compartido (en revisión `D-G` sin ambigüedad):** ni métricas estadísticas ni
  salidas de LLM deciden verdad automáticamente, y ninguna afirmación pasa a verdad verificada en
  silencio sin trazabilidad (`el silencio del corpus no es absurdo`, `el LLM no inventa: archiva`).

## 6. Conflicto lógico (P4)

Conflicto lógico, distinto del de anclaje (la huella deja de sostener vigencia, `§21`). *(El conflicto lógico completo es Contrato
objetivo de la capa G, Etapa C):*

- Lo produce el evaluador de sentido al detectar incompatibilidad dentro de un `W_i` o al proyectar
  contextos (`{:context :facts [...] :kind :contradiction|:ambiguous :candidates [...]}`).
- Vive fuera del pool afirmado hasta que un actor lo resuelve.
- Resoluciones admitidas (siempre mediante transacción registrada con trazabilidad): **(a)** separar en
  contextos `W_i` distintos; **(b)** retractar o invalidar con historia y mantenimiento de dependientes
  (`F17`: distinguir pruebas conjuntivas vs. alternativas); **(c)** marcar una fuente como equivocada
  en ese contexto mediante un hecho sobre su anchor. Nunca se sobrescribe en silencio.
- Un conflicto sin resolver no corrompe ni bloquea el resto de la KB: marca el `W_i` afectado y las
  consultas que lo tocan devuelven estado ambiguo con candidatos, nunca eligen arbitrariamente.

## 8. Evaluación en dos etapas (P7, P9)

> **Contrato objetivo (Etapa C, posterior a `G1`).** Ninguna parte del evaluador `G` está implementada hoy (el evaluador anclado: `drafts/diseno-evaluador-anclado.md`).

```
pregunta (EDN)
  → resolver símbolos        cascada: :resolved | :ambiguous (exit 2) | :missing (exit 1)
  → recorrer el grafo        Datalog sobre triples con procedencia (índice derivado; R1)
  → evaluar en el W_i        álgebra booleana: V_i, S_i, I; cierre según propiedades de R (§4)
  → respuesta                {:answer :truth :sense :justification [aristas con evidencia] :citations [spans]}
```

- **Representación vinculante (P9):** cada `W_i` se materializa para evaluar como matrices booleanas por
  relación (`A × B`) más las tablas de verdad/sentido/indeterminación derivadas por contexto. Son
  **índices derivados**, nunca nodos del pool, y **nunca crecen `p×p` sobre el corpus entero**. Qué
  motor las ejecuta (Matrix en Python por protocolo o núcleo Clojure/GPU) es detalle de
  implementación separable por protocolo (`§11`).
- **Consulta Datalog (spike `R1`):** bajo Babashka, el pod de **Datalevin** cargó 47 349 triples en
  2–3 s, consultas de dos saltos en 35–205 ms y cierre recursivo en 15 ms (1 M triples sintéticos en
  30–60 s de carga y cierre de 1,47 M filas en 15–37 s), con respaldo semi-naive in-process como
  opción offline. El índice `<store>/index/graph/` es estrictamente **derivado y reconstruible**.
- Nada de lo que produce una consulta se persiste salvo afirmación explícita por transacción.

## 11. Motores y protocolo

El protocolo 1 de adaptadores (borrado el 2026-11-15 junto con el grupo `adapters`) se sustituye
en el contrato objetivo por el perfil **`propositions`** (`(R A B) @ ctx` con procedencia `{path
source_hash span extractor confidence}`). Un motor es cualquier proceso que cumpla el contrato; kimun
coordina la sensorización, persistencia, indexación y consulta:

| motor | papel | lenguaje / frontera | estado actual |
|---|---|---|---|
| **tree-sitter** | parser de la capa **M** (bloques Markdown y símbolos de código) | Rust (`pods/treesitter`) como pod de Babashka (`KIMUN_POD`); `R2`: pod 3–4 MB, 19 ms carga, 1,2 ms/doc, paridad de bloques `1099/1099` (`S1`/`S2`) | **Implementado** para bloques Markdown (`S1` CST libre ~3 % pendiente); el pod trae Markdown, Markdown en línea y Python; el adaptador Python `treesitter_symbols.py` se retiró el 2026-11-15 (`11 §9.4`); supera `11 §1` |
| **descompositor** | texto → `(R A B)` detectados (heurística o LLM) | proceso externo bajo protocolo `propositions` (sin auto-confirmación ni categoría `proposed` como verdad) | **Contrato objetivo** (Etapa C) |
| **Matrix / wittgenstein** | evaluación booleana por `W_i`, detección de conflicto y convergencia entre contextos | Python externo por protocolo; **productor y evaluador, no almacén** (`R1 §5`, `12 §3`) | **Contrato objetivo** (`G1` / Etapa C; manifiesto `T01` fijado en `28` capacidades) |
| **Datomic Local** | almacén del `db` de la sesión, con historia | librería en el servicio JVM (componente `database`); las consultas las responde `graph-query` sobre una vista en memoria de ese `db` | **Parcial**: se guarda por defecto; la consulta de G es **Etapa C** (`G2`) |
| **embeddings** | ubicación semántica continua multilingüe sobre nodos/anchors (`P15`, `2026-11-14`) | motor externo pluggable; caché derivada `(id, motor, versión)` | **Contrato objetivo** (`G3`, Etapa C) |

---

# Tema V — Estado implementado vs. contrato objetivo (`§12`, `§13`, `§14`, `§15`)

## 12. Decisiones

Reúne las decisiones `21–46` (los números faltantes describían mecanismos retirados y no se reutilizan) (numeradas a continuación de `05 §3`), señalando explícitamente su
**estrato actual**, el **documento dueño** y la **evidencia/tests asociados** (`F18`).

| # | decisión | estrato / estado | dónde vive | evidencia / tests |
|---|---|---|---|---|
| 21 | Autoridad partida por clase: bytes → archivo (+git), estructura → caché verificable, hechos → grafo + docs de decisión | **Parcialmente implementado** (G objetivo) | `14 §2`, `01 §4`, `05 §3` | — |
| 22 | Todo hecho vive en un `W_i`; contexto por defecto = documento `source`; ruteo solo por proyecciones promovidas | **Contrato objetivo** (bloqueado por `G1`/`D0`) | `14 §3`, `05 §3` | `manifest.edn` `C01–C02` |
| 23 | `R`, `A`, `B` en taxonomías con herencia (`isa?`); propiedades algebraicas de `R` por contexto; vocabulario `L_i` en EDN (`source`) | **Contrato objetivo** (herencia usada en docs/tags; reglas G esperan `G1`) | `14 §4`, `05 §3` | `semantic_test`, `manifest.edn` `C06–C08` |
| 24 | Afirmación en arista `projection` + `V`/`S` por `(hecho, W_i)` + promoción explícita a `TRUE` | **EN REVISIÓN (`D-G`)** | `14 §5`, `drafts/capa-g-dudas.md` | — (bloqueado hasta cierre `D-G`) |
| 25 | Conflicto lógico vive fuera del pool; se resuelve por transacción (separar contextos, retractar, fuente equivocada); nunca en silencio | **Contrato objetivo** (`G1`, Etapa C) | `14 §6`, `05 §3` | `manifest.edn` `C11` |
| 26 | Evaluación booleana por matrices `W_i`, índices derivados, nunca `p×p` global | **Contrato objetivo** (`G1`, Etapa C) | `14 §8`, `05 §3` | — |
| 28 | Modelo = símbolo-tipo + selector + proyecciones; template v1 como caso especial | **Especificado (`M1`) / Parcial** (v1 implementado; selector EDN en diseño objetivo) | `16-modelos-como-subgrafos.md`, `14 §9` | `spec16_models_contract_test` |
| 29 | Tree-sitter como pod es el parser de la capa M, por fases; SLDB-MD perfil cerrado; `blocks.cljc` como oráculo | **Implementado** (fase 1 `blocks` `1099/1099`; fase 2 `cst_ast` en `S1`) | `04-superficie-markdown.md`, `14 §11` | `cst_test`, `segments_test` |
| 30 | Datalog para consulta de G; índice G derivado; se cumple con Datomic Local (JP, 2026-12-24) | **Parcialmente implementado** (almacén; la consulta de G es `G2`) | `14 §8`, `drafts/diseno-database-datomic.md` | `components/database/test` |
| 31 | Salida de prompt como `proposed` + políticas de promoción (harness) | **EN REVISIÓN (`D-G`)** (no existe categoría `"propuesto"`) | `14 §7`, `drafts/capa-g-dudas.md` | — |
| 32 | Unidad de anclaje = hoja + grafemas NFC; chunks en code points mapeados al entrar | **Parcialmente implementado** (hojas/grafemas en M; cruce completo es `S2` tras `K1`) | `02-sustrato-computacional.md §4.1`, `14 §7` | `anchor_test`, `cst_ast_test` |
| 34 | Transversales de primera clase = pack mínimo de autodescripción (clase, procedencia, `W_i`, kimun) | **Contrato objetivo** | `14 §1 P13`, `14 §16` | — |
| 35 | Cualquiera propone (selector, motor, LLM); el humano tiene la autoridad máxima | **Principio vigente / Contrato objetivo** (UI pendiente) | `14 §16`, `01 §4` | — |
| 36 | Diccionario de signos cortos = otro grafo, diferenciable por contexto `W_i` | **Contrato objetivo** | `14 §1 P14`, `14 §4` | — |
| 37 | Hechos almacenados en la forma más simple (CAS) + caché de derivados con clave por inputs | **Contrato objetivo** (caché de árbol ya existe; derivados G en Etapa C) | `14 §12`, `05 §3` | — |
| 38 | Embeddings multilingües sin idioma fijo ni plantilla declarada sobre forma canónica (`dog/perro/hund`) | **Contrato objetivo** (`G3`; corrige `Q13`) | `14 §1 P15`, `14 §7` | — |
| 41 | Todo documento es instancia de una clase; herencia con `derive`/`isa?`; clase cambiada = otra clase | **Parcialmente implementado** (clase genérica; Spec 16 `M1` redactado, runtime M1 espera `K1`) | `14 §18`, `16-modelos-como-subgrafos.md` | `spec16_models_contract_test`, `typed_docs_test` |
| 42 | Anclaje y generación son modelos distintos; azúcar en nodo; `source` vs `generado` | **Especificado (`M1`)** (desk actual tratado como `source` tras retiro de modelos legacy, `F10`) | `14 §18.7–9`, `16-modelos-como-subgrafos.md` | `spec16_models_contract_test`, `manifest.edn` |
| 46 | El hash detecta mutaciones; no es identidad (ni lugar es identidad positiva; dirección `2026-11-14`) | **Contrato S–M derivado por el concilio (`D0`, 2026-11-15)**; implementación pendiente | `14 §21`, `runs/research/2026-11-15/concilio/d0-contrato-sintesis.md`, `drafts/fuentes-identidad.md` | **Sin código todavía**: lo implementa `K1`; `K2b`, `S2` y `M1` esperan a `K1`; `G1` además a `D-G` |

## 13. Etapas (P12)

El backlog vivo y sus dependencias residen en `docs/v2/12-ecosistema-y-pendientes.md §1`; el plan por
etapas, en `drafts/plan-producto.md`.

- **Etapa S — Capa S/M:** parser M por el pod `tree-sitter` (el único lector de Markdown, `04 §11.2`);
  anclas por nodo estructural como evidencia sin identidad; sensorización con git (`stores sense|changed|seen|heartbeat`).
  **Fase 3 del parser M** (anclas por rangos de bytes / nodos del CST, `S2`) espera a `K1`, la
  implementación del contrato `D0`; para que no haya ciclo con `K1` se parte en anclas CST como
  evidencia (sin identidad) → unidades de sección y bloque (`K1`) → anclas que referencian ids de unidad.
- **Etapa A — Arquitectura sostenible:** `M1` redactado y contratado (`docs/v2/16-modelos-como-subgrafos.md`;
  implementación espera `K1`/`D0`); manifiesto de inclusión de wittgenstein `C01–C28`
  (`docs/v2/tests/wittgenstein-manifest.md`); layout Polylith (`19-polylith.md`); `K1` implementa el
  contrato `D0` (ya derivado; no espera al dueño). Esperan a `K1`: `S2` (fase 3); `15-capa-g.md` (`G1`)
  espera además a `D-G`.
- **Etapa C — Completar el sistema nervioso y la capa G:** motores (`Matrix`/wittgenstein por
  protocolo, descompositor, embeddings `G3`), evaluación en dos etapas de punta a punta, descubrimiento
  de modelos, `M2`, y heartbeat asíncrono completo (por especificar). El wrapper Python (`C2`) se
  agrega solo cuando kimun esté probado (decisión 47; `12 §1`).

## 14. Promesas (resumen; la traza viva está en `tests/promises.md`)

La tabla promesa → test vive en `tests/promises.md`. Resumen normativo:

- Un documento `source` sin cambios conserva intactos sus anchors (sujeto a revisión al resolverse `D0`).
- Cambiar una hoja deja huérfano solo lo anclado a ella; el resto conserva anclaje.
- **Contratos aún NO implementados (capa G):** conflicto lógico al unir contextos (`§6`), promoción controlada de verdad (`§5`, pendiente `D-G`) y evaluación booleana en dos etapas (`§8`).

## 15. Qué revisa de los documentos vigentes

| documento | qué cambia o precisa respecto a su texto actual | estado de integración |
|---|---|---|
| `01 §4` | autoridad partida por clase (`§2`, decisión 21); la identidad (`§21`, decisión 46) está bajo `D0` | `§2` vigente por tabla de autoridad; `§21` abierto en `D0` |
| `12 §3` | wittgenstein/Matrix = productor y evaluador externo por protocolo, no almacén; inventario en `tests/wittgenstein-manifest.md` (`T01`) | `T01` cerrado |

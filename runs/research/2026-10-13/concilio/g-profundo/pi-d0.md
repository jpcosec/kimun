# D0 — «hash no es identidad, es estado»: consecuencias y ambigüedad restante

Autor: Pi. Eje: D0 (identidad / hash / anchors). Solo lectura; no se editó `docs/v2`,
código, `spec-final-candidato.md` ni `roadmap-produccion.md`. D0 se toma **resuelto en el
principio** por indicación del dueño (2026-10-13); aquí no se elige por él.

Fuentes: `docs/v2/14-juego-del-lenguaje.md §21`; `docs/v2/05-estado.md` decisiones 1, 3, 4, 46;
`docs/v2/02-sustrato-computacional.md §2.1, §3.2, §6.2`; `docs/v2/01-orden-filosofico.md §4`
(principio 3); `docs/v2/drafts/preguntas-abiertas.md` (D0); `docs/v2/drafts/ids-desde-matrix.md`;
`docs/v2/drafts/fuentes-identidad.md`. Código: `src/kimun/kernel/{node,edge,anchor,tree,revision,
store,mmap}.cljc`. Tractatus: transcripción alemana
`wittgenstein/Matrix/Old/tractatus/truth_machine/tractatus_tree_de.json` (526 proposiciones;
procedencia declarada en la cabecera del JSON: `structure_source: tractatus_formatted.md`,
`text_source: TLP.json`), contrastada por número.

## 1. Hechos textuales

- `14 §21` (tabla del dueño): `ID del nodo` = identidad (nombre, ruta, símbolo); `content` = lo que
  el nodo dice; `hash` = huella del content; `embedding` = ubicación semántica. Y: "Kimun no es una
  base de datos content-addressed".
- `14 §21` (respuestas del dueño): "Los IDs **estructurales** cumplen la función de anclaje…
  Un ID estructural que se rompe es **un borrado o una mutación**… si es borrado, no se mantiene el
  nodo… se **declara**. Si es mutación, el hash la detecta."
- `05` decisión 46 (marcada PENDIENTE): "el hash detecta mutaciones; no es identidad. La identidad
  de un nodo es su contenido en sentido semántico: ids estructurales para lo que ancla (S),
  semánticos para M/G".
- El dueño (2026-10-13): **hash no es identidad, es estado**; tratar D0 como resuelto en ese
  principio.
- Código actual (EL HECHO QUE HAY QUE CAMBIAR): el hash **es** el id. `node.cljc:75,80`
  (`identity-form`/`node-id` = `H({:class :kind :content})`); `edge.cljc:70,75` (`edge-id` y
  `:from`/`:to` son ids-hash); `edge.cljc:23-32` exige `:ref-hash` (el hash del referente) como
  evidencia; `mmap.cljc:99-103` trata una clave hex de 64 caracteres como su propio camino;
  `store.cljc:445,471` (`references`/`reachable`) cierra el grafo por referencias de id
  (acíclico precisamente porque el id es el hash); `tree.cljc:43,195,225` (descriptor y
  `tree-object`/`merkle-root`); `revision.cljc` (`tx-id = H(plan)`, `revision-id = H(8 campos)`).

## 2. Interpretación del dueño (la aclaración)

**[Interpretación]** El hash pasa de ser el **nombre** del objeto a ser la **huella de su estado**:
el valor que dice "así estaba este contenido" en el momento de anclarlo o afirmarlo. Sirve para
(a) detectar que el estado cambió y (b) reconciliar. No sirve para referenciar ni para encontrar:
para eso está la **identidad** (lugar estructural en S, lugar semántico/contextual en M/G).

Consecuencia de vocabulario: "estado" queda **sobrecargado** y conviene separar tres cosas:
1. **estado del contenido** (lo que el dueño llama hash): huella del content;
2. **estado del anclaje** (`intact`/`superseded`/`orphan`, `02 §6.2`): derivado, no persistido
   (invariante 18);
3. **estado del store**: heads, log, revisión vigente.
El hash es (1); no es (2) ni (3). Hoy el código los confunde porque usa el hash como id y como
evidencia de anclaje a la vez.

## 3. Explicación no técnica de CAS (y por qué kimun no lo es)

**Qué es un CAS.** "Almacenamiento direccionado por contenido": en vez de ponerle a cada objeto un
nombre arbitrario (`documento-1`, `nota-final.md`), se le pone como nombre el resultado de una
función matemática (un *hash*) aplicada a su contenido. Dos contenidos iguales producen el mismo
nombre; dos contenidos distintos, nombres distintos. Ventajas: no se guarda duplicado, es
inmutable y cualquiera puede comprobar que el contenido no cambió recalculando el nombre.

**Qué corrige el dueño.** Que el **nombre** de un nodo sea el hash obliga a que dos cosas
idénticas sean "la misma cosa" (una sola), aunque estén en lugares distintos, y hace que mover o
renombrar cambie el nombre. Eso es lo que el dueño rechaza: la identidad es el **lugar** (dónde
está / qué símbolo es), y el contenido es lo que dice; el hash solo describe **cómo estaba** ese
contenido. Un almacén por hash puede seguir usándose para **guardar estados de contenido** (y
deduplicarlos), pero eso es una decisión de almacenamiento, no de identidad. Por eso "kimun no es
una base de datos content-addressed": puede tener un almacén por hash, pero no identifica por hash.

## 4. Consecuencias concretas (código → cambio)

| pieza actual | ruta / función | consecuencia de "hash = estado" |
|---|---|---|
| id de nodo = hash | `node.cljc:75,80` `identity-form`/`node-id` | separar **ID (lugar)** de **estado (hash)**; el hash pasa a atributo (`:state`/`:content-state`), calculado con los mismos `canonical-bytes` |
| aristas referencian por hash | `edge.cljc:70,75` `identity-form`/`edge-id`; `:from`/`:to` | `:from`/`:to` son IDs de lugar; el hash del extremo deja de ser la clave |
| evidencia `:ref-hash` | `edge.cljc:23-32` `required-evidence` | pasa a **estado registrado del referente** (nombrarlo p. ej. `:ref-state`); sigue siendo lo que detecta mutación |
| resolución de anclaje | `anchor.cljc:69` `resolves?`, `:18` `state-order`, `:86` `follow`, `:129` `state` | `intact` = el lugar resuelve **y** su estado actual = el registrado; `superseded` = sucesión por identidad; `orphan` = el lugar desapareció. Hoy la resolución ya es "por posición + CAS" para S/M/G; lo que cambia es que la clave deja de ser el hash |
| árbol y Merkle | `tree.cljc:43` `descriptor-id`, `:195` `tree-object`, `:225` `merkle-root` | el id nominal del árbol ya es ULID (bien); el **hash de objeto de árbol es un estado** de la rama; ownership por path ya es "por lugar" |
| revisión y transacción | `revision.cljc` `tx-id = H(plan)`, `revision-id = H(8 campos)`; `heads` | revisar si el id de revisión/transacción debe ser nominal o la posición en el DAG, dejando el hash como estado verificable (afecta `heads`, `:parents`, `store/heads-record`) |
| mapas persistentes | `mmap.cljc:99-103` `path` (hex = su propio camino) | indexar por **identidad** (nombre/ruta) y guardar el estado (hash) como valor; el truco "hash es su propio camino" deja de aplicar a ids |
| alcance/verificación | `store.cljc:445,471` `references`/`reachable`; `verify` | el cierre deja de ser trivialmente acíclico; verificar = comparar estado registrado con estado actual por identidad, no rehash de un cierre por hashes |
| dedupe | `canon.cljc` `digest` | el dedupe por contenido se mantiene **como almacén de estados**, no como identidad: dos párrafos idénticos son **dos** identidades (dos ocurrencias) con el mismo estado (resuelve la tensión de `14 §18.8`) |
| oráculo | `bb oracle`, `scripts/canon_oracle.py` | los ids canónicos cambian dentro de K1 (`12 §1`); el oráculo se actualiza con el contrato, a propósito |

## 5. ¿D0 está respondida? Ambigüedad semántica restante

**Respondida en el principio:** hash = estado; ID = lugar/identidad; borrado o mutación de un ID
estructural se declara; dos contenidos idénticos en lugares distintos son dos identidades.
**[Interpretación]** Con esto, las decisiones 1, 3 y 4 (que fundan el id en el hash) y el principio
3 de `01 §4` quedan superados y hay que reescribirlos; no hace falta volver a plantear el CAS como
identidad.

**Única ambigüedad semántica que resta (no la resuelvo):**
> **¿Un ID de lugar sobrevive a una reubicación (renombrar, mover, re-parentar)?**

Es exactamente la pregunta abierta 1 de `drafts/ids-desde-matrix.md`: "Si el lugar estructural
cambia (sección renombrada, archivo movido), ¿anchor roto a reanclar (el hash ayuda a ubicarlo) o
el ID estructural debe sobrevivir?". El dueño ya respondió para **borrado** y **mutación de
contenido**, pero un *move/rename* no es ninguna de las dos.

Dos ramas, ambas compatibles con "hash = estado":
- **(i) ID posicional/taxonómico**: el ID es el lugar *de ahora*; un move/rename crea un ID nuevo
  y el viejo se **declara roto** (no es borrado en el sentido de "el usuario quiso borrar", pero se
  declara la pérdida de soporte). El hash del contenido, al no haber cambiado, permite reconocer
  que fue un movimiento.
- **(ii) ID nominal estable**: el ID es un nombre que sobrevive al move; el lugar es un atributo
  que se actualiza y la reubicación se **declara** como tal (ni borrado ni mutación).

Lo mismo aplica a M/G (el "lugar semántico" de un símbolo: ¿su ruta en el árbol de contextos, o un
nombre dentro del contexto?). No elijo.

**Consecuencias de formato/implementación que ya no son decisión de principio** (a especificar,
no a decidir): gramática del ID (estructural y semántico); forma y nombre del atributo de estado;
forma del *estado registrado* en aristas/anclas (`:ref-state`); cómo se declara un ID roto;
estrategia de almacén de estados (¿blobs por hash aparte?); migración de stores (los ids cambian);
y el cierre no-hash de `reachable`/`verify`.

## 6. Falso, negación explícita, hecho negativo y ausencia (TLP literal vs decisión kimun)

El dueño ya respondió: «lo que no se sabe simplemente **no está mapeado**». Se interpreta
**prima facie** como **ausencia / no establecida**, sin asumir mundo cerrado. Aquí se separan
cuatro cosas que la palabra "estado de verdad" suele mezclar. Citas por número de la transcripción
alemana.

**(i) Proposición falsa.** Un enunciado (*Satz*) es una imagen (*Bild*) de la realidad; concuerda
o no con ella y **por eso** es verdadero o falso (2.21, 2.222). La realidad queda fijada por el
enunciado "a sí o a no" (4.023) y "el enunciado solo puede ser verdadero o falso por ser imagen de
la realidad" (4.06). Para el enunciado elemental: "si es verdadero, el Sachverhalt existe; si es
falso, el Sachverhalt no existe" (4.25). Ser falso es una propiedad **del enunciado**: su sentido
discrepa.

**(ii) Negación explícita `~p`.** No es un meta-juicio ("p es falso"), sino **otro enunciado**, con
sentido **opuesto** (4.0621: "entgegengesetzten Sinn"); determina un lugar lógico *fuera* del que
determina `p` (4.0641); el signo `~` **no corresponde a nada en la realidad** (4.0621); `~~p = p`
y la negación se construye indirectamente desde el positivo (4.0621, 4.0641, 5.5151). Es un
enunciado de pleno derecho, con su propio valor de verdad.

**(iii) Hecho negativo.** 2.06: "El consistir y el no-consistir de Sachverhalte es la realidad
(llamamos al consistir también hecho positivo y al no-consistir **hecho negativo**)". Es un
componente **ontológico** de la realidad, no un signo: el no-consistir de un estado de cosas.
1.12: la totalidad de los hechos determina lo que es el caso **y también todo lo que no es el
caso**. 5.5151 incluso plantea expresar el enunciado negativo mediante un hecho negativo, y aun
así concluye que el negativo se forma indirectamente del positivo.

**(iv) Ausencia de mapeo.** **No es categoría del Tractatus.** En TLP la realidad es completa y
bivalente (1.12, 2.06, 4.023): todo enunciado con sentido es verdadero o falso. Que una
proposición "no esté" es una propiedad del **mapa parcial** de kimun, no de la realidad ni del
sentido.

**Puente (i)↔(iii).** 4.25 identifica el enunciado elemental falso con la no-existencia del
Sachverhalt; y 4.0621 dice que a `p` y `~p` les corresponde **una y la misma realidad**. Es decir:
`p` falsa, `~p` verdadera y el hecho negativo son tres descripciones correlacionadas — dos del lado
del **símbolo** (sentidos opuestos) y una del lado de la **realidad**.

**Qué es decisión representacional de kimun (no del Tractatus):**
- Que el mapa sea **parcial** y que "no sabido" = sin fila (iv). TLP no tiene esa categoría.
- **Cómo se registra una falsedad explícita**: (a) una entrada "proposición `p` = False"; (b) una
  proposición distinta "`~p` = True"; (c) un hecho negativo reificado. TLP sostiene que (a) y (b)
  son extensionalmente equivalentes pero **no el mismo símbolo** (sentidos opuestos, 4.0621); si
  kimun quiere conservar *el sentido de lo afirmado*, la identidad de la entrada debe incluir la
  **forma/sentido** de la proposición, no solo un booleano.
- Que el **estado de anclaje** (`intact/superseded/orphan`, `02 §6.2`) y el **valor de verdad**
  sean ejes distintos: el primero habla del soporte, el segundo del hecho (alineado con
  `drafts/capa-g-dudas.md`).
- Que **tautología y contradicción** son *sinnlos* (4.461, 4.462): "no dicen nada", no son imagen
  de la realidad; no deberían entrar al mapa como hechos. Es un caso distinto de (iv).

No se pregunta si ausencia = False: se interpreta ausencia = **no establecida / sin fila**, y el
mapa no se lee como mundo cerrado.

## 7. Preguntas al dueño

1. La ambigüedad de §5: ¿ID posicional (move = ID roto, declarado) o nominal (move conserva el ID)? ¿Aplica igual a S y a M/G?
2. (Representacional, fija G) ¿La identidad de un hecho incluye la **forma/sentido** de la proposición — para distinguir "`p` falsa" de "`~p` verdadera" (4.0621) — o se colapsa a un booleano? ¿Un hecho negativo se reifica como fila propia (2.06) o queda fuera del modelo?
3. Confirmar que el almacén por hash sigue permitido **solo como estados de contenido** (dedupe), no como identidad.

## 8. Coordinación

`g-profundo/` tenía solo el `README.md` al cerrar este informe. Dejo la ambigüedad de §5 (D0) y
la distinción de §6 (eje D-G) a disposición de los demás ejes. Spec y roadmap cubren **kimun
completo**: no se propone dividir el trabajo en releases parciales S/M y G.

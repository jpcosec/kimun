---
estado: vigente
posee: índice y tabla de autoridad de docs/v2
fuentes: [docs/README.md (principios de fuente única), docs/v2/*.md (cabeceras de estado)]
al: 2026-12-21
---

# kimun (SLDB v2) — documentos de dirección

Índice y tabla de autoridad de la documentación de dirección. `01`–`04` fijan el contrato
técnico; `06`–`08` y `13` describen el producto; `05` es el estado; `12`, los pendientes; `19`, el
modelo físico del código. Los principios para escribir y
mantener estos documentos (un dueño por hecho, cifras que no se escriben a mano, cabecera de estado)
están en `docs/README.md`; lo transitorio, en `bitacora.md`.

**Dirección vigente (borradores):** el 2026-11-15 el dueño cambió el marco (kimun ve, sintetiza y genera; la
realidad vive en las fuentes; git para el nivel de archivo) y el 2026-11-16 aprobó un plan. Eso está en
`drafts/sesion-2026-11-15.md` (sus palabras, textuales), `drafts/diseno-declaraciones.md`,
`drafts/diseno-evaluar.md` y `drafts/diseno-generar.md` (los diseños que salen de ellas: borradores del
coordinador, elecciones suyas y no decisiones del dueño) y `drafts/plan-producto.md` (el plan por etapas, con su avance). Son borradores (van en la
tabla de autoridad como punto 0), y son lo vigente para la dirección: donde un documento numerado describe lo contrario, vale el borrador.

## Arquitectura vigente

Tres ejes, y lo que los hace cumplir:

- **Código, por capas:** `kernel` → `lib` → `ops` → `face` (`drafts/diseno-kernel-en-modulos.md`,
  2026-11-29). Lo cumple `scripts/check_rings.clj` (`bb lint`).
- **Código, por conos (físico):** el repo es un workspace Polylith de componentes y bases con un
  manifiesto `brick.edn` cada uno; un producto (`projects/*`) ensambla el núcleo más el cono de
  dependencias de su base. Es el modelo de `19-polylith.md`; el campo `:ring` de los `brick.edn`
  es solo una guarda de monotonía de ese eje, **no** los anillos de dato.
- **Dato, por anillos:** 0 núcleo canónico → 1 gramática y ontologías → 2 motores derivados sin
  autoridad → 3 proyecciones → 4 caras; con contrato y tests mínimos por anillo:
  `drafts/diseno-anillos-templates-y-paquetes.md` (2026-12-01).
- **Lo que se hace cumplir:** `bb lint` (dependencias, dueños únicos y trinquetes que solo se
  achican), `bb lean` (`formal/lean/`: teoremas de canonicalización, certeza, proyección, clases,
  anillos y equivalencia incremental), `bb test` y `bb budget` (costo de trabajo sobre un desk).

`AGENTS.md` es solo una puerta de entrada; no es autoridad.

## Empieza aquí

`00-nucleo.md` — el núcleo de kimun en una página (proposiciones numeradas al modo del *Tractatus*):
lo que, si cambia, hace que kimun deje de ser kimun. Resume y ordena lo que el dueño fijó; no agrega
decisiones ni corrige a los documentos de abajo, y nombra como abierta D-G (D0 dejó de serlo el 2026-11-15: contrato S–M derivado por el concilio, `14 §21`; pendiente su implementación, `K1`).

## Autoridad

De mayor a menor. Ante contradicción gana el número menor.

0. `principios.md` (adoptados el 2026-11-28; mandan sobre `00-nucleo.md` donde difieran) y, para
   la arquitectura, `drafts/diseno-kernel-en-modulos.md` y `drafts/diseno-anillos-templates-y-paquetes.md`.
0. (borradores, pero lo vigente para la dirección) `drafts/sesion-2026-11-15.md`, `drafts/diseno-declaraciones.md`, `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md`, `drafts/plan-producto.md`: palabras del dueño, diseños (del coordinador) y plan; ver arriba.
1. `01-orden-filosofico.md`
2. `14-juego-del-lenguaje.md` (borrador estable 2026-10-08; revisa `01 §4` y `12 §3`: mientras esas revisiones no se integren en sus documentos, gana)
3. `02-sustrato-computacional.md`
4. `03-estandares-de-codigo.md`
5. `04-superficie-markdown.md`
6. `06-superficies-y-cli.md`, `08-distribucion.md`, `13-include.md`, `19-polylith.md` (cada uno dueño de su tema)
7. `05-estado.md` (estado y decisiones vigentes)
8. `tests/promises.md` (evidencia)
9. `desk/atoms/` (`epoch:v2` prevalece sobre los atoms anteriores)
10. `12-ecosistema-y-pendientes.md`

## Documentos

| doc | estado | qué posee |
|---|---|---|
| `00-nucleo.md` | vigente | el núcleo de kimun en una página (Claude y Astra, 2026-10-09; borradores en `drafts/nucleo-*.md`) |
| `01-orden-filosofico.md` | vigente | qué es el objeto persistido, las capas S/M/G y las garantías |
| `02-sustrato-computacional.md` | vigente | contenido canónico, direcciones stand-off, capas de superficie, runtime e invariantes |
| `03-estandares-de-codigo.md` | vigente | anillos de dependencia (`bb lint`), compartimentación, docstrings y tests |
| `04-superficie-markdown.md` | vigente | perfil SLDB-MD: CST, AST neutro, render canónico, opacos |
| `05-estado.md` | vigente | estado actual y la tabla de decisiones (las del dueño del 2026-11-15 y las elecciones del coordinador del 2026-11-16) |
| `06-superficies-y-cli.md` | vigente | inventario de la CLI vigente, envelope, códigos de salida y rutas de `serve` |
| `08-distribucion.md` | vigente | topología de repos, toolchain, `bb jar`/`bb release`, layout e instalación |
| `12-ecosistema-y-pendientes.md` | vigente | pendientes de kimun, consumidores de v1 y la capa G (`wittgenstein`) |
| `13-include.md` | vigente | `kimun.include.edn`: qué versiona un repo en git y el grupo `include` |
| `14-juego-del-lenguaje.md` | vigente | **reordenado por tema**: separa contrato objetivo, estado implementado y decisiones abiertas (`D-G`; `D0` es desde el 2026-11-15 contrato S–M derivado); integra `P1–P15`, tres capas (`§19`), clases/anclaje vs. generación (`§18`), identidad vs. huella (`§21`, contrato `D0`; implementación `K1`) y decisiones `21–46` |
| `16-modelos-como-subgrafos.md` | borrador | **spec M1 (Etapa A, diseño objetivo)**: modelos de anclaje vs. generación, selectores EDN sobre substrato tree-sitter (`R3`), herencia de clases e inmutabilidad de contrato (`14 §18`, pendiente de `K1` para implementar) |
| `17-estandares.md` | vigente | **manual de estándares** (2026-12-03): qué estándar (W3C y otros) cumple cada rol en kimun, su estado y qué pieza de sldb reemplaza; se consulta antes de diseñar cualquier formato, vocabulario o mapeo |
| `18-superficie-para-consumidores.md` | vigente | **contrato de superficie para consumidores (`RS2`, 2026-12-12)**: por consumidor (deskops, pron, graph_ui, specIR/spec2viz) qué uso de sldb tiene equivalente en kimun —CLI, HTTP, MCP, paquete montado por `kimun.lock.edn`, envoltorio Python— con su estabilidad (estable/alpha/ninguna), el contrato de envelope y códigos de salida, y lo que **no** se garantiza |
| `19-polylith.md` | vigente | **modelo Polylith del repo**: componentes con interfaz, bases (`cli`/`http`/`mcp`), conos y proyectos (`projects/*`), `poly` como chequeo estructural JVM, Babashka como puerta y cómo se agrega un brick |
| `tests/promises.md` | vigente | promesa normativa de `02`/`04` → test que la prueba |
| `drafts/sesion-2026-11-15.md`, `drafts/diseno-declaraciones.md`, `drafts/plan-producto.md` | borrador | **borradores, pero lo vigente para la dirección** (2026-11-15/16): las palabras del dueño (textuales), el diseño de las declaraciones y el plan aprobado por etapas (con su avance al 2026-11-16) |
| `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md` | borrador | **borradores del coordinador** (2026-11-16, elecciones suyas, no decisiones del dueño): evaluar declaraciones como Clojure (lo implementado, con sus «Decidido al implementar») y generar documentos desde las proposiciones (`declare generate` está en curso, no hecho) |
| `drafts/` (resto) | borrador | **no autoritativo**: registro de la sesión 2026-10-08/09, **preguntas abiertas al dueño**, dudas de la capa G, IDs a partir de Matrix |
| `runs/research/2026-10-08/` | — | evidencia de la sesión: spikes R1–R3 |

## Orden de lectura

Por intención (la tabla corta de entrada está en `AGENTS.md`):

- **Entender qué es kimun:** `00-nucleo.md` → `principios.md` → `01` (por qué) → `02` (qué) → `04`
  (la superficie Markdown). Después, la dirección vigente: `drafts/sesion-2026-11-15.md` (palabras
  del dueño), `drafts/diseno-declaraciones.md`, `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md`
  y `drafts/plan-producto.md` (borradores, pero lo vigente).
- **Tocar el código o la arquitectura:** `19` (modelo físico, conos, cómo se agrega un brick) →
  `03` (capas y reglas de dependencia) → `components/*/brick.edn` y `scripts/check_rings.clj`.
- **Usar o extender la CLI y los consumidores:** `06` (la CLI), `18` (consumidores),
  `13` si vas a versionar un repo con kimun; `tests/promises.md` para la evidencia.
- **Saber el estado y lo que falta:** `05` (estado y decisiones), `12` (pendientes, leídos a través
  del plan), `bitacora.md` (lo más reciente) y `desk/` (`deskops list tasks`).

Agente que retoma: `AGENTS.md` → `principios.md` → «Arquitectura vigente» (arriba) → `00` → los
borradores vigentes → `05` → el documento dueño del tema de la tarea.

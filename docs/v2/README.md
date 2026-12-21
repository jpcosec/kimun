---
estado: vigente
posee: índice y tabla de autoridad de docs/v2
fuentes: [docs/README.md (principios de fuente única), docs/v2/*.md (cabeceras de estado)]
al: 2026-12-21
---

# kimun (SLDB v2) — documentos de dirección

Índice y tabla de autoridad de la documentación de dirección. `01`–`04` fijan el contrato
técnico; `06`–`08` y `13` describen el producto; `05` es el estado; `12`, los pendientes; `19`, el
modelo físico del código. La historia está en `docs/archive/`. Los principios para escribir y
mantener estos documentos (un dueño por hecho, cifras que no se escriben a mano, cabecera de estado)
están en `docs/README.md`; lo transitorio, en `bitacora.md`.

**Dirección vigente (borradores):** el 2026-11-15 el dueño cambió el marco (kimun ve, sintetiza y genera; la
realidad vive en las fuentes; git para el nivel de archivo) y el 2026-11-16 aprobó un plan. Eso está en
`drafts/sesion-2026-11-15.md` (sus palabras, textuales), `drafts/diseno-declaraciones.md`,
`drafts/diseno-evaluar.md` y `drafts/diseno-generar.md` (los diseños que salen de ellas: borradores del
coordinador, elecciones suyas y no decisiones del dueño) y `drafts/plan-producto.md` (el plan por etapas, con su avance). Son borradores (van en la
tabla de autoridad como punto 0), y son lo vigente para la dirección: donde un documento numerado describe lo contrario, vale el borrador (ver «Mecanismos diferidos o reemplazados»).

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

`drafts/arquitectura-anillos-plugins.md` (2026-11-27) está **superado** por esos dos: sus nombres
(`kimun.host`, `kimun.engine`, `kimun.surface`) ya no existen. `AGENTS.md` es solo una puerta de
entrada; no es autoridad.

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
2. `14-juego-del-lenguaje.md` (borrador estable 2026-10-08; revisa `01 §4` (principio 1), `07` y
   `12 §3`: mientras esas revisiones no se integren en sus documentos, gana)
3. `02-sustrato-computacional.md`
4. `03-estandares-de-codigo.md`
5. `04-superficie-markdown.md`
6. `06-superficies-y-cli.md`, `07-modelos-como-nodos.md`, `08-distribucion.md`,
   `13-include.md`, `19-polylith.md` (cada uno dueño de su tema)
7. `05-estado.md` (estado y decisiones vigentes)
8. `tests/promises.md` (evidencia)
9. `desk/atoms/` (`epoch:v2` prevalece sobre los atoms anteriores)
10. `12-ecosistema-y-pendientes.md` (las filas del store retirado se leen como historia)
11. Histórico, no autoritativo: `10-escala.md` (el store se retiró el 2026-12-02) y `docs/archive/`;
    nunca corrigen a `docs/v2/`

## Documentos

| doc | estado | qué posee |
|---|---|---|
| `00-nucleo.md` | vigente | el núcleo de kimun en una página (Claude y Astra, 2026-10-09; borradores en `drafts/nucleo-*.md`) |
| `01-orden-filosofico.md` | vigente | qué es el objeto persistido, las capas S/M/G, las garantías y lo retirado del diseño anterior |
| `02-sustrato-computacional.md` | vigente | estructuras, invariantes, runtime, roadmap y el contrato de revisión |
| `03-estandares-de-codigo.md` | vigente | anillos de dependencia (`bb lint`), compartimentación, docstrings y tests |
| `04-superficie-markdown.md` | vigente | perfil SLDB-MD: CST, AST neutro, render canónico, mapeo al pool, opacos |
| `05-estado.md` | vigente | estado actual fechado y la tabla de decisiones 1–47 y las del dueño del 2026-11-15, y las elecciones del coordinador del 2026-11-16 |
| `06-superficies-y-cli.md` | vigente | inventario de la CLI vigente, envelope, códigos de salida y rutas de `serve`; las secciones de la superficie retirada el 2026-12-02 están en `docs/archive/v2/06-cli-retirada-2026-10-09.md` |
| `07-modelos-como-nodos.md` | vigente | modelos como descriptores EDN en el árbol `models`; frontmatter y segmentos |
| `08-distribucion.md` | vigente | topología de repos, toolchain, `bb jar`/`bb release`, layout e instalación |
| `10-escala.md` | historico | formato y coste del store en disco, **retirado el 2026-12-02** (la nota de su cabecera manda); se conserva como historia. El nivel de archivo lo ve git |
| `12-ecosistema-y-pendientes.md` | vigente | pendientes de kimun, consumidores de v1 y la capa G (`wittgenstein`) |
| `13-include.md` | vigente | `kimun.include.edn`: qué versiona un repo en git y el grupo `include` |
| `14-juego-del-lenguaje.md` | vigente | **reordenado por tema (`DOC1` / `F18`)**: separa contrato objetivo, estado implementado, decisiones abiertas (`D-G`; `D0` es desde el 2026-11-15 contrato S–M derivado) e historia; integra `P1–P15`, tres capas (`§19`), clases/anclaje vs. generación (`§18`), trackeable vs. trackeado (`§20`), identidad vs. huella Merkle (`§21`, contrato `D0` derivado por el concilio; implementación `K1`) y decisiones `21–46` |
| `16-modelos-como-subgrafos.md` | borrador | **spec M1 (Etapa A, diseño objetivo)**: modelos de anclaje vs. generación, selectores EDN sobre substrato tree-sitter (`R3`), herencia de clases e inmutabilidad de contrato (`14 §18`, pendiente de `P1` y `K1` para implementar) |
| `17-estandares.md` | vigente | **manual de estándares** (2026-12-03): qué estándar (W3C y otros) cumple cada rol en kimun, su estado y qué pieza de sldb reemplaza; se consulta antes de diseñar cualquier formato, vocabulario o mapeo |
| `18-superficie-para-consumidores.md` | vigente | **contrato de superficie para consumidores (`RS2`, 2026-12-12)**: por consumidor (deskops, pron, graph_ui, specIR/spec2viz) qué uso de sldb tiene equivalente en kimun —CLI, HTTP, MCP, paquete montado por `kimun.lock.edn`, envoltorio Python— con su estabilidad (estable/alpha/ninguna), el contrato de envelope y códigos de salida, y lo que **no** se garantiza |
| `19-polylith.md` | vigente | **modelo Polylith del repo**: componentes con interfaz, bases (`cli`/`http`/`mcp`), conos y proyectos (`projects/*`), `poly` como chequeo estructural JVM, Babashka como puerta y cómo se agrega un brick |
| `tests/promises.md` | vigente | promesa normativa de `02`/`04` → test que la prueba |
| `drafts/sesion-2026-11-15.md`, `drafts/diseno-declaraciones.md`, `drafts/plan-producto.md` | borrador | **borradores, pero lo vigente para la dirección** (2026-11-15/16): las palabras del dueño (textuales), el diseño de las declaraciones y el plan aprobado por etapas (con su avance al 2026-11-16) |
| `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md` | borrador | **borradores del coordinador** (2026-11-16, elecciones suyas, no decisiones del dueño): evaluar declaraciones como Clojure (lo implementado, con sus «Decidido al implementar») y generar documentos desde las proposiciones (`declare generate` está en curso, no hecho) |
| `drafts/` (resto) | borrador | **no autoritativo**: registro de la sesión 2026-10-08/09, **preguntas abiertas al dueño**, análisis previo del 14, dudas de la capa G, IDs a partir de Matrix |
| `runs/research/2026-10-08/` | historico | evidencia de la sesión: spikes R1–R3, dossiers del store, reportes de las tandas A y S |
| `09-evaluador-anclado.md` | historico | archivado en `docs/archive/v2/09-evaluador-anclado.md` (no implementado) |

Diagramas: fuente YAML en `docs/architecture/spec2viz/v2-*.yml`, render en
`docs/architecture/spec2viz/rendered/v2/*.mmd`; se editan en YAML y se vuelven a renderizar
(`spec2viz diagram render … --renderer mermaid`).

## Orden de lectura

Por intención (la tabla corta de entrada está en `AGENTS.md`):

- **Entender qué es kimun:** `00-nucleo.md` → `principios.md` → `01` (por qué) → `02` (qué) → `04`
  (la superficie Markdown). Después, la dirección vigente: `drafts/sesion-2026-11-15.md` (palabras
  del dueño), `drafts/diseno-declaraciones.md`, `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md`
  y `drafts/plan-producto.md` (borradores, pero lo vigente).
- **Tocar el código o la arquitectura:** `19` (modelo físico, conos, cómo se agrega un brick) →
  `03` (capas y reglas de dependencia) → `components/*/brick.edn` y `scripts/check_rings.clj`.
- **Usar o extender la CLI y los consumidores:** `06` (la CLI), `18` (consumidores), `07` (modelos),
  `13` si vas a versionar un repo con kimun; `tests/promises.md` para la evidencia.
- **Saber el estado y lo que falta:** `05` (estado y decisiones), `12` (pendientes, leídos a través
  del plan), `bitacora.md` (lo más reciente) y `desk/` (`deskops list tasks`).
- **Historia:** `10` (store retirado) y `docs/archive/`.

Agente que retoma: `AGENTS.md` → `principios.md` → «Arquitectura vigente» (arriba) → `00` → los
borradores vigentes → `05` → el documento dueño del tema de la tarea.

## Mecanismos diferidos o reemplazados

Una frase por documento; los textos de abajo siguen en sus documentos y no se han reescrito.

- `02 §5` (revisiones encadenadas, historia de archivos en el store) y `10` (árbol Merkle por ruta,
  recolección): describen mecanismos que **rehacen git**; el dueño los difirió explícitamente el 2026-11-15
  (`drafts/sesion-2026-11-15.md §11`); kimun usa git para el nivel de archivo.
- `14 §20` en lo del nivel de archivo (Merkle por ruta de lo trackeado): mismo caso; vale en lo de
  «solo lo anclado importa a nivel de campo».
- `16` en lo de leer como fuentes los Markdown del desk con modelos regenerados (`M2`): reemplazado; lo que
  generaba SLDB pasa a ser materialización desde modelos (`drafts/sesion-2026-11-15.md §4`). Su modo de
  compatibilidad con v1 (`:legacy-v1-template`, `§3.5`) se borró el 2026-11-16.
- `07` (modelos como nodos con la plantilla de v1): el modelo como receta de materialización desde el grafo
  está en `drafts/plan-producto.md`, etapa 5, y en `16`.
- La paridad con v1 está suspendida (`drafts/sesion-2026-11-15.md §8`); sus pruebas y su marcador se borraron el 2026-11-16.
- No existe un documento `11`: el diseño de adaptadores se retiró y el subsistema se borró el 2026-11-15.

Lo retirado del diseño anterior está en `01 §7`.

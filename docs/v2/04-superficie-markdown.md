---
estado: vigente
posee: perfil SLDB-MD: CST, AST neutro y render canónico
fuentes: [tests/promises.md]
al: 2026-12-21
---

# SLDB v2 — Superficie Markdown (perfil SLDB-MD)

> **Nota 2026-12-14 — vigencia.** El perfil SLDB-MD y su AST siguen vigentes; cambió el
> entorno: el parser es solo el pod de tree-sitter (decisión 13, 2026-12-01), las lenguas viven
> en `kimun.markdown.*` (no `kimun.surface.markdown.*`) y el «pool» del store se retiró el
> 2026-12-02 (`05-estado.md`). La medición de §11.2 se conserva como evidencia del parser.

> Primera superficie del kernel: texto Markdown → CST → AST estructural neutro → árbol
> de documento + hojas de texto en el pool, y de vuelta. Precisa `docs/v2/02 §7` con
> reglas cerradas para implementarla. Vive en el anillo 2 (`kimun.surface.markdown.*`),
> fuera del kernel.

## 1. Alcance: un perfil, no todo CommonMark

El perfil SLDB-MD es un **subconjunto cerrado y canónico de CommonMark** (una sola forma
de escribir cada construcción). Lo que está fuera del perfil no se rechaza ni se pierde:
se conserva como región **opaca** (§7). La
conformidad CommonMark completa es un drawer posterior; el perfil es suficiente para que
`parse(render(A)) == A` sea una propiedad demostrable y para que el informe de
direccionabilidad diga con exactitud qué parte de un documento es operable.

## 2. Puerto de grafemas

`kimun.ports/TextSegmenter`: `(graphemes [this s])` → **vector de strings**, un
elemento por clúster de grafemas (UAX #29) de `s`, en orden; `(apply str v) == s`. La
longitud en grafemas es `(count v)`. Implementación: `java.text.BreakIterator`
(`getCharacterInstance`) en Babashka/JVM; `Intl.Segmenter` en Node (task de paridad).
Todos los offsets de este documento son índices en ese vector.

## 3. CST (invariante 8)

`cst/parse` es **total** y **lossless**: divide el texto en una secuencia de bloques con
sus líneas de origen, sin interpretar inlines.

```clojure
{:blocks [{:kind :heading|:paragraph|:code|:quote|:list|:thematic-break|:html|:table|:frontmatter|:blank
           :lines ["…" …]            ; líneas tal cual, sin el salto de línea
           :start 0}                 ; índice de la primera línea
          …]
 :newline "\n"                        ; "\r\n" si la primera línea termina así, "\n" si no
 :trailing-newline? true}             ; si el texto termina en salto de línea
```

`(cst/text cst) == texto original` **siempre** (invariante 8): cada línea conserva su `\r`
si lo tenía, así que reconstruir es unir todas las `:lines` con `"\n"` y añadir un salto
final si `:trailing-newline?`. El campo `:newline` es informativo.
Un texto vacío da `{:blocks [] …}`. Un texto con saltos mezclados (`\r\n` y `\n`) se
segmenta por `\n` y cada línea conserva su `\r` final como parte de la línea, así que la
reconstrucción sigue siendo exacta.

Un documento que empieza con `---` seguido de líneas no vacías y un cierre `---` se
segmenta con `cst/parse-document` como un bloque `:frontmatter`, byte a byte; `cst/parse`
(usado dentro de quotes y items) no reconoce frontmatter. El AST lo conserva como opaco
`"markdown/frontmatter"` (§7; forma y motivo en `07-modelos-como-nodos.md` §5).

### 3.1 Reglas de segmentación

Las líneas se recorren en orden. Un bloque "está abierto" hasta que una regla lo cierra.
Regla de **inicio de bloque** para una línea `L` (se aplica la primera que coincida; los
patrones son sobre `L` sin su `\r` final):

| # | patrón (regex) | bloque |
|---|---|---|
| 1 | `^\s*$` | `:blank` |
| 2 | `^ {0,3}(`{3,}\|~{3,})([^`]*)$` | `:code` (fence; el grupo 2 recortado es el *info string*) |
| 3 | `^ {0,3}#{1,6}( |$)` | `:heading` |
| 4 | `^ {0,3}([-*_])( *\1){2,} *$` | `:thematic-break` |
| 5 | `^ {0,3}>` | `:quote` |
| 6 | `^ {0,3}([-*+]\|\d{1,9}\.)( |$)` | `:list` |
| 7 | `^ {0,3}<[A-Za-z/!?]` | `:html` |
| 8 | `^ {0,3}\|` | `:table` |
| 9 | cualquier otra | `:paragraph` |

Reglas de **continuación/cierre** (qué líneas siguientes pertenecen al bloque abierto):

- `:blank`: líneas consecutivas que cumplen 1.
- `:code`: todas las líneas hasta la primera que cumple `^ {0,3}(C){n,} *$` donde `C` es el
  carácter del fence de apertura (`` ` `` o `~`) y `n` su longitud; esa línea de cierre
  pertenece al bloque. Sin cierre, hasta el final del texto. Un fence de `~` no cierra
  uno de `` ` `` ni al revés.
- `:heading`, `:thematic-break`: una sola línea.
- `:quote`: líneas consecutivas que cumplen 5. Una línea en blanco cierra el quote (dos
  quotes separados por blanco son dos bloques).
- `:list`: una línea siguiente pertenece a la lista si (a) cumple 6 **con el mismo tipo
  de marcador** que el primer item (misma viñeta `-`/`*`/`+`, u ordenada) y con indent
  < `w`, o (b) es una línea en blanco **seguida** de una línea que cumple (a) o que
  empieza con ≥ `w` espacios,
  donde `w` es el ancho del marcador del primer item (`2` para `- `, `len("n. ")` para
  ordenadas), o (c) empieza con ≥ `w` espacios, o (d) es una línea no en blanco que no
  cumple ninguna regla 2–8 (continuación perezosa del párrafo del item). En cualquier
  otro caso la lista se cierra **antes** de esa línea (las líneas en blanco no absorbidas
  forman su propio `:blank`).
- `:html`, `:table`: hasta la siguiente línea en blanco (exclusive) o el fin.
- `:paragraph`: líneas consecutivas que no cumplen 1–8.

La regla (b) de listas necesita **una línea de lookahead**: el segmentador conserva la
línea en blanco pendiente y decide al ver la siguiente; es la única regla no local.

### 3.2 Del CST a bloques anidados (quotes e items)

Los contenedores se parsean **recursivamente** con el mismo segmentador:

- `:quote`: a cada línea se le quita el prefijo `^ {0,3}> ?` (el `>` y, si existe, un
  espacio); las líneas resultantes se vuelven a segmentar y convertir en bloques (§4).
- `:list`: se divide en items en cada línea que cumple la regla 6 con el mismo tipo de
  marcador. El contenido de un item = su primera línea con el marcador y su espacio
  sustituidos por `w` espacios, más sus líneas siguientes; después **todas** las líneas
  del item se dedentan quitando `min(w, espacios iniciales)` espacios (una línea de
  continuación perezosa tiene 0 y queda igual). Ese texto se segmenta y convierte
  recursivamente. `w` es el ancho del marcador del primer item (`2` para `- `,
  `len("n. ")` para el primer marcador ordenado).
- El **join** de líneas de un párrafo o heading (§4: "unidas por un espacio") ocurre en la
  conversión a AST de cada nivel, sobre las líneas ya dedentadas de ese nivel.

## 4. AST estructural neutro

```clojure
Doc     = {:type :document :attrs {} :children [Block …]}
Block   = {:type :heading   :attrs {:level 1..6 :marks Marks} :text Text}
        | {:type :paragraph :attrs {:marks Marks} :text Text}
        | {:type :code      :attrs {}  o {:lang "…"} :text Text}     ; :lang solo si hay info string
        | {:type :quote     :attrs {} :children [Block …]}
        | {:type :list      :attrs {:ordered false} o {:ordered true :start n} :children [Item …]}
        | {:type :item      :attrs {} :children [Block …]}
        | {:type :thematic-break :attrs {}}
        | {:type :opaque    :format "markdown/html"|"markdown/table"|"markdown/frontmatter"|"markdown/unparsed" :blob "…"}
Text    = string NFC sin marcas
Mark    = [:emphasis s e] | [:strong s e] | [:code s e] | [:link s e url]
```

- `s`, `e` son offsets en grafemas sobre `Text`, semiabiertos `[s, e)`, con
  `0 ≤ s < e ≤ (count graphemes)`. **Orden canónico** de `Marks`: por `s` ascendente,
  luego `e` **descendente** (la marca exterior antes que la interior), luego el nombre
  del kind ascendente; es decir, ordenadas por la clave `[s (- e) (name kind)]`.
- Dos marcas son **disjuntas** si `e₁ ≤ s₂` o `e₂ ≤ s₁`, **anidadas** si `s₁ ≤ s₂` y
  `e₂ ≤ e₁` (o al revés). Todo par debe ser disjunto o anidado; dos marcas del mismo
  kind no pueden anidarse ni tener el mismo rango; `:code` no puede contener otras marcas;
  `:link` no puede contener `:link`. `url` no contiene espacios, `(`, `)` ni saltos.
- `:code` (bloque) guarda el texto tal cual, sin marcas ni escapes; `Text` es el
  contenido entre fences unido con `\n`, sin salto final.
- Texto de un `:heading`/`:paragraph`: sus líneas fuente unidas por **un espacio**, tras
  quitar el marcador de heading (y un cierre opcional `#+` al final del heading),
  recortar espacios al inicio y al final de cada línea, aplicar el parser inline (§5) y
  normalizar a NFC.

### 4.1 ASTs canónicos

`render` (§6) es inyectivo sobre el conjunto **canónico** de ASTs, que es el que `gen-ast`
genera y el que `parse` siempre produce:

1. `Text` de heading/párrafo no empieza ni termina en espacio, no contiene `\n` ni `\t`, y
   el de párrafo no está vacío (el de heading puede estarlo).
2. `Marks` cumple §4 y ninguna marca tiene rango vacío; el primer y el último grafema
   de cada marca no son espacios (un delimitador junto a un espacio no abre/cierra en
   §5); dos marcas **disjuntas** dejan al menos un grafema entre ellas (`e₁ < s₂`), porque
   dos delimitadores contiguos formarían una racha distinta; el contenido de una marca
   `:code` no empieza ni termina en backtick (se fundiría con su delimitador); un
   `:emphasis` exterior y un `:strong` interior no comparten inicio ni fin (una racha
   `***` siempre se lee como strong exterior + emphasis interior).
3. `:attrs` tiene exactamente las claves de la tabla de §4 (`:lang` solo cuando no está
   vacío).
4. Dos hermanos consecutivos no son ambos `:list` con el mismo `:ordered`, ni ambos
   `:opaque`, ni ambos `:paragraph`… — **falso**: párrafos y opacos consecutivos sí son
   canónicos (una línea en blanco los separa); solo se prohíbe la pareja de listas del
   mismo tipo (se fusionarían al re-parsear).
5. El primer bloque de un `:item` es un `:paragraph`, `:heading`, `:code` u `:opaque`
   (nunca otra lista, quote o break: el marcador necesita contenido en su línea).
6. `:blob` de un opaco no contiene líneas en blanco ni empieza con espacios más allá de
   3; su primera línea cumple la regla 7 u 8 de §3.1 (html/table), es un frontmatter
   válido que abre en `---` y es el **primer** bloque del documento, o, para
   `markdown/unparsed`, no cumple 1–8.
7. `:code` `:text` no contiene una línea que sea solo su carácter de fence repetido ≥ el
   largo del fence elegido (el renderer garantiza esto eligiendo el largo).
8. `:list` no está vacía; cada `:item` tiene ≥ 1 bloque.

## 5. Parser inline (paragraph/heading → Text + Marks)

Entrada: la línea lógica del bloque (§4, líneas unidas por un espacio). Salida:
`{:text Text :marks Marks}` o `:unparsed` (el bloque se vuelve opaco). Algoritmo
determinista de una pasada con una pila de delimitadores:

1. **Escapes**: `\` seguido de un carácter de puntuación ASCII (`` !"#$%&'()*+,-./:;<=>?@[\]^_`{|}~ ``)
   emite ese carácter literal; `\` seguido de otra cosa es un `\` literal.
2. **Code span**: una racha de `n` backticks abre; se cierra en la siguiente racha de
   **exactamente** `n` backticks; el contenido es literal (sin escapes ni marcas); si no
   hay cierre, `:unparsed`. Genera `[:code s e]` sobre el contenido (sin los backticks).
   Un code span vacío (` `` `) es `:unparsed`.
3. **Énfasis**: una racha de `*` de longitud 1 es un delimitador de `:emphasis`; de 2, de
   `:strong`; de 3, `:strong` + `:emphasis` (exterior strong); ≥ 4, `:unparsed`. Un
   delimitador **abre** si el carácter siguiente no es espacio ni fin; **cierra** si el
   anterior no es espacio ni inicio. Al cerrar, el kind debe coincidir con la cima de la
   pila; si no coincide (p. ej. `*a **b* c**`), o queda un delimitador abierto al final,
   `:unparsed`. `_` nunca es delimitador: un `_` con letra/dígito solo a un lado (que en
   CommonMark sería énfasis) es `:unparsed`; entre letras (`snake_case`) o entre espacios
   es literal.
4. **Link**: `[` abre; se cierra con `](url)` donde `url` = `[^\s()]+`; el texto entre
   corchetes se parsea con estas mismas reglas (puede contener énfasis/code, no links).
   `[` sin esa forma exacta (referencias `[x][r]`, `[x]`, footnotes `[^1]`, wikilinks
   `[[x]]`, imágenes `![x](u)`) ⇒ `:unparsed`. `]` suelto ⇒ `:unparsed`.
5. **HTML inline y autolinks**: `<` seguido de letra, `/`, `!` o `?` ⇒ `:unparsed`; otro
   `<` es literal.
6. Todo lo demás es literal. Al final: `Text` = los literales concatenados (NFC);
   `Marks` = las marcas cerradas, con offsets calculados sobre los grafemas de `Text`,
   ordenadas por la clave canónica. Si `Marks` viola §4 (p. ej. dos `:emphasis` anidados
   por `*a *b* c*`), `:unparsed`.

## 6. Render canónico (invariante 9)

`render(ast)` produce **una sola** forma, con `\n` como salto y salto final:

- Bloques hermanos separados por **una** línea en blanco; un `:item` renderiza su primer
  bloque en la línea del marcador y los siguientes indentados `w` espacios (§3.1) —
  **también las líneas en blanco** dentro del item llevan los `w` espacios, para que
  cuenten como continuación indentada (regla c) —, sin línea en blanco entre items de
  la misma lista.
- heading: `#` × level + ` ` + inline (o solo `#` × level si el texto es vacío);
  párrafo: inline en **una línea**.
- inline: se recorre `Text` por grafemas; en cada offset se emiten primero los cierres
  de las marcas que terminan ahí (interiores antes que exteriores, es decir en orden
  inverso de apertura) y luego las aperturas de las que empiezan ahí (orden canónico).
  `:emphasis` → `*…*`, `:strong` → `**…**`, `:code` → `` `…` `` con tantos backticks como
  la racha máxima interior + 1, `:link` → `[…](url)`. Dentro de un `:code` el texto va tal
  cual; fuera, cada grafema que sea `\`, `*`, `_`, `[`, `]`, `` ` ``, `<` o `|` se emite
  precedido de `\` (en un heading también `#`, para que un `#` final no se lea como
  cierre; y `!` cuando lo sigue inmediatamente la apertura de un link, para no formar
  `![`). Además, si la línea resultante empezara cumpliendo alguna regla 2–8
  de §3.1 (`#`, fence, break, `>`, marcador de lista, `<`, `|`), se escapa su primer
  carácter no-espacio (`\#`, `\-`, `1\.`, `\>`, …).
- code: fence de `` ` `` × `max(3, racha máxima de backticks al inicio de línea en el
  texto + 1)`, `:lang` pegado al fence de apertura, texto, fence de cierre.
- lista: `- ` para no ordenadas; `<n>. ` con `n` desde `:start` incrementando 1 por item
  para ordenadas; las líneas de continuación se indentan `w` = ancho del **primer**
  marcador (`2` o `len("<start>. ")`), exactamente el ancho por el que §3.2 dedenta.
- quote: cada línea del render de sus hijos prefijada con `> ` (`>` solo si la línea
  es exactamente vacía; una línea en blanco indentada conserva sus espacios).
- thematic break: `---`.
- opaco: `:blob` tal cual.

`parse(render(A)) == A` para todo `A` canónico, y `render(parse(s))` es idempotente.

## 7. Regiones opacas (addressability; `docs/v2/01` §4, principio 7)

Por defecto, el perfil las conserva como `:sign/:opaque`, con hash sobre el blob y sin bajar a su contenido. Un modelo puede declarar que se baje (§7.1). Son estas:

- bloques `:html` → `"markdown/html"`; bloques `:table` → `"markdown/table"`;
- un frontmatter inicial → `"markdown/frontmatter"` (bloque completo, `---` incluidos;
  `07-modelos-como-nodos.md` §5);
- párrafos y headings cuyo inline devuelve `:unparsed` → `"markdown/unparsed"`, blob =
  sus líneas fuente unidas con `\n` (sin el marcador de heading procesado: la línea tal
  cual);
- listas cuyo dedentado deja un item sin bloques o con un primer bloque que no es
  párrafo/heading/código/opaco → todo el bloque `:list` opaco `"markdown/unparsed"`
  (un cambio de marcador no mezcla: cierra la lista y abre otra, §3.1).

Las regiones opacas se re-emiten byte a byte, así que un documento fuera del perfil
sigue cumpliendo `parse(render(parse(s))) == parse(s)`.

### 7.1 Profundidad declarada: lo opaco y la recursión (JP, 2026-12-04)

Que el perfil deje un bloque como `:opaque` no fija hasta dónde llega el modelo, y
tampoco es un hueco que haya que llenar. Las dos lecturas son a priori, y en kimun no
hay a prioris: **cada caso o modelo declara** hasta dónde se baja y qué se rastrea.

- **El AST es recursivo.** Son solo grafos de la misma forma, a cualquier profundidad.
  Un archivo no es "un tipo por archivo": un Markdown puede llevar un bloque Python, ese
  bloque un docstring, el docstring Markdown, y así hacia abajo, con un tipo y un
  lenguaje por nodo.
- **Dejar un bloque opaco es una opción válida.** Muchas veces no interesa saber qué
  hay adentro. Entonces el bloque es un solo nodo, se ancla entero y su contenido es
  texto. Un párrafo con un `[[link]]` puede quedar así si el modelo no necesita tratar
  ese link como algo propio, por ejemplo cuando no le importa que el link cambie.
- **Bajar un nivel es otra opción.** Cuando el modelo lo declara, el contenido del
  bloque se vuelve a parsear con la gramática que le corresponde, y sus partes pasan a
  ser nodos del grafo, que se pueden recorrer y anclar. Ejemplos: los campos de un
  frontmatter, las filas y celdas de una tabla, un `wiki_link` dentro de un párrafo.
  Un caso existente: la superficie de modelos parsea el frontmatter con `clj-yaml`
  (`07` §5).
- **Qué se rastrea también se declara.** Un modelo puede indexar todos los campos de
  un frontmatter y rastrear solo algunos.

El estándar para pasar de una gramática a otra es el de las **inyecciones de
tree-sitter** (`injections.scm`). `tree-sitter-md` 0.5.3, que ya usa el pod, declara
estas inyecciones:

- yaml en el frontmatter `---` y toml en `+++`;
- html en los bloques html;
- en el código con cerca, el lenguaje de su info string;
- `markdown_inline` en el texto, con el nodo `wiki_link`.

Las tablas son `pipe_table` en la gramática de bloques. El pod parsea Markdown,
`markdown_inline`, Python, JS/TS/TSX, SQL, Clojure y YAML (`tree-sitter-yaml` 0.7.2,
desde 2026-12-04); html no.

**Lo que existe (2026-12-04).** Bajar se declara de dos maneras, y ninguna baja sola:

1. **Por caso: anclas recursivas** (`kernel/anchoring/declared.cljc`, la composición
   `refinedBy` de Web Annotation). Un localizador sigue más allá de una parte con un
   paso `{:in <lenguaje>}` y un localizador de ese lenguaje, que se resuelve sobre el
   **contenido** de la parte que eligieron los pasos anteriores; se encadena sin límite
   de profundidad. El lenguaje lo declara quien ancla, no se deduce de la info string.
   El contenido lo da cada lenguaje (`:content` del contrato,
   `kernel/trees/language.cljc`): el cuerpo de un bloque de código con cerca, el YAML
   entre los `---` del frontmatter, el blob de cualquier otro bloque opaco (una tabla,
   html), el texto de un docstring de Clojure o de Python/JS/TS/SQL. Las líneas que
   devuelve son líneas del ARCHIVO, el hash es el de la parte más interna, `:kind` es
   el más interno y la fila lleva `:in [lenguajes…]`. Se vigila como cualquier ancla:
   `stores health`, `(certainty)` y el doctor la ven, y queda `:unresolved` o
   `:mutated` cuando la parte interna se va o cambia aunque el bloque de afuera siga
   en su lugar. Formas:
   - una función Python dentro de un bloque de código:
     `(at "docs/a.md" ["Intro"] {:type :code :n 1} {:in :python} {:symbol "f"})`;
   - un campo del frontmatter (el frontmatter es el primer bloque opaco de la sección
     raíz): `(at "docs/a.md" [] {:type :opaque :n 1} {:in :yaml} {:key ["status"]})`;
     en un `.yaml`/`.yml` la misma forma sin pasos: `(at "c.yaml" {:key ["deps" 0 "id"]})`
     (cada clave es un string; un entero es el índice de un ítem de secuencia, desde 0
     como en JSON Pointer);
   - una celda de una tabla (filas de datos desde 1; la cabecera no es fila de datos):
     `(at "docs/a.md" ["Estado"] {:type :opaque :n 1} {:in :table} {:row 2 :col "Estado"})`,
     o la fila entera con `{:row 2}`;
   - recursión: una sección del Markdown del docstring de una función que está en un
     bloque de código, y una función dentro de ese Markdown:
     `(at "docs/a.md" ["Intro"] {:type :code :n 1} {:in :python} {:docstring "f"} {:in :markdown} ["Uso"] {:type :code :n 1} {:in :python} {:symbol "g"})`.
2. **Por modelo: el índice como grafo.** El `doc` que ve un lector
   (`lib/declare/reading.cljc`) trae `:front` (el frontmatter) y `:tables` (cada tabla
   de pipes del cuerpo con su ruta de secciones, su línea, la cabecera y las filas como
   vectores de celdas); con `(reading (files PATRÓN) LECTOR :ids)` trae además `:ids`,
   `{ruta id}` de los documentos del proyecto que declaran `id`, para que un campo que
   nombra otro documento por su ruta (`desk/rituals/phase.md`) llegue a su nodo
   (`ritual-phase`) y no al nombre del archivo. Un lector que quiere una proposición por fila o por celda la
   emite desde ahí; nada se indexa si ningún lector lo declara.

Las inyecciones de `tree-sitter-md` (`injections.scm`) no se consultan: dicen qué
gramática *podría* ir adentro; en kimun la elige la declaración.

## 8. Mapeo al pool (docs/v2/02 §2.1)

| AST | nodo del pool |
|---|---|
| `:document`, `:quote`, `:list`, `:item`, `:thematic-break` | `:sign/:block {:format :markdown :type <type> :attrs <attrs>}` |
| `:heading`, `:paragraph`, `:code` | `:sign/:block {:format :markdown :type <type> :attrs <attrs>}` con **exactamente un hijo** `:sign/:text {:text Text}` |
| `:opaque` | `:sign/:opaque {:format <format> :blob <blob>}` |

El árbol es `:kind :document`, `:name` = el nombre que pasa el llamante; el orden de
hermanos es el del documento. Las marcas viven en `:attrs` del bloque padre y **entran
en su hash** (son contenido canónico, no una capa derivada: no se pueden recomputar
desde el texto plano); las hojas `:text` son compartibles entre documentos (mismo texto
⇒ mismo nodo). `docs/v2/02 §4` queda precisado así: la capa "markup inline" del stand-off
es **almacenada** en el bloque; las capas UAX #29 sí son derivadas.

Funciones (todas puras, en `kimun.surface.markdown.plan`):

- `(ast->plan host ast {:tree-id ulid|nil :name str :actor str :timestamp str :base rev|nil})`
  → `TransactionPlan` con un `:add-node` por nodo **distinto** (un mismo texto o un mismo
  bloque —todos los `:item`— ⇒ un alias reutilizado), un `:new-tree` y un
  `:add-edge :ownership` por posición, con `:parent` = path del padre y `:order` =
  índice del hijo (docs/v2/02 §3.1: árboles de posiciones). Alias: `:n<i>` en orden de
  primera aparición; el árbol `:t`.
- `(store->ast store tree-id)` → AST: parte de `(get-in store [:trees tree-id])`, recorre
  `:children` desde el root; cada id se resuelve con `revision/get-object`; un
  `:sign/:block` produce el bloque `{:type (:type content) :attrs (:attrs content)}` y, si
  su tipo es heading/paragraph/code, toma `:text` de su único hijo `:sign/:text`; un
  `:sign/:opaque` produce `{:type :opaque :format :blob}`; los demás bloques toman sus
  hijos recursivamente. Lanza `:markdown/not-a-document` cuando: el árbol no existe; el
  root no es `:sign/:block` de `:type :document`; un bloque no es `:sign/:block` ni
  `:sign/:opaque`, o su `:format` no es `:markdown`; un heading/paragraph/code no tiene
  exactamente un hijo `:sign/:text`; un `:list` tiene un hijo que no es `:item`; un
  `:text` u `:opaque` tiene hijos.
- `(markdown->plan host text opts)` = `ast->plan` ∘ `parse`; `(store->markdown store tree-id)`
  = `render` ∘ `store->ast`.
- `(markdown->update-plan host store tree-id text {:actor :timestamp :base})` (hito 5b)
  → `TransactionPlan` que **reingesta** un fichero editado fuera del kernel sobre un árbol
  que ya existe: `:add-node` de los nodos que falten, un `:detach [0]` por cada hijo actual
  del root (repetido, porque los hermanos se corren) y los `:add-edge :ownership` del AST
  nuevo. El root **no se toca**: en este perfil siempre es el mismo nodo `:document`
  (`{:format :markdown :type :document :attrs {}}`), y la función lo **verifica** — si el
  root del AST nuevo no es el nodo raíz del árbol, levanta `:markdown/root-changed` en vez
  de re-enraizar, porque re-enraizar exigiría un `:replace` y un `:replace` registra una
  sucesión que la superficie no tiene derecho a inventar; un árbol que no existe es
  `:markdown/not-a-document`, como en `store->ast`. No emite **ningún** `:replace`, y por
  tanto ninguna arista `supersedes`: la superficie ve texto nuevo, no sabe qué sustituyó a
  qué, y ésa es exactamente la definición de cambio externo de `docs/v2/02 §6`. Los nodos
  que sobreviven a la edición son content-addressed, así que se vuelven a colocar y siguen
  `intact`; los que desaparecen quedan `orphan` y los recoge `reconcile/proposals`.

### 8.1 Hojas y árbol por referencia (formato 4, docs/v2/14 §18–§19, docs/v2/10 §11)

El mapeo no cambia (el árbol sigue siendo el mismo, con las mismas posiciones y los mismos
ids), pero en un store formato 4 **qué se persiste** sí: por defecto (`:content
:by-reference`) el documento con anchor externo se registra con su anchor, su clase y su hash
raíz; su árbol, bloques y valores de campo NO se escriben en el CAS, viven en
`<store>/cache/` y se recalculan del archivo (el resolver `kimun.surface.docs/doc-tree`
verifica `merkle-root`). El texto se lee del archivo. Con `:content :inline`
(`docs create|track --inline`, `:store {:content :inline}`) sí se escribe el signo verbatim
del texto y el árbol, como en el formato 2. En todos los casos
`store->ast`/`store->markdown` funcionan: `docs` resuelve `:source` desde el signo si lo hay,
si no desde el archivo (mientras su fingerprint coincide) y si no desde el árbol (del CAS o
del caché). `ast->update-plan` (que diffea posiciones contra el árbol del CAS) es el camino
de los documentos `:inline`; un documento con archivo se actualiza por el registro
(`:register-tree`), sin árbol en el plan.

## 9. Informe de direccionabilidad

```clojure
(report host ast)
=> {:blocks n                      ; bloques de cualquier tipo, contando anidados
    :structural n :opaque n
    :coverage 0.0..1.0            ; grafemas en :text (heading, paragraph, code) / (esos + grafemas de los :blob)
    :opaque-regions [{:path [i j …] :format "…" :graphemes n} …]}   ; path = índices de hijo completos desde el documento
                                                                     ; (documento→quote 0→opaco 2 ⇒ [0 2]), en orden de documento
```

`coverage` = 1.0 para un documento sin opacos; los marcadores y escapes del render no
cuentan (no son contenido).

## 10. Garantías y tests (docs/v2/03 §5)

La traza promesa → test de esta superficie está en `docs/v2/tests/promises.md`, sección
"§04 — superficie Markdown"; esta tabla solo la resume.

| promesa | test |
|---|---|
| inv. 8: `(cst/text (cst/parse s)) == s` ∀ `s` (incl. `\r\n`, tabs, blancos finales, sin salto final) | `cst_test/lossless-for-any-string` |
| reglas de segmentación §3.1 (una por fila, incl. fence `~` vs `` ` ``, cierre de listas por blanco, continuación perezosa, quote cortado por blanco) | `cst_test/segmentation-rules` |
| inv. 9: `(parse (render A)) == A` ∀ `A` canónico de `gen-ast` | `roundtrip_test/parse-render-identity` |
| `render` idempotente: `(render (parse (render A))) == (render A)` | `roundtrip_test/render-is-idempotent` |
| escapes: todo grafema escapable y todo inicio de línea peligroso vuelven literal | `roundtrip_test/escapes-round-trip` |
| inline §5: cada regla de `:unparsed` produce opaco; `snake_case` es literal; code span con backticks internos | `inline_test/profile-rules` |
| orden canónico y validez de marcas §4 | `inline_test/marks-canonical-order` |
| fixture dorado `profile.md` ⇄ `profile.ast.edn`, render byte a byte | `roundtrip_test/golden-profile` |
| fixture `outside-profile.md`: informe congelado y opacos re-emitidos verbatim | `plan_test/golden-outside-profile` |
| frontmatter inicial opaco y byte a byte; tabla opaca | `frontmatter_test/frontmatter-is-one-opaque-block`, `frontmatter_test/tables-are-opaque-with-exact-bytes` |
| mapeo §8: `markdown->plan` sobre store vacío, `store->ast` == `parse`, `store->markdown` == `render(parse)`; hoja compartida entre dos documentos | `plan_test/store-round-trip`, `plan_test/text-leaves-are-shared` |
| `store->ast` rechaza árboles que no son documentos | `plan_test/not-a-document` |
| `markdown->update-plan` reingesta sin `supersedes`; los bloques intactos siguen colocados y el editado queda `orphan` | `drift_test/external-edit-orphans-the-anchor` |
| informe §9: coverage 1.0 sin opacos; paths y grafemas de cada región | `plan_test/coverage` |

`gen-ast` (en `test/kimun/kernel/generators.cljc`) genera solo ASTs canónicos (§4.1):
headings 1–6 con texto vacío o no, párrafos con marcas anidadas/disjuntas y texto que
contiene cada carácter escapable y palabras con `_` interno, code con backticks al
inicio de línea, listas anidadas hasta 3 niveles con `:start` variados, quotes con
bloques dentro, breaks y opacos válidos; nunca dos listas del mismo tipo consecutivas.

## 11. Fuera del perfil

Conformidad CommonMark completa, `_` como énfasis, tablas, footnotes, imágenes,
referencias, setext headings, tree-sitter, paridad Node, capas UAX #29 más allá de los
grafemas, edición fina vía planes parciales (hoy un documento se crea entero; editar =
recrear el árbol o `:replace` de nodos por parte del llamante).

### 11.1 Parser de bloques: pod tree-sitter (decisión 29, R2 §5)

La segmentación de bloques de la capa M la hace el pod `pod-kimun-treesitter`
(`kimun.host.treesitter`), y solo el pod. **Decisión 11 (owner, 2026-12-01) cumplida:** el
parser in-process y su oráculo diferencial (R2 §5 fase 1) están retirados. Markdown tiene una lectura, no dos: sin pod, o ante un `kind` del pod sin
contrapartida aquí, `parse` lanza `:markdown/parser-unavailable` con `:reason :pod-missing` o
`:reason :unknown-block-kind` (el mismo error tipado que el AST neutro, §11.2); una excepción
del propio pod propaga intacta. Donde los fences del pod difieren del perfil, **gana
tree-sitter (decisión 13a)**. El pod no cambia
este perfil: sigue siendo un perfil **cerrado** y las reglas del perfil se aplican *después*
del parse (la vista sobre el CST, fase 2).

Dos gaps de `blocks.cljc` frente a CommonMark que el pod sí trae quedan decididos así:

- **setext (`===`, y `-` como subrayado): no entra al perfil.** Sigue fuera (§11), como
  párrafo; la vista de fase 2 mapea `setext_heading` a las reglas del perfil para que el AST
  no cambie. La segmentación de bloques de los modelos sí lo ve como heading (era deuda
  conocida del oráculo retirado, R2 §6), y así lo fija el test dirigido.
- **bloques HTML: `:opaque "markdown/html"`.** Ya era el comportamiento (§7); el pod solo
  los nombra (`html_block`). Se confirma que entran al perfil como región opaca, nunca como
  contenido descendido.

### 11.2 Vista sobre el CST: el único lector de Markdown

**Nota (2026-12-01, decisión 13: «usemos treesitter en todo lo que se pueda»).** El parser de
bloques in-process (`profile/parse` y su segmentador de líneas) y la bandera `KIMUN_PARSER` se
borraron. Markdown se lee **solo** con el pod: `kimun.markdown.ast/parse` es
`kimun.markdown.cst-ast/parse`, y sin pod leer Markdown es `:markdown/parser-unavailable`
(dice dónde buscó el pod y cómo apuntar `KIMUN_POD`). No hay respaldo nativo. El contrato de
lectura (`kimun.models.parse-contract`) registra siempre `kimun.surface.markdown/treesitter`
con la versión del pod; un documento registrado con el parser retirado (`native`, gramática
`builtin`) compara como cambio de parser y gramática.

`kimun.markdown.cst-ast` segmenta con el CST de bloques del pod (`parse-block`) y aplica
las reglas del perfil (`kimun.markdown.profile`) *después* del parse, así que `_` nunca es
énfasis, lo fuera de perfil cae a `:opaque` byte a byte y el render canónico sigue siendo
función del AST neutro. El contenido de una cita o de un ítem de lista también lo lee el pod.
Qué decide el pod y qué el perfil:

- **El pod**: dónde abre y cierra cada bloque de código cercado (empareja las vallas), si la
  línea 0 abre metadatos, y la extensión y el tipo de todo bloque que el perfil lee igual.
- **Nodos del CST rehechos desde su estructura**: un título setext es su párrafo más su
  subrayado (`---` es un corte temático, `===` una línea más del párrafo); una cita termina en
  su última línea con `>` (las perezosas son un párrafo aparte); una definición de enlace es
  texto de párrafo; una lista con `1)` es texto de párrafo (el perfil no tiene esas listas).
- **Reglas por línea del perfil** (`kimun.markdown.lines`) donde el perfil difiere de
  CommonMark: continuación perezosa dentro de una lista, una línea `<span>` o `|` dentro de un
  párrafo (html y tabla hasta línea en blanco), ítems alineados al ancho del primer marcador.
  Nunca abren una valla que el pod no abrió. Cuando el perfil termina un bloque dentro de un
  nodo del pod, o pasado un error del que el pod se recuperó, el pod vuelve a leer el resto del
  texto por su cuenta.

Medición del 2026-12-01 (`runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/`):
sobre los 1830 `*.md` del repo y los fixtures de `test/`, el AST es el de antes en 1828; los dos
que cambian son casos donde tree-sitter empareja vallas distinto (una valla `~~~` con acentos
graves en el info string, que CommonMark admite; un cierre que el pod toma como tal aunque
lleve texto detrás). 44 634 posiciones de bloque las da el CST; 61 las reglas por línea.

Historia: hasta el 2026-11-30 la vista estaba detrás de `KIMUN_PARSER=treesitter`, con el
parser in-process por defecto y como oráculo (AST idéntico 1099/1099 en el corpus y el desk el
2026-10-08, 0/500 y 0/3000 divergencias en Markdown libre, `runs/subagents/2026-11-15-S1/`).

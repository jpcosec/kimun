# CLI retirada de kimun (texto del 2026-10-09, archivado el 2026-12-14)Secciones que salieron de `docs/v2/06-superficies-y-cli.md` cuando el store anteriorse retiró (2026-12-02): describen el store `.kimun/objects` y los grupos `docs`,`models`, `find`, `corpus`, `rebuild-indexes`, `edges`, `predicates`, `graph`,`sections` y `semantic`, que ya no existen. Se conservan verbatim como historia;la superficie vigente está en `06` y en `kimun --help`.## 2. El store `.kimun/` (formato 4; 2/3 legados)

Descubrimiento (`kimun.cli.store/resolve-store`): `--store` > `$KIMUN_STORE` > walk-up buscando `.kimun/store.edn` desde el cwd. Un valor de `--store` que no es ruta existente y parece nombre de enlace se busca como enlace del store actual o de un ancestro; si tampoco, `cli/no-store` (exit 5). Sin store, todo comando que lo exige falla con `cli/no-store` (exit 5).

Layout de un store formato 4 (`kimun.kernel.store`; detalle en `10`):

```
.kimun/
  store.edn      ; {:format-version 4 :hash-alg :sha-256 :capabilities {…} :name :links}
  objects/<id>   ; CAS: EDN canónico del objeto; H(fichero) == id (registro y estructura referenciada)
  cache/objects/<id>  ; derivado (tree objects, nodos block/text/opaque de docs con archivo), gitignored
  cache/docs/<key>.edn ; índice por documento: {fingerprint, class, root-hash, tree}
  log.edn        ; una Transaction por línea, append-only
  heads.edn      ; {:head rev-id :heads-root <id-mmap>}  (commit point)
  lock           ; fichero vacío; lock exclusivo de commit
  index/<head>.edn   ; índice derivado por cabecera (`rebuild-indexes`), gitignored
```

- Un store de formato anterior al 4 o sin esquema de rutas 2 no se abre: cualquier comando que lo abra falla con `store/unsupported-format` (exit 5) y pide reconstruir con `include build --rebuild` (`10 §8`). No hay `stores upgrade`.
- Los enlaces (`:links`) son `{:name :path}` con `:path` **relativo al store**; un enlace absoluto o duplicado es `store/invalid-links` (exit 5). `stores link NAME PATH` enlaza un `.kimun` o su proyecto; `stores links` informa `ok | missing | not-a-store`.
- Capacidades por defecto al crear: `{actor :all "kimun/derive" :all "kimun/materialize" :all}`.
- `index/` es derivado: leer nunca escribe; `rebuild-indexes` lo reconstruye bajo orden.

### docs

#### Nombres de documento (K8)

Un documento tipado tiene tres formas de nombrarse; ninguna de las dos primeras es su identidad.

| forma | qué es | estabilidad |
|---|---|---|
| nombre corto (`:name`) | un **alias**: por defecto el nombre del archivo sin extensión | varios documentos pueden compartirlo |
| nombre cualificado (`:qualified`) | la **ruta** del archivo, relativa al proyecto y normalizada (`/`, sin `./`, NFC); es el localizador del anclaje | sigue al archivo: si la ruta cambia, cambia |
| id de árbol (`:tree`) | la referencia estable del documento en el store | no cambia |

- `a/README.md` y `b/README.md` son dos documentos con alias `README`. Antes de K8 el segundo se
  rechazaba con `docs/exists`.
- Todo comando que recibe un documento (`docs show|update|untrack|delete|recover|compose`, `fields`,
  `sections`) acepta cualquiera de las tres formas. Orden: id de árbol, nombre corto, nombre cualificado.
- **Un alias que nombra a más de un documento no se resuelve nunca**: falla con `docs/ambiguous`
  (exit 2) y `:candidates [{:name :qualified :tree :path :model}]`. No se elige por orden, por hash
  ni por última escritura.
- `docs/exists` (3) queda para lo que nada distingue: el mismo nombre sobre el mismo archivo, o el
  mismo nombre cuando alguno de los dos documentos no tiene archivo.
- El diagnóstico (`stores check|health|sense|heartbeat`) sigue dando `:document` = nombre corto, con
  `:path`, y añade `:qualified` y `:tree` al finding. Si el alias es compartido, `:action` y el mensaje
  nombran el documento por su nombre cualificado. `stores update` repara por id de árbol.
- La ruta **no es identidad**: un archivo movido es una fuente ausente (`source/missing`), no se
  reapunta solo. Cuando su archivo se mueve, la continuidad se **declara** (contrato D0, `14 §21`):
  `docs reanchor NAME FILE [--reason TEXT]` conserva la unidad; sin declaración sigue ausente.

Fuera de este corte:

- **`include`** sigue nombrando por el nombre del archivo sin extensión y rechaza dos declarados
  con el mismo (`include/conflict`, `13`). Compara lo declarado con el store por nombre; pasarlo a
  ruta va con el registro de rutas de K2a (corte C2 de
  `runs/research/2026-11-14/concilio/k2a-implementacion.md`), que aún no existe.
- Los documentos **no tipados** (`docs ingest`) siguen con nombre único.
- Enlaces: `docs recover|compose ALIAS` con un alias compartido falla con `docs/ambiguous`. Dentro de
  un documento, `[[alias]]` compartido **no** se liga a ningún documento del store: se resuelve solo
  si nombra un archivo (junto al documento o bajo la raíz) y, si no, queda en `:unresolved`
  (`links/missing`). `[[a/README.md]]` se resuelve por ruta, como antes.
- Buscar por nombre cualificado lee todos los documentos (no hay índice por ruta hasta C2); por
  nombre corto e id de árbol cuesta lo de antes.

#### Rutas de lo trackeado (K2a, corte C2b)

Cada documento registrado con archivo —tipado o de clase genérica— lleva una **ruta** en el mapa
de rutas del store (`kimun.kernel.route`, `10 §11`), cuya raíz es el Merkle de `14 §20`. La
superficie `docs` la mantiene en cada escritura; la entrada es:

| campo | qué cubre | tipado | `generic/md` |
|---|---|---|---|
| `:path` | localizador: la ruta cualificada | igual | igual |
| `:fingerprint` | los bytes de la fuente | hash del texto | igual |
| `:class` | qué clase selecciona | id del descriptor del modelo | `"generic/md"` |
| `:projection-hash` | la estructura leída: digest canónico del AST neutro, **antes** de ponerle el id del documento | igual | igual |
| `:content-hash` | lo que la clase selecciona de esa estructura | hash del payload extraído | el mismo que `:projection-hash`: la clase selecciona la estructura entera |

- **La raíz no depende de ids nominales.** Registrar los mismos archivos de nuevo, con ULID nuevos,
  da la misma raíz. El `tree-id` va en la entrada como localizador, fuera de la raíz.
- **Qué mueve la raíz:** una edición (fingerprint, proyección y, en tipados, contenido), un
  reformateo (solo el fingerprint; la proyección no cambia), un cambio de clase y una ruta que entra
  o sale. **No** la mueve un cambio de contrato de parse que deja la misma estructura: eso lo
  sensoriza K6 (`contract/changed`).
- **Mover** un documento a otra ruta (`docs update OTRO.md --name N` en un genérico; `:path` en
  `update-plan` para un tipado) retira la ruta anterior y registra la nueva **en el mismo commit**.
- **`docs untrack|delete`** retira la ruta junto con el anclaje; la ruta queda libre. Son un
  **cierre declarado**: `--reason TEXT` es opcional; `:closure {:file :reason}` de la respuesta lleva
  la razón y el estado del archivo antes de actuar (`present | missing | none`).
- **`docs mark|unmark|marks`** son las **unidades estructurales** (K1e): una sección o un
  bloque se marca por **declaración** (nada se marca solo), con id propio acuñado al marcarla
  y localizador + contrato como anclaje. `docs marks` calcula un estado contra el texto leído
  ahora —`anchored`, `mutated` (el lugar resuelve y lo registrado no está en otra parte),
  `ambiguous` (el lugar resuelve a otra cosa y lo registrado aparece en otro sitio) o
  `missing`— y, si hay evidencia, **candidatos**; kimun **nunca decide** que una unidad se
  movió, se partió o es otra: lista todos los candidatos y el actor declara (`docs mark --unit
  … --reason …`). Una escritura normal registra la huella nueva de una marca `mutated` y no
  toca las demás; una marca no se quita en una escritura (`docs unmark` lo declara). Los
  ordinales del localizador se desplazan al insertar: eso es exactamente lo que `ambiguous`
  señala sin resolver.
- **`docs anchors NAME`** devuelve las **anclas** de un documento como evidencia: secciones
  (encabezado y lo que sigue hasta el siguiente de nivel menor o igual, anidadas) y bloques
  (hijos directos del documento), cada uno con un **localizador** —camino de títulos con ordinal
  entre hermanas, o `{:section :type :n}`—, la huella de su sub-AST y, cuando la capa de bloques
  concuerda 1:1 con el AST neutro, línea y bytes. Un localizador **no es identidad**: insertar un
  bloque desplaza los ordinales de los siguientes del mismo tipo en esa sección (lo que justifica
  que `K1e` acuñe identidad al marcar). Es solo lectura y no baja dentro de un bloque; los rangos
  en grafemas son de `S2b`.
- **`docs reanchor NAME FILE [--reason TEXT]`** declara que el documento está anclado ahora en FILE:
  conserva id de documento e id de árbol, libera la ruta vieja y toma la nueva en una sola
  revisión. La ausencia no termina una unidad y el sensor no decide continuidad: eso lo declara
  este comando. kimun **no mueve ni borra** el archivo; si el viejo sigue ahí, warning
  `docs/previous-file-present`. Límites: no hay detección de movimientos, `--reason` es
  opcional, no existen copiar/dividir/fusionar con linaje declarado, y un
  `kimun.include.edn` que declara la ruta vieja hay que cambiarlo a mano.
- **Una ruta, un documento.** Registrar un documento nuevo —tipado o genérico— sobre un archivo cuya
  ruta tiene otro es `docs/exists` (3) y nombra al que la tiene.
- **Archivo fuera del proyecto.** La API admite `--store` desde otro directorio y guarda una ruta
  relativa con `..`. El mapa de rutas rechaza una ruta así (`kimun.kernel.route/valid-path?`), de
  modo que ese documento sigue funcionando **sin ruta** y `stores check` lo declara
  (`:routes-outside`, warning `routes/outside-project`). Admitir `..` en el mapa cambiaría una
  guarda del kernel; queda como decisión aparte.
- La ruta es **localizador, no identidad**: nada aquí decide qué pasa con un documento cuyo archivo
  se movió por fuera (sigue siendo `source/missing`).

**Raíz parcial (stores anteriores a las rutas).** Un documento registrado antes de C2 no tiene
ruta, y la raíz cubre solo lo escrito después. Eso **se declara, nunca se informa como completo**:
`stores check` da `:routes-complete? false`, `:routes-missing [rutas]` y el warning `routes/partial`
con cuántos documentos cubre la raíz; el store sigue válido. `:routes-complete?` también es false
mientras haya documentos en `:routes-outside`: la raíz no los cubre. Cada documento gana su ruta al
volver a registrarse, aunque su archivo no haya cambiado: `docs update NAME` (tipado) o
`docs update FILE --name NAME` (genérico). `include build --rebuild` la completa de una vez.

**Pendiente, tarea C4:** no hay todavía un comando que registre de una vez las rutas que faltan en
un store existente sin reconstruirlo (por ejemplo dentro de `stores update`), y `stores sense` /
`heartbeat` no informan la cobertura: solo `stores check`.

**Esquema del mapa (K2a, corte C5; `10 §11.2`).** Un store nuevo guarda el mapa como **árbol
Merkle por ruta** (esquema 2): una escritura reescribe solo los nodos del camino que tocó (cada uno
entero: un directorio ancho cuesta en proporción a sus hijos, `10 §11.2`), abrir lee solo el nodo
raíz y dos raíces se comparan bajando por donde difieren. `stores check`
informa `:route-count` y `:routes-root`. Un nodo dañado del árbol es `route/corrupt` (5) al leer esa rama.

El objeto del mapa de rutas (en esquema 2, su nodo raíz) es, junto con la revisión de cabecera y la raíz de cabeceras por árbol,
uno de los tres que la apertura misma verifica: dañado o ausente, todo comando falla con
`store/corrupt-head` (5).

Límites: los documentos `:inline`, los sin archivo y los no tipados con árbol persistido no tienen
ruta ni cuentan para la cobertura.

#### Documentos sin modelo: clase genérica (K3)

`14 §18.1`: no hay documentos sin clase. Un archivo ingerido sin modelo se registra como un
documento tipado con archivo (`10 §11`): entra al store su **anclaje externo** (ruta relativa y
fingerprint, con el contrato de parse de K6), la **clase** `generic/md` en el descriptor del árbol y
el **hash raíz**; el árbol y sus bloques son **caché**, recalculable desde el archivo. Antes de K3 se
persistía el árbol entero y el archivo no quedaba anclado.

- Vale para stores por referencia (el defecto) con el archivo dentro del proyecto. En un store
  `:inline`, o con un archivo fuera del proyecto, el árbol se persiste como antes.
- El documento **queda sensorizado**: `stores check|health|sense|heartbeat` lo cuentan en `:tracked` y
  dan `source/missing`, `source/mutated` (cambió la estructura), `source/reformatted` (cambió el texto,
  no la estructura) y las señales de contrato de K6. El finding lleva `:generic true` y `:model nil`.
  `stores update` vuelve a registrar lo que no requiere decisión, sin reescribir el archivo.
- **Una ruta, un documento**: ingerir un archivo que ya ancla otro documento (tipado o genérico), o
  reanclar sobre él, es `docs/exists` (3). Es unicidad del localizador, no identidad; coincide con el
  rechazo de rutas duplicadas del registro de rutas de K2a.
- `docs list` lo muestra entre los no tipados con `:class "generic/md"`. No es un documento tipado:
  `docs show NAME` (sin `--ast`) y `fields` siguen sin verlo (no tiene modelo ni campos; `sections fields`
  da `cli/usage`). `find` y `sections list|find` sí lo ven (ver `find` y `sections` abajo).
- El nombre sigue siendo único entre documentos sin modelo.
- `docs untrack NAME` y `docs delete NAME --yes` valen también para estos documentos (por nombre,
  ruta o id de árbol): se retira el anclaje, el archivo deja de sensorizarse y su ruta y su nombre
  quedan libres; el árbol queda en la historia, oculto.
- Tipados y genéricos se resuelven **juntos** (regla de K8): un alias que comparten un documento
  tipado y uno genérico es `docs/ambiguous` (exit 2) con ambos candidatos (el genérico lleva `:class`
  en vez de `:model`), en `docs show|render|update|untrack|delete`. El nombre cualificado o el id de
  árbol los distingue; el diagnóstico nombra al genérico por su id de árbol si el alias es compartido.

Compatibilidad: un documento sin modelo ingerido antes de K3 conserva su árbol persistido y se lee
y actualiza como antes; no hay migración automática (se vuelve a ingerir con otro nombre o tras
`docs untrack`). No cambia la versión de formato.

Fuera de este corte: el **perfil de indexación por tipo de archivo** y su granularidad por store
(`14 §18.5`) no existen todavía: `generic/md` es el árbol SLDB-MD completo, y otros tipos de
archivo esperan al spec 16 (M1). `include` sigue sin admitir documentos sin modelo (`13`).

| subcomando | opciones | `:data` y notas |
|---|---|---|
| `docs ingest FILE` | `--name N` | `{:name :tree :path :blocks}` más `:class "generic/md" :anchor <ruta relativa>` cuando se registra bajo la clase genérica (K3, abajo); `docs/exists` (3) si el nombre ya existe o el archivo ya está trackeado |
| `docs update FILE --name N` | — | reingesta de un documento sin modelo (edición externa); si está registrado bajo la clase genérica vuelve a registrar el archivo y añade `:class :anchor :unchanged?` |
| `docs update NAME [FILE]` | `--data F`, `--set k=v` | reingesta/edición parcial de un documento tipado; `:unchanged?` |
| `docs render NAME\|TREE` | — | Markdown canónico como string de `:data` (`--format text` lo imprime crudo) |
| `docs list` | `--model M` | untyped `{:name :tree :root}`; typed añade `:model :model-version :state :path` |
| `docs create MODEL NAME` | `--data F` \| `--set k=v…`, `--path P`, `--inline` | mapa del documento (con payload, hashes, path); `--inline` guarda el texto en el store |
| `docs track MODEL FILE` | `--name N`, `--force`, `--inline` | mapa del documento; `--force` para un fichero que no ida-vuelta; `--inline` guarda el texto en el store Con una clase spec 16 (M1g, sin `:template`): extrae con el selector compuesto de la clase (propio + heredado por `:base`); no hay ida-vuelta ni ruido que comprobar (no hay renderizador, M2); `docs create` y `docs update --data/--set` se rechazan por lo mismo; las mutaciones de `fields` y `sections fields` también se rechazan; `stores health/sense/check` y `find` sí leen el documento |
| `docs show NAME` | `--format md`, `--ast` (equivale a `--format ast`) | mapa con `:markdown` y, en un documento tipado, `:units [{:field :id :status}]` (`anchored \| missing`, K1c); `--ast` ⇒ `{:name :tree :ast}`. Un documento de clase spec 16 añade `:class` (dirección del descriptor con el que se ancló) y `:ancestors` (direcciones de los ancestros con los que se compuso su selector); **[inferencia del equipo]** la cadena se fija por revisión exacta: si se redefine la clase o un ancestro, el documento sigue leyéndose bajo la cadena registrada y pasa a `:superseded` hasta `docs update`. Un documento v1 no lleva esas claves |
| `docs anchors NAME` | `--sections` | anclas estructurales del documento como **evidencia, sin identidad** (S2a): `{:name :tree :path :parse-contract :sections [{:locator :level :hash :lines :bytes :blocks}] :blocks [{:locator :hash :lines :bytes}]}`; `--sections` omite `:blocks`. Solo lectura: no escribe store ni caché y no acuña ids. Tipado o genérico |
| `docs mark NAME` | `--locator L` o `--field F` con `--index N` / `--path a.b`, `--label TEXT`, `--unit ID`, `[--reason TEXT]` | **declara** una unidad estructural (sección o bloque) de un documento por referencia: sin `--unit` acuña su id; con `--unit` re-ancla la **misma** unidad (`--reason` opcional). `L` es el localizador que imprime `docs anchors` (EDN o JSON). Con `--field F --index N` (ítem de un campo lista) o `--field F --path a.b` (clave anidada de un campo estructurado, claves separadas por `.`; una clave con punto se da con `--locator '{"field":F,"path":[…]}'`) marca un valor **de un documento tipado** (K1h; localizador `{:field :index}` / `{:field :path}`, `:kind :item` / `:nested`); un documento genérico no tiene campos (`docs/not-anchored`). Con `--locator B --range S:E` (B = localizador de un **párrafo o encabezado**) marca un **rango de grafemas `[S E)` del texto plano NFC** de ese bloque (S2b-r; localizador `{:block B :range [S E]}`, `:kind :span`, huella del subtexto); un rango vacío o mal formado es `cli/usage`, y uno que pasa del texto o un bloque sin texto plano (código, lista, opaco) es `docs/anchor-unresolved`. Data: el documento más `:marked {:kind :locator :hash :label}` y `:id`. Rechazos sin revisión: `docs/anchor-unresolved`, `docs/exists` (localizador ya marcado), `docs/missing` (unidad desconocida), `docs/not-anchored`, `cli/usage` |
| `docs unmark NAME ID` | `[--reason TEXT]` | **declara** el cierre de la unidad `ID`: la marca sale del descriptor. Con la id de una **unidad de campo** (K1f), la id sale de `:units` y no se reutiliza (`--reason` opcional); un campo aún presente recibe una id nueva en la escritura siguiente. Data: el documento más `:unmarked` |
| `docs mark OTHER --unit ID --from NAME` | `--locator L` o `--field F`, `[--reason TEXT]` | **declara el traslado** (K1f) de la unidad `ID` de NAME a OTHER con la misma id, en una sola revisión (`--reason` opcional). `--locator` traslada una marca (documentos tipados o genéricos); `--field` una unidad de campo (dos tipados; `F` es clave del payload de OTHER y no tiene unidad). Rechazos sin revisión: `cli/usage` (ni uno ni ambos de `--locator`/`--field`, mismo documento), `docs/exists` (localizador o campo ya con unidad: no se fusiona), `docs/missing`, `docs/anchor-unresolved`, `docs/not-anchored`. Data: el documento de OTHER más `:id` y `:moved` |
| `docs marks NAME` | — | estado derivado de las marcas: `[{:id :kind :label :locator :status :candidates}]` por id y `:parse-contract`. Estados `anchored \| mutated \| ambiguous \| missing`; los candidatos son **propuestas** (`:locator`, `:reason :locator\|:hash`), nunca una decisión. Solo lectura |
| `docs reanchor NAME FILE` | `[--reason TEXT]` | declara el ancla nueva conservando ids: `:reanchored {:from :to :previous-file :reason}` + warning si el archivo viejo sigue |
| `docs untrack NAME` | `[--reason TEXT]` | desrastrea; `:closure {:file :reason}` |
| `docs delete NAME` | `--yes`, `[--reason TEXT]` | desrastrea y borra el fichero; sin `--yes` ⇒ `docs/confirmation-required` (3) |
| `docs recover DOC` | `--depth N`, `--links-only`, `--include-transclusions` (aceptada e ignorada) | `{:root :path :links [...] :unresolved [...]}`; enlaces sin resolver ⇒ `links/missing` (1) |
| `docs compose DOC` | `-o FILE\|-` | Markdown con transclusiones expandidas; sin resolver ⇒ `links/missing` (1) |

**Contrato de lectura (A1, 2026-10-08).** Un documento tipado recuerda el descriptor con el
que se escribió (el `:contract` de la evidencia de su arista de fuente); `docs show|list`,
`fields`, `sections`, `find`, `edges` y `stores check|health` lo leen bajo ESE descriptor
hasta que se actualiza, así que redefinir un modelo no cambia su payload en silencio.
`docs update NAME` (sin FILE ni `--data`/`--set`) y `stores update` mueven el documento al
contrato actual re-renderizando su payload registrado (y reescriben su fichero);
`models define|field-add … --backfill` hace lo mismo en masa. Un documento sin `:contract`
(anterior a A1 o migrado de v1) cae al contrato actual del modelo.




### models

Validación del descriptor (tipos, bases, `:state`, template, `py•` rechazado) en `07`.

| subcomando | opciones | notas |
|---|---|---|
| `models define` | `-f X.edn`, `--dry-run`, `--backfill` | nombre nuevo ⇒ `:add-node`; existente ⇒ versión+1 y `supersedes`; el descriptor es v1 (`:template`) o spec 16 (`:anchoring`), nunca ambos; `:document-role :generated` se rechaza (F10) |
| `models field-add` | `NAME --field F --type T --description TEXT [--default D] [--required]` | nueva versión del descriptor |
| `models field-remove` | `NAME --field F` | nueva versión del descriptor |
| `models template` | `NAME [-f FILE]` | sin `-f` muestra el template; con `-f` lo reemplaza (nueva versión) |
| `models list` | `[--isa BASE]` | `[{:name :version :id :fields :documents :not-intact}]`; `--isa BASE` filtra a BASE y sus subclases transitivas por `:base` (spec 16 §4.1) |
| `models show` | `NAME [--format md]` | descriptor, bases, template, historial, documentos que lo referencian |
| `models history` | `NAME` | versiones (cadena `supersedes`) |
| `models check` | `[NAME] [-f DRAFT.edn]` | valida descriptores y documentos; `models/*` (3) |

### find

`find TERM` | `--in physical|semantic|all` (v1 `both` se acepta) | `--type KIND[,KIND]` (`store model doc section field tag`) | `--global` | `--regex` | `--fuzzy` (Dice ≥ 0.7) | `--where EXPR` | `--select K,…` | `--limit N`.

`:data` es `[{:store :tree :name :model :path :kind :matches …}]`, ordenado por store y tree-id. Sin resultados ⇒ `find/empty` (1); `--where` inválido ⇒ `query/bad-where` (3); `--regex` y `--fuzzy` se excluyen.

Formas de `--where`: `[:has f]`, `[:in x f]`, `[:re f pat]`, `[:model<= Base]`, `[:cmp op f v]` con `op ∈ = != >= <=`, combinadas con `:and`/`:or`/`:not`. `--global` recorre los `:links` y cada resultado lleva su `(store, tree-id)`.

Direcciones de `TERM`: `st.{Store}.{Model}.doc.field`, `st.{Base+}`, `se.<tag>`, `gse.<tag>`. Un documento sin modelo (genérico, K3) no tiene dirección: ninguna `st.…`/`se.…`/`gse.…` lo nombra.

**Documentos genéricos.** `find` ve también los documentos de clase `generic/md`: un resultado `:kind :doc` por documento (por nombre, ruta y `generic/md/NAME`; el texto anterior al primer encabezado también es buscable) y uno `:kind :section` por encabezado. Ambos llevan `:model nil` y `:class "generic/md"`. Un genérico no tiene campos, así que no da `:field`. El texto de cada sección (sus líneas propias, desde debajo del encabezado hasta el siguiente encabezado de cualquier nivel) es buscable en la capa física; el encabezado calza como título, no como texto. Forma de un calce de texto: `{:in :physical :value "<primera línea que calzó, ≤120 car.>" :line N}` con `:line` la línea (1-based) del Markdown canónico del documento. Ejemplo real (`notes.md` = `# Notas`, párrafo «Algo sobre el cache derivado.», `## Otra`):

```
kimun find cache  →  [{:kind :section :doc "notes" :section "notas" :path "notes.md#notas" :title "Notas"
                       :level 1 :line 1 :class "generic/md" :model nil :breadcrumbs ["Notas"]
                       :matches [{:in :physical :value "Algo sobre el cache derivado." :line 3}] …}]
```

`--type doc|section`, `--regex`, `--fuzzy`, `--where` (sobre `title`, `slug`, `path`, `level`, `about`, `breadcrumbs`, igual que un tipado), `--select`, `--limit` y `--global` valen igual. `--where` sobre `model` ve `nil`; `st.{Model}` no los incluye. El texto sale del mismo camino que `docs render` (caché de árboles, si no el archivo). Si no se puede leer ni uno ni otro, ese documento queda fuera del texto buscable (su nombre y ruta siguen buscables) y `find` lo dice en `:warnings` (`find/unreadable-document`; con `find/empty` también en `:error :data :unreadable`); no falla la búsqueda. El índice en caché (`index/<head>.edn`, versión 2) guarda la clave `:generics` con las secciones y su texto; `rebuild-indexes` informa `:generic-documents` y nombra en `:skipped` los que no pudo leer. Costo: construir el índice en memoria (sin caché en disco) lee el árbol de cada genérico, del orden de 2–3 ms por documento; un store sin genéricos no cambia.

### corpus

| subcomando | opciones | `:data` |
|---|---|---|
| `corpus rank QUERY…` | `--k N` (5), `--threshold X`, `--among ID,…`, `--fields`, `--refresh` | `{:query :fields :hits [{:id :model :name :score :payload :tags …}]}` |
| `corpus refresh` | — | `{:stores [{:store :head :documents :fields}]}` |

### rebuild-indexes

Sin opciones ni subcomandos. Escribe el índice derivado de la cabecera bajo `.kimun/index/<head>.edn`. `:data` incluye `bytes cache complete documents head models pruned skipped tags revision`.

### edges

El grafo es la vista derivada del store en su cabecera; `init` y `rebuild` solo informan. Sin `--local`, `show`, `node` y `nodes` incluyen los stores enlazados alcanzables, sus documentos y secciones calificados por el nombre de enlace (`sldb://document/annex:Table:t99`, `semantics.store`); `--local` los deja fuera.

| subcomando | opciones | `:data` |
|---|---|---|
| `edges show` | `[ID \| --from ID \| --to ID] [--relation R] [--no-links] [--exclude-tag TAG] [--local]` | `{:from :to :relation :links :count :edges …}` |
| `edges check` | `[--no-links] [--exclude-tag TAG]` | validación del grafo local (no federa) |
| `edges node ID` | `[--local]` | `{:id :type :semantics :facets :edges}` |
| `edges nodes` | `--type T [--local]` | `{:type :count :nodes [{:id :type}]}` |
| `edges types` | — | `{:count :types …}` |
| `edges relate` | `FROM TO --relation R` | `{:changed :relation :from :to :anchor}` |
| `edges unrelate` | `FROM TO --relation R` | igual |
| `edges type-define NAME` | `--direction --cardinality --source-types --target-types --condition --description` | `{:changed :type}` |
| `edges init` \| `edges rebuild` | — | no-op informado: `{:changed false :derived true :message … :nodes :edges …}` |

### predicates

| subcomando | opciones | `:data` |
|---|---|---|
| `predicates add NAME` | `--axis A [--description D]` | `{:changed :predicate {:name :axis :description}}` |
| `predicates list` | — | `{:count :predicates […]}` |
| `predicates show NAME` | — | la definición |
| `predicates validate [NAME]` | — | validación |
| `predicates remove NAME` | — | `{:changed …}` |

### graph

Lecturas puras sobre el grafo (`--snapshot FILE` lee un snapshot en vez del store). Salvo `--snapshot`, `--local` limita la lectura al store actual; sin él, los stores enlazados alcanzables entran calificados por nombre de enlace (v1). Nada se escribe salvo el fichero de `snapshot save`, `export -o` e `ingest-sldb -o`; las rutas de salida no son absolutas.

| subcomando | opciones | `:data` |
|---|---|---|
| `graph get ID` | `--snapshot F` | `{:id :type :semantics :facets :edges}`; desconocido ⇒ `graph/missing` (1) |
| `graph list` | `--type T` | `{:count :nodes [id]}` |
| `graph query` | `-f FILE.json` | `{:count :nodes […]}`; consulta malformada ⇒ `graph/bad-query` (3) |
| `graph neighborhood ID` | `--depth N` (1), `--direction both\|incoming\|outgoing`, `--relation R` | `{:node :depth :direction :nodes [id]}` |
| `graph path FROM TO` | `--directed`, `--relation R \| --all-relations` | `{:from :to :length :path [id]}`; sin ruta ⇒ `graph/empty` (1) |
| `graph cycles` | `--limit N` (10), `--relation R` | `{:count :cycles [[id]]}` |
| `graph order` | `--relation R` | `{:order [id] :layers [[id]]}`; ciclo ⇒ `graph/cycle` (3) |
| `graph components` | `--type T`, `--relation R` | `{:count :components [[id]]}` |
| `graph central` | `--metric pagerank\|betweenness\|degree\|in_degree\|out_degree` (pagerank), `--limit N` (20), `--kind` (nombre v1 de `--metric`), `--type T` | `{:metric :nodes [{:id :score}]}` |
| `graph isolated` | `--type T`, `--relation R` | `{:count :nodes [id]}` |
| `graph similar ID` | `--limit N` (10), `--type T`, `--relation R` (por defecto `tagged_as`) | `{:node :nodes [{:id :shared}]}` |
| `graph snapshot save FILE` | `[--local]` | `{:path :nodes :edges :types :relations}` |
| `graph snapshot load FILE` | — | igual (no abre store) |
| `graph export` | `-o FILE [--local]` | node-link (`{"directed" "multigraph" "graph" "nodes" "links"}`) o resumen |
| `graph ingest-sldb FILE` | `-o OUT` | convierte un export semántico (contrato `sldb_kgdb_semantic_export` v2) |

### sections

| subcomando | opciones | `:data` |
|---|---|---|
| `sections list DOC` (alias `show`) | — | `{:document :model :path :sections [{:path :title …}]}`; un documento genérico (sin modelo) también: `:model nil`, `:class`, sin tags; si no se puede leer ⇒ `sections/unreadable` |
| `sections find [TERM]` | `--in physical\|semantic\|both` (both), `--regex`, `--fuzzy`, `--where EXPR` | `{:term :results [{:kind :store :name …}]}`; incluye las secciones de los genéricos (`:model nil`, `:class`), que `--model M` deja fuera; busca por título, no por texto (el texto es de `find`) |
| `sections fields DOC SECTION` | — | `{:document :section :fields [{:field_path :value …}]}`; sobre un genérico ⇒ `cli/usage` (6): no tiene campos |

### semantic

| subcomando | opciones | `:data` |
|---|---|---|
| `semantic show [TAG]` | — | un tag (`{:tag :parents :children :below :above :equivalents :documents}`) o el DAG (`{:roots :nodes :equivalences}`) |
| `semantic tags [PREFIX]` | — | `{:prefix :tags :documents}` |
| `semantic parent-add CHILD PARENT` | — | `{:changed …}` |
| `semantic parent-remove CHILD PARENT` | — | `{:changed …}` |
| `semantic equivalent-add A B` | — | `{:changed …}` |
| `semantic export` | `-o FILE` | payload (productor `kimun`, rutas relativas) |

## Mapeo sldb v1 → kimun (2026-10-09)

| v1 (sldb) | kimun | nota |
|---|---|---|
| `stores init` | `stores init [--name]` | `init` es explícito y falla si ya existe (`cli/store-exists`, 5) |
| `stores add`, `store update` | `stores link NAME PATH` | enlaces federados con ruta relativa al store |
| `stores list`, `store show` | `stores show` | descriptor y cabeceras sin replay |
| `stores check` | `stores check` | abre por replay; findings como warnings |
| — | `stores verify` | nuevo: recomputa hashes y verifica el replay |
| — | `stores health`, `stores update`, `stores reconcile [--apply]` | nuevos: diagnóstico, reparación sin decisión, federación |
| `stores semantic-map` | `rebuild-indexes` | solo reconstruye bajo orden; leer nunca escribe |
| `stores semantic-export`, `query` | `graph export\|snapshot\|query`, `semantic export` | export con rutas relativas, `producer kimun`, contrato v2 |
| `models add\|update` | `models define` | modelo = datos en el árbol, no clase Python |
| `models list\|show\|validate\|template\|schema\|fields` | `models list\|show\|check\|history\|template\|field-add\|field-remove` | |
| `extract`, `render`, `validate` | mismos | CST/AST, sin store en modo directo |
| `docs create\|track\|update\|untrack\|show\|list\|recover\|compose` | mismos | más `docs ingest\|render\|delete\|status` |
| `fields show\|query\|clean`, `doc … fields` | `fields get\|schema\|query\|set\|append\|unset\|clean\|clear` con alias `show\|create\|update\|remove` | un solo parser de `--where` |
| `sections show\|find\|fields` | `sections list\|find\|fields` | las secciones salen del Markdown, sin índice persistido |
| `predicates add\|list\|show\|validate\|remove` | `predicates` (mismos) | predicados como nodos del árbol `relations` |
| `edges …` | `edges …` | grafo como vista derivada |
| `graph …` | `graph …` | |
| `find`, `serve` | `find`, `serve` | |

Retirados, no portados: `explore`, `faq`, `inbox`, `ast show|schema` (→ `docs show --ast`), `lint`, `legacy ls|get|glob|raw-find`, textos de `help` hardcodeados (→ `--help` genérico), `project init|example`, la materialización de kgdb (`project`), y las banderas `--kgdb-output`/`--kgdb-command`.

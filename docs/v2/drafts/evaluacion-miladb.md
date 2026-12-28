# MilaDB como motor del grafo: medidas y recomendación

> Borrador de evaluación (2026-12-28,
> `task-medir-miladb-con-las-proposiciones-reales-contra-database-sobre-datomic-local`).
> No es autoridad y no cambia código. Las medidas de MilaDB son de una prueba sobre las
> proposiciones reales de este repo (commit `adfc4e3d`), en una copia temporal, con MilaDB desde
> fuentes (commit `2c9fe40`, origen en `runs/research/2026-12-28-miladb/PRELIMINAR.md`). Las cifras de
> Datomic Local no se midieron de nuevo: son las de `diseno-database-datomic.md` (commit `6266dc83`,
> 11546 proposiciones; aquí son 12094). Scripts y salidas crudas: `runs/research/2026-12-28-miladb/`.

## Recomendación

**Esperar: no adoptar MilaDB hoy.** Lo que el diseño sobre Datomic Local paga caro, MilaDB lo
mejora y está medido: conecta en 0,17 s contra 4–7 s, reabre en un proceso de 0,28 GB contra
1,3 GB, carga el repo en 6,4 s contra 14–22 s y admite strings de 16384 bytes contra 4096
caracteres. Pero contesta mal o no contesta consultas que `graph-query` hoy responde bien:

1. un agregado con otra variable en `:find` no agrupa y devuelve **una fila equivocada sin error**;
2. una regla recursiva se cae con `StackOverflowError` a partir de unos 300 saltos, y la que sí
   termina sobre los datos reales tarda 25 s contra 2,2 s de `graph-query`;
3. `not` con una variable que solo aparece dentro es error;
4. no hay upsert por identidad, ni `:db/cas`, ni `[:db/retract e a]`, ni se llega de un datom a su
   transacción como en Datomic: `publish!` habría que reescribirlo;
5. el archivo ocupa 102–108 MB contra 19–26 MB;
6. un `Thread.interrupt` durante una escritura deja la conexión muerta y el archivo sin poder
   reabrirse en ese proceso;
7. no carga en Babashka, así que no quita la restricción que motivó el residente en la JVM.

A eso se suma lo que no es medida sino estado del proyecto: cinco commits de un autor entre el
2026-04-28 y el 2026-05-09, sin tests en el repo.

Condiciones para volver a mirarlo (cada una se comprueba corriendo `casos.clj` y `proof.clj`):

- el agregado agrupa (`casos.clj`, sección 1) y `:with` y `count-distinct` existen o fallan con error;
- la regla recursiva no depende de la pila (sección 2) y la de `queries.edn` baja de 25 s al orden
  de `graph-query`;
- el repo de MilaDB trae tests y sigue teniendo commits;
- hay respuesta para el tamaño en disco (compactar o explicar los 350 bytes por datom).

Sin esas cuatro, un adaptador tendría que agregar, recorrer y vigilar por su cuenta lo que hoy hace
el motor. Descartarlo del todo no se sostiene con estas medidas: el arranque y la memoria son
justo lo que a Datomic Local le cuesta.

## Tabla comparada

Datomic Local: cifras de `diseno-database-datomic.md`. MilaDB: medido aquí. Las cinco consultas de
la prueba de Datomic no están en el repo (`proof.clj` de entonces no se guardó), así que se
reescribieron en `queries.edn`: **sus tiempos no se comparan fila a fila con los de Datomic de
entonces**; la tercera columna da el mismo texto de consulta corrido hoy en `graph-query` (Datomic
`:mem`), que es contra lo que se compararon las filas.

| Medida | Datomic Local (diseño) | MilaDB (medido) | `graph-query` hoy, misma consulta |
|---|---|---|---|
| proposiciones / datoms | 11546 / 283236 | 12094 / 309336 | 12094 |
| cargar el cliente desde fuentes | 3,2 s (0,8 s compilado) | 2,1–2,5 s (compilado: no medido) | |
| crear base + esquema | 58 + 59 ms | 94 + 115 ms | |
| carga: stubs + entidades y proposiciones + anchorings | 1,1 + 11,3 + 1,5 s (otra: 1,6 + 17,7 + 2,7) | 0,86 + 3,9 + 1,6 s | |
| count-by-rel, 1ª / 2ª | 42 / 39 ms, 106 filas, iguales | 37 / 30 ms, **1 fila de 122: mal** | 33 ms (la 1ª, 3800 ms, arma la vista) |
| join-anchor | 80 / 87 ms, iguales | 221 / 168 ms, 5208 filas, iguales | 92 / 45 ms |
| two-hop | 54 / 52 ms, iguales | 228 / 167 ms, 1026 filas, iguales | 28 / 19 ms |
| declared | 9,5 / 7,4 ms, iguales | 39 / 40 ms, 1015 filas, iguales | 11 / 7 ms |
| not-clause | 145 / 126 ms, iguales | **error**; con `not-join` o `_`: 94 y 88 ms, 22 filas, iguales | 15 / 10 ms |
| regla recursiva | 175 ms (otra regla) | 25,5 s, 144 filas, iguales | 2,2 s |
| pull | 13 ms | 1,9 ms | |
| retract de un archivo (259 proposiciones y sus anchorings, una tx) | 322 ms | 442 ms | |
| `with` de lo mismo | 354 ms; especulativo 0, real 259 | 424 ms; especulativo 11835, real 12094 | |
| as-of t0 tras el retract | 259 (consulta 42 ms) | 12094 proposiciones (31 ms) | |
| history | 259 retracciones | 259 retracciones (37 ms) | |
| `:db/cas` con valor viejo | rechazado `:db.error/cas-failed` | **no existe**: `invalid tx item` | |
| string de 100000 caracteres | `Item too large` (límite 4096 caracteres) | `inline value exceeds 16384 bytes` (límite 16384 bytes UTF-8) | |
| proceso de carga: reloj, RSS, disco | 22,98 s, 1038472 kB, 19M | 64,88 s (51 s son la regla recursiva, dos veces), 1163940 kB, 108M | |
| reabrir en otro proceso: connect | 6930 ms | 169 ms | |
| reabrir: primera consulta | 152 ms | 147 ms | |
| reabrir: as-of | 259, esperado 259 | 12094, esperado 12094 | |
| reabrir: reloj, RSS, disco | 13,41 s, 1344036 kB, 26M | 3,40 s, 277624 kB, 108M | |
| dos procesos a la vez | el segundo falla: `.lock is in use by another process` | el segundo **espera sin error** hasta que el primero cierra (17,7 s en la prueba) | |
| `:find` escalar y colección | error en la API cliente | funcionan | |
| atributo sin esquema en una consulta | error `:db.error/not-an-entity` | vacío, sin error | |
| Babashka | no corre | no carga: `java.lang.foreign.MemorySegment` | |

El RSS de un proceso con `-Xmx2g` mide sobre todo cuánto heap tomó la JVM: el de la carga incluye
leer 21 MB de EDN y no separa a los dos motores; el de reabrir sí (0,28 GB contra 1,3 GB).

## Fallas de la prueba preliminar

| Falla de `PRELIMINAR.md` | Con caso mínimo (`casos.clj`) y datos reales |
|---|---|
| el agregado no agrupa | **confirmada**: 300 entidades con 3 valores dan `#{["r0" 300]}`; con los datos reales, 1 fila en vez de 122. En `miladb/query.clj` (`run-query*`) el agregado se calcula sobre todas las filas y las demás variables se leen de la primera. `:with` se toma por variable de `:find` y `(count-distinct ?r)` devuelve la forma sin evaluar, ambos sin error. Agrupar fuera de la consulta da las 122 filas correctas en 37 ms |
| `StackOverflowError` en regla recursiva grande | **confirmada y acotada**: una cadena de 200 nodos responde, una de 300 ya no. Con un hilo de pila de 1 GB, 500 y 1000 responden: es profundidad de recursión del evaluador, no un ciclo |
| sin `:db/cas` | **confirmada** |
| sin tuplas | **confirmada**: `unsupported value type :db.type/tuple` |
| string de 100000 caracteres | **confirmada**; el límite exacto es 16384 bytes UTF-8 (8192 «ñ» entran, 8193 no). `:db.type/bytes` fuera de línea guarda 1 MB |
| segundo `connect` se queda esperando | **confirmada**, en el mismo proceso y entre procesos; nunca falla, espera |
| no carga en Babashka 1.13.231 | **confirmada** |

Fallas nuevas, no vistas en la prueba preliminar:

- **Sin upsert por identidad**: un mapa con un atributo `:db.unique/identity` que ya existe da
  `unique constraint violation`; hay que nombrar la entidad con `:db/id [attr valor]`. La carga de
  `db->tx-data` tal como sale falla en el primer mapa.
- **`not` con variable existencial**: `(not [?p :prop/a ?e])` da `var not bound in clause`.
- **`[:db/retract e a]` sin valor** no se acepta (`:db/retract expects [op e a v]`); existe
  `[:db/retractAttribute e a]`.
- **La transacción no se alcanza desde un datom**: `[?e a v ?tx] [?tx :pub/head ?h]` da
  `expected entity UUID/bytes, got class java.lang.Long`, porque `?tx` es el número y la entidad de
  la transacción es un UUID; se llega con `[?tx :miladb/tx-id ?t]`. El tempid de la transacción es
  `"miladb.tx"`; `"datomic.tx"` se toma como una entidad cualquiera, sin error.
- **Lookup ref a una entidad creada en la misma tx** falla (la prueba de Datomic también cargó stubs antes); el tempid string
  compartido funciona, y la tx fallida no deja nada escrito.
- **`Thread.interrupt` durante un `transact`**: la conexión sigue leyendo pero la escritura
  siguiente da `ClosedChannelException`, y cerrar y reconectar en el mismo proceso no responde en
  60 s. Otro proceso sí abre el archivo y escribe; la tx interrumpida no quedó.
- **Tamaño en disco**: 102 MB tras la carga y 108 MB al cerrar, unas cinco veces Datomic Local.

Lo que sí resistió: `with` (también uno sobre otro), `as-of`, `history` con `added?`, `pull` suelto
y dentro de `:find` con entrada `[?id ...]`, `or` y `not-join`, cardinalidad múltiple, una
transacción de 50000 entidades (100000 datoms) en 3,5 s, y un `kill -9` mientras escribía: al
reabrir estaban las 450 transacciones completas, una más que la última confirmada por salida, y se
pudo seguir escribiendo.

## Qué pide `kimun.database.interface` que MilaDB no da

Leído de `components/database/src/kimun/database/core.cljc`. «Medido» remite a `casos.clj`.

| Lo que hace `database` | Con MilaDB |
|---|---|
| `open` levanta `:database/locked` si otro proceso tiene el almacén, y la sesión sigue en memoria | no hay error: espera sin plazo (medido). Haría falta un candado propio con `tryLock` antes de conectar |
| `open` con `:storage-dir :mem` (tests y cada vista de `graph-query`) | no se encontró modo en memoria en las fuentes (inferido de `grep`); serían archivos temporales, a unos 0,1 s crear cada uno (medido) |
| `publish!` con `:basis`: compara `:t` bajo un monitor, no usa `:db/cas` | `basis-t` es un `long` y sirve igual (medido); que no haya `:db/cas` no lo rompe mientras un solo proceso escriba |
| `publish!` marca la transacción con `{:db/id "datomic.tx" :pub/head …}` | hay que usar `"miladb.tx"`; con `"datomic.tx"` crea otra entidad sin avisar (medido) |
| `retraction-ops` usa `[:db/retract [:prop/id id] a]` | hay que cambiarlo por `:db/retractAttribute` (medido) |
| las ops de `graph-store` son mapas que confían en el upsert por `:entity/id`, `:prop/id`, `:anchoring/id`, `:blob/id`, `:meta/key` | fallan si la entidad existe (medido); el adaptador tendría que averiguar cuáles existen y nombrarlas con `:db/id` |
| `db conn t`, `with-ops`, `pull`, `entities` (datoms `:aevt`) | funcionan (medido); los ids de entidad son UUID y no `long` (si algún lector lo asume, no se revisó) |
| `q`: reescribe `:find` escalar y colección porque la API cliente no los tiene | sobra: son nativos. Pero un agregado agrupado da una fila mal, `not` con variable interna da error y la recursión profunda bota la pila (medido). En `components/*/src`, `bases/*/src`, `kimun` y `resources` no se encontró ningún `:find` con agregado (`grep`, 2026-12-28); las consultas de usuario sí los usan (`d-q` con `(count ?p)` en el diseño de Datomic) |
| `check!` de `graph-query` existe porque Datomic llama cualquier función que la consulta nombre | MilaDB también resuelve cualquier var cargada (medido con `clojure.java.io/file`): la lista permitida sigue haciendo falta |
| `shielded`: ningún `Thread.interrupt` llega al almacén | sigue haciendo falta; el daño medido es mayor que el descrito para Datomic Local |
| `stand-in` para strings de más de 4096 caracteres | sigue haciendo falta, con otro umbral y medido en bytes UTF-8, no en caracteres; hoy el string más largo del repo tiene 3501 caracteres y 3654 bytes |
| trozos de 4000 elementos por transacción | podrían ser mayores (100000 datoms en una tx, medido con `-Xmx2g`) |

## Método

Datos, como en la prueba de Datomic (`ps/open-project-session` en memoria y `db->tx-data`), más los
anchorings desde `:at` y `:also-at`, y lo que `graph-query` contesta a `queries.edn`. Desde un clon
temporal del repo, con el candado y el tope de `docs/operacion-agentes.md`:

```
clojure -J-Xmx2g -M:dev runs/research/2026-12-28-miladb/extract.clj OUT runs/research/2026-12-28-miladb/queries.edn
{:props 12094, :tx-maps 19376, :anchorings 12067, :relations 488, :open-ms 3069, :tx-data-ms 383,
 :how {:observed 11052, :declared 1015, :calculated 27}, :max-string-chars 3501, :max-string-utf8 3654,
 :graph-query {:count-by-rel {:rows 122, :ms [3800.0 33.3]}, :join-anchor {:rows 5208, :ms [92.1 44.7]},
               :two-hop {:rows 1026, :ms [28.0 19.3]}, :declared {:rows 1015, :ms [10.7 6.9]},
               :not-clause {:rows 22, :ms [14.8 9.5]}, :recursive {:rows 144, :ms [2258.0 2177.7]}}}
wall 19.00s maxrss 1196860kB
```

El esquema es `kimun-schema` de `kimun.datom-mapping.datalog` entero (con los `*/edn`, el caso
peor, como en la prueba de Datomic) más los atributos `:anchoring/*`. Las consultas devuelven solo
strings para poder comparar filas entre motores. En lo que sigue `DEPS` es
`-Sdeps '{:paths [] :deps {miladb/miladb {:local/root "<clon de MilaDB>"}}}'`.

Carga, consulta y cambio:

```
clojure -J-Xmx2g DEPS -M proof.clj load STORE.mdb OUT
require miladb.api 2545.2 ms
create-database -> true (94.3 ms)
connect 20.6 ms
schema -> 73 (114.5 ms)
stubs -> 18818 (856.3 ms)
entities+props tal como salen de db->tx-data (mapas con :entity/id ya existente) -> {:error "clojure.lang.ExceptionInfo: unique constraint violation for :entity/id: anchor:adapters/embeddings/kimun_embeddings.py"} (2.3 ms)
entities+props con :db/id [:entity/id …] -> 19376 (3883.9 ms)
anchorings -> 12067 (1621.3 ms)
datoms (con historia) -> 309336 (413.4 ms)
datoms vigentes (:eavt) -> 309336 (514.3 ms)
archivo MB tras la carga 102.08203125
consulta: MilaDB 1ª / 2ª ms · filas MilaDB · filas graph-query · iguales
count-by-rel 36.9 / 30.0 ms · 1 · 122 · false
join-anchor 221.4 / 168.4 ms · 5208 · 5208 · true
two-hop 228.0 / 166.6 ms · 1026 · 1026 · true
declared 38.9 / 40.2 ms · 1015 · 1015 · true
not-clause 62.4 / 61.0 ms · {:error clojure.lang.ExceptionInfo: var not bound in clause (not [?p :prop/a ?e])} · 22 · false
not-clause con (not-join [?e] [?p :prop/a ?e]), iguales -> true (94.4 ms)
not-clause con (not [_ :prop/a ?e]), iguales -> true (88.0 ms)
count-by-rel agrupando fuera de la consulta, iguales -> true (37.4 ms)
regla recursiva -> 144 (25457.4 ms)
regla recursiva: filas graph-query 144 iguales true
pull -> #:prop{:id "ba5ca7c3…", :r "vocab.rdfs/isDefinedBy", :a #:entity{:id "term:vocab.scxml/scxml", :kind :term}, :b #:entity{:id "term:https://www.w3.org/TR/2015/REC-scxml-20150901/"}} (1.9 ms)
archivo a retractar prototypes/kimun-web/bridge/server.py props 259 anchorings 259 t0 15 props antes 12094
with de lo mismo: [props especulativo, props real] -> [11835 12094] (423.8 ms)
retract file, una tx: props después -> 11835 (441.9 ms)
valor anterior de la base, intacto -> 12094 (22.5 ms)
as-of t0: props -> 12094 (31.4 ms)
count-by-rel agrupado fuera, as-of t0: relaciones -> 122 (37.2 ms)
history: retracciones de :prop/id -> 259 (36.5 ms)
history: valores de :prop/id -> 12094 (29.4 ms)
:db/cas con valor viejo -> {:error "clojure.lang.ExceptionInfo: invalid tx item [:db/cas [:entity/id \"cas\"] :pub/head \"otro\" \"b\"]"} (15.1 ms)
string de 100000 caracteres -> {:error "clojure.lang.ExceptionInfo: inline value exceeds 16384 bytes"} (3.4 ms)
string de 16384 bytes -> :aceptado (5.8 ms)
string de 16385 bytes -> {:error "clojure.lang.ExceptionInfo: inline value exceeds 16384 bytes"} (2.1 ms)
release -> nil (0.9 ms)
archivo MB al cerrar 107.40234375
wall 64.88s maxrss 1163940kB · du 108M
```

Reabrir en otro proceso, y dos procesos a la vez (el segundo arranca 8 s después del primero, que
mantiene la conexión 25 s):

```
proof.clj reopen STORE.mdb
connect 169.0 ms · primera consulta (declared): 1015 filas (147.0 ms)
as-of tras reabrir: props -> 12094 (76.4 ms), esperado 12094 · props ahora -> 11835 (32.8 ms)
wall 3.40s maxrss 277624kB · du 108M
proof.clj hold STORE.mdb   +   proof.clj intrude STORE.mdb (simultáneos, -Xmx512m)
intruder: a los 8 s -> :sigue-esperando
holder: escribe mientras el otro espera -> :ok (38.1 ms)
holder: cerrado
intruder: a los 40 s -> [:abrio 19] (17695.6 ms)
```

`kill -9` de un proceso que escribe transacciones de 200 entidades y dice cada una confirmada:

```
proof.clj crash-write CRASH.mdb   (kill -9 a los 9 s)   +   proof.clj crash-check CRASH.mdb
última confirmada: confirmada 448
connect tras kill -9 :abrio 65.5 ms
entidades 90000 = transacciones completas 450.0
escribe después -> :ok (27.7 ms)
```

Casos mínimos (`clojure -J-Xmx2g DEPS -M casos.clj DIR`; salida entera en
`runs/research/2026-12-28-miladb/salida/casos.txt`, reloj 75 s, RSS máximo 2327072 kB):

```
[:find ?r (count ?p)] con 3 valores de ?r (esperado 3 filas de 100) -> #{["r0" 300]}
[:find ?r (sum ?n) :with ?p] -> #{["r0" 44850 :with #uuid "01a2bacb-…"]}
(count-distinct ?r) -> #{(count-distinct ?r)}
cadena de 200 sin ciclo, alcanzables desde 0 -> 199
cadena de 300 sin ciclo, alcanzables desde 0 -> ERROR java.lang.StackOverflowError:
cadena de 1000 sin ciclo, alcanzables desde 0 -> ERROR java.lang.StackOverflowError:
  lo mismo en un hilo con pila de 1 GB -> 999
cadena de 3000 con ciclo, alcanzables desde 0 -> ERROR java.lang.StackOverflowError:
upsert: otro mapa con la misma identidad -> ERROR clojure.lang.ExceptionInfo: unique constraint violation for :e/id: a
lookup ref a una entidad creada en la misma tx -> ERROR clojure.lang.ExceptionInfo: Lookup ref did not match any entity: [:e/id "x1"]
tempid string compartido en la misma tx -> "d"
atributos en la transacción con {:db/id "datomic.tx" :pub/head …}: tempids que devuelve -> ("miladb.tx" "datomic.tx")
lo mismo con el tempid propio "miladb.tx": :pub/head de la entidad :tx-eid del informe -> "def"
de un datom a su transacción, como en Datomic ([?e a v ?tx] [?tx :pub/head ?h]) -> ERROR clojure.lang.ExceptionInfo: expected entity UUID/bytes, got class java.lang.Long
de un datom a su transacción por :miladb/tx-id -> #{"def"}
:db/cas -> ERROR clojure.lang.ExceptionInfo: invalid tx item [:db/cas [:e/id "a"] :e/doc "3" "4"]
[:db/retract e a] sin valor (así retracta kimun.database.core) -> ERROR clojure.lang.ExceptionInfo: :db/retract expects [op e a v], got [:db/retract [:e/id "a"] :e/doc]
atributo sin esquema en una tx -> ERROR clojure.lang.ExceptionInfo: unknown attribute :no/existe
atributo sin esquema en una consulta -> #{}
tupla (:db/tupleAttrs) -> ERROR clojure.lang.ExceptionInfo: unsupported value type :db.type/tuple
llama cualquier var cargada que la consulta nombre (clojure.java.io/file) -> "x"
tipo del id de entidad y de basis-t -> [java.util.UUID java.lang.Long]
tras retractEntity: ahora / valor viejo / as-of t0 / history -> [0 1 1 1]
string de 8192 caracteres «ñ» (16384 bytes UTF-8) -> :ok
string de 8193 caracteres «ñ» -> ERROR clojure.lang.ExceptionInfo: inline value exceeds 16384 bytes
:db.type/bytes fuera de línea, 1 MB -> 1000000
segundo connect al mismo archivo, mismo proceso (5 s) -> :se-queda-esperando
Thread.interrupt durante un transact de 10.000 entidades: ¿terminó el hilo? -> true
  leer después, misma conexión -> 0
  escribir después, misma conexión -> ERROR java.nio.channels.ClosedChannelException:
  cerrar y reabrir el archivo: entidades -> SIN RESPUESTA en 60 s
una transacción de 50000 entidades -> "3471 ms"
```

Ese archivo, abierto después desde otro proceso: `:abrio 0`, `:escribe 1`. Babashka
(`bb -cp <clon>/src:<clon>/resources bb.clj`, 1.13.231):
`Unable to resolve classname: java.lang.foreign.MemorySegment` (`bbolt/internal/jvm/bytes.clj:19`).

## No medido

- El cliente de MilaDB compilado (el jar de Clojars `in.a6n.miladb/zero`): todo se cargó desde fuentes.
- Compactar el archivo: `bbolt.compact` existe en las fuentes pero `miladb.api` no lo expone; no se probó.
- El esquema real de `graph-store` (el de `kimun.database.core`, con `:blob/*` y sin los `*/edn`):
  se cargó el de la prueba de Datomic, que es mayor.
- Varias ramas (un archivo por rama), historia de muchas publicaciones y el arranque del residente
  completo sobre MilaDB.
- Los tiempos de Datomic con estas mismas cinco consultas sobre disco: la columna de `graph-query`
  es Datomic `:mem` sobre la vista, no el almacén.
- Cada cifra es de una corrida (la carga y la reapertura se corrieron dos veces, con diferencias de
  hasta 20 % en la primera corrida de una consulta), en máquina compartida.

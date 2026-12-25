# `database`: el grafo es Datomic Local

> Borrador de diseño (2026-12-24, `task-disenar-y-probar-el-componente-database-sobre-datomic-local`).
> No es autoridad y no cambia código. Las medidas son de una prueba sobre las proposiciones reales
> de este repo (commit `6266dc83`), en una copia temporal, con `com.datomic/local` 1.0.301.

## Recomendación

**Sí: un componente `database` sobre Datomic Local, como único grafo, dentro de un proceso
residente en la JVM.** Reemplaza `session.engine`, `query.datalog` y el componente `datalevin`.
Las consultas dan lo mismo que el evaluador actual, y el as-of y la especulación vienen dados.
El costo está en tres sitios: un solo proceso puede abrir el almacén, carga y consulta son más
lentas que hoy en memoria, y el grafo de mapas tiene muchos lectores que hay que migrar.

## Interface

```clojure
(open {:storage-dir dir-o-:mem, :project p, :branch b})   ; -> conn
(close! conn)
(publish! conn {:basis t, :head commit, :retract-files [f …], :ops [op …]})  ; una tx, falla si la cabeza cambió
(db conn)          ; valor actual        (db conn t) ; como estaba en la publicación t
(with-ops db ops)  ; valor especulativo, no escribe
(q query db & inputs)
(pull db pattern eid)
```

Nada más. Validar y normalizar ops (R/A/B, ids por contenido) es dominio y se queda en `graph`.
La huella de las fuentes no es base de datos: es del componente `watermark`
(`kimun.watermark.interface`).

## Esquema

- Se conservan `:entity/id`, `:prop/id` (identidad), `:prop/r`, `:prop/a` y `:prop/b` (refs),
  `:prop/context` y los atributos de término, ancla y literal de `kimun-schema`.
- **Anchoring aparte**: `:anchoring/id`, `/prop`, `/file`, `/line`, `/how`, `/by`, `/reason`,
  `/replaces`. Reemplaza `:also-at`. En la prueba: 11520.
- **Publicación en la transacción**: `:pub/head`, `:pub/files-root`, `:pub/rules`.
- **Sin `active?`**: vigente es estar en el valor de la base; lo anterior se ve con `as-of`.
  **Una base por proyecto y rama**; `d/with` para lo efímero. Así responde el reparo de la spec
  del grafo contextual: las ramas no caben en un booleano.
- Se van `:prop/edn`, `:prop/seq`, `:prop/a-id`, `:prop/b-id` y `:entity/label` (derivables). Lo que
  solo vivía en el EDN (`:why`, `:fingerprint`) pasa a atributos. La prueba sí los cargó: el tamaño
  medido es el del caso peor.
- Límite de Datomic Local: **4096 caracteres por string** y 10^5 datoms por transacción. Los blobs
  EDN de declaraciones (vistas, proyecciones, hooks) no deben guardarse como un string.

## Qué se borra

`session/engine.cljc` (690 líneas), `session/engine_mappings.cljc` (165, solo lo usa su test),
`query/datalog.cljc` (1792), el componente `datalevin` (288) con su pod y `babashka.pods`,
`datalevin-pod` de `versions.edn`, las opciones `--datalevin`, `--memory`, `--engine`, `--compact`,
y al final los vectores e índices de `graph.db`. Líneas: `wc -l`, al 2026-12-24.

## Qué pasa con `bb`

Datomic Local no corre en Babashka. El servidor es JVM y es el **único dueño del almacén**; ya
existe `kimun.cli.resident` (proceso por proyecto, con socket) y ahí va. El cliente puede seguir
en `bb` mientras no cargue `database`. `bb lint` sigue; `bb test` deja de poder cargar lo que
dependa de `database`, y manda `scripts/test_jvm.sh`.

## Orden de cortes

Hechos: el residente en la JVM, `database` en lugar de Datalevin, la lectura barata (`datoms`,
Datomic compilado en el jar) y la base en disco por defecto, publicada después de responder (brick
`graph-store`). Siguen, en este orden (2026-12-24):

| # | Corte | Al terminar se borra |
|---|---|---|
| 2 | `d-q` y `d-pull` leen `database` (tests con `:mem`) | evaluador de `query.datalog`, motor en memoria, protocolo `EngineStore` |
| 3 | Las escrituras de sesión emiten `publish!` | `engine.cljc`, `engine_mappings.cljc`, almacenamiento compacto |
| 4+ | Un lector de `(:db @state)` por tarea pasa a consultar | al final, `:propositions` e índices de `graph.db` |

- **Publicar tras responder solo sirve mientras exista el evaluador**, que contesta desde el mapa.
  Desde el corte 2, el primer `d-q` sobre una base vacía espera la publicación, una vez por
  almacén y rama.
- El corte 2 necesita completar el esquema: vistas, relaciones, tipos y hooks, que hoy se consultan
  con `d-q`, se guardan como EDN en trozos.

Hasta el último corte hay dos representaciones (mapa que valida y base que responde). Datomic es el
grafo recién al final: `rg -c ':propositions' components/*/src bases/*/src` da sus lectores.

## Medidas

Datos (`ps/open-project-session` en memoria y `db->tx-data`, JVM):

```
clojure -J-Xmx3g -M:dev extract.clj OUT
{:open-ms 11286, :tx-data-ms 436, :props 11546, :tx-maps 18531,
 :how {:observed 11059, :declared 461, :calculated 26}, :relations 463}
```

Carga, consulta y cambio (`:storage-dir` en disco):

```
clojure -J-Xmx2g -Sdeps '{:deps {com.datomic/local {:mvn/version "1.0.301"}}}' -M:dev proof.clj load STORE
max string 3503 strings>4096 0
create-database 57.6 ms · schema 58.5 ms · stubs 1088 ms · entities+props 11281 ms
anchorings 11520 en 1499 ms · datoms 283236        (otra corrida: 1612, 17652 y 2733 ms)
                      datomic 1ª / 2ª      evaluador actual     filas  iguales
count-by-rel            42 /  39 ms              49 ms            106    true
join-anchor             80 /  87 ms              45 ms           1266    true
two-hop                 54 /  52 ms              34 ms           2040    true
declared               9.5 / 7.4 ms             1.3 ms            461    true
not-clause             145 / 126 ms              40 ms            487    true
(db-indexes del evaluador actual, antes de la primera consulta: 1043 ms)
regla recursiva 175 ms · pull 13 ms
retract file (259 props y sus anchorings, una tx) 322 ms
d/with de lo mismo 354 ms: especulativo 0, real 259
as-of t0 tras el retract: 259 (consulta count-by-rel as-of: 42 ms) · history: 259 retracciones
:db/cas con valor viejo: rechazado :db.error/cas-failed
string de 100000 caracteres: "Item too large"
wall 22.98s maxrss 1038472kB · du 19M
```

Reabrir en otro proceso, y dos procesos a la vez:

```
proof.clj reopen STORE
connect 6930 ms · primera consulta 152 ms · as-of tras reabrir 259, esperado 259
wall 13.41s maxrss 1344036kB · du 26M
proof.clj hold STORE   +   proof.clj intrude STORE (simultáneos)
intruder failed: File …/kimun/main/.lock is in use by another process.
java clojure.main -e nil                  0.56 s / 0.48 s
require datomic.client.api + connect      4.21 s / 3.96 s
```

Hoy, con `bin/kimun eval` y `KIMUN_NO_RESIDENT=1`, contando las relaciones con `d-q`:

```
bin/kimun eval "(do (println (d-backend)) (count (d-q '[:find ?r (count ?p) :where [?p :prop/r ?r]])))" --memory|--datalevin
--memory            wall 11.50 s    (106 relaciones)
--datalevin tibio   wall 3.69–3.89 s (106)    du .kimun/datalevin 9.9M
--datalevin frío    wall 8.02 s     (primera corrida, sin KIMUN_NO_RESIDENT)
```

Datomic no es más barato que esto: en disco ocupa 19–26M contra 9.9M, y un proceso nuevo tarda
4–7 s solo en conectar. La ventaja aparece con el proceso residente, ya conectado.

En memoria (tests) y formas de consulta, `clojure -J-Xmx1g -M mem.clj`:

```
first mem db 39 ms · 50 bases :mem con esquema y 1 tx 31 ms (ya en caliente)
find scalar (:find ?n .)    -> ERROR Only find-rel elements are allowed in client :find
find coll   (:find [?n ...]) -> ERROR Only find-rel elements are allowed in client :find
clojure.string/starts-with?  -> funciona
atributo sin esquema         -> ERROR :db.error/not-an-entity
```

El evaluador actual admite `:find` escalar y colección (`supported-in-memory-subset`): `database/q`
tiene que traducirlas o el cambio las rompe. Líneas que las usan, sobre todo en tests (al
2026-12-24): `rg -c ':find \[|:find \?[a-z-]+ \.' components bases kimun`. Además, consultar un
atributo que no existe hoy da vacío y en Datomic es error.

No medido: `publish!` con validación de `graph` delante, varias ramas cargadas a la vez, historia
de muchas publicaciones, y el arranque del residente completo en la JVM.

## Riesgos

1. **Un solo proceso por almacén** (medido). CLI, HTTP, MCP y worktrees pasan por el residente, o
   cada uno lleva su `:storage-dir`.
2. **Frío**: cargar el repo cuesta 14–22 s y cada rama nueva se carga entera (no hay fork de bases).
3. **Memoria**: 1,0–1,3 GB de RSS con `-Xmx2g`; hoy la máquina reparte topes de 3–5 GB.
4. **4096 caracteres**: hoy el máximo es 3503; un literal o docstring largo haría fallar la tx.
5. Datomic Local no tolera `Thread.interrupt` durante I/O
   ([documentación](https://docs.datomic.com/operation/datomic-local.html)); el residente no debe
   cancelar consultas interrumpiendo hilos.
6. Las consultas de usuario cambian de comportamiento: sin `:find` escalar ni colección, y un
   atributo desconocido falla (medido arriba).

## Decisiones de JP

1. Una base por rama (recomendado) o una base con la rama como atributo.
2. ¿`bb` deja de ejecutar kimun desde que el residente corre en la JVM? Afecta el bundle de `bb release`.
3. ¿Se guarda en la base la historia de lo `:observed` desde el principio, o empieza con `database`?
4. ¿Los worktrees comparten almacén (vía residente) o cada uno tiene el suyo (recomendado)?

## Reabrir desde la base (2026-12-24)

Con el paquete de `bb release` sobre una copia de este repo (11.593 proposiciones), en máquina
compartida y con el candado: `bin/kimun eval` contando relaciones con `d-q`, con el servicio
detenido antes de cada corrida. Segundos de reloj; mediana de tres en las dos primeras filas.

| | s |
|---|---|
| `--engine memory`, con caché de lectura | 6,5 |
| `--engine database`, reabrir | 6,7 |
| `--engine database`, primera vez (publica) | 13,4 |
| reabrir tras `resident stop` o SIGTERM | 5,6–6,1 |
| reabrir tras `kill -9` de un proceso que acababa de publicar | 9,8 |

Leer la base entera (JVM nueva, disco): `pull` por entidad 5,0–5,1 s, `datoms` 0,6 s. Cargar el
cliente de Datomic: 3,2 s desde fuentes, 0,8 s compilado. Reabrir no es más rápido que la memoria,
así que la opción por defecto no cambia en este corte (`default-engine` en `project-session`).

Desvíos del esquema propuesto: se guarda `:prop/seq` (sin orden no sale el mismo `db`); lo que los
atributos no dicen va en `:prop/extra-edn` y `:anchoring/extra-edn` como diferencia; el resto del
`db`, la huella y las actividades van como EDN en trozos (`:blob/*`); no hay `:term/ancestor` ni
`:entity/types`, que decidirá el corte de `d-q`; una publicación de más de 4000 elementos se escribe en
varias transacciones marcadas `publishing` hasta la última.

## Base por defecto (2026-12-24)

Con el paquete de `bb release` sobre una copia de este repo (11.593 proposiciones), contra `main`
(`c7267743`, en memoria), máquina compartida y con el candado: `bin/kimun eval` contando las
proposiciones con `d-q`, con caché vacía y el servicio detenido antes. Reloj y RSS del servicio;
mediana de tres.

| | `main` | base por defecto |
|---|---|---|
| primera vez de todas | 10,8 s | 11,5 s |
| reapertura | 6,1 s | 5,5 s |
| RSS 20 s después de la primera respuesta | 763 MB | 918 MB |
| RSS 10 s después de reabrir | 691 MB | 697 MB |

`resident stop` justo después de la primera respuesta espera lo pendiente: 1,8 s (una corrida). La
base de este repo ocupa 19 MB. Un servicio que arranca mientras otro termina de escribir espera su
candado.

## Consultas sobre Datomic: `graph-query` (2026-12-25)

El brick `graph-query` es lo único que responde Datalog: `d-q` y `d-pull` de la sesión, las
condiciones de hooks y máquinas, las vistas y el motor derivado de `package-contract`, cada uno
sobre una vista propia en Datomic `:mem`. La interface está en `kimun.graph-query.interface`; quien
abre una vista la cierra.

- **Quién abre y cierra.** La sesión crea la suya con la primera consulta, la sigue con el `db` que
  ve y la cierra en `session/close!`; una carga de declaraciones que consulta usa otra, que termina
  con la carga. Hooks, vistas y máquinas reciben la función de consulta (`:query-fn`).
- **Vista.** Los datoms de `kimun.query.datalog` sin los atributos `*/edn` ni `*-edn`. Una
  referencia se guarda como el id que kimun contesta, así que los ids salen como strings; en la
  posición de entidad la traducción une con `:kimun.graph-query/eid`.
- **Lista permitida.** `translate` solo acepta las formas que conoce y `check!` vuelve a recorrer
  lo que recibe Datomic, que llama cualquier función del classpath que una consulta nombre.
- **Jerarquía.** `subclass*` y `types/matches-term?` llaman a `kimun.graph.hierarchy` del db de la
  vista, no a reglas sobre `:term/ancestor`: los ancestros de un nombre que no es término (una
  relación) no están en la base.
- **Diferencias con el evaluador que reemplazó.** Escritas una por una en
  `components/graph-query/test/kimun/graph_query/parity_test.cljc`.
- **Puesta al día.** Si solo se añadieron proposiciones al final (y ninguna toca la jerarquía) se
  calculan sus datoms; si no, los de todo el db, y se escribe la diferencia.

Medido sobre este repo (11.606 proposiciones, con el paquete, mediana de tres, 2026-12-25, máquina
compartida), antes y después de conectarlo:

| Qué | Con el evaluador | Con `graph-query` |
|---|---|---|
| reabrir sin consultar | 4,5 s | 4,5 s |
| primera consulta en la sesión abierta (carga Datomic y construye la vista) | 1,2 s | 2,3 s |
| consulta siguiente | 0,12 s | 0,13 s |
| `eval` suelto que abre y consulta | 5,6 s | 6,8 s |
| memoria residente del servicio tras consultar | 717 MB | 737 MB |

---
estado: historico
posee: formato y coste del store en disco, retirado el 2026-12-02
fuentes: [05-estado.md, 00-nucleo.md]
al: 2026-12-21
---

# kimun (SLDB v2) — Escala y formatos del store (2026-10-09)

> Por qué y cómo cambió la forma en disco de las revisiones (formato 2), qué cuesta abrir,
> leer y escribir un store, qué comprueba cada verificación; qué cambia el **formato 3**
> (§10, docs/v2/14 §10) y qué cambia el
**formato 4** (§11, docs/v2/14 §18–§19: registro por documento y árbol como caché).
> Este código solo abre el formato 4 con esquema de rutas 2 (§8). Este documento es el
> **único dueño del formato en disco**; `02` fija el
> contrato de la revisión y enlaza aquí para la forma en disco. Autoridad: `02` (qué
> construye) > este documento. Números en
> `runs/bench/baseline-2026-10-06.txt` (antes) y `runs/bench/after-2026-10-06.txt` (después)
> para el formato 2, en `runs/bench/format3-store-size.txt` (S1) y `runs/research/2026-10-08/S1b-report.md`
> para el 3, y en `runs/subagents/S1c-2026-10-09/store-size-*.txt` para el 4.
>
> **Nota 2026-12-14 — documento histórico.** El store que este documento describe (formatos 2,
> 3 y 4, árboles Merkle, revisiones y su caché) se retiró el 2026-12-02 (`05-estado.md`): kimun
> ya no abre ni escribe `.kimun/`. Lo vigente para el nivel de archivo es git (`stores
> changed|sense|health`, `06 §3`) y para los datos, las proposiciones y sus proyecciones
> (`00-nucleo.md`, `17-estandares.md`). El texto de abajo se conserva como historia del store.

> **Unidades:** 1 MB = 1.024.000 B en las tablas de tamaño del store (la convención de
> `bb store-size`, que imprime KB de 1024); las cifras de `du -sb` se citan en bytes.

## 1. Antes

El store real de sldb v1 migrado a kimun (1.551 documentos, 1.586 transacciones) con el
kernel de formato 1, antes del trabajo de escala:

| medida | valor |
|---|---|
| `docs show` de un documento | 187,9 s |
| `docs list` | 180,3 s |
| `stores check` / `stores verify` | 173,2 s / 228,4 s |
| `.kimun/` (aparente, `du -sb`) | 606 MB, 36.718 objetos |
| migración desde v1 (pasada estricta + `--force`) | 318 s + 204 s |
| sintético, ms por commit | 33 (100 docs) → 56 (200) → 95 (400), lineal |

Un paliativo, el snapshot EDN de apertura (`.kimun/index/open-snapshot.edn`, 721 MB), lo
bajaba a ~25 s: 7x, no la solución. Se retiró (commit `c53a477`).

## 2. Perfil

- **`open` replayaba el log entero**: 205,7 s de los ~200 s de cualquier comando. Leer el
  log costaba 0,5 s y leer los 36.718 objetos 3,1 s: el tiempo estaba en volver a aplicar
  las 1.586 transacciones.
- **Cada revisión guardaba el estado completo**: `:roots {tree-id merkle-root}` de todos los
  árboles vivos, el objeto *tree-set* (un par por árbol) y el objeto *edge-set* (todas las
  aristas activas). Bytes y tiempo por commit eran O(árboles + aristas), y la historia
  O(revisiones × (árboles + aristas)): de ahí los 606 MB.
- `commit!` listaba todas las claves de objetos para saber cuáles escribir, y el valor en
  memoria retenía todos los objetos de toda la historia.
- Medido después, ya en formato 2: los lectores de la superficie que pedían vistas enteras
  (`(:trees store)` cargaba cada árbol con todas sus posiciones para leer su nombre;
  `docs list` leía 16.491 objetos en un store de 800 documentos, 9.190 de ellos objetos
  de árbol); `heads.edn` con una entrada por árbol, reescrito entero en cada commit
  (314 KB y 11,3 ms de `pr-str` a 3.200 documentos, casi todo el crecimiento del costo por
  commit que quedaba); y el nodo modelo, destino de una arista por documento, cuya
  entrada de incidencia (~1.500 ids en una hoja) se reescribía en cada commit (108 KB por
  commit a 800 documentos).

## 3. Diseño

1. **Mapas Merkle independientes de la historia** (`kimun.kernel.mmap`). Un hash trie
   persistente cuyos nodos son objetos EDN del CAS como cualquier otro. Hoja
   `{:mmap :leaf :entries [[k v] …]}` (ordenadas por camino, hasta `leaf-capacity` = 16);
   rama `{:mmap :branch :count n :children {slice id}}` (fan-out 16: un carácter hex del
   camino por nivel). El camino de una clave que ya es un id hex de 64 caracteres es ella
   misma; el de cualquier otra (ULID de árbol) es `canon/digest` de la clave. **La forma
   es función solo del contenido**: un subárbol con ≤ 16 entradas es una hoja, con más es
   una rama, y quitar colapsa. Por eso la raíz de un mismo conjunto es la misma sea cual
   sea el orden de inserción y borrado (propiedad probada en `mmap_test`). Un cambio de
   k claves reescribe O(k · log₁₆ n) nodos, cada uno bajo un bloque de 4 KB.
2. **Revisión de formato 2**: las tres colecciones por revisión pasan a ser raíces de
   mmaps: `:trees` (tree-id → `[descriptor-id merkle-root]`), `:edges` (edge-id → true,
   las aristas activas que no son de propiedad) e `:incidence` (node-id → las aristas
   activas que lo tienen como `:from` o `:to`; un vector ordenado hasta 16 ids, y
   `{:set <raíz de un mmap edge-id → true>}` por encima, de modo que un nodo concentrador
   cuesta unos pocos nodos por arista y no su conjunto entero). Desaparece `:roots`. Siguen
   siendo ocho campos y `revision-id = H(los ocho)`. `:incidence` es derivada de `:edges`
   y determinista; hace que el re-anclaje de §6.1 cueste las aristas que tocan el nodo
   reemplazado, no un recorrido de todas.
3. **`apply-plan` proporcional al plan**: actualiza los mmaps solo en las claves que la
   transacción tocó y devuelve explícitamente `:new-objects`, lo único que `commit!`
   escribe. Diff, `tree-at` y la detección de conflictos descienden los mmaps solo donde
   difieren.
4. **Cabezas por árbol en el CAS**: `heads.edn` es `{:head rev-id :heads-root id}`, y la
   raíz nombra un mmap tree-id → rev-id. Tamaño fijo (154 bytes); el commit escribe unos
   pocos nodos del mmap en vez de reescribir un mapa de todos los árboles.
5. **Valor de store perezoso**. El valor sigue teniendo las claves que lee la superficie
   (`:objects :trees :edges :revisions :heads :head …`), pero un host con el puerto
   opcional `LazyMaps` (`kimun.host.lazy`, un `proxy` de `APersistentMap` en Babashka) las
   calcula al usarlas y nunca cuando nadie pregunta; sin el puerto el kernel cae a mapas
   ansiosos (los hosts de prueba puros siguen funcionando). El adaptador de archivos
   guarda cada objeto ya parseado (puerto opcional `ObjectCache`, sin límite, por
   instancia de backend: un proceso de la CLI abre una vez y muere). Un hash nunca se
   comprueba contra la caché: `verify` y `open` hashean los bytes del disco.
6. **Accesos baratos del kernel** para que la superficie no fuerce vistas enteras:
   `edge-active?`, `edges-touching`, `tree-ids`, `tree-entry`, `tree-descriptor`,
   `tree-descriptors` (descriptores sin objetos de árbol), `trees-named` (índice
   nombre → árboles, construido una vez por linaje de vistas y heredado por `apply-plan`
   en O(plan)).

## 4. Alternativas descartadas

| alternativa | por qué no |
|---|---|
| snapshot EDN del store abierto | 721 MB, 34,6 s en escribirse y 33,9 s en leerse: 7x, sigue O(store) por comando |
| conservar los conjuntos completos por revisión y comprimirlos o guardar deltas | la identidad del conjunto dependería de la historia (los deltas) o seguiría costando O(n) por commit para hashearlo; el trie da raíz canónica y costo O(log n) |
| fan-out 256 | cada commit reescribe una rama raíz de ~18 KB por mapa (medido en `mmap-measure`) |
| `leaf-capacity` 8, 32 o 64 | con fan-out 16, 16 escribe menos bytes canónicos por commit, no más ficheros que 32, y todo nodo cabe en un bloque de 4 KB |
| incidencia siempre como vector | la entrada del nodo modelo crecía con el store (50,7 KB por commit a 200 documentos frente a 40,0 KB con el conjunto anidado) |
| `heads.edn` como mapa de todos los árboles | 314 KB reescritos por commit a 3.200 árboles, ~12 ms; ~25 % del commit |
| store en SQLite | cambia el backend sin cambiar el problema (revisiones con estado completo); queda abierto como backend, no como solución de escala |
| caché de objetos acotada | `stores check` y `stores verify` recorren todo lo alcanzable, y el mapa perezoso de `:objects` ya memoriza los mismos valores: acotar solo añadiría relecturas |
| índice persistente nombre → árboles en la revisión | no hecho: el índice se construye en memoria leyendo un descriptor por árbol (1.552 en el store real, ~0,1 s); sería otro cambio de formato para ahorrar eso |
| escritor perdedor: dejar su línea en el log y que `open` la ignore | toda lectura del log tendría que saltar líneas ajenas; se eligió que el log y las cabezas cambien juntos bajo un lock (§7) |

## 5. Formato 2 en disco

```
<dir>/store.edn      {:format-version 2 :hash-alg :sha-256 :capabilities {...} ...}
<dir>/objects/<id>   texto EDN canónico de la forma hasheada del objeto; H(fichero) == id
<dir>/log.edn        una Transaction {:id :plan :revision} por línea, solo se agrega
<dir>/heads.edn      {:head rev-id :heads-root mmap-root-id}  (antes del primer commit: ausente)
<dir>/lock           vacío; el lock exclusivo de commit-tx! se toma sobre él

Revision (formato 2) {:trees     <raíz mmap tree-id -> [descriptor-id merkle-root]>
                      :edges     <raíz mmap edge-id -> true>
                      :incidence <raíz mmap node-id -> [edge-id …] | {:set <raíz mmap edge-id -> true>}>
                      :parents [rev-id] :tx tx-id :actor :engines :timestamp}
nodo mmap            {:mmap :leaf :entries [[k v] …]} | {:mmap :branch :count n :children {slice id}}
```

Los ids de nodos, aristas, objetos de árbol y descriptores no cambian con el formato
(`bb oracle`). Cambian los ids de revisión (sus campos) y de transacción (el plan
resuelto incluye `:base`, un id de revisión).

Objetos sin referencia que pueden quedar en `objects/` (todos de escritura única e
inofensivos): los de un escritor que perdió la carrera (§7) y los nodos del mmap de
cabezas que un commit posterior reemplazó (nada guarda una raíz vieja de cabezas).
Recogerlos es el GC del hito 8, que no existe todavía. `stores check` cuenta
en `:objects` todo lo que hay en `objects/`, ellos incluidos.

## 6. Qué confía `open` y qué comprueba cada verificación

`open` (host con `LazyMaps`) **no replaya ni lee el log**. Comprueba: que
`store.edn` existe y su `:hash-alg` es el del host; que `heads.edn` tiene la forma
`{:head id :heads-root id}` (`:store/corrupt-heads`); que el objeto `:head` existe, hashea
a su id y es una Revision, y que `:heads-root` existe, hashea a su id y es un nodo mmap
(`:store/corrupt-head`, `:reason :missing | :hash-mismatch | :not-a-revision |
:not-an-mmap-node`). Lee exactamente esos dos objetos, sean cuantos sean los árboles y
las revisiones. **Confía** en que `heads.edn` nombra las cabezas a las que lleva el log
(es el punto de commit), en todo otro objeto (se lee bajo demanda sin rehashear), en las
cabezas por árbol bajo `:heads-root` y en `:incidence` y demás estructuras derivadas
dentro de las Revisiones. Una cola no confirmada del log no se busca.

| comando | función | detecta |
|---|---|---|
| cualquier comando | `store/open` | `store.edn`/hash-alg, forma de `heads.edn`, Revision cabeza y raíz de cabezas ausentes, alteradas o de otra forma |
| `stores check` | `open` + `store/verify` | además: el hash de **todo objeto alcanzable** desde las cabezas (nodos, aristas, objetos de árbol, descriptores, nodos mmap, Revisiones, cabezas de cada árbol) y el **final** del log frente a las cabezas (`:log-heads-mismatch`). No una línea intermedia alterada o cortada. Fallo `store/invalid`, exit 5 |
| `stores verify` | `store/verify-full` | replay completo del log por `apply-plan` (cada id de transacción y revisión, `:incidence` y las cabezas recalculadas, las cabezas finales contra `heads.edn`) y luego `verify` sobre el store replayado. Cualquier línea alterada, cortada o faltante y cabezas que no coinciden con el log. Fallo `store/corrupt`, exit 5, `:bad [{:reason :replay-failed}]` |

Unas cabezas exactamente una transacción por detrás del log son indistinguibles de un
escritor muerto (§7): se informan como `:uncommitted-tail`, no como error.

## 7. Escritor perdedor y ventana de caída

`commit!` escribe primero los objetos nuevos (escritura única: un fichero existente no
se reescribe) y después llama a la única operación de mutación del puerto `Backend`,
`commit-tx! [b expected tx new]`. El adaptador de archivos la ejecuta bajo un lock
exclusivo (`FileChannel.lock` sobre `<dir>/lock` entre procesos, más un monitor de la JVM
entre hilos del mismo proceso, que el lock de fichero solo rechazaría): compara las
cabezas actuales con las que el escritor cargó; si difieren no escribe nada y devuelve
false (`:store/stale`, exit 4); si coinciden repara la cola del log (ver abajo), agrega la
línea y reemplaza `heads.edn` (fichero temporal + `ATOMIC_MOVE`). **El log y las cabezas
cambian juntos**: el perdedor no deja ninguna línea, el store sigue abriendo y pasando la
verificación completa, y un reintento sobre un store recién abierto funciona. Sus objetos
quedan sin referencia (§5). El lock se mantiene milisegundos: lo que dura comparar,
agregar una línea y reemplazar un fichero de 154 bytes. Si **otro proceso** tiene el lock
en ese momento, el commit falla enseguida con `store/busy` (exit 4, sin escribir nada más
que objetos de escritura única) o, con la opción global `--wait` de la CLI
(`fs-store/backend` con `{:wait? true}`), espera a que se libere y sigue (el contrato de
v1: fallar rápido o esperar). Los hilos de un mismo proceso siempre esperan (monitor).
**Ventana de caída**: entre agregar la línea al log y reemplazar `heads.edn`. Un proceso
que muere ahí deja una última línea (entera o cortada) que las cabezas no registran. La
regla pura `store/log-tail` la clasifica: `:clean` (el log termina en la cabeza),
`:uncommitted` (la última línea no está registrada pero la anterior es la cabeza, o es
la única y no hay cabezas: nunca fue un commit) o `:inconsistent` (cualquier otra cosa).
`open` y `replay-open` la ignoran (abren en las cabezas registradas); `stores verify` y
`stores check` la informan como `:uncommitted-tail` sin fallar; el
siguiente commit la descarta (trunca) bajo el lock antes de agregar. Un log
`:inconsistent` hace que el siguiente commit falle con `store/error` sin escribir nada.
No hay `fsync`: está cubierta la muerte del proceso, no un corte de energía.

## 8. Formatos anteriores

Un store de formato 1, 2 o 3, o de formato 4 sin esquema de rutas 2 (`store.edn` sin
`:route-schema 2`), ya no se abre: `open`, `replay` y `replay-open` fallan con
`store/unsupported-format` (exit 5) y el mensaje «format N is no longer supported: rebuild
with `include build --rebuild`». No hay `stores upgrade` ni migración en el sitio: el camino
es reconstruir el store desde los archivos con `include build --rebuild` (o, para un store
de sldb v1, `migrate --from-v1`).

## 9. Después

Store real (copia de 1.551 documentos, migrada al formato 2 en 77,6 s):

| medida | antes | después | objetivo |
|---|---|---|---|
| `docs show` | 187,9 s | 0,37 s | ≤ 2 s |
| `docs list` | 180,3 s | 0,77 s | ≤ 3 s |
| `fields set` | (open solo: 205,7 s) | 0,38 s | ≤ 3 s |
| `stores check` / `stores verify` | 173,2 s / 228,4 s | 18,7 s / 32,0 s | — |
| `.kimun/` (aparente, `du -sb`) | 606 MB, 36.718 objetos | 97,7 MB, 82.755 objetos | ≤ 150 MB (aparente) |
| `.kimun/` (disco real, bloques) | — | 364 MB | 150 MB: **no cumplida** |
| migración desde v1 (estricta + `--force`) | 522 s | 71 s | ≤ 5 min |

El store formato 2 ocupa 364 MB **en disco real** (no aparentes) porque 80.435 de sus 82.787
objetos pesan menos de 4 KB y cada uno ocupa un bloque: la meta de 150 MB no se cumple en disco.
El arreglo sería empaquetar los objetos pequeños (packfiles al estilo git): se probó (`K4`) y se retiró; vive en el historial git.

`docs show` lee 1.923 de 82.755 objetos (2,3 %): 1.552 descriptores (el índice de
nombres), 276 nodos mmap, 53 objetos de árbol, 38 nodos y 4 aristas.

Escala (sintético, un documento por commit):

| revisiones | open | commit | bytes por commit |
|---|---|---|---|
| 201 | 0,3 ms | 42,0 ms | 48,6 KB |
| 801 | 0,2 ms | 36,4 ms | 58,3 KB |
| 1.601 | 0,3 ms | 38,6 ms | 58,8 KB |
| 3.201 | 0,3 ms | 38,4 ms | 62,4 KB |

Abrir no depende de la historia ni del número de árboles; el commit tampoco (la
pequeña subida de bytes por commit es la profundidad log₁₆ de los mapas). Lo que sigue
siendo O(store) por naturaleza: `find`, `stores check` (rehashea todo lo alcanzable) y
`stores verify` (replaya el log). Lo que sigue siendo O(árboles) sin serlo por
naturaleza: el índice de nombres de `docs show`/`fields set` (§4).

## 10. Formato 3 (docs/v2/14 §10)

El formato 3 **no cambia la estructura de la revisión** (los ocho campos de §5, los mmaps
`:trees`/`:edges`/`:incidence`, y los ids de nodo, arista, árbol y descriptor). Los ids de
transacción y revisión **sí cambian** para el mismo plan de entrada, porque hashean el plan
resuelto, cuya forma fija el formato (S1b: referencia los nodos por id). Cambia qué se escribe
y de qué vive un documento.

```
<dir>/store.edn      {:format-version 3 … :content :inline}   ; :content ausente = by-reference
<dir>/objects/<id>   igual que el formato 2
<dir>/log.edn        una Transaction {:id tx-id :revision rev-id} por línea
<dir>/heads.edn      igual que el formato 2
```

Qué cambia:

1. **Sin copia verbatim del texto.** El signo `markdown/source` y su arista
   `derived root→source` desaparecen del plan por defecto. El `:contract` (id del
   descriptor con que el documento se extrajo, `05` decisión 40) vive en la evidencia de la
   arista `reference root→external` y, para documentos sin archivo, en la `reference
   root→model`. La evidencia del anchor registra además `:content-hash` y `:field-hashes`
   del payload escrito, que es como `diagnostics` distingue un reformateo de una edición sin
   guardar el texto (con el archivo editado, el árbol da el texto rastreado).
2. **El texto se lee del archivo.** `docs` reconstruye `:source` así: el signo verbatim si
   lo hay (`:inline`), si no el archivo **mientras su fingerprint coincide
   con el registrado** (el archivo ES el texto rastreado), si no el render canónico del
   árbol (lo rastreado cuando el archivo se editó por fuera). El kernel no hace I/O: el
   host inyecta `:read-file` en el valor del store.
3. **`inline` por caso** (`:content :inline` en `store.edn`, `stores init --content inline`,
   `:store {:content :inline}` en `kimun.include.edn`, o `docs create|track --inline`):
   entonces sí se escribe el signo verbatim y su arista, y el documento no depende del
   archivo. Por defecto `:by-reference`.
4. **El plan no se guarda dos veces.** La línea del log es `{:id tx-id :revision rev-id}`;
   el plan resuelto sigue en el CAS bajo `tx-id` (invariante 17) y `replay-open`/`verify-full`
   lo leen de ahí. Además, el plan
   resuelto **referencia los nodos por id**: un `:add-node` con alias se resuelve a
   `{:op :add-node :id <node-id>}` y el contenido del nodo vive una sola vez, como objeto del
   CAS; `replay-open`/`verify-full` reconstruyen el nodo desde el CAS cuando falta `:node`. El
   plan de ENTRADA no cambia (sigue aceptando `:node` inline). Del
   mismo plan de entrada cambian `tx-id` y `revision-id`; los ids de nodo, arista, árbol,
   descriptor y mmap no.
5. **Una revisión por `include build`** (§11): todos los modelos y documentos declarados
   componen UN `TransactionPlan` (`kimun.kernel.plan/compose-plans`) y un solo `commit!`.
   `stores update` también compone en **UNA revisión** los `update-plan` de todos los documentos
   que repara.

Para un store `:git :ignore` el camino es `include build --rebuild`, que reconstruye el
store desde los archivos y descarta las copias verbatim.

Medido en este repo (desk de 433 KB, 539 documentos; antes = formato 2 del commit
`b4e02790`, después = formato 3 de S1b): aparente **28.349.458 B → 8.066.006 B** (~7,88 MB)
(`log.edn` 5.891.029 B → 151 B; índice mmap 12.338.663 B → 708.116 B; plan 5.676.855 B →
4.031.322 B, que ya no embebe el contenido de ningún nodo); en disco 119 MB → 55,2 MB;
`include build` 38 s → 13 s, con **1 revisión** en vez de 556. La corrida S1 (el primer
"después") midió plan 4.712.584 B y aparente 8.754.014 B en `runs/bench/format3-store-size.txt`;
las cifras de arriba son de S1b, base del formato 4. `bb store-size [DIR]` reproduce la tabla.

Lo que el formato 3 todavía **no** hace (ver `12` §1): el árbol de un documento con anchor
sigue persistiéndose entero (nodos `block`/`text`/`opaque` y tree objects), y el plan
resuelto de un build sigue en el CAS, así que el store no baja de los 433 KB del desk que
indexa. Convertir el árbol en caché verificable y no persistir el plan de un store
`:git :ignore` es el resto del §10 del 14 (decisión 27).

## 11. Formato 4 (docs/v2/14 §18–§19)

El formato 4 implementa el registro por documento de `14 §18.6` y la separación caché /
store estable de `14 §19`. No cambia la estructura de la revisión (los ocho campos de §5, los
mmaps `:trees`/`:edges`/`:incidence`, ids de nodo, arista, árbol y descriptor): cambia **qué
se persiste de un documento con archivo**. Los `tx-id`/`revision-id` del mismo plan de entrada
cambian otra vez (el plan resuelto tiene otra forma).

```
<dir>/store.edn          {:format-version 4 :hash-alg :sha-256 :capabilities {…} :name :links}
<dir>/objects/<id>       igual que el formato 2/3 (registro y estructura referenciada)
<dir>/cache/objects/<id> objetos derivados por hash (tree objects, nodos block/text/opaque)
<dir>/cache/docs/<key>.edn  índice por documento: {fingerprint, class, parser, root-hash, tree}
<dir>/log.edn            una Transaction {:id tx-id :revision rev-id} por línea
<dir>/heads.edn          igual que el formato 2
```

**Registro por documento.** Un documento trackeado con archivo se registra con:

- su **anchor externo** (`sign/external`: ruta + `:fingerprint`), como en el formato 3;
- su **clase**: el id del descriptor del modelo del que es instancia, o `generic/<ext>` para
  un documento sin modelo (`14 §18.1`); vive en `:class` del descriptor del árbol;
- el **hash raíz** de su estructura indexada (el `merkle-root` del árbol), que ya registra el
  mmap `:trees` de la revisión (`tree-id → [descriptor-id merkle-root]`);
  el descriptor puede llevar además `:units {"<campo>" "<id>"}`, las unidades de campo del
  documento tipado (K1c), y `:marks {"<ulid>" {:kind :locator :hash :label}}`, las unidades
  estructurales declaradas (K1e): **son store, no caché**, y **no entran** en `merkle-root`,
  `projection-hash` ni `content-hash`;
- el **hash de contenido** del payload extraído, `:content-hash` del descriptor del árbol.

La evidencia de las aristas deja de llevar `:field-hashes` (se recomputan del payload cuando
un lector los necesita) y, para estos documentos, tampoco `:content-hash`: viven en el
registro. El `:contract` (decisión 40) sigue en la evidencia de la arista `reference
root→external`, así que un documento sigue leyéndose bajo la clase con que se escribió aunque
el descriptor del modelo se suceda (`14 §18.3`).

**Nada de árbol para un documento con archivo.** El plan de `docs track`/`docs update`/
`include build` ya no emite `:ownership`, ni `:add-node` de bloques/texto, ni tree objects:
emite un `:register-tree` (op nuevo del kernel: descriptor + `merkle-root`, sin posiciones),
el nodo raíz del documento y el anchor externo, más las aristas de modelo/anchor. Los tree
objects y los nodos del documento se escriben en `cache/objects/`, no en `objects/`. Los
documentos sin archivo (`docs create` sin ruta) y los `:inline` (S1) **conservan su árbol
como hoy**: son la excepción en que el store ES la fuente del texto.

**Caché por hash.** `cache/objects/<id>` es content-addressed (el mismo id que tendría en el
CAS); `cache/docs/<key>.edn` es un índice con `key = sha256(fingerprint, clase, versión del
parser)`. El backend de ficheros lee `objects/` y cae al caché si falta, así que un lector no
cambia. **La lectura de caché se verifica contra su id**: si los bytes de
`cache/objects/<id>` no hashean a `<id>`, es un fallo de caché y `read-object` devuelve nil
(C1); la lectura **no** borra, renombra ni sobrescribe el objeto dañado. Un
`kimun.surface.docs/doc-tree` (el resolver de superficie) devuelve el árbol de un documento:
del store si está persistido, del caché si es derivado, y **recalculado del archivo** (y
reescrito al caché) si el caché no está. Un acierto de caché exige **todos** los objetos del
árbol —los tree objects y los nodos que nombran sus posiciones—, no solo la raíz: si falta o
no verifica cualquiera, es caché fría y el árbol se reconstruye del archivo (C2), y el árbol
reconstruido se entrega a los lectores de la misma operación. Comprobar que el árbol está
completo lee todos sus objetos en cada resolución, también cuando el lector iba a usar solo
una parte. Verifica
`merkle-root == hash raíz registrado`; si no coincide, el documento está desactualizado
(fingerprint != registrado). El caché es gitignored (`include gitignore` lo añade) y
borrable: todo se recalcula.

La matriz de comandos de lectura con caché fría o con un objeto corrupto es `test/kimun/cli/cold_cache_test.cljc`; sus brechas conocidas (`known-cold-cache-gaps`) son la deuda de esta promesa (evidencia: `runs/subagents/2026-11-15-cold-cache/REPORT.md`).

Con la caché borrada **y** el archivo del documento ausente, nada puede reconstruir el texto: `docs show`, `docs show --ast`, `docs render` y `fields get` fallan con `docs/file-missing` (exit 1; nombra el documento y su ruta), no con `markdown/not-a-document` ni con una excepción interna. Con la caché caliente y el archivo ausente siguen respondiendo desde la caché (`docs status` lo marca `:missing`).

Coste medido (store de banco de 600 documentos, `docs render`/`docs show` de un documento,
3 corridas): 0,50–0,54 s antes y 0,50–0,52 s después del SHA-256 por acierto de caché; la
salida es idéntica. **Límite:** un objeto de caché dañado hace lento ese documento hasta que
alguien borre `cache/` o reconstruya el store — cada lectura lo rechaza y reconstruye en
memoria, y este corte no añade señal ni comando de reparación.

**Detección y reconciliación.** `fingerprint(archivo) != registrado` ⇒ `:edited`/`:reformatted`
según el contenido (`stores check|health`); archivo ausente ⇒ `:missing`; clase sucedida ⇒
`:contract-moved` (el documento sigue siendo instancia de su clase original y se lee bajo
ella). La acción de reparación sigue siendo `docs update NAME` / `stores update`, que
re-registran fingerprint, clase y hash raíz. Ningún cambio silencioso.

### 11.1 Contrato de parse registrado con digest (K6, primer corte)

El `:contract` solo decía la clase. Si la misma fuente se leía con otro parser, nada lo registraba
y un diagnóstico podía confundirlo con una edición externa (F08 de
`docs/reviews/wittgenstein-superset/reviews/02-findings.md`). Desde K6 la arista de anclaje lleva
además `:parse-contract`, el contrato completo con su digest (`kimun.surface.parse-contract`):

```clojure
{:contract/version 1
 :parser ["kimun.surface.markdown/native" "1"]   ; parser en vigor y store-cache/parser-version
 :grammar "builtin"                              ; o "<pod>/<versión> tree-sitter/<versión>"
 :normalization "nfc"
 :extractor ["kimun.surface.models" "1"]
 :class "<id del descriptor>"                    ; campos y plantilla: selector y clase
 :digest "sha-256:<hex>"}                        ; de los seis componentes, en orden fijo
```

- El parser registrado es el **efectivo** (`kimun.surface.markdown.ast/effective-parser`):
  `KIMUN_PARSER=treesitter` solo cuenta si el pod está disponible. **Nota (2026-12-01,
  decisión 13):** ya no hay parser in-process ni `KIMUN_PARSER`; el parser registrado es
  siempre `kimun.surface.markdown/treesitter` con la versión del pod, y sin pod el contrato
  no se conoce (`:parser-unavailable`); `04 §11.2`.
- Los componentes viajan con el digest para poder decir **cuál** cambió. Al leer, el digest se
  recalcula de los componentes; si no coincide, la evidencia no se usa.
- El entorno que lee (parser, gramática) se resuelve **una vez por diagnóstico**, no por documento.

Qué distingue la sensorización (`stores check|health|sense|heartbeat`):

| situación | categoría | señal | `content-ok` | `contract-ok` | reparación |
|---|---|---|---|---|---|
| cambió la fuente | `:edited` · `:reformatted` · `:missing` | `source/*` | false | según el contrato | como antes |
| cambió el contrato (parser, gramática, extractor o clase), fuente intacta | `:contract-moved` | `contract/changed` | true | false | segura: `docs update` / `stores update`; no reescribe el archivo si la clase no cambió |
| el parser registrado no se puede usar aquí, o el pod no responde | `:parser-unavailable` | `contract/parser-unavailable` | true | false | decide una persona |
| el digest no corresponde a sus componentes | `:contract-inconsistent` | `contract/inconsistent` | true | false | decide una persona |
| fuente y contrato iguales, pero reconstruir en memoria da una raíz (o hash de contenido) distinta | `:rebuild-mismatch` | `contract/rebuild-mismatch` | true | true | decide una persona (`docs update`) |

`:contract {:status :changed}` del finding (y del `:detail` de la señal) nombra los componentes que
difieren; `:parser` aparece solo si cambió el parser, nunca por un cambio de extractor o de clase.
Si cambian fuente y contrato a la vez, la categoría es la de la fuente y `contract-ok` es false.
El recálculo de observación para detectar `:rebuild-mismatch` (`kimun.surface.docs/rebuild-tree` y
`rebuilt-root`) corre **solo en memoria** y nunca escribe en `<store>/cache/`; `doc-tree` solo
repone la caché cuando la raíz recomputada coincide con la registrada (nunca sobrescribe caché ante
archivo desactualizado o `:rebuild-mismatch`), y `docs update` re-registra el árbol cuando detecta
divergencia de raíz o hash de contenido incluso si huella y contrato no cambiaron.

**Clases spec 16 (M1h).** El contrato de un documento de una clase del spec 16 (`docs/v2/16 §3.3`) es de
versión 2: a los seis componentes añade `:substrate` (`parser:grammar` que declara la clase), `:profile`,
`:ancestors` (ids de las revisiones con que se compuso su selector, `M1g`) y `:selector` (digest del
selector y los campos **compuestos**, propio más heredado). Editar un paso del selector, propio o heredado,
es `contract/changed` (`:changed` nombra `:class`, `:ancestors` o `:selector`), no `source/*`; el estado
`:superseded` de `M1g` y esa señal son un solo hecho (la categoría es `:contract-moved`) y la reparación es
`docs update` / `stores update`, sin decisión. Un `:contract/digest` declarado en el descriptor no se lee: el
digest se recalcula siempre. Una clase que declara el sustrato `treesitter` y se lee sin el pod es
`contract/parser-unavailable`. Los documentos v1 y genéricos siguen en versión 1, byte a byte; un documento de
spec 16 registrado en versión 1 (antes de `M1h`) se compara como versión 1 y no se informa como cambio.

**Compatibilidad y migración.** No cambia la versión de formato: es una clave de evidencia adicional
(`02 §3.2`). Un documento escrito antes de K6 no tiene `:parse-contract`: se lee igual, su estado es
`:unrecorded` y **nunca** se informa como cambio de contrato por eso. Adquiere el contrato la próxima
vez que se escribe (`docs update` con cambios, `stores update`, `include build --rebuild`); no hay
migración forzada. Un kimun anterior ignora la clave.

**Fuera de este corte.**

- Gramática y perfil de documentos de código, y selector EDN sobre tree-sitter: dependen del spec 16
  (M1), que no está escrito como implementación.
- Descriptores de los modelos base: el descriptor los nombra, no los resuelve.
- Versión por componente del parser nativo: gramática y normalización son código y comparten
  `store-cache/parser-version`, que se sube a mano.

**Verificación.** `reachable`/`verify` no exige en el CAS los tree objects de un árbol
marcado `:cached?`: son derivados y su integridad la comprueba el resolver (raíz registrada
vs recomputada). El resto de objetos (nodos raíz, anchors, aristas, descriptores, mmaps,
revisiones) se verifica como siempre.

**Cómo se obtiene.** `include build --rebuild` produce el store formato 4 (reconstruye desde
los archivos; es el camino para un store `:git :ignore`): registrar como caché exige los
archivos y no es una reescritura en el sitio.

**Medido en este repo** (desk de 433 KB, 539 documentos; antes = formato 3 de S1b, después =
formato 4; `include build --rebuild` en ambos):

| medida | formato 3 | formato 4 |
|---|---:|---:|
| plan resuelto (1 objeto) | 4.031.322 B | 907.465 B |
| tree-object | 1.650.467 B (5.478) | 3.877 B (18) |
| sign/sign/block | 80.062 B (691) | 62.067 B (540) |
| sign/sign/text | 168.272 B (1.278) | — (0) |
| sign/sign/opaque (17) | 303.151 B (865) | 39.952 B (17) |
| descriptor | 94.859 B (540) | 185.950 B (540) |
| edge/reference | 701.496 B (1.078) | 331.485 B (1.078) |
| edge/derived | 157.927 B (539) | 157.927 B (539) |
| sign/sign/external | 171.995 B (539) | 171.995 B (539) |
| mmap (leaf+branch) | 708.116 B (1.486) | 708.426 B (1.508) |
| revision | 488 B (1) | 488 B (1) |
| **objetos** | **8.065.855 B (12.494)** | **2.569.632 B (4.781)** |
| **aparente** | **8.066.006 B (7,88 MB)** | **2.569.783 B (2,51 MB)** |
| **caché (derivado)** | — | 2.315.429 B (8.815 ficheros) |

El registro (anchor externo 172 KB + descriptor 186 KB + nodo raíz 62 KB + aristas 489 KB) y
el plan (907 KB) fijan el tamaño; el árbol ya no está en el store (tree-object 1,65 MB → 3,9 KB;
texto 168 KB → 0). `bb store-size [DIR]` reproduce la tabla y mide el caché aparte; detalle por
clase en `runs/research/2026-10-08/S1c-report.md §2` (medición `store-size-after.txt`).

### 11.2 El mapa de rutas: árbol Merkle por ruta (K2a, corte C5)

El registro por ruta de lo trackeado (`kimun.kernel.route` valida las entradas,
`kimun.kernel.route-tree` guarda el árbol; contrato de la superficie en `06 §3` «Rutas de lo
trackeado») es un árbol Merkle por ruta: esquema 2, `kimun.route/2`. `store.edn` lleva
`:route-schema 2` y `heads.edn` conserva sus claves (`:routes-root`, `:routes-object`).

| | esquema 2 |
|---|---|
| objeto | un nodo por **directorio** (`kimun.kernel.route-tree`) |
| `:routes-root` | hash de ruta del nodo raíz |
| `:routes-object` | id CAS del nodo raíz |
| escribir una ruta | reescribe **enteros** los nodos de su camino: tantos nodos como segmentos, y un trabajo igual a la suma de los hijos directos de esos directorios |
| abrir | lee y comprueba **solo el nodo raíz** (sus hijos directos) |
| buscar una ruta | un nodo por segmento, cada uno leído y rehasheado entero |
| comparar dos raíces | baja solo por donde los hashes difieren |
| caché | ninguna: los nodos son objetos del CAS |

**Nodo del árbol.**

```clojure
{:route/version "kimun.route/2"
 :children {"segmento" {:entry {:fingerprint … :class … :projection-hash … :content-hash … :tree-id …}
                        :dir   {:hash "<hash de ruta>" :object "<id CAS>" :count n}}}}
```

Un hijo tiene `:entry` (una ruta trackeada termina ahí), `:dir` (hay rutas más abajo) o ambos
(`a` y `a/b.md` a la vez). Un
nodo que no es la raíz nunca queda vacío: el árbol es función de sus entradas y no del orden
de las escrituras que lo construyeron.

**Dos hashes sobre un mismo árbol.** El **hash de ruta** de un nodo cubre los segmentos y los
cuatro campos sensorizados de cada entrada, y deja fuera `:tree-id`, ids de objeto, revisión y
tiempo: registrar los mismos archivos con ULID nuevos da la misma raíz (invariante de C2). El
**id CAS** del nodo cubre todo, incluidos los localizadores. Al bajar, cada nodo se comprueba
contra lo que su padre registró (hash de ruta y cuenta); si no coincide es `route/corrupt`
(exit 5) **en esa rama**, y las demás siguen respondiendo. `stores verify` rehashea todos los
nodos alcanzables como cualquier otro objeto.

**Un store sin esquema 2 no se abre.** Su `store.edn` sin `:route-schema 2` falla con
`store/unsupported-format` (§8). `stores check` informa `:route-count` y `:routes-root`. El
**replay** (`replay-open`, `verify-full`) aplica cada escritura sobre el árbol y compara las
cabeceras resultantes con `heads.edn`.

**Límites.**

- **No hay fan-out dentro de un directorio, y el coste no es independiente del número de
  rutas.** Lo que el árbol acota es la **cantidad de nodos** leídos y escritos (los del camino).
  Cada uno de esos nodos se lee, se rehashea y se reescribe **entero**, de modo que el trabajo y
  los bytes escritos son proporcionales a los hijos directos de los directorios del camino. Un
  directorio ancho cuesta en proporción a su ancho, y un store con todos sus archivos en **un**
  directorio (o en la raíz) paga por todas las rutas en cada escritura.
  Lo medido: 2000 rutas en 20 directorios de 7 subdirectorios tocan 3 nodos por escritura, y
  eso prueba **nodos tocados**, no bytes; con las mismas 2000 rutas en un solo directorio se
  tocan 2 nodos y uno lleva las 2000 entradas (`kimun.kernel.route-tree-test`,
  `a-wide-directory-is-rewritten-whole`). No está medido en un store real.
- `14 §20` pide que el cambio suba a la raíz y se pueda bajar solo por la rama que cambió; eso
  está. **No** está un coste sublineal dentro de un directorio plano. Si K2a lo exige, es un
  pendiente: un índice con fan-out por directorio sería otra forma de nodo, es decir otro
  esquema de rutas.
- Los nodos reemplazados quedan en `objects/` sin referencia, como los demás objetos
  superados; recolectarlos es K5.
- Enumerar todas las rutas (`stores check`, la cobertura) sigue leyendo el árbol entero.
- Las hojas son entradas por documento; los **campos** trackeados como hojas (`14 §20`) no
  están: dependen de K1.
- La ruta sigue siendo localizador, no identidad; nada aquí decide qué es un archivo movido.

# Eficiencia en uso de disco y compresión por clases (Diseño v3)

> **Estado:** diseño definitivo acordado (compresión ≠ destilación; datoms directos sin reificar `:observed` simples; clases/mixins como datos EDN componibles; higiene de LMDB y `reading-cache` v2). Listo para implementación en `/home/jp/proyectos/kimun-wt-residente` (rama `residente`).
> **Alcance:** almacenamiento derivado en Anillo 2 (`.kimun/datalevin/`, `.kimun/reading-cache/`), proyección física desde Anillo 0 (`datalog.cljc`) y primitiva pura de clases EDN (`lib/models/classes.cljc`). Anillo 0 e invariantes de Anillo 1 permanecen intactos.

---

## 1. Línea base empírica medida

### 1.1 Desk sintético (`/dev/shm`, 64 archivos en `desk/` + 3 en `runs/` → 592 proposiciones, 75 relaciones)

| Directorio / archivo | Archivos | Aparente | Bloques (4 KB) | Ratio vs fuentes (~40 KB) |
|---|---:|---:|---:|---:|
| Fuentes (`desk/` + `runs/`) | 67 | `39,8 KB` (`40.731 B`) | `268,0 KB` | `1×` |
| Lectores (`kimun/*.clj`) | 17 | `43,4 KB` (`44.484 B`) | `76,0 KB` | `1,1×` |
| `.sldb/` (core YAML) | 107 | `136,6 KB` (`139.844 B`) | `448,0 KB` | `3,4×` |
| `.sldb_cache/` (shards YAML) | 264 | `1.750,1 KB` (`1.792.089 B`) | `2.484,0 KB` | `44×` |
| **`.kimun/` total** | **4** | **`1.965,5 KB` (`2.012.693 B`)** | **`1.912,0 KB`** | **`49×`** |
| ↳ `.kimun/datalevin/data.mdb` | 1 | `1.860,0 KB` (`1.904.640 B`) | `1.860,0 KB` | **`3.217 B / proposición`** |
| ↳ `.kimun/reading-cache/v1.edn.gz` | 1 | `41,4 KB` (`42.384 B`) | `44,0 KB` | `231.189 B` EDN crudo (`161` entradas) |

### 1.2 Referencia real en `sldb/` y prototipo medido en `dtlv 1.2.10`

- En `sldb/`, `.sldb/` pesa `22M` y `.sldb_cache/` acumula **`537M`** (`367M` en `composed/`, `109M` en `edges/`).
- En `kimun` hoy, 592 proposiciones generan **`13.227` datoms** (`22,34` datoms/prop) y `539.691 B` en strings de transacción (`:prop/edn` = `203.537 B`, `37,7 %`; `:entity/id` + `:prop/id` = `88.978 B`; `:entity/label` = `50.196 B`; `:prop/a`/`:prop/b` + `:prop/a-id`/`:prop/b-id` = `73.804 B`).
- **Prototipo medido en `dtlv 1.2.10` (`600` hechos sobre 100 tareas en `/dev/shm`):**
  - **v2 actual (`data.mdb` sobre 592 hechos):** `1.904.640 B`
  - **Reificado compacto (sin `:prop/edn`, `:entity/label`, `*-id`, con `:prov/id`):** `294.912 B` (**~6,5× menos**)
  - **Datoms directos (`:r/isa`, `:r/has-status`, etc.):** **`118.784 B`** (**~16× menos**)
  - **LMDB KV puro:** `53.248 B`

---

## 2. Principios de diseño acordados

1. **Compresión estructural ≠ Destilación:**
   - **Compresión** ahorra espacio declarando clases/mixins ortogonales como **datos EDN** (`{:fijas ... :slots ...}`) para no repetir herencia, defaults ni propiedades constantes de clase, además de guardar datoms directos en lugar de reificar cada relación observada.
   - **Destilación** depura texto con idioma, estilo y azúcar hasta proposiciones simples y conocimiento destilado, enlazando hacia atrás con **anchoring** (`at` / derivación en el grafo) sin hardcodear ninguna escalera única de niveles.
2. **En abstracto todo es `(R A B)`, pero no todo en disco necesita reificarse:**
   - En **Anillo 0 (`db` en memoria)** nada cambia de semántica: todo sigue viéndose como proposiciones `(R A B)`.
   - En **Anillo 2 (disco)**, los hechos `:observed` simples (sin `:replaces`, `:reason`, `:why`, `:probability`, `:also-at`, ni `:sources` > 1, ni extremos `:proposition`) se persisten como **datoms directos** sobre el sujeto (`:kimun.rel.ref/<enc>` o `:kimun.rel.str/<enc>`), junto a un manifiesto compacto por archivo en DBI KV.
   - La **reificación** (`:prop/*`) se reserva para hechos con identidad/procedencia independiente (`:declared`, `:proposed`, `:calculated`, overrides o `:observed` con metadatos propios).
3. **Clases y mixins ortogonales como datos EDN en Clojure (`lib/models/classes.cljc`):**
   - Una clase/mixin es un mapa EDN composable (múltiples dimensiones ortogonales sobre un mismo sujeto: estructural, dominio, Zettelkasten, diagramas, retórica).
   - Al ser dato EDN (y no `defn` opaca), el **mismo dato** permite omitir `:fijas` y defaults al compactar, expandirlas al materializar, e inspeccionar/matchear subgrafos en sentido inverso.
4. **Higiene física de LMDB y `reading-cache`:**
   - Sin `:prop/edn`, `:entity/label`, `:prop/a-id`/`:prop/b-id` ni `:term/ancestor` materializado.
   - Blobs no indexados (`meta`, manifiestos por archivo, `watermark`, actividades acotadas) en DBIs KV nativos dentro del mismo `data.mdb` (`datalog-kv`).
   - Swap atómico de directorio en rebuild y compactación al cruzar umbral de deltas (`500`).
   - `reading-cache/v2.edn.gz` con diccionarios compartidos, `:id` recomputado al cargar y poda determinista; **no** se escribe a disco cuando Datalevin ya persiste el store.

---

## 3. Diseño técnico por capas (implementación)

### 3.1 Puerto Datalevin (`src/kimun/kernel/ports/datalevin.cljc`)
Expone los wrappers de `dtlv 1.2.10` verificados: `update-schema!`, `datalog-kv`, `open-dbi!`, `transact-kv!`, `get-kv`, `get-kv-range`, `clear-dbi!`.

### 3.2 Proyección compacta v3 y Query Rewriter (`src/kimun/kernel/query/datalog.cljc`, Ring 0 puro)
- Mantiene intactas las APIs públicas existentes (`kimun-schema`, `db->tx-data`, `tx-maps->db`, `db->datoms`, `q`, `datalog-q`, `pull`, `db-pull`).
- Añade `compact-base-schema`, `encode-rel-attr` (`:kimun.rel.ref/<enc>` para refs de entidad y `:kimun.rel.str/<enc>` para strings escalares planos sin crear entidad `:literal`), `db->compact-storage`, `compact-storage->db` y `rewrite-query-for-compact`:
  - **`db->compact-storage`:** separa `direct-observable?` de `reified-props`; emite datoms directos en las entidades sujeto, guarda manifiestos por archivo `{:groups [{:ctx :by :at :has-source? :has-sources? :facts [[seq r a b] ...]}]}` para `:files-kv`, interna procedencia `:prov/id` para reificadas, y coloca relaciones/tipos/bindings/vistas/proyecciones/plugins/comandos/hooks/contextos en `:meta-kv`.
  - **`compact-storage->db`:** reconstruye pérdidas-cero el `db` canónico de Anillo 0 recalcula `:id` por `canon/digest`, ordenando por `:seq` y restaurando `:prop-index`.
  - **`rewrite-query-for-compact`:** reescribe consultas clásicas `[?p :prop/r R] [?p :prop/a ?a]` / `:prop/a-id` a datoms directos `:kimun.rel.ref/*` cuando `R` vive solo en el plano directo `:ref`, o las enruta limpiamente al `db` hidratado (`:mode :hydrated`) cuando inspeccionan múltiples planos, `?r` variable o metadatos de reificación/clausuras.

### 3.3 Motor persistente v3 y swap atómico (`src/kimun/lib/session/engine.cljc`)
- `engine-schema-version` → `"3"`.
- Tres DBIs KV sobre el mismo `conn`: `"kimun-meta"` (`meta`, `schema`, `watermark`), `"kimun-files"` (manifiesto compacto por `source-file`) y `"kimun-acts"` (`activities` acotadas a últimas `500`).
- **Incremental seguro por archivo (`apply-delta!`):** al editar o borrar `f`, calcula los datoms directos únicos de `f` comparando contra los restantes manifiestos en `"kimun-files"` (preservando datoms compartidos por otros archivos!) y emite `:db/retract` puntual + retracta `:observed` reificadas de `f`, luego llama `update-schema!` si aparecen relaciones nuevas y transacciona el delta.
- **Swap atómico (`rebuild-store-atomically!`):** en `full-sync?`, `sync!` o al superar `500` deltas, construye `<dir>.next-<pid>-<nanos>`, cierra y renombra atómicamente sobre `<dir>`, eliminando páginas muertas de LMDB.
- **`verify`:** fuerza hidratación desde disco (evitando caché en memoria) para comprobar paridad exacta contra `db`.

### 3.4 `reading-cache` v2 con poda (`src/kimun/lib/declare/reading_cache.cljc`) + `plugins.cljc`
- Formato `v2.edn.gz` con diccionarios `:rel-dict`, `:ctx-dict`, `:by-dict`, `:at-dict`, tuplas `[r-idx a b]` agrupadas por procedencia y omisión de `:id` (recomputado al cargar).
- Poda en `flush!`: retiene claves usadas/activas en `hashes` más hasta `max-stale-entries = 256` recientes, descartando entradas obsoletas y borrando `v1.edn.gz` legado si existe.
- Opción `:no-disk-write? true` activada en `open-warm-datalevin-session!` (`plugins.cljc`) para no duplicar `.kimun/reading-cache/` cuando `.kimun/datalevin` ya persiste el grafo.

### 3.5 Primitiva de clases/mixins EDN (`src/kimun/lib/models/classes.cljc`)
Funciones puras de Anillo 1 sobre mapas EDN de clase (`compose-class`, `compact-instance`, `expand-instance`, `match-class`) con herencia múltiple/mixins ortogonales, omisión de `:fijas` y defaults, e inspección inversa sobre triples.

---

## 4. Resultados medidos (implementación v3)

Medido sobre el desk sintético (`deskops_synthetic_desk.py`, 67 archivos fuente, 592 proposiciones, 75 relaciones / 58 relaciones usadas en datoms directos) en `/dev/shm`:

| Artefacto | Antes (v2) | Después (v3) | Factor / notas |
|---|---|---|---|
| `.kimun/datalevin/data.mdb` (build inicial) | `1.904.640 B` (`1.860,0 KB`) | **`450.560 B` (`440,0 KB`)** | **4,23× menor** (`58` attrs dinámicos `:kimun.rel.*` + KV DBIs) |
| `.kimun/datalevin/data.mdb` tras 3 deltas incrementales | — | `524.288` → `532.480` → `557.056 B` | `:mode :incremental-files`, `:verify true`, `592` props |
| `.kimun/datalevin/data.mdb` tras swap atómico (`rebuild`) | — | **`458.752 B` (`448,0 KB`)** | `:verify true`, `592` props; recupera páginas muertas de LMDB |
| `.kimun/reading-cache/` bajo `--datalevin` | `42.384 B` (duplicado) | **`0 B`** (no se escribe) | Total `.kimun/` baja de `1.965,5 KB` a `~440–450 KB` (**~4,4×**) |
| `.kimun/reading-cache/v2.edn.gz` (`declare read`) | `42.384 B` gz (`231.189 B` EDN) | **`10.699 B` (`10,4 KB`)** gz (`67.736 B` empacado) | **3,96× menor** en disco (`3,41×` EDN empacado) |
| Board `eval --datalevin` | `9` filas | `9` filas (`1,776 s` frío / `0,119 s` tibio) | Query reescrita ejecutando directo sobre datoms v3 |

- **Tests corridos (todos `0 failures, 0 errors`):** `check_rings.clj` (`144 files, 27 packages`), `datalog-test` (`5/32`), `engine-test` (`6/51`), `session-test` (`7/65`), `repl-test` (`3/23`), `reading-cache-test` (`1/29`), `classes-test` (`2/12`), `resident-test` (`2/27`), `sdk-test` (`12/162`).
- **Paridad `scripts/deskops_compare.py`:** bloqueada antes de invocar `kimun` porque `sldb stores build` falló sobre un estado previo de `sldb` (`"predicates_changed": true, "undeclared": ["sldb/relation_types/applies_to_source.md", ...]`).

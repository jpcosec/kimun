# MilaDB: prueba preliminar (2026-12-28)

Fuente: `git clone https://rosa.radicle.network/z31B2pnXYDMJEeiwZ3Md97efTFDKg.git`, commit `2c9fe40`
(2026-05-09). 5 commits, un autor, 16.554 líneas, sin tests en el repo. MPL-2.0; `src/bbolt` es un
port de bbolt (MIT). En Clojars: `in.a6n.miladb/zero`.

Datos sintéticos (3.000 entidades, 12.000 proposiciones R/A/B), no los del repo. JVM, desde fuentes:
`clojure -Sdeps '{:paths [] :deps {miladb/miladb {:local/root "<clon>"}}}' -M smoke.clj` (y `g.clj`);
`bb -cp <clon>/src:<clon>/resources bb.clj`.

| Qué | Resultado |
|---|---|
| cargar el namespace (fuentes) | 2,3 s |
| crear y conectar | 0,12 s |
| cargar 3.000 entidades y 12.000 proposiciones | 1,8 s |
| `:find` escalar y colección | funcionan |
| atributo sin esquema | vacío, sin error |
| `clojure.string/starts-with?` en la consulta | funciona |
| `pull`, `with` (no escribe), `as-of`, `history` | funcionan; el valor viejo de la base no cambia |
| `not` sobre 12.000 | 170 ms |
| dos saltos con join | 760 ms |
| `[:find ?r (count ?p) :where [?p :p/r ?r]]` con 3 valores de `?r` | **`#{["r0" 300]}`: no agrupa** (esperado 3 filas de 100) |
| regla recursiva, cadena de 50 con ciclo | 50, correcto |
| regla recursiva sobre 3.000 nodos con ciclos | **`StackOverflowError`** |
| `[:db/cas …]` | **no existe** (`invalid tx item`) |
| tuplas (`:db/tupleAttrs`) | no aparecen en el código |
| string de 100.000 caracteres | **error: `inline value exceeds 16384 bytes`** (hay `:db.type/bytes` fuera de línea) |
| segundo `connect` al mismo archivo | se queda esperando (no falla) |
| Babashka 1.13.231 | **no carga**: `java.lang.foreign.MemorySegment` |

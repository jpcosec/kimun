# kimun sobre el desk de deskops (~2.200 documentos) contra el propio (328) — 2026-12-09

Pedido: nota de inbox `20261209-214229` (sesión coordinadora de SLDB_1, aprobado por JP). Solo
medición; no abre tareas de migración.

## Cómo

- `scripts/bench/desk_budget.py`, los seis pasos de siempre. Nuevo `--project DIR` (mide una
  copia desechable tal cual, sin presupuestos) y `--edited` (archivo que tocan los pasos de
  edición; por defecto `desk/tasks/Board.md`, que deskops también tiene).
- Desk de deskops: `git archive origin/main` de `jpcosec/deskops` a un `mktemp -d` en `/dev/shm`.
  Nada se escribió de vuelta. Tiene 2.166 `.md` entre `desk/` y `.sldb/` y 22.721 archivos en
  total (19.916 bajo `runs/`).
- kimun lo lee **tal cual**: sus paquetes `kimun/packages/deskops/{onto,readers}` bastan; no hace
  falta `kimun.include.edn`. 2 archivos de declaraciones, 21 lecturas, 0 errores, 29.951
  proposiciones (kimun: 14.990).
- Cada corrida, bajo el candado de `bb`; la carga está en `load*.txt` (entre 1 y 3: máquina
  tranquila).

## Resultado (segundos)

| paso | kimun 328 antes | kimun 328 ahora | deskops ~2.200 antes | deskops ~2.200 ahora | deskops / kimun ahora |
|---|---|---|---|---|---|
| cold_local | 6,16 | 6,18 | 12,58 | 12,14 | 2,0× |
| resident_first | 7,05 | 6,95 | 27,63 | 15,94 | 2,3× |
| resident_warm (`declare read`) | 0,66 | 0,14 | 15,61 | 0,63 | 4,5× |
| query_warm (`eval` de un conteo) | 1,02 | 0,17 | 5,58 | 0,59 | 3,5× |
| edit_read | 1,14 | 0,84 | 18,00 | 3,59 | 4,3× |
| edit_query | 1,55 | 0,44 | 5,98 | 0,96 | 2,2× |

«antes» = `7c66bd44`; «ahora» = `db518314`. JSON en `kimun*.json` y `deskops*.json`.

**Escala:** lineal, no peor. Con 6,6× documentos, 2× proposiciones y 4,1× archivos en el repo, el
paso más caro crece 4,5×. Ese paso es `declare read`, y escala con el tamaño de su salida: 23 MB
contra 3,9 MB. Las consultas escalan con los archivos del repo que recorre la firma de stat.

**Contra sldb:** sldb arma el board de ese desk en 0,3–0,4 s en caliente. kimun responde una
consulta en caliente en 0,59 s; ese tiempo incluye el arranque del cliente `bb`, unos 0,1–0,2 s.

## Lo que la medición destapó (y se arregló)

1. **El resident respondía en local, en frío, y sin avisar** (`db518314`). Metía la salida
   del comando como string dentro de una línea JSON. Los 23 MB de `declare read`, escapados, pasaban
   el límite de 20 M caracteres del lector JSON: el cliente fallaba al parsear y ejecutaba el
   comando localmente. Por eso `resident_warm` (15,6 s) salía más lento que en frío (12,6 s).
   Ahora la respuesta es una cabecera JSON más la salida cruda. Si el reenvío falla, stderr lo
   dice antes de ejecutar en local.
2. **Cada pedido al resident hasheaba el repo entero dos veces** (`de47a997`). La firma de stat
   (antes y después de cada comando) reconstruía dos árboles Merkle sobre todos los archivos:
   2,5 s × 2 en deskops, 0,5 s × 2 en kimun. Ahora reutiliza los árboles si nada cambió, y los
   hashes de las hojas que no cambiaron si algo cambió. Es lo que bajó `query_warm` de 5,58 a
   0,59 s, y de 1,02 a 0,17 s en kimun.
3. **Escrituras perdidas en el store Datalevin del repo, y un store ilegible** (`7d833d21`).
   La reconstrucción completa armaba `<dir>.next-…` y lo cambiaba por rename. Otros procesos
   sobre el mismo repo (el resident, un `kimun` en frío, los tests) seguían con el entorno LMDB
   abierto: su siguiente delta iba al entorno movido y se perdía, o el store quedaba fallando
   con `MDB_PROBLEM`. Pasó dos veces esa noche en `.kimun/datalevin` y tumbó
   `canon_test`/`sdk_test`/`graph_test`. Ahora reconstruye en el lugar, con transacciones LMDB;
   cuesta lo mismo (2,1–2,4 s). El test nuevo con tres procesos falla con el código viejo y
   pasa con el nuevo. Los stores rotos quedaron apartados en `.kimun/datalevin.broken-20261209*`
   (derivados: se pueden borrar).
4. Los presupuestos por cociente de `desk_budget.py` ahora tienen un margen absoluto
   (`KIMUN_RATIO_SLACK`, 0,5 s). Con pasos de 0,2 s, un cociente de 2 era ruido.

## Pendiente

- `edit_read` en deskops: 3,6 s. `declare read` después de una edición rearma todo el sobre (deuda
  ya conocida).
- La firma de stat ignora `.sldb/`, donde vive la mitad de los documentos del desk de deskops.
  Por eso un cambio solo en `.sldb/*.md` no invalida la caché del resident. No lo cambié: es una
  decisión de qué es «el proyecto» para kimun cuando lo lee sldb.
- `runs/` (19.916 archivos) entra en la firma aunque ninguna declaración lo lea.

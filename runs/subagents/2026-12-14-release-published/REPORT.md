# README y `08` decían «no hay release publicada»; alpha.2 ya salió el 2026-12-13

Corte del 2026-12-14, tras el merge de `origin/main` (`7b568556`). `05-estado.md` registra que
`v2.0.0-alpha.2` se publicó el 2026-12-13 (cinco bundles por plataforma con sus pods; alpha.1
salió el 2026-12-12), pero `README.md` seguía diciendo «no published release / release workflow
never run / no pod has been published yet» y `08 §4–§5` que ningún pod estaba publicado.

Actualizados: README (estado y `Install`: alpha.2 publicada, flujo de release, `python/tests`
en CI desde el 2026-12-13, wrapper Python `docs/v2/18 §6`, otras plataformas construidas pero
solo linux-amd64 con smoke, `release.edn` sigue con pods `:sha256 nil` aunque los pods se
publicaron como assets) y `08 §4–§5` (misma aclaración de pods).

## Validación

- `check.py` + `diff.txt`: README y `08` nombran `v2.0.0-alpha.2`; sin «There is no published
  release» ni «no pod published»; 0 fallos.
- `lint.txt`: `bb lint`, 166 archivos, 27 paquetes, ok (`versions ok`).

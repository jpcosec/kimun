# `14-juego-del-lenguaje` (autoridad alta) no avisaba que el store del que habla se retiró

Corte del 2026-12-14. `docs/v2/14-juego-del-lenguaje.md` es el documento nº 2 de autoridad y
describe el store `.kimun/objects`, sus revisiones encadenadas y el árbol Merkle (formato 4,
árboles por ruta); eso se retiró el 2026-12-02 (`05-estado.md`). Se agregó una nota de vigencia
en la cabecera: esas partes son historia; lo válido de identidad/unidades/anclaje sigue en §21
y `17-estandares.md`; el estado de hoy en `05 §1`; `G` espera `D-G`. No se borra texto.

## Validación

- `check_note.py` + `diff.txt`: nota, fecha del retiro, remisión a `05 §1` y `D-G` presentes;
  0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

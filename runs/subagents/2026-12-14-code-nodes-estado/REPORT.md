# `05-estado` seguía diciendo que los nodos de código no existían

Corte del 2026-12-14. La corrección del 2026-12-12 de `docs/v2/05-estado.md` listaba «nodos de
código» entre lo que no existe, con la evidencia de que `src/kimun/lib/code/` solo tenía anclas.
Hoy existen como proposiciones: `kimun/packages/code/symbols` (anillo 1) declara los lectores
sobre el `:code` del adaptador genérico de tree-sitter y emite `identifier`, `isPartOf`,
`signature`, `language`, `type`, `decorator` y `Command`/`Argument` para comandos de CLI; el
símbolo *es* su ancla `(at ruta {:symbol …})` y el archivo `(at ruta)`.

## Hecho

- `docs/v2/05-estado.md`: nota **Corrección 2026-12-14** en la cabecera, con las cifras medidas y
  lo que sigue faltando: relaciones como nodos (solo se reifican en la proyección RDF), varias
  clases por nodo (`:class` sigue solo en hooks y documentos, `db.cljc:424`) y capa G (`D-G`).
- La misma nota retira un punto obsoleto: «que las declaraciones reemplacen al store» ya no
  aplica (store retirado el 2026-12-02; `stores seen` contesta desde git y `.kimun/seen.edn`).
- Bullet «Anclaje y lenguajes» de §1: nombra `kimun/packages/code/symbols` como dueño de los
  nodos de código.

## Validación (salida real)

- `bin/kimun declare read`: **5.473** proposiciones leídas, **0** errores de lectura; por relación
  `type` 1.034, `identifier` 871, `isPartOf` 871, `signature` 784, `requires` 670, `language` 163,
  `decorator` 30; **5.525** posiciones con nodo ancla sobre **163** archivos de código (3.863 con
  locator en forma de lista —símbolos—, 1.662 sin locator —el archivo entero—).
- `bin/kimun stores seen`: `{"data": {"head": "9b26913f…", "behind": false}, "store": null}`.
- `bb test kimun.code-packages-test kimun.architecture-self-index-test`: 3 tests, 33 aserciones,
  0 fallos.
- `bb test kimun.doc14-contract-test kimun.code-packages-test`: 6 tests, 199 aserciones, 0 fallos.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.

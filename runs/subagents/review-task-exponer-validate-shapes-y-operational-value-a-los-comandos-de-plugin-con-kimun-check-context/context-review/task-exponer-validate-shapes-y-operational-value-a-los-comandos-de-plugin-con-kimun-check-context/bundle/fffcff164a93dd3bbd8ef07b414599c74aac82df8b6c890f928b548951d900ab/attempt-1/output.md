**REFORMULACION**

- **Propósito:** que un def-command de plugin pueda obtener el veredicto SHACL (`validate-shapes`, `operational-value`) y que `kimun check A --context C` juzgue un hecho contra las formas de su contexto, en vez de devolver `unknown`.
- **Resultado:** añadir ambos símbolos a `gate/vocabulary-symbols` con stubs inertes en `make-ctx`; que `check` pase `{:context C}` a `operational-value`; tests de comando y de `evaluate`; una frase en el doc 06.
- **Repo:** kimun (`components/declare`, `bases/cli`, `docs/v2`).
- **Límites:** no cambia las funciones del SDK ni toca la guarda SCXML ni `shape-violations`. Sin `--context`, el comportamiento actual se mantiene.

**AMBIGUEDADES**

1. "kimun check A acepta --context C": no define si C es un nombre de contexto lógico o una ruta. Obliga a inventar la convención de resolución.
2. "un archivo de contexto datos y PersonShape en otro de contexto formas": no indica cómo se obtiene el "true con edad 3" (¿fixture aparte o mutación del hecho?).
3. "Los tests que usan pySHACL se saltan si no está el adaptador" frente a "los tests tocados en verde": no dice si un test saltado cuenta como verde.
4. "Test de un def-command que llama validate-shapes y obtiene el reporte": el formato del reporte solo se especifica como `conforms` y foco. Obliga a inventar qué afirmar sobre `results`.
5. El paquete no incluye rituales del Board, átomos (`atoms: []`), la referencia `desk/inbox/...@73df0ca8` ni el contenido de `gate.cljc` o `evaluate.cljc`. Obliga a asumir el estado actual del repo y la vigencia de la reproducción del 2026-12-22.
6. "el caso de specIR": la Done When no nombra los valores reales de A ni de C.

**DRY-RUN** (hipotético, sin ejecutar)

- **Lecturas:** `gate.cljc` (`vocabulary-symbols`), `declare.cljc` (`make-ctx`), `evaluate.cljc` (`check-cmd`, `operational-value-in`), `repl_plugins_test`, `evaluate_test`, doc 06.
- **Cambios previstos:** dos símbolos nuevos; stub de `validate-shapes` (0–1 args → `{:conforms true :results []}`) y de `operational-value` (1–2 args → `nil`); parseo de `--context` hacia `{:context C}`; tests de ambos archivos; una frase en el doc 06.
- **Dependencias:** `make-sdk-fns` como `:extra-fns`, ya existente. pySHACL es opcional. Los símbolos y stubs deben existir antes de los cambios en `check` y en los tests.
- **Validaciones futuras:** `bb lint`; `bb test kimun.cli.repl-plugins-test kimun.cli.commands.evaluate-test kimun.ops.operational-value-test`; `bb test kimun.declare`; comprobación del caso specIR (`check A --context C` no devuelve `unknown`).

**FUTURO**

- Un humano decide la convención de nombres de contexto (ambigüedad 1) y si los tests saltados cuentan como verde (3).
- Un ejecutor produce el cambio, los tests y el commit (`closeout_evidence`).
- Otra tarea cubre la guarda SCXML.
- Un humano pasa el estado de `draft` a listo tras revisar.
- El coordinador aporta el bundle que falta (ambigüedad 5).

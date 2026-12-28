**REFORMULACION**
- **Propósito:** que un recién llegado pueda hacer cada tarea de kimun desde `kimun --help`, sin depender del catálogo de eval.
- **Resultado:** una primera pantalla corta con una línea por tarea, ayuda propia por grupo con un ejemplo probado por test, un catálogo SDK legible y filtrable, y dos defectos de salida corregidos (`vocab check` sale con 0 al fallar; un grupo desconocido responde JSON aunque se pida `--format text`).
- **Repo:** kimun (`/home/jp/proyectos/kimun`). Superficies: `components/surface`, `components/command`, `bases/cli`, y `docs/v2/06-superficies-y-cli.md`.
- **Límites:** no agregar comandos ni capacidades, no cambiar el comportamiento de ningún comando salvo los dos defectos, y no prometer lo que no existe.

**AMBIGUEDADES**
1. «la ayuda no debe prometer lo que no existe» junto a «qué decía antes y qué cambió» y «por qué se sostiene un hecho»: no se dice si esas capacidades existen. Listarlas en la primera pantalla obligaría a suponerlo.
2. «la primera pantalla corta»: no hay límite de líneas, así que no hay criterio de éxito para la medición.
3. «para cada pregunta 1, 2, 9, 10, 14 y 15»: el enunciado de las preguntas está en `docs/v2/tests/agente-nuevo/preguntas.md`, que no viene en el input.
4. «`vocab check` falla con salida 0»: no se indica el código de salida ni el mensaje esperados.
5. «un grupo desconocido contesta JSON aunque se pida --format text»: no se dice qué salida debe dar en su lugar.
6. «filtrable por categoría o palabra»: no se sabe si es una opción o las dos, y las categorías no están definidas.
7. «Cada ejemplo de la ayuda tiene un test»: no se fija cuántos ejemplos hay ni cuáles.
8. `history: []`, `pills: []`, `atoms: []`, y ningún ritual del Board: no hay contexto de cierre ni contenido de los runs citados, así que el criterio de cierre tendría que inventarse.
9. La validación lista namespaces que no incluyen ninguno de vocab, y no dice dónde vive el test de `vocab check`.

**DRY-RUN**
- **Lecturas (hipotéticas):** el TaskDoc; las secciones «dónde se perdió» y «qué me costó» de los dos runs; `preguntas.md`; `docs/v2/06-superficies-y-cli.md`; y la salida actual de `kimun --help`, `help <grupo>`, `<grupo> --help`, `eval '(help)'` y `eval '(sdk-catalog)'`.
- **Cambios previstos:** reorganizar la primera pantalla (`components/surface`), la ayuda por grupo (`components/command`), los dos defectos (`bases/cli`), la presentación de `sdk-catalog` y `help` en eval, la documentación, y sus tests y fixtures.
- **Dependencias:** ninguna declarada en `depends_on`; sí depende de los runs citados.
- **Validaciones futuras:** `scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.session kimun.errors kimun.service`; `bb lint`; un test por ejemplo de ayuda; y la medición antes y después de las líneas de la primera pantalla y los pasos para las preguntas 1, 2, 9, 10, 14 y 15.

**FUTURO**
- Decidir si las capacidades de «qué decía antes», «qué cambió» y «por qué se sostiene» existen y entran en la primera pantalla. Lo decide una persona.
- Fijar el límite de líneas de la primera pantalla y el contrato de salida de los dos defectos. Lo decide una persona.
- Redactar el contenido de las preguntas 1 a 15 y del resto del catálogo. Lo produce otro nodo.

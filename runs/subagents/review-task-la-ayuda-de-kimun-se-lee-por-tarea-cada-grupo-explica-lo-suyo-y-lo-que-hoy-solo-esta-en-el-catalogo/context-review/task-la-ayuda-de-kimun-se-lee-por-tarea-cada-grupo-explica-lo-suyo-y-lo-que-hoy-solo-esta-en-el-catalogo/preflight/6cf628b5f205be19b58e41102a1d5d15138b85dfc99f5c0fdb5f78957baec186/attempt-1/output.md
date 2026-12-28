**REFORMULACION**

- **Propósito:** que un recién llegado encuentre en `kimun --help` cómo hacer cada tarea de la prueba, y que `kimun <grupo> --help` explique ese grupo con un ejemplo que se ejecuta en test.
- **Resultado:** primera pantalla corta, ordenada por tarea, con el comando o la forma de `eval` que la resuelve; ayuda propia por grupo; catálogo del SDK legible y filtrable; formas `validate-shapes`, `certainty`, `anchors`, `export-rdf` y `q` nombradas desde el primer nivel; arreglados `vocab check` (sale con 0 al fallar) y el grupo desconocido que responde JSON aunque se pida `--format text`.
- **Repo:** kimun. Superficies: `components/surface`, `components/command`, `bases/cli`, `docs/v2/06-superficies-y-cli.md`, con sus tests y fixtures.
- **Límites:** solo texto y estructura de la ayuda, presentación de `(sdk-catalog)` y `(help)`, documentación y tests. Sin comandos nuevos ni cambios de comportamiento, salvo los dos defectos.

**AMBIGUEDADES**

1. «la primera pantalla corta»: no fija un número de líneas, aunque se pide medirla antes y después. Obliga a inventar un umbral.
2. «una línea por tarea que nombra el comando o la forma de eval que la resuelve»: solo se asignan comandos a cinco formas. Tareas como «qué dice una fuente», «qué decía antes» o «exportar y consultar en lenguajes estándar» no tienen comando. Obliga a inventar el mapa tarea→comando.
3. «filtrable por categoría o palabra»: no define la sintaxis (flag o argumento) ni el formato de salida.
4. «`vocab check` falla con salida 0» y «un grupo desconocido contesta JSON aunque se pida --format text»: no dicen qué código de salida ni qué formato de error se espera.
5. «Cada ejemplo de la ayuda tiene un test que lo corre»: no dice cuántos ejemplos hay por grupo ni en qué namespace van los tests.
6. «cuántos pasos de ayuda hacen falta»: no define qué cuenta como paso.
7. «docs/v2/tests/agente-nuevo/preguntas.md» aparece en Implementation Path pero no en references. Los runs citados en Rationale no vienen en el input, así que la base no es verificable aquí.

**DRY-RUN** (hipotético, sin ejecutar)

- **Lecturas:** los dos runs, `preguntas.md`, la ayuda actual (`kimun --help`, `help <grupo>`, `<grupo> --help`, `eval '(help)'`, `eval '(sdk-catalog)'`) y los componentes indicados.
- **Cambios previstos:** reordenar la primera pantalla; ayuda por grupo; render legible y filtro del catálogo; corregir los dos defectos de salida; actualizar `docs/v2/06`.
- **Dependencias:** resolver las ambigüedades 2 y 3 antes de escribir texto.
- **Validaciones futuras:** `scripts/test_jvm.sh` sobre los namespaces listados; tests que ejecutan cada ejemplo; `bb lint`; conteo de líneas y pasos antes y después para las preguntas 1, 2, 9, 10, 14 y 15.

**FUTURO** (lo producen otros nodos o decide un humano)

- Batería de lenguajes y validación por contexto o publicación: otros nodos, excluidos del alcance.
- Lectura efectiva de los runs para confirmar la base del problema.
- Aprobación humana del cierre.

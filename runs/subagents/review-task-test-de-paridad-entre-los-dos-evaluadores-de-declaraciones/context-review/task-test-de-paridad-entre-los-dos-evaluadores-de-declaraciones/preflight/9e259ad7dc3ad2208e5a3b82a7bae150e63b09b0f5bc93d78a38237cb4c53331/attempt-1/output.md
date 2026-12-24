**REFORMULACION**

- **Propósito:** fijar el comportamiento actual de `kimun.declaration` y `kimun.session` antes de retirar uno de los dos evaluadores de declaraciones.
- **Resultado:** un archivo de test nuevo, `components/project-session/test/kimun/project_session/parity_test.cljc`, que pasa a ambos evaluadores el mismo texto. Exige igualdad donde hoy coinciden y registra lo que cada lado devuelve donde difieren.
- **Repo:** kimun, en un worktree propio. El input no da el nombre ni la ruta del worktree.
- **Límites:** no cambiar `src` ni elegir qué comportamiento queda. Validación con `bb lint`, `bb test kimun.project-session.parity-test` y `scripts/test_jvm.sh kimun.project-session.parity-test`.

**AMBIGUEDADES**

1. "Un test da el mismo texto a kimun.declaration y a kimun.session": el input no dice qué función o API de cada namespace se invoca, ni cómo se obtiene el resultado comparable. Habría que inventar la firma de entrada y salida.
2. "los casos de la tabla de diferencias del borrador": el borrador se referencia en `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`, pero su tabla no viene en el input. Sin ella no se conocen los casos ni los valores esperados.
3. "un texto que use cada forma del lenguaje": no se enumeran las formas del lenguaje. Habría que decidir cuáles cubre el texto de entrada.
4. "Entradas: las declaraciones de este repo": no se indica qué archivos o declaraciones concretos. Habría que elegirlos.
5. "exige que den lo mismo donde hoy coinciden": el input no define cómo se decide que "coinciden". Habría que definir el criterio de igualdad (valor, tipo o error).
6. "si uno de los dos lados cambia en un caso de la tabla, el test falla y nombra el caso": no se especifica el mecanismo (valores fijos, fixtures, snapshot). Habría que inventarlo.
7. "scripts/test_jvm.sh": el input no confirma que exista ni cómo se invoca.

**DRY-RUN** (hipotético, nada ejecutado)

- **Lecturas previstas:** el propio task; el borrador de análisis (tabla de diferencias); los namespaces `kimun.declaration` y `kimun.session`; la estructura de tests existente en `components/project-session`.
- **Cambios previstos:** un único archivo nuevo `parity_test.cljc`, en un worktree propio.
- **Dependencias:** el borrador con la tabla, la forma de invocar ambos evaluadores, `bb` y `scripts/test_jvm.sh`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.project-session.parity-test`; `scripts/test_jvm.sh kimun.project-session.parity-test`. Se cumple "Done When" si el test pasa en Babashka y en JVM, y falla nombrando el caso cuando cambia un lado.

**FUTURO**

- Decidir qué comportamiento de los dos evaluadores queda (fuera de alcance de este task).
- Decidir si las diferencias de la tabla son bugs a corregir o comportamiento intencional.
- Aportar o aprobar la tabla de diferencias del borrador, que es un insumo humano.
- Confirmar el nombre y la ruta del worktree.

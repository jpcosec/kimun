**REFORMULACION**
- **Propósito:** que `kimun.declaration` atribuya cada declaración a su archivo, línea y autor, y que consultar la base durante la carga sea un error.
- **Resultado:** lo que declara una función importada queda en el archivo que la llama, con la línea de la forma que la llama. Las definiciones heredan `:ns-how` y `:ns-by`. Una consulta durante la carga responde `:declare/query-at-load` con archivo y línea.
- **Repo:** kimun, rama `refactor/evaluador-unico`. Alcance: `components/declaration` (core.cljc, project_test.cljc), el test de paridad de `components/project-session` y el borrador `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`.
- **Límites:** no tocar `components/session`.

**AMBIGUEDADES**
1. «el test de paridad de components/project-session» / «parity_test.cljc»: no dice la ruta exacta. Obligaría a suponer dónde está.
2. «el borrador del análisis»: no dice qué cambiar. Obligaría a inventar el contenido de la actualización.
3. «el error :declare/query-at-load con archivo y línea»: no fija la forma del error (mapa, excepción, claves). Obligaría a inventar el contrato.
4. «seis consultas durante la carga»: no enumera cuáles. Obligaría a inventar los casos de prueba.
5. «en los dos evaluadores»: no los nombra. Obligaría a suponer cuáles son.
6. «como ya hacen las relaciones»: ese código no se entrega. Obligaría a adivinar el patrón.
7. «eval-string+», «home», «after-load»: se citan sin indicar si existen o hay que crearlos.
8. «Rama refactor/evaluador-unico»: no dice si existe ni desde qué base.
9. «kimun.source-reading» aparece en Validation pero no en Scope ni en Implementation Path. Obligaría a decidir si entra en alcance.
10. `files: []` y `pointers: []` frente a rutas nombradas en el texto. Obligaría a inferir rutas.
11. «los rituales del Board»: solo llega el TaskDoc. Obligaría a asumir que no hay rituales.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** el TaskDoc, `core.cljc` y `project_test.cljc` de declaration, el test de paridad de project-session y el borrador de análisis.
- **Cambios previstos:** en `core.cljc`, evaluar forma por forma (`sci/parse-next` + `sci/eval-form` dentro de `eval-string+`) guardando `:form-line` en el estado del archivo. `*evaluating*` lleva ese estado; `home` reenvía al archivo llamador lo que declara una función importada; `after-load` rechaza consultas; las definiciones toman `:ns-how`/`:ns-by`. Luego actualizar tests y borrador.
- **Dependencias:** existencia de `eval-string+`, `home` y `after-load`; la rama; exclusión de `components/session`.
- **Validaciones futuras:** `bb lint`; `scripts/test_jvm.sh kimun.declaration kimun.project-session kimun.source-reading`; `clojure -M:poly check`; evidencia de tests y commit.

**FUTURO**
- La tarea del evaluador único (`components/session`) consume este resultado.
- Un humano decide si se crea o se reutiliza la rama, y cierra las ambigüedades 1–11.
- Los rituales del Board, si existen, se revisan aparte.

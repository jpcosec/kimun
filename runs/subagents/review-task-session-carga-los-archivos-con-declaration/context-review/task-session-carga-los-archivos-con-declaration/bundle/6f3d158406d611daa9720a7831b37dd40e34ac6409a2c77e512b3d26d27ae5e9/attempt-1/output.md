## REFORMULACION

- **Propósito:** que la sesión deje de evaluar archivos por su cuenta y aplique los resultados que produce `kimun.declaration`.
- **Resultado:** `session` carga y aplica las ops de declaration, guarda funciones de comandos y hooks, y deja de tener evaluador propio de archivos y caché de vocabularios en disco. Pasan `applied_test.cljc` y `view_test.cljc`.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), rama `refactor/session-aplica`.
- **Límites:** dentro, `components/declaration`, `components/session` (`load-sources!`, `ensure-vocab!`, `open`, `reload!`), la opción `:eval-cache` de `components/project-session`, sus tests y el borrador de análisis. Fuera, `eval!` y la publicación/almacén.

## AMBIGUEDADES

1. **"los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra"**: el input solo trae el TaskDoc. Obliga a no evaluar rituales, pills, átomos ni archivos ausentes.
2. **"que 19 archivos inválidos dan el mismo error en los dos lados"**: no se listan los archivos. Obliga a inventar el conjunto.
3. **"cada forma del lenguaje"**: no hay lista de formas. Obliga a elegir qué cubre `applied_test.cljc`.
4. **"los archivos de este proyecto"**: no se define el corpus de comparación.
5. **"un handler consulta y declara en su propia sesión"**: el handler y la vista de `view_test.cljc` no se identifican. Obliga a inventar el escenario.
6. **"modo estricto o tolerante"**: no se dice cuál es el valor por defecto ni cuándo usar cada uno.
7. **"aunque se pasen consultas"**: no se sabe si las consultas se ignoran o si el resultado se comparte igual. Obliga a inferir el contrato de `:eval-cache`.
8. **"omite los vocabularios ya cargados"**: no se define el criterio de "ya cargado".
9. **"su caché de vocabularios en disco"**: no se dan ruta ni tratamiento de cachés existentes.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** el TaskDoc; `components/declaration`; `components/session`; `components/project-session` (`:eval-cache`); `parity_test.cljc`; el borrador `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md` (listado en references, no provisto).
- **Cambios previstos:**
  - En declaration: `read-sources`, `ops`, `:after-load` y el caché compartido.
  - En session: `load-sources!` y `ensure-vocab!` con ops, `say-results` y `keep-functions`. Se elimina el evaluador de archivos y el caché en disco.
  - Se renombra `parity_test.cljc` a `applied_test.cljc` y se añade `view_test.cljc`.
- **Dependencias:** rama `refactor/session-aplica`; `depends_on` vacío; `eval!` queda fuera.
- **Validaciones futuras:** `bb lint`, `scripts/test_jvm.sh`, `clojure -M:poly check`, los casos de Done When y la evidencia de tests y commit.

## FUTURO

- Crear o confirmar la rama `refactor/session-aplica` (ejecutor o humano).
- Fijar el conjunto de 19 archivos inválidos y las formas del lenguaje (humano o nodo que genere los fixtures).
- Producir el bundle faltante: rituales, pills, átomos y archivos nombrados (otro nodo).
- Decidir la tarea del evaluador único que cubrirá `eval!` (humano).
- Cambiar `status` de draft y completar `summary` y `tags` (humano).
- Actualizar o no el borrador de análisis (humano).

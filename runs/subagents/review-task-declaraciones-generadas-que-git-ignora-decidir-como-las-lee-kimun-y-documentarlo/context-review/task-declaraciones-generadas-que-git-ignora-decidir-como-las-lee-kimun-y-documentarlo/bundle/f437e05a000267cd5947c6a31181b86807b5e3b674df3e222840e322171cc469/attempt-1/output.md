## REFORMULACION

- **Propósito:** decidir y documentar cómo kimun lee archivos generados que git ignora. La regla es que kimun solo los lee si `kimun.include.edn` los marca en `:generated`.
- **Resultado:** `:generated` implementado en `components/include`, con `visible-files` y `generated-files`. Lectores, `file-scope` y `ensure-decl-graph!` ajustados. `doctor` con `include/ignored-declaration` e `include/generated-unused`. Tests con repos git temporales y `docs/v2/13-include.md` actualizado.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** no cambia quién escribe lo generado ni `(generated PATH RECIPE)`.
- **Tipo:** `task.code` ejecutable, no agregado. El nodo es un TaskDoc y no contiene sus hijos.

## AMBIGUEDADES

1. "sea una declaración bajo kimun/ o un archivo que lee un (reading …)". No se define la forma `(reading …)`. Para implementar el caso habría que inventar su sintaxis y cómo se resuelve su ruta.
2. "pueden contener algo de :generated" (paso 4). No se indica el criterio exacto para decidir que una ruta ignorada "puede contener" un glob. Habría que inventarlo.
3. "La entrada se quita cuando deja de hacer falta". No se dice si la retirada es automática, manual o solo avisada por doctor. Habría que inventar el mecanismo.
4. "docs/v2/13-include.md". No consta si el archivo existe ni si se crea o se amplía. Habría que suponerlo.
5. "kimun.cli.include" aparece en Validation, pero "Scope" no incluye ningún componente CLI. No se sabe si el CLI debe cambiar o solo probarse.
6. Los rituales del Board, pills y átomos ligados están anunciados en el encargo, pero el input solo trae el TaskDoc. El nodo `ritual-execution` no tiene contenido visible.

## DRY-RUN

Sin ejecutar nada. Un ejecutor futuro haría esto:

- **Lecturas:** el TaskDoc; `components/include` (config, core, interface); `components/workspace` en `workspace.cljc:35`; `project-session`, `declaration-files`, `document-editor`, `workspace-io`; `components/doctor`; `docs/v2/13-include.md`; los tests de esos namespaces.
- **Cambios previstos:** añadir `:generated` (vector de globs, vacío si falta, `:include/invalid` si la forma no es válida); implementar `visible-files` y `generated-files` con `git check-ignore`; conectar los lectores; ajustar `file-scope` y `ensure-decl-graph!`; añadir `check-include` en doctor; escribir tests y la documentación.
- **Dependencias:** `include` debe estar listo antes que `workspace` y `doctor`. Los lectores dependen de `generated-files`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.include kimun.workspace kimun.project-session kimun.declaration-files kimun.document-editor kimun.doctor`; `bb test kimun.cli.include`. Además, el closeout pide evidencia de tests y commit.

## FUTURO

- Decidir la forma de `(reading …)` y la regla de retirada de entradas, si no las fija el coordinador.
- Confirmar si `docs/v2/13-include.md` ya existe.
- Decidir si el CLI cambia o solo se prueba.
- Un nodo posterior o un humano debe revisar el contenido de los rituales del Board y de los átomos ligados.

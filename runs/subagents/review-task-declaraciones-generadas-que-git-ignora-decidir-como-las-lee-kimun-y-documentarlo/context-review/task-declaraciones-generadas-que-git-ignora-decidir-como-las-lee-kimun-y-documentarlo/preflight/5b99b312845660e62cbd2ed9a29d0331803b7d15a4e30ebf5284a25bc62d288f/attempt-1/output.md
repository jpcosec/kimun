## REFORMULACION
- **Propósito:** fijar cómo kimun lee declaraciones generadas que git ignora. Regla única: kimun lee un archivo ignorado solo si `kimun.include.edn` lo marca en `:generated`. Lo demás ignorado no se lee y doctor lo informa.
- **Resultado:** clave `:generated`; `include/visible-files` e `include/generated-files`; cambios en los listadores, `file-scope`, `ensure-decl-graph!` y `check-include`; tests con repos git temporales; `docs/v2/13-include.md`.
- **Repo:** kimun (`components/include`, `workspace`, `doctor`, sus tests y docs).
- **Límites:** no cambia quién escribe lo generado ni `(generated PATH RECIPE)`.

## AMBIGUEDADES
1. "sea una declaración bajo kimun/ o un archivo que lee un (reading …)": no define la forma de `(reading …)` ni cómo se detecta. Obligaría a inventar sintaxis y recorrido.
2. "doctor lo informa" frente a "include/ignored-declaration … por cada kimun/*.clj ignorado": el aviso general se limita a `kimun/*.clj`, y no queda claro si otros ignorados también se informan.
3. "los lugares que listan declaraciones (project-session, declaration-files, document-editor, workspace-io) y los que listan candidatos … (project-session, declaration-files, workspace-io)": dos listas solapadas sin indicar qué cambia en cada una.
4. "los mismos de :documents": la semántica de los globs de `:documents` no está en el input.
5. "ensure-decl-graph! no carga un archivo oculto": "oculto" no se define. Además, "pueden contener algo de :generated" no dice cómo decidirlo sin leer el contenido.
6. "bb test kimun.cli.include": el alcance no menciona componentes CLI; no está claro si hay que modificarlo o solo ejecutarlo.
7. "docs/v2/13-include.md": el input no dice si el archivo existe o hay que crearlo.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** `components/include` (config, core, interface); `components/workspace` (`file-scope`, `ensure-decl-graph!`); listadores; `components/doctor` (`check-include`); tests; `docs/v2/13-include.md`; estado de `git check-ignore`.
- **Cambios previstos:** parsear `:generated` (vacío si falta, otra forma → `:include/invalid`); `visible-files` filtra ignorados no marcados; `generated-files` añade ignorados marcados y no llama a git sin la clave; ajustar `file-scope` y `ensure-decl-graph!`; dos checks en doctor; tests con repos temporales; documentación.
- **Dependencias:** git disponible; semántica de globs de `:documents`; definición de `(reading …)`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.include kimun.workspace kimun.project-session kimun.declaration-files kimun.document-editor kimun.doctor`; `bb test kimun.cli.include`.

## FUTURO
- JP define la forma de `(reading …)` y el criterio de "pueden contener".
- JP o un nodo decide si `kimun.cli.include` entra en alcance.
- Un ejecutor crea o actualiza `docs/v2/13-include.md`.
- JP decide si `generated-unused` es aviso o `:expected`.

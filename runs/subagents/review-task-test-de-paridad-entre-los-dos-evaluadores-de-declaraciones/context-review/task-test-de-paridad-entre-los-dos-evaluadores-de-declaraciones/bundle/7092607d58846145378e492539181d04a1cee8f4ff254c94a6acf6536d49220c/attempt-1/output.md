## REFORMULACION

- **Propósito:** fijar qué hace hoy cada evaluador de declaraciones (`kimun.declaration` y `kimun.session`) con un test de paridad, antes de dejar uno solo.
- **Resultado:** un archivo de test nuevo, `components/project-session/test/kimun/project_session/parity_test.cljc`. Da el mismo texto a ambos lados y exige igualdad en los campos acordados donde coinciden. Donde difieren, registra lo que da cada lado. Debe pasar en Babashka y en la JVM.
- **Repo:** kimun, worktree `../kimun-wt-paridad`, rama `test/paridad-evaluadores`.
- **Límites:** no cambiar `src`; no elegir qué comportamiento queda.

## AMBIGUEDADES

1. "tomada de la sección 'Qué difiere de verdad' del borrador": el borrador `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md` solo aparece en `references`. Su contenido no llega, así que la tabla de casos habría que inventarla.
2. "un texto con cada forma del lenguaje": el TaskDoc no enumera las formas. Obligaría a inventar el corpus.
3. "lo que da cada lado (valor o :type del error)": no dice si dos errores con `:type` distinto cuentan como coincidencia o como diferencia.
4. "la :db de snapshot": no indica de dónde sale ni cómo se produce.
5. Goal: "anota lo que da cada lado donde hoy difieren". Done When: "si uno de los dos lados cambia en un caso de la tabla, el test falla". No está claro si la tabla guarda valores literales fijos o solo registra, ni si una divergencia fuera de la tabla también debe fallar.
6. Lista de coincidencia: mezcla `:doc`, `:spec` y "docstring" sin aclarar si son el mismo atributo.
7. "Rituales del Board, pills, átomos y archivos": el encargo los anuncia, pero el input no los trae. El frontmatter tiene `pills: []`, `atoms: []`, `files: []` y `depends_on: []`, y solo `current_node: ritual-execution`.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** el TaskDoc; la sección del borrador (no disponible); `kimun.project-session.core/project-sources`; las interfaces `kimun.declaration.interface/read-project` y `kimun.session.interface.session/open`.
- **Cambios previstos:** crear `parity_test.cljc` en la rama del worktree. Incluiría una entrada común `[{:file :text}]`, una tabla de casos, una comparación por la lista de campos y `clojure.test/testing` con el nombre del caso. No se tocaría `src`.
- **Dependencias:** worktree y rama disponibles; tabla del borrador; declaraciones del repo cargables.
- **Validaciones futuras:** `bb lint`; `bb test kimun.project-session.parity-test`; `scripts/test_jvm.sh kimun.project-session.parity-test`; commit, como evidencia de cierre.

## FUTURO

- Un humano decide qué comportamiento queda (fuera de alcance).
- Otro nodo o un humano extrae la tabla "Qué difiere de verdad" del borrador.
- Un humano decide si una divergencia fuera de la tabla debe fallar.
- El ejecutor crea el worktree, la rama y el commit.

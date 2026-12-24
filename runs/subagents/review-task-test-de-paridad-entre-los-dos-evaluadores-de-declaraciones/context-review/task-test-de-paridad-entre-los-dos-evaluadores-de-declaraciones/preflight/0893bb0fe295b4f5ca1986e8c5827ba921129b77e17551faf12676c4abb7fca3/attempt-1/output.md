## REFORMULACION

- **Propósito:** fijar, con un test de paridad, qué hace hoy cada uno de los dos evaluadores de declaraciones (`kimun.declaration` y `kimun.session`) sobre el mismo lenguaje, antes de dejar uno solo.
- **Resultado:** un archivo nuevo, `components/project-session/test/kimun/project_session/parity_test.cljc`. Alimenta la misma entrada `[{:file :text}]` a ambos lados, exige igualdad en los campos listados donde coinciden y registra, por caso de una tabla incluida en el test, lo que devuelve cada lado (valor o `:type` del error). `clojure.test/testing` nombra el caso.
- **Repo:** kimun, worktree `../kimun-wt-paridad`, rama `test/paridad-evaluadores`.
- **Límites:** solo tests. No cambia `src` ni decide qué comportamiento se conserva.

## AMBIGUEDADES

1. **"tomada de la sección 'Qué difiere de verdad' del borrador"**: el borrador (`docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`) no está en el input. Los casos y sus valores esperados tendrían que inventarse.
2. **"un texto con cada forma del lenguaje"**: no se enumeran las formas. Su conjunto tendría que inventarse.
3. **"la :db de snapshot"**: no se define qué es el snapshot ni cómo se obtiene la `:db` que recibe `session/open`.
4. **"Coincidir es: iguales :id, :r, :a…"**: no se dice cómo mapear la forma de salida de cada lado si difiere, ni si la comparación es con `=`, normalizada o por subconjunto.
5. **"anota lo que da cada lado donde hoy difieren" frente a "El test pasa"**: no se indica cómo afirmar una diferencia conocida sin que el test falle.
6. **"kimun.project-session.core/project-sources"**: se nombra, pero no se describe su contrato ni se confirma su existencia.

## DRY-RUN

- **Lecturas previstas:** el borrador citado, las declaraciones del repo vía `project-sources`, y los interfaces de `declaration` y `session`.
- **Cambios previstos:** crear `parity_test.cljc` en el worktree y la rama indicados. Sin tocar `src`.
- **Ejecución hipotética:** cargar la entrada común, invocar `read-project` y `session/open`, comparar los campos de proposiciones, tipos, comandos, vistas, proyecciones, hooks y relaciones, y afirmar el resultado esperado de cada caso de la tabla.
- **Dependencias:** la tabla del borrador, los dos evaluadores y `project-sources`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.project-session.parity-test`; `scripts/test_jvm.sh kimun.project-session.parity-test`; y comprobar que el test falla al cambiar un caso de la tabla. Nada de esto se ejecuta aquí.

## FUTURO

- Un ejecutor o un humano crea el worktree y la rama si no existen.
- Un humano o el nodo que produjo el borrador fija la tabla final de valores esperados.
- Un humano decide la política para aserciones de diferencias conocidas.
- Quien diseña el snapshot define cómo construir la `:db`.

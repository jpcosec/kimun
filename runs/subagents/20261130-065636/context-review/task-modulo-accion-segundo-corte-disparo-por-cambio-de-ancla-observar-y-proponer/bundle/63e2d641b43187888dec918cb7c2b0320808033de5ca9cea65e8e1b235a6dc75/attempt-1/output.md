REFORMULACION
Propósito: implementar el segundo corte del módulo Acción: disparo por cambio de ancla, efectos `:observe` y `:propose`, y `:when` con sujeto. Resultado: hooks `:anchor-changed` que corren solo vía `(react)` o `(certainty {:run-hooks true})`; `:observe` registra proposiciones `:observed` con ancla/huella; `:propose` deja `:proposed` con ops para listar, aceptar y descartar; `:when` recibe `?subject`. Repo: worktree `/home/jp/proyectos/kimun-accion2`, rama `feat/accion-2`, desde `main`. Límites: fuera disparo por cambio de estado de nodo, comandos externos, Jev y web; sin persistir propuestas pendientes; sin endpoints nuevos.

AMBIGUEDADES
1. “la op nueva (react)” no define firma, opciones ni forma de retorno; obligaría a inventar su API.
2. “cuando el valor viene de un archivo, con ancla (at ...) y la huella del contenido” no precisa cómo detectar archivo ni la forma exacta de `at`/huella; obligaría a inventar el esquema.
3. “aceptar escribe la proposicion como declarada en kimun/*.clj” no dice qué archivo elegir entre varios; obligaría a inventar el criterio de destino.
4. “deja el hecho del descarte como proposicion calculada sobre la propuesta” no fija términos `r/a/b` ni vocabulario; obligaría a inventar la representación.
5. “check_rings sin cambios de reglas salvo lo que el codigo pida dentro de lo permitido” no define “permitido”; obligaría a inventar la política.
6. Validación lista “bb test”, “bb oracle” y “bin/kimun include check” sin prefijo, mientras Implementation Path exige `flock`/`memcap`; no aclara si validación debe usar ese prefijo; obligaría a inventar la invocación.

DRY-RUN
Lecturas: TaskDoc, `hooks.md`, docs v2 citados, `hooks.cljc`, `support`, `ops.sdk`, `graph.db`, `declare-add!`, guardia y tests existentes. Cambios previstos: `on-support`, efectos observe/propose, ops proposals/accept/dismiss, entrada `?subject`, docs y pruebas. Dependencias: certeza de support, `declare-add!`, guardia antes-de-escribir, sesión viva. Validaciones futuras: las cuatro listadas, con la invocación a resolver según punto 6. No se ejecuta nada.

FUTURO
El coordinador escribe `REPORT.md`; un humano acepta o descarta propuestas; otra tarea decide persistir propuestas pendientes. No son ambigüedades del encargo.

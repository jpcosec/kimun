**REFORMULACION**
- **Propósito:** corregir o describir con verdad siete puntos donde kimun engaña o queda incompleto: `eval -o`, `check`/`validate-shapes`/`operational-value`, `certainty`, `declare about --path`, `sparql` y `propagation-plan`.
- **Resultado:** `-o FILE` escribe con eval o falla diciéndolo; una violación no sale con 0 (o la ayuda explica por qué); `certainty` distingue «nunca existió» de «dejó de sostenerse» y dice en qué publicación; el respaldo de un hecho sale completo en una respuesta (archivo, parte, líneas, texto y publicación); `sparql` dice qué perdió; la ayuda de `propagation-plan` dice que mira ediciones ya hechas. Todo con tests y docs actualizados.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), con `docs/v2/06-superficies-y-cli.md`.
- **Límites:** no cambiar qué hechos ve una regla (D9); no probar cambios sin escribirlos; no validar en publicaciones pasadas; ningún atributo de sentido o verdad; si cambiar el código de salida rompe consumidores, no se cambia y se documenta.

**AMBIGUEDADES**
1. «sale con el mismo código que doctor (3) o la ayuda dice por qué no»: no fija cuál rama aplica en cada caso; elegir obliga a decidir por el dueño.
2. «Si cambiar el código de salida … rompe consumidores (hooks, guardas, MCP, HTTP)»: no hay inventario de consumidores; comprobar la ruptura exige inventar esa lista.
3. «el respaldo de un hecho trae, en una sola respuesta»: no dice si la respuesta sale de `about --proposition`, de `certainty`, de `declare about --path` o de una superficie nueva.
4. «la primera publicación en que la proposición tiene esa fuente» y «dice en qué publicación dejó de hacerlo»: no define cómo calcular «dejó de sostenerse» ni cómo distinguir «nunca existió» si la proposición ya no existe.
5. «sparql dice qué perdió o cómo verlo»: la disyunción deja sin decidir cuál de las dos salidas se implementa.
6. «la descripción de propagation-plan dice que mira ediciones ya hechas»: el texto actual de su ayuda no está en el input; redactarla obliga a inventarla.
7. «una sola respuesta de kimun contesta la pregunta 10 entera»: el contenido de `preguntas.md` (10) y de `armar.sh` no está en el input; no se puede fijar qué debe contestar.
8. «Actualizar help_test si cambia un ejemplo»: `help_test` no está definido en el input.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `runs/agente-nuevo/2026-12-28-tercera-corrida.md` y las otras dos corridas; `preguntas.md` (10–12); `armar.sh`; código de cada comando nombrado; `docs/v2/06-superficies-y-cli.md`.
- **Reproducción previa:** sobre el ejemplo armado, anotar comando y salida de cada punto; lo no reproducido se reporta y no se toca.
- **Cambios previstos:** tests primero; `eval -o` escribe o falla; códigos de salida según decisión; `certainty` con las dos clases de ausencia y la publicación; respaldo completo reutilizando anchors y export RDF (`oa:exact`, `line=`) y `publications`, `publication-diff`, `database/touched` de graph-store, sin persistir nada; mensaje de pérdida en `sparql`; ayuda de `propagation-plan`; docs 06 y `help_test` si cambia un ejemplo.
- **Dependencias:** graph-store, anchors, export RDF.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados; `bb lint`; salida antes/después de cada punto; una respuesta de kimun que conteste la pregunta 10 entera.

**FUTURO** (lo decide otro nodo o una persona)
- JP decide D9 y si el código de salida cambia cuando hay consumidores afectados.
- Elegir la superficie del respaldo completo y el texto final de `sparql`.
- Inventariar consumidores (hooks, guardas, MCP, HTTP) antes de tocar códigos de salida.
- Proveer `preguntas.md` (10) y `armar.sh` para cerrar la validación de la pregunta 10.

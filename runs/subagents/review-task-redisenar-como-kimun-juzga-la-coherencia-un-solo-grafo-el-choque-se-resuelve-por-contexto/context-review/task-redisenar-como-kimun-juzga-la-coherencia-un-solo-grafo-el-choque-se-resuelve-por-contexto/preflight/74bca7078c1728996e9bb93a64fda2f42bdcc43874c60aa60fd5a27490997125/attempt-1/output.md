## REFORMULACION

- **Propósito:** sustituir el enfoque de `docs/v2/drafts/diseno-reglas-por-contexto.md` por un modelo donde hay un solo grafo coherente y los choques se resuelven por contexto.
- **Resultado:** un borrador nuevo en `docs/v2/drafts/` con seis partes (modelo en una página, lo que hace kimun hoy, coherencia por contexto, multicontexto, conflictos, comandos, orden de cortes), más salidas de medición en `runs/research/2026-12-28-crab-datomic/coherencia-por-contexto/` y una nota al inicio del borrador anterior.
- **Repo:** `kimun`, solo documentación.
- **Límites:** no tocar código del producto, no cerrar decisiones de JP y no fijar ninguna lectura de la capa G (J1 abierta).

## AMBIGUEDADES

1. «JP (2026-12-29, … «Corrección de JP sobre el contexto»)». La fecha es posterior a hoy (2026-12-28) y no se puede verificar que la corrección exista ni qué dice. Obligaría a inventar su contenido, del que depende el modelo «en mis palabras».
2. «(QA dice SAML, Producción dice OAuth; en la segunda publicación QA dice los dos)». El input no describe la primera ni la tercera publicación, pero el encargo afirma que «la tercera publicación es coherente». Obligaría a inventar el contenido de las tres.
3. «la capa G (sentido y verdad: J1 sigue abierta, y el borrador no fija ninguna de sus dos lecturas)». Las dos lecturas no aparecen en el input. Obligaría a inventarlas para no fijarlas.
4. «Un borrador nuevo en docs/v2/drafts/» y «una nota … por cuál borrador». No se da el nombre del archivo nuevo, así que la nota no puede referenciarlo.
5. «Validation: bb lint». No se dice qué comprueba `bb lint` sobre Markdown, ni qué hace observable el «Done When» (por ejemplo, qué secciones bastan). Obligaría a elegir el criterio de éxito.
6. «sus scripts en runs/research/2026-12-28-crab-datomic/reglas-por-contexto/, que se pueden reusar». No consta que existan ni que funcionen.

## DRY-RUN

- **Lecturas**, en el orden del Implementation Path: la sección de corrección del README del plan, `conversacion-chatgpt.md`, `00-nucleo.md`, `14-juego-del-lenguaje.md`, `capa-g-dudas.md`, `diseno-reglas-por-contexto.md` con sus scripts, y `docs/v2/tests/agente-nuevo/`.
- **Cambios previstos:** (a) scripts de medición y salidas en `coherencia-por-contexto/`; (b) borrador nuevo en `docs/v2/drafts/` que abra con «El modelo, en mis palabras»; (c) nota al inicio de `diseno-reglas-por-contexto.md`.
- **Dependencias:** los archivos de lectura deben existir; el borrador consume las salidas de medición.
- **Validaciones futuras:** `bb lint`; que cada afirmación sobre kimun cite una medida o archivo:línea; que el ejemplo aparezca en sus tres publicaciones; que la nota enlace al nombre definitivo del borrador.

Nada se ha ejecutado.

## FUTURO

- Elegir la representación de hechos con varios contextos y su costo en ids (decisión de JP).
- Elegir entre corregir y retractar con historia como resolución de conflictos (decisión de JP).
- Fijar el orden de cortes de código (decisión de JP o nodo posterior).
- Cerrar las lecturas de J1 en la capa G (decisión de JP).
- Confirmar la corrección de JP y su fecha (humano).

## REFORMULACION
- **Propósito:** diseñar y medir cómo un grafo RDF u OWL RL queda escrito en kimun y vuelve igual, sin tocar el producto.
- **Resultado:** borrador en `docs/v2/drafts/` con, para cada uno de los tres defectos, reproducción, causa (archivo y línea), medidas de opciones, tests e ids afectados, recomendación, decisiones de JP y orden de cortes. Scripts y salidas en `runs/research/2026-12-28-crab-datomic/rdf-ida-y-vuelta/`.
- **Repo:** `/home/jp/proyectos/kimun`.
- **Límites:** sin cambios en código de producto, batería o casos. No decide la identidad de términos entre contextos ni la jerarquía de contextos. Nivel 3 fuera.

## AMBIGUEDADES
1. "antes de tocar código hay que saber qué opciones hay" (Rationale). No enumera las opciones; obligaría a inventar el conjunto a medir.
2. "recomienda una y separa lo que es decisión de JP" (Goal). No define el criterio de recomendación ni si puede recomendar sobre identidad o jerarquía, que Scope reserva a JP.
3. "en los vocabularios que kimun ya trae" (Goal). No lista cuáles; obligaría a elegir el conjunto de medición.
4. "qué tests de la suite cambiarían de resultado" (Implementation Path). No indica qué suite ni cómo evaluarla sin tocar código.
5. "- bb lint" (Validation). Es la única validación y no cubre las medidas; obligaría a inventar el criterio de "Done When".
6. "14-juego-del-lenguaje.md" (Implementation Path). No está en `references`; obligaría a inferir su ruta.

## DRY-RUN (hipotético, nada ejecutado)
- **Lecturas:** `bateria-lenguajes-formales.md` §4.1 y §8; casos en `resources/kimun/battery/rdf` y `owlrl`; comprobaciones en `components/language-battery`; compilador en `components/vocabulary`; export en `components/rdf` y `export-rdf`; `00-nucleo.md`; `medir.clj` como patrón.
- **Reproducción:** correría `kimun languages` y registraría los tres defectos con archivo y línea.
- **Cambios previstos:** scripts que llaman a las mismas funciones con cada variante; salidas versionadas en `runs/...`; borrador en `docs/v2/drafts/`. Ningún cambio en código de producto.
- **Medidas:** proposiciones y términos que cambian de id por vocabulario; tests que cambian por variante.
- **Dependencias:** acceso a `kimun languages` y a las funciones del compilador; decisiones de JP pendientes.
- **Validaciones futuras:** `bb lint`; que cada opción tenga resultado para RDF y OWL RL de la batería.

## FUTURO
- Un nodo posterior ejecuta los cortes de código, una vez decididos.
- JP decide la identidad de términos entre contextos (p. ej. `vocab.g1/ana` frente a `vocab.g2/ana`), la jerarquía de contextos y la opción de ida y vuelta a adoptar.

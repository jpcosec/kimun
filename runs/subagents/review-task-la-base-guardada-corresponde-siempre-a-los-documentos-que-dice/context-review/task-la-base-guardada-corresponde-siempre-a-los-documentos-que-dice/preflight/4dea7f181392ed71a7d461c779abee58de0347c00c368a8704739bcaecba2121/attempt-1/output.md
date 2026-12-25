## REFORMULACION
- **Propósito:** que la base guardada de kimun coincida siempre con los documentos en disco, incluso tras editar con el servicio abierto, apagarlo, revertir y reabrir.
- **Resultado:** toda transacción que cambie proposiciones leídas de archivos escribe en la misma transacción la marca de los archivos leídos. Un cierre abrupto deja una base cuya marca es correcta. Se añade un test que hoy falla y se mide el costo por edición.
- **Repo:** kimun (`docs/v2/06-superficies-y-cli.md` como referencia).
- **Límites:** dentro, la sincronización en caliente, la marca, la lista de problemas guardada, el cierre abrupto y sus tests. Fuera, el formato de la base salvo la marca, y las sesiones en memoria.

## AMBIGUEDADES
1. "la sincronización guarda las proposiciones en la base sin avanzar la marca". No se define qué es la marca (hash, marca temporal, versión, Merkle). Sin eso no se puede implementar ni verificar el paso 2.
2. "Medir el costo por edición". No se dice qué métrica, con qué herramienta ni con qué umbral. Obligaría a inventar un criterio de aceptación.
3. "Lo mismo para crear, borrar, declare add y remove, y guardar desde la web". No se describe qué hace "declare add/remove" ni dónde vive. Obligaría a inferir el alcance de cada operación.
4. "respuestas distintas de las de una base construida desde cero". No se define qué consultas cuentan ni qué significa "distinta". Obligaría a inventar el oráculo de equivalencia.
5. "revertir la edición" y "cambiar de rama". No se dice cómo se revierte ni cómo se simula el cambio de rama. Solo "cambiar de rama" aparece en Done When, no en el plan.
6. "scripts/test_jvm.sh", "bb lint", "bb arch". No se indica cuál es el runtime objetivo ni si ambos conjuntos son obligatorios.

## DRY-RUN
*Hipotético, sin ejecutar.* Un ejecutor futuro:
- **Lecturas:** `docs/v2/06-superficies-y-cli.md`; después, los módulos de sincronización y persistencia que localice a partir de ese documento (el input no los nombra).
- **Cambios previstos:** escribir primero el test que falla (editar, consultar, apagar, revertir, abrir); añadir la marca a las transacciones de escritura de proposiciones; repetir para crear, borrar, add/remove y guardado web; ajustar el cierre abrupto; añadir la medición de costo.
- **Dependencias:** `depends_on` está vacío. Depende de la definición de la marca (ambigüedad 1).
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, más el test de secuencia de Done When.

## FUTURO
- Un humano debe decidir la definición de la marca y el oráculo de equivalencia.
- Un humano debe fijar la métrica de costo y el runtime objetivo.
- Un ejecutor debe escribir el test que falla antes de cambiar código.

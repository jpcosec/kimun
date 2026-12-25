**REFORMULACION**
- **Propósito:** que ninguna escritura sobre un archivo existente pise contenido sin comprobarlo, que toda escritura pueda deshacerse aunque el proceso muera, y que kimun detecte todo cambio de contenido.
- **Resultado:** `/api/author/save` exige `expected_hash` en archivos existentes; la intención de escribir se registra antes de tocar el archivo y se completa o descarta al reabrir; la firma de archivo distingue cambios que conservan fecha y tamaño; `health` informa documentos ilegibles.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), con referencia a `docs/v2/06-superficies-y-cli.md`.
- **Límites:** dentro, guardado web, journal, vigilancia de archivos de workspace, health, sus tests y docs/v2/06. Fuera, la UI y el formato de actividades salvo lo necesario para recuperar una a medias.

**AMBIGUEDADES**
1. "exige expected_hash y un hash viejo es conflicto": no se indica algoritmo de hash ni formato, ni qué código HTTP devuelve el conflicto. Habría que inventarlo.
2. "la siguiente apertura completa o descarta el registro según lo que haya en disco": no se define el criterio (¿hash del resultado esperado?, ¿existencia del archivo?). Habría que inventarlo.
3. "La firma de un archivo distingue un cambio que conserva fecha y tamaño": no se dice qué compone la firma (contenido, inode, ctime). Habría que inventarlo.
4. "deshacer ... un cambio que history revert deshace": `history revert` no está definido en el input ni en la referencia. Habría que inventar su contrato.
5. "Matar el servicio en cualquier punto": no se enumeran los puntos de corte ni cómo simularlos en tests. Habría que inventar la lista.
6. "Un test que falle hoy por cada caso": los casos no están enumerados.
7. "health dice cuántos documentos no se pudieron leer": no se especifica el formato de salida ni si el dato es un contador o una lista.
8. "salvo lo necesario para recuperar una a medias": no se indica qué cambio de formato es necesario. Habría que inventarlo.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `docs/v2/06-superficies-y-cli.md`; el handler de `/api/author/save`; el módulo de journal; la vigilancia de workspace; el código de health y de firma de archivos; los tests existentes de esas áreas.
- **Cambios previstos:** (a) tests que fallen por cada caso; (b) `expected_hash` obligatorio en escrituras sobre archivo existente, con conflicto ante hash viejo; (c) registro de intención antes de escribir y reconciliación en la apertura; (d) firma que distinga cambios con fecha y tamaño iguales; (e) contador de documentos ilegibles en health; (f) actualización de docs/v2/06.
- **Dependencias:** depende de la definición de `history revert` y de los criterios de reconciliación (ambigüedades 2 y 4).
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`; además, pruebas de interrupción y de `touch -r` según "Done When".

**FUTURO**
- Un humano decide el algoritmo y formato de `expected_hash` y la política de reconciliación.
- Un humano decide si `history revert` existe o se crea en esta tarea.
- Un nodo ejecutor implementa los cambios una vez resueltas las ambigüedades.

## REFORMULACION

- **Propósito:** que quien llega a kimun sepa cómo empezar en un proyecto existente y qué leyó la herramienta. Surge de la prueba de uso del 2026-12-25.
- **Resultado:** cada comando muestra su propia ayuda; un comando desconocido indica cómo empezar; el README tiene un camino para proyecto existente comprobado; `declare read` informa documentos leídos y fallidos; `add` y `remove` firman igual; ningún doc vigente nombra un brick o archivo inexistente.
- **Repo:** kimun (`docs/v2/06-superficies-y-cli.md` como referencia).
- **Límites:** no quitar datos de respuestas que otros consumen, no crear comandos que escriban archivos, no cambiar el formato de salida por defecto.

## AMBIGUEDADES

1. "desde la misma tabla que ya describe los comandos": no se indica qué tabla ni dónde está. Obligaría a localizarla por inferencia.
2. "Un comando desconocido como init dice cómo se empieza": no se define el texto ni los pasos que debe mostrar.
3. "el camino del README… comprobado corriéndolo": no se dice qué proyecto existente usar ni qué pasos son "el camino".
4. "suma cuántos documentos leyó y cuántos fallaron": no se sabe si el conteo va en la salida por defecto. Esto choca con "no cambiar el formato de salida por defecto".
5. "el actor por defecto" y "Una sola función decide el actor": no se especifica qué nombre debe usarse ni cuál es el nombre canónico.
6. "add y remove firman igual": no se define qué significa "firmar" ni con qué valor deben quedar.
7. "docs vigentes" frente a "docs/v2 vigentes": el Scope habla de docs vigentes en general, el Implementation Path solo de docs/v2, y no hay criterio para decidir qué es vigente.
8. "en pocas líneas": no hay límite de extensión para el README.

## DRY-RUN

- **Lecturas previstas:** el código de ayuda de la CLI y la tabla de comandos; la implementación de `init`, `add`, `remove` y `declare read`; el punto donde se fija el actor por defecto; el README; `docs/v2/06-superficies-y-cli.md` y demás docs v2; el árbol real de bricks y archivos para contrastar menciones.
- **Cambios previstos:** renderizar ayuda por grupo y subcomando desde la tabla existente; mensaje de error con guía para comandos desconocidos; sección de README para proyecto existente; contadores en el resumen de `declare read`; una función centralizada para el actor; correcciones de menciones muertas en docs.
- **Dependencias:** la tabla de comandos debe existir como fuente única; el camino del README depende de que la CLI funcione en un proyecto con declaraciones.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`. Estas no cubren directamente la ayuda, el camino del README ni la firma de actor. Harían falta pruebas específicas para esos tres puntos.

## FUTURO

- Un humano debe decidir el nombre canónico del actor por defecto.
- Un humano debe decidir si el conteo de `declare read` aparece en la salida por defecto.
- Un humano debe fijar el criterio de "vigente" para los docs.
- Un humano debe aprobar el contenido final del README.
- Un nodo ejecutor deberá escribir las pruebas de ayuda y de actor que faltan en Validation.

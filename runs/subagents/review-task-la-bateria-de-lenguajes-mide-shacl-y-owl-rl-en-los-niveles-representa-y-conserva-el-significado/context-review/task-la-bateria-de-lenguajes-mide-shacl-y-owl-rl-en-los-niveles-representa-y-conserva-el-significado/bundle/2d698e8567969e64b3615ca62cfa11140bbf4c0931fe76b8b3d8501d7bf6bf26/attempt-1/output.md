## REFORMULACION

- **Propósito:** que `kimun languages` ejecute de verdad las filas SHACL y OWL RL en niveles 1 y 2, usando un caso mínimo. El nivel 3 queda fuera.
- **Resultado:** cuatro filas con `passed` o `failed` y su detalle, el resumen baja de 24 a 20 `untested` y cada nivel nuevo tiene un control negativo.
- **Repo:** `/home/jp/proyectos/kimun`. Superficies: `resources/kimun/battery/`, `components/language-battery` y, si cambian sus números, `docs/v2/06-superficies-y-cli.md`.
- **Límites:** no implementar el nivel 3 ni compilar a consultas del motor, no corregir lo que la batería encuentre, no tocar los otros formalismos ni los casos RDF, SKOS o SPARQL.

## AMBIGUEDADES

1. "el caso mínimo que el borrador docs/v2/drafts/bateria-lenguajes-formales.md define en §4.4 y §4.5": el contenido de esos apartados no está en el input. Obligaría a inventar las formas y los axiomas del caso.
2. "mismo reporte de validación de pyshacl sobre lo que vuelve": no se define si "mismo" compara el flag `conforms`, los mensajes o el grafo completo del reporte. Obligaría a elegir el criterio.
3. "con el control de mundo abierto del borrador": el control no está descrito. Obligaría a inventarlo.
4. "una vuelta que pierde una restricción de una forma (SHACL) o un axioma (OWL)": no se indica cuál restricción ni cuál axioma. Obligaría a elegirlos.
5. "si cambian los números que citan": no hay forma de verificar si cambian sin leer `docs/v2/06-superficies-y-cli.md`, que no está en el input.
6. "DELEGATED, con su razón": el estado y su razón no están definidos en el input. Obligaría a inventar la razón.
7. "con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra": solo llega el TaskDoc. Los rituales (`ritual-execution`), las pills, los átomos y los archivos no están. Obligaría a inventar su contenido.

## DRY-RUN

Hipotético, sin ejecutar nada:

- **Lecturas:** borrador §2, §4.4, §4.5 y §8; casos RDF y SKOS de `components/language-battery` y `resources/kimun/battery/` como patrón.
- **Cambios previstos:** tests primero, con un control negativo por nivel; casos SHACL y OWL RL en `resources/kimun/battery/`; comprobaciones en `language-battery`; ajuste de `docs/v2/06` solo si cambian números.
- **Dependencias:** `vocab.sh` y `vocab.owl` ya compilados; oráculos pyshacl, owlrl y rdflib.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados en Validation; `bb lint`; comprobar que el resumen queda en 20 `untested` y que los controles negativos fallan cuando deben.

## FUTURO

- Un ejecutor futuro produce las filas, sus detalles y el informe de diferencias.
- Un humano decide si los `failed` se corrigen en otro nodo, ya que quedan fuera de alcance aquí.
- Un humano decide el estado y la razón del nivel 3 de ambos formalismos.
- Un humano o el ritual de cierre actualiza `status` e `history` del TaskDoc.

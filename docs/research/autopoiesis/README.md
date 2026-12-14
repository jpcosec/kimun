# Autopoiesis: fuentes para revisar identidad, membrana y estados

Recopilación local del 2026-10-10, solicitada por el dueño. Material de investigación;
no modifica el núcleo ni sustituye las decisiones de `docs/v2/`. La revisión general
del spec queda por hacer: esta carpeta prepara sus fuentes y preguntas.

## Fuentes y orden de lectura

1. **Varela, Maturana y Uribe (1974). _Autopoiesis: The Organization of Living Systems,
   Its Characterization and a Model_.** BioSystems 5, 187–196.
   [PDF local](sources/varela-maturana-uribe-1974.pdf) ·
   [texto extraído](sources/varela-maturana-uribe-1974.txt) ·
   [DOI](https://doi.org/10.1016/0303-2647(74)90031-8).
   Leer §2 (organización y clase de sistemas), §3–§4 (unidad y conservación),
   §6–§7 (modelo, frontera y dinámica), §9 (criterios de reconocimiento).

2. **Humberto R. Maturana. _The Organization of the Living: A Theory of the Living
   Organization_.** Trabajo publicado en 1975; la copia descargada es la reedición
   de 1999, International Journal of Human-Computer Studies 51, 149–168.
   [PDF local](sources/maturana-1975-reprint-1999.pdf) ·
   [texto extraído](sources/maturana-1975-reprint-1999.txt) ·
   [DOI de la reedición](https://doi.org/10.1006/ijhc.1974.0304).
   Empezar por las definiciones de unidad, organización y estructura, pp. 150–152
   de esta edición. No confundir año de recepción, primera publicación y reedición.

3. **Francisco J. Varela. _Autopoiesis y una Biología de la Intencionalidad_.**
   Traducción de Xabier Barandiaran, versión 0.8, 13 de junio de 2003.
   [PDF local](sources/varela-intencionalidad-traduccion-2003.pdf) ·
   [texto extraído](sources/varela-intencionalidad-traduccion-2003.txt) ·
   [procedencia](https://www.sindominio.net/~xabier/textos/traduccion/varela.pdf).
   Leer §2.1 y §2.2: constitución de la unidad, identidad y entorno, demarcación
   topológica. La traducción incluye dudas y notas del traductor; no es una edición
   definitiva. Su referencia remite al taller de 1992 y las actas de 1994.

4. **Wikipedia, _Autopoiesis_ (español).** Punto de entrada indicado por el dueño;
   fuente secundaria que orienta hacia las anteriores.
   [Captura HTML local](sources/wikipedia-autopoiesis-es.html) ·
   [artículo](https://es.wikipedia.org/wiki/Autopoiesis).
   Leer «Definición» y «Maturana y Varela». El HTML conserva el texto de la respuesta
   descargada; no empaqueta imágenes, estilos ni otros recursos externos.

## Qué revisar en kimun

| Distinción | Pregunta para la revisión | Documentos a contrastar |
|---|---|---|
| Unidad / estado / contenido | ¿Cada referencia declara cuál de los tres identifica? | `docs/v2/02-sustrato-computacional.md`, D0 |
| Organización / estructura | ¿Qué constituye la cosa y qué puede variar conservándola? | `docs/v2/00-nucleo.md`, `01-orden-filosofico.md` |
| Membrana / ubicación | ¿La delimitación de la unidad se confunde con una ruta o posición? | `docs/v2/14-juego-del-lenguaje.md` §21 |
| Clase / individuo | ¿Compartir organización se confunde con ser la misma unidad? | `docs/v2/14-juego-del-lenguaje.md` §18 |
| Estado / evidencia vigente | ¿Qué comprueban las huellas y qué requiere reconciliación? | `docs/v2/14-juego-del-lenguaje.md` §19–§20 |
| Anclaje textual / evaluación | ¿Se conserva el soporte documental o el de una ejecución y sus dependencias? | `docs/v2/drafts/capa-g-dudas.md`, D-G |

Las aplicaciones a kimun son preguntas de diseño nuestras: estos artículos no especifican
IDs, hashes, árboles Merkle ni un modelo de persistencia. Adoptar sus distinciones tampoco
establece por sí mismo que un documento sea un sistema autopoiético.

## Contexto aportado por el dueño el 2026-10-10

Paráfrasis de la conversación, separada de las fuentes bibliográficas:

- A nivel de contenido, igualdad byte a byte. En otro nivel, cosas cuya identidad declara
  su membrana y que tienen estados. Un nodo o subtree debe poder referir a la cosa y su
  membrana; otro, a sus estados.
- Kimun debe explicar el soporte de lo que dice y comprobar si ese soporte sigue vigente.
  El dueño no pide un evaluador general de verdad filosófica.
- El soporte puede ser un fragmento documental o una ejecución de programa o rutina.

Esto precisa la discusión de D0 y D-G respecto de la lista del 2026-10-09. No equivale
a aprobar una representación técnica; hay que contrastarlo con el spec antes de actualizar
sus decisiones. En particular, no reintroducir `TRUE/FALSE/UNKNOWN` como obligación general
sin considerar esta aclaración.

## Procedencia y verificación

[manifest.json](manifest.json) registra URL solicitada y final, fecha UTC de descarga,
tamaño y SHA-256 de las fuentes. También conserva el intento fallido de obtener Maturana
desde Reflexus; la copia disponible procede del enlace alternativo registrado.

Los `.txt` son derivados obtenidos con `pdftotext -layout`, para búsquedas, y pueden contener
errores de OCR y orden de columnas. Para citas y páginas prevalece el PDF. Los originales
conservan sus avisos y derechos; no se les aplica la licencia MIT del código de kimun.
La traducción de Varela incluye sus propias condiciones y notas editoriales en la primera
página numerada.

[validation.txt](validation.txt) contiene el control de integridad de las descargas y páginas
de los tres PDF. No se ejecutaron tests de producto: esta tarea solo incorpora fuentes y
una guía de lectura. Sin commit.

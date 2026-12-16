REFORMULACION

Propósito: rediseñar el evaluador anclado sobre las piezas actuales, porque los subcomandos existentes devuelven `eval/not-available`.
Resultado: un borrador de diseño en `docs/v2/drafts/diseno-evaluador-anclado.md`, con qué evalúa, su contrato, su relación con anchors, operational-value, actividades y SCXML, y qué subcomandos quedan o se retiran.
Repo: el repositorio que contiene `desk/tasks/task-redisenar-el-evaluador-anclado-sobre-lo-que-existe-hoy.md`; el input no le da un nombre propio.
Límites: solo diseño, sin código; la implementación queda fuera y requiere aprobación previa del dueño.

AMBIGUEDADES

1. Cita: «docs/v2/14». Obligaría a inventar el nombre completo y la extensión del documento a leer.
2. Cita: «el código de anchoring/declare anchors, ops operational-value, activity y scxml». Obligaría a inventar rutas concretas y alcance de esa lectura, porque el input no las fija.
3. Cita: «qué subcomandos quedan y cuáles se retiran». Obligaría a inventar el criterio para conservar o retirar cada subcomando.
4. Cita: «preguntas abiertas marcadas». Obligaría a inventar el formato o convención de marcado.
5. Cita: «el dueño lo revisó» frente a la validación «test -f docs/v2/drafts/diseno-evaluador-anclado.md». Obligaría a inventar qué evidencia registra esa revisión.

DRY-RUN

Es un nodo único de diseño, no un agregado no ejecutable.

Lecturas futuras hipotéticas: `docs/archive/v2/09-evaluador-anclado.md`, el documento citado como `docs/v2/14` y el código de anchoring/declare anchors, operational-value, activity y SCXML.
Cambios previstos: crear solo `docs/v2/drafts/diseno-evaluador-anclado.md` con contrato, mapa a piezas existentes, subcomandos que quedan/se retiran y preguntas abiertas marcadas; sin tocar código.
Dependencias: el contrato propuesto depende de lo que hoy ofrecen declare anchors, operational-value (SHACL), el registro de actividades (K1) y las máquinas SCXML.
Validaciones futuras, sin ejecutar: comprobar la existencia del archivo con el `test -f` indicado y revisar que contiene contrato, mapa, decisión de subcomandos y preguntas abiertas.

FUTURO

El dueño revisa el borrador, lo aprueba o pide cambios y resuelve las preguntas abiertas. Un nodo posterior, fuera de este encargo, implementaría el diseño si se aprueba.

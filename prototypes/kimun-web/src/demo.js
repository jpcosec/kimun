export const types = {
  guia: { label: 'Guía', icon: 'book-open' },
  concepto: { label: 'Concepto', icon: 'box' },
  decision: { label: 'Decisión', icon: 'git-commit-horizontal' },
  codigo: { label: 'Código', icon: 'code' },
}

export const groups = [
  { id: 'inicio', label: 'Inicio' },
  { id: 'conceptos', label: 'Conceptos' },
  { id: 'codigo', label: 'Código' },
  { id: 'decisiones', label: 'Decisiones' },
]

export const demoNodes = [
  {
    id: 'mapa', title: 'Mapa de Kimun', path: 'mapa.md', group: 'inicio', type: 'guia', x: 306, y: 245,
    initial: '# Mapa de Kimun\n\nKimun reúne documentos y relaciones en un mismo espacio. Explora el grafo para ver cómo se conectan las ideas del proyecto.\n\n## Piezas del espacio\n\n- [Grafo de conocimiento](conceptos/grafo.md) · organiza las relaciones entre documentos.\n- [Documentos](conceptos/documentos.md) · conserva el contenido en Markdown.\n\n## Prueba el flujo\n\nUsa el botón de enlace en la barra del editor para vincular otro documento. La conexión aparece en el grafo mientras editas.\n\n> Cada vez que guardas una versión, puedes volver a ella desde el historial.\n',
    previous: '# Mapa de Kimun\n\nGuía de entrada para recorrer el espacio de demostración.\n\n- [Grafo de conocimiento](conceptos/grafo.md)\n- [Documentos](conceptos/documentos.md)\n',
  },
  {
    id: 'grafo', title: 'Grafo de conocimiento', path: 'conceptos/grafo.md', group: 'conceptos', type: 'concepto', x: 306, y: 85,
    initial: '# Grafo de conocimiento\n\nUn grafo permite explorar el conocimiento por sus relaciones. En Kimun, una proposición se expresa como `(R A B)` dentro de un contexto.\n\n## Una proyección navegable\n\nEn esta demo, un enlace en Markdown aparece como una arista dirigida entre dos documentos. La lista de conexiones muestra su origen y destino.\n\n- [Declaraciones](declaraciones.md) · expresa proposiciones explícitas.\n- [Mapa de Kimun](../mapa.md) · punto de entrada al espacio.\n',
  },
  {
    id: 'documentos', title: 'Documentos', path: 'conceptos/documentos.md', group: 'conceptos', type: 'concepto', x: 115, y: 158,
    initial: '# Documentos\n\nUn documento agrupa bloques de texto bajo una ruta estable. Su título se toma del primer encabezado de nivel 1.\n\n## Contenido y referencias\n\nPuedes usar títulos, listas, citas y enlaces. Usa [Markdown](markdown.md) para revisar la representación de origen o abre [Anclas](anclas.md) para ver cómo Kimun ubica evidencia.\n',
  },
  {
    id: 'versiones', title: 'Versiones', path: 'decisiones/versiones.md', group: 'decisiones', type: 'decision', x: 499, y: 155,
    initial: '# Versiones\n\nUna versión guarda el contenido del documento y apunta a la versión que la precede. El historial de esta demo vive en este navegador.\n\n## Restauración\n\nCargar una versión anterior la copia al borrador. Si guardas ese borrador, se agrega una nueva versión al historial.\n\nConsulta [Documentos](../conceptos/documentos.md) y el [Flujo de trabajo](flujo.md).\n',
  },
  {
    id: 'declaraciones', title: 'Declaraciones', path: 'conceptos/declaraciones.md', group: 'conceptos', type: 'concepto', x: 113, y: 323,
    initial: '# Declaraciones\n\nLas declaraciones de Kimun expresan proposiciones en el contexto de un namespace. Al referirse a un documento o fragmento, pueden vincular una afirmación con su fuente.\n\n## Ejemplo\n\n```clojure\n(decides decision-cache Cache)\n```\n\nMira [Anclas](anclas.md) para ver cómo se identifica el fragmento de evidencia.\n',
  },
  {
    id: 'markdown', title: 'Markdown', path: 'conceptos/markdown.md', group: 'conceptos', type: 'concepto', x: 497, y: 322,
    initial: '# Markdown\n\nLas pestañas Documento y Markdown editan el mismo borrador. El editor visual admite el subconjunto de CommonMark que usa la demo.\n\n## Enlaces internos\n\nUn enlace relativo apunta a la ruta de otro documento. Por ejemplo, `[Anclas](anclas.md)` se convierte en una conexión cuando se usa como enlace en el cuerpo.\n\n- [Versiones](../decisiones/versiones.md) · revisa una edición anterior.\n',
  },
  {
    id: 'anclas', title: 'Anclas', path: 'conceptos/anclas.md', group: 'conceptos', type: 'concepto', x: 209, y: 431,
    initial: '# Anclas\n\nUn ancla refiere a un fragmento dentro de una fuente, por ejemplo una sección identificada por sus encabezados. La CLI de Kimun resuelve esas referencias cuando cambia el texto de origen.\n\n## Recorrido\n\nLee [Declaraciones](declaraciones.md) para ver el contexto de las proposiciones.\n',
  },
  {
    id: 'flujo', title: 'Flujo de trabajo', path: 'decisiones/flujo.md', group: 'decisiones', type: 'decision', x: 421, y: 431,
    initial: '# Flujo de trabajo\n\n1. Selecciona un nodo del grafo.\n2. Edita su título, su contenido o sus enlaces.\n3. Revisa el grafo y la pestaña Markdown.\n4. Guarda una versión y revísala en Historial.\n\nPuedes empezar por el [Mapa de Kimun](../mapa.md).\n',
  },
  {
    id: 'codigo', title: 'Código de Kimun', path: 'src/kimun/demo.clj', group: 'codigo', type: 'codigo', x: 306, y: 162,
    initial: '(ns kimun.demo\n  "Corte de demostración para la vista de código."\n  (:require [clojure.string :as str]))\n\n(def tipos\n  {:guia "Guía"\n   :concepto "Concepto"\n   :decision "Decisión"\n   :codigo "Código"})\n\n(defn ruta-segura?\n  "Acepta rutas relativas que no escapan del proyecto."\n  [ruta]\n  (and (string? ruta)\n       (not (str/starts-with? ruta "/"))\n       (not (str/includes? ruta ".."))))\n\n(defn describir\n  [{:keys [titulo tipo ruta]}]\n  (let [etiqueta (get tipos tipo tipo)]\n    (str titulo " · " etiqueta " · " ruta)))\n\n(comment\n  (describir {:titulo "Mapa de Kimun"\n              :tipo :guia\n              :ruta "mapa.md"}))',
  },
]

import { defaultMarkdownParser } from 'prosemirror-markdown'
import { demoNodes } from './demo.js'

const rule = (id, node, label, path, block, occurrence) => ({ id, node, label, path, block, occurrence })

export const anchoringRules = [
  rule('mapa-intro', 'mapa', 'Introducción', ['Mapa de Kimun'], 'paragraph'),
  rule('mapa-piezas', 'mapa', 'Piezas del espacio', ['Mapa de Kimun', 'Piezas del espacio'], 'bullet_list'),
  rule('mapa-recorrido', 'mapa', 'Prueba el flujo', ['Mapa de Kimun', 'Prueba el flujo'], 'paragraph'),
  rule('grafo-proyeccion', 'grafo', 'Una proyección navegable', ['Grafo de conocimiento', 'Una proyección navegable'], 'paragraph'),
  rule('documentos-referencias', 'documentos', 'Contenido y referencias', ['Documentos', 'Contenido y referencias'], 'paragraph'),
  rule('versiones-restauracion', 'versiones', 'Restauración', ['Versiones', 'Restauración'], 'paragraph', 1),
  rule('declaraciones-ejemplo', 'declaraciones', 'Ejemplo de declaración', ['Declaraciones', 'Ejemplo'], 'code_block'),
  rule('markdown-enlaces', 'markdown', 'Enlaces internos', ['Markdown', 'Enlaces internos'], 'paragraph'),
  rule('anclas-recorrido', 'anclas', 'Recorrido', ['Anclas', 'Recorrido'], 'paragraph'),
  rule('flujo-pasos', 'flujo', 'Pasos del flujo', ['Flujo de trabajo'], 'ordered_list'),
]

export const compositions = [
  {
    id: 'mapa-tecnico',
    title: 'Mapa técnico',
    context: 'arquitectura',
    blocks: [
      { title: 'Punto de partida', anchor: 'mapa-piezas' },
      { title: 'Cómo se proyecta el grafo', anchor: 'grafo-proyeccion' },
      { title: 'Contenido y referencias', anchor: 'documentos-referencias' },
      { title: 'Ejemplo de declaración', anchor: 'declaraciones-ejemplo' },
    ],
  },
  {
    id: 'guia-de-trabajo',
    title: 'Guía de trabajo',
    context: 'operacion',
    blocks: [
      { title: 'Primer recorrido', anchor: 'mapa-recorrido' },
      { title: 'Pasos para editar', anchor: 'flujo-pasos' },
      { title: 'Cómo restaurar una versión', anchor: 'versiones-restauracion' },
    ],
  },
  {
    id: 'referencia-de-enlaces',
    title: 'Referencia de enlaces',
    context: 'arquitectura',
    blocks: [
      { title: 'Sintaxis de enlaces internos', anchor: 'markdown-enlaces' },
      { title: 'Del ancla a su contexto', anchor: 'anclas-recorrido' },
    ],
  },
]

export const contexts = { arquitectura: 'Arquitectura', operacion: 'Operación' }
export const rulesById = new Map(anchoringRules.map(rule => [rule.id, rule]))

const blockNames = {
  paragraph_open: 'paragraph',
  ordered_list_open: 'ordered_list',
  bullet_list_open: 'bullet_list',
  fence: 'code_block',
  code_block: 'code_block',
  blockquote_open: 'blockquote',
}

export function sourceStructure(markdown) {
  const lines = markdown.split(/\r?\n/)
  const tokens = defaultMarkdownParser.tokenizer.parse(markdown, {})
  const path = []
  const blocks = []
  tokens.forEach((token, index) => {
    if (token.level !== 0 || !token.map) return
    if (token.type === 'heading_open') {
      const level = Number(token.tag.slice(1))
      while (path.at(-1)?.level >= level) path.pop()
      const inline = tokens[index + 1]
      const label = inline.children
        ?.filter(child => !child.nesting)
        .map(child => child.content).join('') ?? inline.content
      path.push({ level, label: label.trim(), start: token.map[0] })
    }
    const kind = blockNames[token.type]
    if (!kind) return
    const [start, mappedEnd] = token.map
    let end = mappedEnd
    while (end > start + 1 && !lines[end - 1]?.trim()) end--
    blocks.push({
      kind,
      path: path.map(section => section.label),
      sectionStart: path.at(-1)?.start ?? -1,
      start,
      end,
      markdown: lines.slice(start, end).join('\n').trimEnd(),
    })
  })
  return { lines, blocks }
}

function matches(structure, rule) {
  const blocks = structure.blocks.filter(block => block.kind === rule.block &&
    block.path.length === rule.path.length && block.path.every((label, index) => label === rule.path[index]))
  if (!rule.occurrence) return blocks
  const counts = new Map()
  return blocks.filter(({ sectionStart }) => {
    const occurrence = (counts.get(sectionStart) || 0) + 1
    counts.set(sectionStart, occurrence)
    return occurrence === rule.occurrence
  })
}

const baseline = new Map(demoNodes.map(node => [node.id, sourceStructure(node.initial)]))

export function resolveAnchor(structure, rule) {
  const candidates = matches(structure, rule)
  const reference = matches(baseline.get(rule.node), rule)[0]
  let status = 'missing'
  if (candidates.length > 1) status = 'ambiguous'
  else if (candidates.length === 1) status = candidates[0].markdown === reference?.markdown ? 'anchored' : 'mutated'
  return { rule, candidates, reference, status }
}

export function recipesUsing(anchorId) {
  return compositions.filter(recipe => recipe.blocks.some(block => block.anchor === anchorId))
}

export function resolveComposition(recipe, documents) {
  const structures = new Map()
  return recipe.blocks.map(block => {
    const rule = rulesById.get(block.anchor)
    if (!structures.has(rule.node)) structures.set(rule.node, sourceStructure(documents.get(rule.node).markdown))
    return { ...block, ...resolveAnchor(structures.get(rule.node), rule) }
  })
}

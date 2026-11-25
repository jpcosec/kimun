import { defaultMarkdownParser } from 'prosemirror-markdown'
import { splitSourceLines } from './code/clojureHighlight.js'
import { demoNodes } from './demo.js'

const rule = (id, node, label, path, block, occurrence) => ({ id, node, label, path, block, occurrence })
const codeRule = (id, node, label, start, end) => ({
  id, node, label, path: [], block: 'code_range', lines: [start, end],
})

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
  codeRule('codigo-ruta-segura', 'codigo', 'Ruta segura', 11, 16),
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
  {
    id: 'referencia-de-codigo',
    title: 'Referencia de código',
    context: 'arquitectura',
    blocks: [
      { title: 'Ruta segura en Clojure', anchor: 'codigo-ruta-segura' },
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

function structureFor(markdown, isCode = false) {
  return isCode ? { lines: splitSourceLines(markdown), blocks: [] } : sourceStructure(markdown)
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

function codeCandidate(structure, rule) {
  const [startLine, endLine] = rule.lines
  const total = structure.lines.length
  if (!total || startLine > total) return []
  const start = Math.max(0, startLine - 1)
  const end = Math.min(total, Math.max(start + 1, endLine))
  return [{
    kind: rule.block,
    path: [],
    sectionStart: -1,
    start,
    end,
    markdown: structure.lines.slice(start, end).join('\n'),
  }]
}

function matches(structure, rule) {
  if (rule.lines) return codeCandidate(structure, rule)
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

const baseline = new Map(demoNodes.map(node => [
  node.id,
  structureFor(node.initial, node.path.endsWith('.clj')),
]))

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
    if (!structures.has(rule.node)) {
      const document = documents.get(rule.node)
      structures.set(rule.node, structureFor(document.markdown, Boolean(rule.lines)))
    }
    return { ...block, ...resolveAnchor(structures.get(rule.node), rule) }
  })
}

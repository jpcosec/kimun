function cljString(value) {
  return '"' + String(value)
    .replaceAll('\\', '\\\\')
    .replaceAll('"', '\\"')
    .replaceAll('\n', '\\n')
    .replaceAll('\r', '\\r')
    .replaceAll('\t', '\\t') + '"'
}

export function toClojureExpr(value) {
  if (value === null || value === undefined) return 'nil'
  if (typeof value === 'boolean') return value ? 'true' : 'false'
  if (typeof value === 'number') return String(value)
  if (typeof value === 'string') return cljString(value)
  if (Array.isArray(value)) return '[' + value.map(toClojureExpr).join(' ') + ']'
  if (typeof value === 'object') {
    const entries = Object.entries(value).map(([k, v]) => {
      const valStr = k === 'type' && typeof v === 'string' ? (v.startsWith(':') ? v : ':' + v) : toClojureExpr(v)
      return `:${k} ${valStr}`
    })
    return '{' + entries.join(' ') + '}'
  }
  return cljString(String(value))
}

function formatStep(step) {
  if (Array.isArray(step) && step.length === 2) return `${step[0]} (${step[1]})`
  return String(step)
}

export function formatLocator(locator) {
  if (!Array.isArray(locator) || locator.length === 0) return 'Archivo completo'
  const [first, second, third] = locator
  if (first && typeof first === 'object' && !Array.isArray(first)) {
    if (first.ns) return `ns ${first.ns}`
    if (first.defn) return `defn ${first.defn}`
    if (first.def) return `def ${first.def}`
    if (first.docstring) return `docstring ${first.docstring}`
    if (first['ns-docstring']) return `ns-docstring ${first['ns-docstring']}`
    return JSON.stringify(first)
  }
  if (Array.isArray(first)) {
    const secLabel = first.length ? first.map(formatStep).join(' › ') : 'Inicio (antes de títulos)'
    if (!second) return `Sección: ${secLabel}`
    const blkLabel = typeof second === 'object' ? `${second.type ?? 'block'} #${second.n ?? 1}` : String(second)
    if (Array.isArray(third)) return `${secLabel} · ${blkLabel} [${third[0]}..${third[1]}]`
    return `${secLabel} · ${blkLabel}`
  }
  return JSON.stringify(locator)
}

export function formatAnchorTitle(anchor) {
  const parts = [anchor?.r, anchor?.kind].filter(Boolean)
  const loc = formatLocator(anchor?.anchor?.locator)
  const target = anchor?.other?.term ? ` → ${anchor.other.term}` : ''
  return `${parts.join(' · ')} (${loc})${target}`
}

export function buildTypeOfForm(path, block, typeName, { targetDocstring = false } = {}) {
  const cleanType = String(typeName ?? '').trim()
  if (!cleanType || /[\s()"']/.test(cleanType)) {
    throw new Error('El nombre de tipo debe ser un símbolo válido sin espacios')
  }
  const docLoc = block?.['docstring-locator'] ?? block?.docstringLocator
  const locator = (targetDocstring && Array.isArray(docLoc) && docLoc.length)
    ? docLoc
    : (Array.isArray(block?.locator) ? block.locator : [])
  const args = [cljString(path), ...locator.map(toClojureExpr)]
  return `(type-of (at ${args.join(' ')}) ${cleanType})`
}

export function updateBlockContent(blocks, id, content) {
  return blocks.map(block => (block.id === id ? { ...block, content } : block))
}

export function insertBlockAfter(blocks, afterId, newBlock) {
  const idx = blocks.findIndex(block => block.id === afterId)
  const insertAt = idx >= 0 ? idx + 1 : blocks.length
  return [
    ...blocks.slice(0, insertAt),
    newBlock,
    ...blocks.slice(insertAt),
  ]
}

export function moveBlock(blocks, id, delta) {
  const idx = blocks.findIndex(block => block.id === id)
  if (idx < 0) return blocks
  const target = idx + delta
  if (target < 0 || target >= blocks.length) return blocks
  const next = [...blocks]
  const [item] = next.splice(idx, 1)
  next.splice(target, 0, item)
  return next
}

export function removeBlock(blocks, id) {
  return blocks.filter(block => block.id !== id)
}

// The document browser and reader, without React: which files the browser
// lists, the status a highlighted block shows, the propositions that come out
// of an anchor and where a relative link of a rendered document points.
import { anchorRange } from '../services/kimunClient.js'
import { anchorRef } from '../shell/refs.js'

// ---- Browser ----------------------------------------------------------------

export const KIND_FILTERS = {
  all: () => true,
  markdown: kind => kind === 'markdown',
  code: kind => kind !== 'markdown',
}

// The files whose path contains every word of `query` (case-insensitive) and
// whose kind passes `kind` ('all', 'markdown' or 'code').
export function filterFiles(files, query = '', kind = 'all') {
  const words = query.toLowerCase().split(/\s+/).filter(Boolean)
  const kindOk = KIND_FILTERS[kind] ?? KIND_FILTERS.all
  return files.filter(f => kindOk(f.kind) && words.every(w => f.path.toLowerCase().includes(w)))
}

// [{folder, files}] sorted by folder ('' first: the project root), each
// folder's files sorted by path.
export function groupByFolder(files) {
  const groups = new Map()
  for (const f of files) {
    const slash = f.path.lastIndexOf('/')
    const folder = slash < 0 ? '' : f.path.slice(0, slash)
    if (!groups.has(folder)) groups.set(folder, [])
    groups.get(folder).push(f)
  }
  return [...groups.entries()]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([folder, list]) => ({ folder, files: list.slice().sort((x, y) => x.path.localeCompare(y.path)) }))
}

// ---- Anchors ----------------------------------------------------------------

// The three states the reader colours, as the SDK's resolve-ref collapses a
// kimun.kernel.anchoring.declared status: vigente, cambiado or roto.
export function anchorStatus(status) {
  if (status === 'resolved' || status === 'anchored') return 'resolved'
  if (status === 'mutated' || status === 'ambiguous' || status === 'unknown') return 'changed'
  return 'missing'
}

const SEVERITY = { resolved: 0, changed: 1, missing: 2 }

// The worst status among anchor rows, or null for none.
export function worstStatus(rows = []) {
  let worst = null
  for (const row of rows) {
    const s = anchorStatus(row.status)
    if (worst === null || SEVERITY[s] > SEVERITY[worst]) worst = s
  }
  return worst
}

// The canonical reference of an anchor row: the backend's `ref` when present
// (kimun.kernel.base.ref/render), else rebuilt from the JSON locator.
export function rowRef(row) {
  return row?.ref ?? anchorRef(row?.anchor?.path, row?.anchor?.locator)
}

function otherLabel(other) {
  if (other === null || other === undefined) return 'nil'
  if (typeof other !== 'object') return String(other)
  return JSON.stringify(other)
}

// The propositions that come out of anchor rows, one per proposition id:
// {id, relation, a, b} with each end as {ref} or, for a literal, {label}.
export function propositionsOf(rows = []) {
  const seen = new Map()
  for (const row of rows) {
    if (seen.has(row.proposition)) continue
    const self = { ref: rowRef(row) }
    const other = row['other-ref'] ? { ref: row['other-ref'] } : { label: otherLabel(row.other) }
    seen.set(row.proposition, {
      id: row.proposition,
      relation: row.r,
      how: row.how ?? null,
      by: row.by ?? null,
      a: row.role === 'b' ? other : self,
      b: row.role === 'b' ? self : other,
    })
  }
  return [...seen.values()]
}

// The anchor rows of a decomposed document that no block carries: whole-file
// anchors and the ones that do not resolve.
export function unplacedAnchors(doc) {
  const key = row => row.proposition + '|' + row.role
  const placedKeys = new Set((doc?.blocks ?? []).flatMap(block => (block.anchors ?? []).map(key)))
  return (doc?.anchors ?? []).filter(row => !placedKeys.has(key(row)))
}

// The 1-based line numbers a code file highlights: every line of every
// anchor that resolves to a range (anchorRange, as the IDE does).
export function codeHighlightLines(anchors, file) {
  const lines = new Set()
  for (const row of anchors ?? []) {
    const range = anchorRange(row, file)
    if (!range) continue
    for (let n = range[0]; n <= range[1]; n += 1) lines.add(n)
  }
  return [...lines].sort((a, b) => a - b)
}

// ---- Links inside a rendered document ----------------------------------------

// The project path a relative link `href` of document `fromPath` names, or
// null for an external link, an in-page fragment or a path leaving the
// project. A fragment or query after the path is dropped.
export function resolveDocLink(fromPath, href) {
  if (typeof href !== 'string' || href === '' || href.startsWith('#')) return null
  if (/^[a-z][a-z0-9+.-]*:/i.test(href) || href.startsWith('//')) return null
  const target = decodeURI(href.split(/[?#]/)[0])
  if (target === '') return null
  const base = target.startsWith('/') ? [] : fromPath.split('/').slice(0, -1)
  const parts = [...base]
  for (const part of target.split('/')) {
    if (part === '' || part === '.') continue
    if (part === '..') {
      if (parts.length === 0) return null
      parts.pop()
    } else {
      parts.push(part)
    }
  }
  return parts.length ? parts.join('/') : null
}

// ---- Re-anchoring (principle 7) ------------------------------------------------

// The blocks of a decomposed Markdown document a node can be re-anchored to:
// [{at, label}] with `at` the canonical at: reference of the block's locator
// (a section for a heading, a block otherwise) and a short label.
export function anchorTargets(doc) {
  if (!doc?.path) return []
  return (doc.blocks ?? [])
    .filter(b => Array.isArray(b.locator) && b.locator.length > 0 && !(b.locator.length === 1 && b.locator[0]?.length === 0))
    .map(b => {
      const text = String(b.content ?? '').replace(/\s+/g, ' ').trim()
      return { at: anchorRef(doc.path, b.locator), label: `${b.title ?? b.kind}: ${text.length > 60 ? text.slice(0, 59) + '…' : text}` }
    })
}

// The nodes the anchor rows `rows` support (their other end with a
// reference), distinct and in order: who re-anchoring would review.
export function supportedNodes(rows = []) {
  return [...new Set(rows.map(r => r['other-ref']).filter(Boolean))]
}

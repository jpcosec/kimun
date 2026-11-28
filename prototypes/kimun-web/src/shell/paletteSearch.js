// The palette's items and ranking: files (/api/files) and the term nodes of
// /api/graph; prefix matches before substring matches, case-insensitive, at
// most PALETTE_LIMIT results.

export const PALETTE_LIMIT = 50

export function paletteItems(files = [], graphNodes = []) {
  const items = files.map(f => ({
    id: 'doc:' + f.path,
    label: f.path,
    auxiliaryData: { kind: 'doc', hint: f.kind },
  }))
  const seen = new Set(items.map(i => i.id))
  for (const node of graphNodes) {
    if (node.kind !== 'term' || seen.has(node.id)) continue
    seen.add(node.id)
    items.push({ id: node.id, label: node.label ?? node.id, auxiliaryData: { kind: 'term', hint: (node.types ?? []).join(', ') } })
  }
  return items
}

// The text a query is matched against: the label and, for a path, its file
// name, so "app" ranks src/app.clj as a prefix match.
function keys(item) {
  const label = item.label.toLowerCase()
  const base = label.split('/').pop()
  return base === label ? [label] : [base, label]
}

export function rankItems(items, query, limit = PALETTE_LIMIT) {
  const q = query.trim().toLowerCase()
  if (!q) return items.slice(0, limit)
  const prefix = []
  const substring = []
  for (const item of items) {
    const ks = keys(item)
    if (ks.some(k => k.startsWith(q))) prefix.push(item)
    else if (ks.some(k => k.includes(q))) substring.push(item)
  }
  return prefix.concat(substring).slice(0, limit)
}

// What a projection and an answer say about themselves (docs/v2/principios.md,
// principles 2 and 8), as the short Spanish lines the views show. Pure: the
// views pass the data kimun answered.

function plural(n, one, many) {
  return `${n} ${n === 1 ? one : many}`
}

// "Reglas: <rules> · conserva <todo|una parte> · <N> links sin dibujar" of the
// :projection render-view answers; null without one.
export function projectionLine(projection) {
  if (!projection) return null
  const conserves = projection.conserves === 'all' ? 'todo' : 'una parte'
  const skipped = projection.lost?.['skipped-links'] ?? 0
  return `Reglas: ${projection.rules} · conserva ${conserves} · ${plural(skipped, 'link', 'links')} sin dibujar`
}

// The header X-Kimun-Lost ("<nodes>,<edges>") of /api/view/export as
// { nodes, edges } counts; null when it is missing or malformed.
export function parseLostHeader(value) {
  const m = /^\s*(\d+)\s*,\s*(\d+)\s*$/.exec(value ?? '')
  return m ? { nodes: Number(m[1]), edges: Number(m[2]) } : null
}

// What the way back of the spec YAML lost, from counts ({ nodes, edges }) or
// from the lists export-check answers.
export function lostOnReturn(lost) {
  if (!lost) return null
  const count = x => (Array.isArray(x) ? x.length : Number(x ?? 0))
  const nodes = count(lost.nodes)
  const edges = count(lost.edges)
  if (nodes === 0 && edges === 0) return 'Al volver no se perdió nada'
  return `Al volver se perdieron ${plural(nodes, 'nodo', 'nodos')} y ${plural(edges, 'relación', 'relaciones')}`
}

const emptyReasons = {
  'sin-marcado': 'Este documento no tiene marcado',
  'archivo-inexistente': 'El archivo no existe',
}

// The sentence of an :empty-reason of view-data; null for an unknown one.
export function emptyReasonText(reason) {
  return emptyReasons[reason] ?? null
}

// Why a read document shows no marking: the file is missing (the bridge
// answered file/not-found) or it is there with no anchor; null otherwise.
export function documentEmptyReason({ doc, error } = {}) {
  if (error && (error.code === 'file/not-found' || error.status === 404)) return 'archivo-inexistente'
  if (doc && (doc.anchors ?? []).length === 0) return 'sin-marcado'
  return null
}

const directions = { both: 'ambas direcciones', out: 'salientes', in: 'entrantes' }

// One line with the :looked of a view-data answer: "Miré: vecindad de X,
// profundidad 2, ambas direcciones, 164 aristas, 370 ocultas". `spec` is the
// answered spec (for the focus or the prefix) and `edges` how many came back.
// With the certainty of the zone (principle 7) it ends with "N firmes, M
// movidos, K sueltos".
export function lookedSummary(looked, { spec = {}, edges = 0 } = {}) {
  if (!looked) return null
  const parts = []
  if (looked.mode === 'focus') {
    parts.push(`vecindad de ${spec.focus ?? '?'}`, `profundidad ${looked.depth}`, directions[looked.direction] ?? looked.direction)
  } else if (looked.mode === 'query') {
    parts.push('query Datalog')
  } else {
    parts.push(`jerarquía de ${spec.hierarchy ?? '?'}`)
  }
  parts.push(plural(edges, 'arista', 'aristas'))
  if (looked['hidden-edges'] > 0) parts.push(`${looked['hidden-edges']} ocultas`)
  if (looked.truncated) parts.push(`truncada en ${looked.limit} nodos`)
  const c = looked.certainty
  if (c) {
    parts.push(plural(c.firm ?? 0, 'firme', 'firmes'), plural(c.moved ?? 0, 'movido', 'movidos'), plural(c.loose ?? 0, 'suelto', 'sueltos'))
  }
  return `Miré: ${parts.join(', ')}`
}

import { MarkerType } from '@xyflow/react'
import { keepEdgesBetween, neighbourhoodIds } from './graphFilters.js'

export const NODE_ORIGIN = [0.5, 0.5]

export const KIND_META = {
  files: { label: 'Patrón', badge: 'info', lane: 0 },
  anchor: { label: 'Anclaje', badge: 'blue', lane: 0 },
  proposition: { label: 'Proposición', badge: 'purple', lane: 1 },
  term: { label: 'Término / Tipo', badge: 'green', lane: 2 },
  generated: { label: 'Generado', badge: 'teal', lane: 3 },
  literal: { label: 'Literal', badge: 'neutral', lane: 3 },
}

const LANE_WIDTH = 300
const SUB_COL_GAP = 210
const ROW_GAP = 92
const MAX_ROWS_PER_COL = 8

function computePositions(nodes) {
  const byLane = new Map()
  for (const node of nodes) {
    const lane = KIND_META[node.kind]?.lane ?? 2
    if (!byLane.has(lane)) byLane.set(lane, [])
    byLane.get(lane).push(node)
  }

  const positions = new Map()
  let xCursor = 120
  for (const lane of [0, 1, 2, 3]) {
    const group = byLane.get(lane) ?? []
    if (!group.length) continue
    const cols = Math.max(1, Math.ceil(group.length / MAX_ROWS_PER_COL))
    group.forEach((node, idx) => {
      const col = Math.floor(idx / MAX_ROWS_PER_COL)
      const row = idx % MAX_ROWS_PER_COL
      positions.set(node.id, {
        x: node.x ?? (xCursor + col * SUB_COL_GAP),
        y: node.y ?? (100 + row * ROW_GAP),
      })
    })
    xCursor += cols * LANE_WIDTH
  }
  return positions
}

export function toFlowElements({ nodes = [], edges = [], selectedId, neighborhood = false }) {
  const knownIds = new Set(nodes.map(node => node.id))
  const validEdges = edges.filter(
    edge => edge && knownIds.has(edge.source) && knownIds.has(edge.target) && edge.source !== edge.target,
  )
  const adjacent = neighbourhoodIds(nodes, validEdges, selectedId)
  const neighborhoodActive = Boolean(neighborhood && adjacent.size)
  const visibleIds = neighborhoodActive ? adjacent : knownIds

  const visibleNodes = nodes.filter(node => visibleIds.has(node.id))
  const positions = computePositions(visibleNodes)

  const flowNodes = visibleNodes.map(node => {
    const isCurrent = node.id === selectedId
    const isNeighbor = !isCurrent && adjacent.has(node.id)
    return {
      id: node.id,
      type: 'kimun',
      position: positions.get(node.id) ?? { x: 100, y: 100 },
      origin: NODE_ORIGIN,
      data: {
        id: node.id,
        label: node.label || node.id,
        kind: node.kind || 'term',
        semantics: node.semantics || {},
        types: Array.isArray(node.types) ? node.types : [],
        isCurrent,
        isNeighbor,
      },
      selected: isCurrent,
      draggable: false,
      connectable: false,
      ariaLabel: node.label || node.id,
      className: [isCurrent ? 'is-current' : '', isNeighbor ? 'is-neighbor' : ''].filter(Boolean).join(' ') || undefined,
    }
  })

  const flowEdges = keepEdgesBetween(visibleIds, validEdges).map(edge => {
    const active = selectedId === edge.source || selectedId === edge.target
    return {
      id: edge.id || `${edge.source}->${edge.relation ?? 'edge'}->${edge.target}`,
      source: edge.source,
      target: edge.target,
      label: edge.relation || '',
      data: { relation: edge.relation, context: edge.context },
      type: 'floating',
      className: active ? 'kimun-graph-edge active' : 'kimun-graph-edge',
      markerEnd: {
        type: MarkerType.ArrowClosed,
        width: 14,
        height: 14,
      },
      selectable: false,
      focusable: false,
      ariaLabel: `${edge.source} —${edge.relation ?? ''}→ ${edge.target}`,
    }
  })

  return { nodes: flowNodes, edges: flowEdges }
}

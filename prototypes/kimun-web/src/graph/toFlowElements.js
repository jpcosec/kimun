import { MarkerType } from '@xyflow/react'
import { keepEdgesBetween, neighbourhoodIds } from './graphFilters.js'

/**
 * React Flow places a node's `position` relative to its `origin`. The demo graph has always
 * positioned documents by their centre, so keep the same coordinates and centre the node.
 */
export const NODE_ORIGIN = [0.5, 0.5]

const EDGE_COLORS = {
  normal: '#a5a6b6',
  active: '#8265e4',
}

function referencesOf(descriptions, nodeId) {
  const references = descriptions?.get?.(nodeId)?.references
  return Array.isArray(references) ? references : []
}

function nodeFor(node, index, descriptions, selectedId, adjacent, visible) {
  const description = descriptions?.get?.(node.id)
  const isCurrent = node.id === selectedId
  const isNeighbor = !isCurrent && adjacent.has(node.id)
  return {
    id: node.id,
    type: 'document',
    position: {
      x: node.x ?? (index % 4) * 180,
      y: node.y ?? Math.floor(index / 4) * 110,
    },
    origin: NODE_ORIGIN,
    data: {
      id: node.id,
      title: description?.title || node.title,
      type: node.type,
      path: node.path,
      isCurrent,
      isNeighbor,
      visible,
    },
    selected: isCurrent,
    draggable: false,
    connectable: false,
    ariaLabel: description?.title || node.title,
    className: [
      isCurrent ? 'is-current' : '',
      isNeighbor ? 'is-neighbor' : '',
    ].filter(Boolean).join(' ') || undefined,
  }
}

function edgeFor(source, target, active) {
  const color = active ? EDGE_COLORS.active : EDGE_COLORS.normal
  return {
    id: `${source}->${target}`,
    source,
    target,
    type: 'floating',
    className: active ? 'graph-edge active' : 'graph-edge',
    markerEnd: {
      type: MarkerType.ArrowClosed,
      color,
      width: 14,
      height: 14,
    },
    selectable: false,
    focusable: false,
    ariaLabel: `${source} → ${target}`,
  }
}

function candidateEdges(nodes, descriptions) {
  const knownIds = new Set(nodes.map(node => node.id))
  const seen = new Set()
  const edges = []
  for (const node of nodes) {
    for (const targetId of referencesOf(descriptions, node.id)) {
      if (targetId === node.id || !knownIds.has(targetId)) continue
      const key = `${node.id}->${targetId}`
      if (seen.has(key)) continue
      seen.add(key)
      edges.push(edgeFor(node.id, targetId, false))
    }
  }
  return edges
}

/**
 * Pure adapter from the demo document graph to the elements consumed by React Flow.
 *
 * The neighbourhood follows the same rule as graph-ui's focus mode: the selected node is
 * kept together with every node at either end of an incident edge, and only edges whose
 * endpoints both survive are drawn.
 *
 * @param {object} input
 * @param {Array<{id: string, title: string, type: string, path: string, x: number, y: number}>} input.nodes
 * @param {Map<string, {title: string, references: string[]}>} input.descriptions
 * @param {string} [input.selectedId]
 * @param {boolean} [input.neighborhood] keep only the selected document and its neighbours
 * @returns {{nodes: Array<object>, edges: Array<object>}}
 */
export function toFlowElements({ nodes = [], descriptions, selectedId, neighborhood = false }) {
  const knownIds = new Set(nodes.map(node => node.id))
  const edges = candidateEdges(nodes, descriptions)
  const adjacent = neighbourhoodIds(nodes, edges, selectedId)
  const neighborhoodActive = Boolean(neighborhood && adjacent.size)

  const visibleIds = neighborhoodActive
    ? new Set(nodes.filter(node => adjacent.has(node.id)).map(node => node.id))
    : knownIds

  const flowNodes = nodes
    .map((node, index) => nodeFor(node, index, descriptions, selectedId, adjacent, visibleIds.has(node.id)))
    .filter(node => node.data.visible)

  const flowEdges = keepEdgesBetween(visibleIds, edges)
    .map(edge => edgeFor(edge.source, edge.target, selectedId === edge.source || selectedId === edge.target))

  return { nodes: flowNodes, edges: flowEdges }
}

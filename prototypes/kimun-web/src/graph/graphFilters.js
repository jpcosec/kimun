/**
 * Adapted from graph-ui review-workbench L2-canvas/GraphCanvas.tsx: the `keepEdgesBetween`
 * helper and the focusMode block of `applyCanvasFilters`. Nothing here reads the SLDB graph
 * store or the UI store; callers pass plain nodes/edges.
 */
export function keepEdgesBetween(nodeIds, edges) {
  const ids = new Set(nodeIds)
  return edges.filter(edge => ids.has(edge.source) && ids.has(edge.target))
}

export function neighbourhoodIds(nodes, edges, focusedNodeId) {
  const known = new Set(nodes.map(node => node.id))
  if (!focusedNodeId || !known.has(focusedNodeId)) return new Set()

  const neighbourhood = new Set([focusedNodeId])
  for (const edge of edges) {
    if (edge.source === focusedNodeId) neighbourhood.add(edge.target)
    if (edge.target === focusedNodeId) neighbourhood.add(edge.source)
  }
  return neighbourhood
}

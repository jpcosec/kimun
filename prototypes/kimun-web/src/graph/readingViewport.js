/**
 * Adapted from graph-ui mindmap map projection (`readingViewport`): fit small graphs
 * completely and keep large ones at a readable scale near their origin.
 *
 * Differences from the source: node bounds honour React Flow's `origin` (the demo graph
 * positions documents by their centre) and measured dimensions, a configurable maximum
 * keeps the prototype's previous 1.12 ceiling, and a large graph can be centred on a focus.
 */
const DEFAULT_NODE_WIDTH = 176
const DEFAULT_NODE_HEIGHT = 48

function dimension(value, fallback) {
  const number = typeof value === 'number' ? value : Number.parseFloat(value)
  return Number.isFinite(number) && number > 0 ? number : fallback
}

function boundsOf(node) {
  const width = dimension(node.measured?.width ?? node.width ?? node.style?.width, DEFAULT_NODE_WIDTH)
  const height = dimension(node.measured?.height ?? node.height ?? node.style?.height, DEFAULT_NODE_HEIGHT)
  const origin = Array.isArray(node.origin) ? node.origin : [0, 0]
  const originX = Number.isFinite(origin[0]) ? origin[0] : 0
  const originY = Number.isFinite(origin[1]) ? origin[1] : 0
  const x = Number.isFinite(node.position?.x) ? node.position.x : 0
  const y = Number.isFinite(node.position?.y) ? node.position.y : 0
  return {
    left: x - originX * width,
    top: y - originY * height,
    right: x + (1 - originX) * width,
    bottom: y + (1 - originY) * height,
  }
}

// `focus` ({x, y, width, height} in flow coordinates): a graph too large to
// read whole is centred on it instead of on its origin.
export function readingViewport(nodes, width, height, { maxScale = 1.12, focus } = {}) {
  if (!nodes?.length || !width || !height) return { x: 24, y: 40, zoom: 1 }

  const boxes = nodes.map(boundsOf)
  const left = Math.min(...boxes.map(box => box.left))
  const top = Math.min(...boxes.map(box => box.top))
  const right = Math.max(...boxes.map(box => box.right))
  const bottom = Math.max(...boxes.map(box => box.bottom))
  const graphWidth = right - left
  const graphHeight = bottom - top

  if (!Number.isFinite(graphWidth) || !Number.isFinite(graphHeight) || graphWidth <= 0 || graphHeight <= 0) {
    return { x: 24, y: 40, zoom: 1 }
  }

  const scale = Math.min(maxScale, Math.max(0.01, (width - 64) / graphWidth), Math.max(0.01, (height - 96) / graphHeight))
  if (scale >= 0.72) {
    return {
      x: (width - graphWidth * scale) / 2 - left * scale,
      y: (height - graphHeight * scale) / 2 - top * scale,
      zoom: scale,
    }
  }

  const zoom = width < 500 ? 0.8 : 0.9
  if (focus && [focus.x, focus.y, focus.width, focus.height].every(Number.isFinite)) {
    return {
      x: width / 2 - (focus.x + focus.width / 2) * zoom,
      y: height / 2 - (focus.y + focus.height / 2) * zoom,
      zoom,
    }
  }
  return { x: 32 - left * zoom, y: 48 - top * zoom, zoom }
}

import { Position } from '@xyflow/react'

// Ported from graph-ui review-workbench L2-canvas/edges/edge-helpers.ts. The original
// assumes measured, non-zero nodes and finite centres; this port keeps the same geometry
// but falls back to positive dimensions and stays finite for coincident centres.
const DEFAULT_NODE_WIDTH = 170
const DEFAULT_NODE_HEIGHT = 68

function positive(value, fallback) {
  const number = typeof value === 'number' ? value : Number.parseFloat(value)
  return Number.isFinite(number) && number > 0 ? number : fallback
}

function finitePoint(point) {
  return {
    x: Number.isFinite(point?.x) ? point.x : 0,
    y: Number.isFinite(point?.y) ? point.y : 0,
  }
}

function getNodeSize(node) {
  return {
    width: positive(node?.measured?.width ?? node?.width ?? node?.style?.width, DEFAULT_NODE_WIDTH),
    height: positive(node?.measured?.height ?? node?.height ?? node?.style?.height, DEFAULT_NODE_HEIGHT),
  }
}

function getNodeOrigin(node) {
  return finitePoint(node?.internals?.positionAbsolute ?? node?.positionAbsolute ?? node?.position)
}

export function getNodeIntersection(source, target) {
  const sourceSize = getNodeSize(source)
  const targetSize = getNodeSize(target)
  const sourceOrigin = getNodeOrigin(source)
  const targetOrigin = getNodeOrigin(target)

  const sourceCenterX = sourceOrigin.x + sourceSize.width / 2
  const sourceCenterY = sourceOrigin.y + sourceSize.height / 2
  const targetCenterX = targetOrigin.x + targetSize.width / 2
  const targetCenterY = targetOrigin.y + targetSize.height / 2

  const w = sourceSize.width / 2
  const h = sourceSize.height / 2

  // A zero-length centre-to-centre vector makes the diamond equation 0 / 0.
  if (targetCenterX === sourceCenterX && targetCenterY === sourceCenterY) {
    return { x: sourceCenterX + w, y: sourceCenterY }
  }

  const xx1 = (targetCenterX - sourceCenterX) / (2 * w) - (targetCenterY - sourceCenterY) / (2 * h)
  const yy1 = (targetCenterX - sourceCenterX) / (2 * w) + (targetCenterY - sourceCenterY) / (2 * h)
  const alpha = 1 / (Math.abs(xx1) + Math.abs(yy1))
  const xx3 = alpha * xx1
  const yy3 = alpha * yy1

  return {
    x: w * (xx3 + yy3) + sourceCenterX,
    y: h * (-xx3 + yy3) + sourceCenterY,
  }
}

function getEdgePosition(node, intersectionPoint) {
  const origin = getNodeOrigin(node)
  const size = getNodeSize(node)

  const nX = Math.round(origin.x)
  const nY = Math.round(origin.y)
  const pX = Math.round(intersectionPoint.x)
  const pY = Math.round(intersectionPoint.y)

  if (pX <= nX + 1) return Position.Left
  if (pX >= nX + size.width - 1) return Position.Right
  if (pY <= nY + 1) return Position.Top
  return Position.Bottom
}

export function getEdgeParams(source, target) {
  const sourceIntersection = getNodeIntersection(source, target)
  const targetIntersection = getNodeIntersection(target, source)

  return {
    sx: sourceIntersection.x,
    sy: sourceIntersection.y,
    tx: targetIntersection.x,
    ty: targetIntersection.y,
    sourcePosition: getEdgePosition(source, sourceIntersection),
    targetPosition: getEdgePosition(target, targetIntersection),
  }
}

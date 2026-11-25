import { describe, expect, it } from 'vitest'
import { Position } from '@xyflow/react'
import { getEdgeParams, getNodeIntersection } from '../edgeGeometry.js'

function node(x, y, width = 100, height = 50, extra = {}) {
  return { position: { x, y }, measured: { width, height }, ...extra }
}

function finiteParams(params) {
  for (const key of ['sx', 'sy', 'tx', 'ty']) expect(Number.isFinite(params[key])).toBe(true)
}

describe('edgeGeometry', () => {
  it('intersects horizontal neighbours at their facing sides', () => {
    const source = node(0, 0)
    const target = node(200, 0)

    expect(getNodeIntersection(source, target)).toEqual({ x: 100, y: 25 })
    expect(getNodeIntersection(target, source)).toEqual({ x: 200, y: 25 })
    expect(getEdgeParams(source, target)).toMatchObject({
      sx: 100,
      sy: 25,
      tx: 200,
      ty: 25,
      sourcePosition: Position.Right,
      targetPosition: Position.Left,
    })
  })

  it('intersects vertical neighbours at their facing sides', () => {
    const source = node(0, 0)
    const target = node(0, 200)

    expect(getEdgeParams(source, target)).toMatchObject({
      sx: 50,
      sy: 50,
      tx: 50,
      ty: 200,
      sourcePosition: Position.Bottom,
      targetPosition: Position.Top,
    })
  })

  it('stays finite for coincident centres', () => {
    const source = node(40, 40)
    const target = node(40, 40)

    expect(getNodeIntersection(source, target)).toEqual({ x: 140, y: 65 })
    finiteParams(getEdgeParams(source, target))
    expect(getEdgeParams(source, target).sourcePosition).toBe(Position.Right)
  })

  it('falls back to positive dimensions when measured bounds are zero or missing', () => {
    const source = node(0, 0, 0, 0)
    const target = { position: { x: 0, y: 100 }, measured: { width: undefined, height: undefined } }

    finiteParams(getEdgeParams(source, target))
    finiteParams(getEdgeParams({}, {}))
    expect(Number.isFinite(getNodeIntersection(source, target).x)).toBe(true)
  })

  it('reads absolute positions from React Flow internal nodes', () => {
    const source = { position: { x: 0, y: 0 }, internals: { positionAbsolute: { x: 10, y: 20 } }, measured: { width: 100, height: 50 } }
    const target = { position: { x: 0, y: 0 }, internals: { positionAbsolute: { x: 210, y: 20 } }, measured: { width: 100, height: 50 } }

    expect(getEdgeParams(source, target)).toMatchObject({ sx: 110, sy: 45, tx: 210, ty: 45 })
  })
})

import { describe, expect, it } from 'vitest'
import { readingViewport } from '../readingViewport.js'

function node(x, y, width = 176, height = 48) {
  return { position: { x, y }, origin: [0.5, 0.5], measured: { width, height } }
}

describe('readingViewport', () => {
  it('returns a default viewport without nodes or canvas size', () => {
    expect(readingViewport([], 600, 500)).toEqual({ x: 24, y: 40, zoom: 1 })
    expect(readingViewport([node(0, 0)], 0, 500)).toEqual({ x: 24, y: 40, zoom: 1 })
  })

  it('centres and fits a small graph below the maximum scale', () => {
    const viewport = readingViewport([node(113, 158), node(497, 322)], 612, 501)

    expect(viewport.zoom).toBeGreaterThan(0.72)
    expect(viewport.zoom).toBeLessThanOrEqual(1.12)
    expect(Number.isFinite(viewport.x)).toBe(true)
    expect(Number.isFinite(viewport.y)).toBe(true)
  })

  it('honours centred origins when computing the graph bounds', () => {
    const viewport = readingViewport([node(0, 0, 100, 50)], 200, 200, { maxScale: 1 })

    expect(viewport.zoom).toBeLessThanOrEqual(1)
    expect(Number.isFinite(viewport.x)).toBe(true)
    expect(Number.isFinite(viewport.y)).toBe(true)
  })

  it('keeps a readable scale for a graph that does not fit completely', () => {
    const viewport = readingViewport([node(0, 0, 2000, 1200)], 612, 501)

    expect(viewport).toEqual({
      x: 32 - (-1000) * 0.9,
      y: 48 - (-600) * 0.9,
      zoom: 0.9,
    })
  })
})

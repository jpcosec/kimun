import { describe, expect, it } from 'vitest'
import { demoNodes } from '../../demo.js'
import { describe as describeDocument, readMarkdown } from '../../model.js'
import { NODE_ORIGIN, toFlowElements } from '../toFlowElements.js'

const demoDescriptions = new Map(demoNodes.map(node => [
  node.id,
  describeDocument(node, readMarkdown(node.initial)),
]))

function fixtureNodes() {
  return [
    { id: 'a', title: 'Documento A', type: 'concepto', path: 'a.md', x: 100, y: 80 },
    { id: 'b', title: 'Documento B', type: 'guia', path: 'b.md', x: 300, y: 160 },
    { id: 'c', title: 'Documento C', type: 'decision', path: 'c.md', x: 500, y: 240 },
  ]
}

function fixtureDescriptions() {
  return new Map([
    ['a', { title: 'Documento A', references: ['a', 'b', 'missing'] }],
    ['b', { title: 'Documento B', references: ['c', 'c'] }],
    ['c', { title: 'Documento C', references: [] }],
  ])
}

describe('toFlowElements', () => {
  it('maps all eight demo documents to deterministic React Flow nodes', () => {
    const { nodes } = toFlowElements({
      nodes: demoNodes,
      descriptions: demoDescriptions,
      selectedId: 'mapa',
    })

    expect(nodes).toHaveLength(8)
    expect(nodes.map(node => node.id)).toEqual(demoNodes.map(node => node.id))
    nodes.forEach((node, index) => {
      expect(node.type).toBe('document')
      expect(node.position).toEqual({ x: demoNodes[index].x, y: demoNodes[index].y })
      expect(node.origin).toEqual(NODE_ORIGIN)
      expect(node.data).toMatchObject({
        id: demoNodes[index].id,
        title: demoDescriptions.get(demoNodes[index].id).title,
        type: demoNodes[index].type,
        path: demoNodes[index].path,
      })
    })
  })

  it('derives one edge per reference and excludes self-links, duplicates and dangling ids', () => {
    const { edges } = toFlowElements({
      nodes: fixtureNodes(),
      descriptions: fixtureDescriptions(),
      selectedId: 'a',
    })

    expect(edges.map(edge => edge.id)).toEqual(['a->b', 'b->c'])
    expect(edges[0]).toMatchObject({
      source: 'a',
      target: 'b',
      type: 'floating',
      className: 'graph-edge active',
    })
  })

  it('marks only the selected node and highlights every edge touching it', () => {
    const { nodes, edges } = toFlowElements({
      nodes: demoNodes,
      descriptions: demoDescriptions,
      selectedId: 'mapa',
    })

    expect(nodes.filter(node => node.selected).map(node => node.id)).toEqual(['mapa'])
    expect(nodes.find(node => node.id === 'mapa').className).toBe('is-current')
    expect(nodes.find(node => node.id === 'grafo').className).toBe('is-neighbor')

    const active = edges.filter(edge => edge.className === 'graph-edge active')
    expect(active).toHaveLength(4)
    for (const edge of active) expect([edge.source, edge.target]).toContain('mapa')
    expect(edges.filter(edge => edge.className === 'graph-edge')).toHaveLength(8)
  })

  it('keeps only the selected document and its neighbours in neighborhood mode', () => {
    const { nodes, edges } = toFlowElements({
      nodes: demoNodes,
      descriptions: demoDescriptions,
      selectedId: 'mapa',
      neighborhood: true,
    })

    expect(nodes.map(node => node.id)).toEqual(['mapa', 'grafo', 'documentos', 'flujo'])
    expect(nodes.every(node => node.data.visible)).toBe(true)
    expect(edges.map(edge => edge.id)).toEqual([
      'mapa->grafo',
      'mapa->documentos',
      'grafo->mapa',
      'flujo->mapa',
    ])
  })

  it('derives the twelve demo edges without self-links', () => {
    const { edges } = toFlowElements({
      nodes: demoNodes,
      descriptions: demoDescriptions,
      selectedId: 'mapa',
    })

    expect(edges).toHaveLength(12)
    expect(edges.some(edge => edge.source === edge.target)).toBe(false)
    expect(new Set(edges.map(edge => edge.id)).size).toBe(edges.length)
  })
})

import { describe, expect, it } from 'vitest'
import { KIND_META, NODE_ORIGIN, toFlowElements } from '../toFlowElements.js'

function kernelFixture() {
  return {
    nodes: [
      { id: 'anchor:docs/a.md#0', label: 'docs/a.md', kind: 'anchor', types: ['markdown-doc'] },
      { id: 'prop:1', label: 'about · block', kind: 'proposition', semantics: { r: 'about' } },
      { id: 'term:kimun/core', label: 'kimun/core', kind: 'term', types: ['module'] },
      { id: 'gen:out/summary.md', label: 'out/summary.md', kind: 'generated' },
      { id: 'dangling', label: 'Aislado', kind: 'files', x: 40, y: 55 },
    ],
    edges: [
      { source: 'anchor:docs/a.md#0', target: 'prop:1', relation: 'subject-of', context: 'c1' },
      { source: 'prop:1', target: 'term:kimun/core', relation: 'about' },
      { source: 'prop:1', target: 'gen:out/summary.md', relation: 'generates' },
      { source: 'prop:1', target: 'prop:1', relation: 'self-loop' },
      { source: 'prop:1', target: 'missing-node', relation: 'dangling' },
    ],
  }
}

describe('toFlowElements over Kernel DB graph', () => {
  it('lays out nodes by semantic lane, preserves explicit coordinates, and filters invalid edges', () => {
    const fixture = kernelFixture()
    const { nodes, edges } = toFlowElements({
      nodes: fixture.nodes,
      edges: fixture.edges,
      selectedId: 'prop:1',
    })

    expect(nodes).toHaveLength(5)
    expect(nodes.every(n => n.type === 'kimun')).toBe(true)
    expect(nodes.every(n => n.origin === NODE_ORIGIN)).toBe(true)

    const byId = Object.fromEntries(nodes.map(n => [n.id, n]))
    expect(byId.dangling.position).toEqual({ x: 40, y: 55 })
    expect(byId['anchor:docs/a.md#0'].position.x).toBeLessThan(byId['prop:1'].position.x)
    expect(byId['prop:1'].position.x).toBeLessThan(byId['term:kimun/core'].position.x)
    expect(byId['term:kimun/core'].position.x).toBeLessThan(byId['gen:out/summary.md'].position.x)
    expect(KIND_META[byId['term:kimun/core'].data.kind].label).toBe('Término / Tipo')

    expect(edges.map(e => `${e.source}->${e.label}->${e.target}`)).toEqual([
      'anchor:docs/a.md#0->subject-of->prop:1',
      'prop:1->about->term:kimun/core',
      'prop:1->generates->gen:out/summary.md',
    ])
    expect(edges[0].type).toBe('floating')
    expect(edges[0].label).toBe('subject-of')
    expect(edges[0].data.relation).toBe('subject-of')
  })

  it('marks the selected node, neighbors, and active vs inactive edges', () => {
    const fixture = kernelFixture()
    const { nodes, edges } = toFlowElements({
      nodes: fixture.nodes,
      edges: fixture.edges,
      selectedId: 'anchor:docs/a.md#0',
    })

    const byId = Object.fromEntries(nodes.map(n => [n.id, n]))
    expect(byId['anchor:docs/a.md#0'].selected).toBe(true)
    expect(byId['anchor:docs/a.md#0'].className).toBe('is-current')
    expect(byId['prop:1'].className).toBe('is-neighbor')
    expect(byId['term:kimun/core'].className).toBeUndefined()

    expect(edges.filter(e => e.className === 'kimun-graph-edge active').map(e => e.data.relation)).toEqual(['subject-of'])
    expect(edges.filter(e => e.className === 'kimun-graph-edge').map(e => e.data.relation)).toEqual(['about', 'generates'])
  })

  it('keeps only the selected node and direct neighbors in neighborhood mode', () => {
    const fixture = kernelFixture()
    const { nodes, edges } = toFlowElements({
      nodes: fixture.nodes,
      edges: fixture.edges,
      selectedId: 'term:kimun/core',
      neighborhood: true,
    })

    expect(nodes.map(n => n.id)).toEqual(['prop:1', 'term:kimun/core'])
    expect(edges.map(e => e.data.relation)).toEqual(['about'])
  })
})

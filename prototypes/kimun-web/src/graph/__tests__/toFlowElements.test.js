import { describe, expect, it } from 'vitest'
import ELK from 'elkjs/lib/elk.bundled.js'
import {
  applyLayout,
  elkGraph,
  filterOptions,
  layoutFlow,
  markSelection,
  relationColor,
  toFlowElements,
  viewRequest,
} from '../toFlowElements.js'

// A view answer with nested groups (app ⊃ app.ui), a term node that is the
// parent of an anchor (DocGuia ⊃ at:docs/guia.md, its isa edge pointing at
// its own container), a node whose parent is absent, and invalid edges.
function viewAnswer() {
  return {
    nodes: [
      { id: 'app.core', kind: 'term', label: 'app.core', types: [], parent: 'group:app' },
      { id: 'app.ui.web', kind: 'term', label: 'app.ui.web', types: [], parent: 'group:app.ui' },
      { id: 'DocGuia', kind: 'term', label: 'DocGuia', types: [], parent: null },
      { id: 'at:docs/guia.md', kind: 'anchor', label: 'docs/guia.md', types: ['DocGuia'], parent: 'DocGuia' },
      { id: 'huerfano', kind: 'term', label: 'huerfano', types: ['Modulo.x'], parent: 'group:no-such' },
    ],
    edges: [
      { id: 'e1', source: 'app.ui.web', target: 'app.core', relation: 'ctx/usa' },
      { id: 'e2', source: 'app.core', target: 'DocGuia', relation: 'ctx/usa.lectura' },
      { id: 'e3', source: 'at:docs/guia.md', target: 'DocGuia', relation: 'isa' },
      { id: 'e4', source: 'app.core', target: 'missing', relation: 'ctx/usa' },
      { id: 'e5', source: 'app.core', target: 'app.core', relation: 'ctx/usa' },
    ],
    groups: [
      { id: 'group:app', label: 'app', parent: null },
      { id: 'group:app.ui', label: 'ui', parent: 'group:app' },
      { id: 'group:vacio', label: 'vacio', parent: null },
    ],
  }
}

describe('toFlowElements over a view answer', () => {
  it('turns groups and nodes with children into parent nodes, parents first', () => {
    const { nodes } = toFlowElements({ ...viewAnswer(), focusId: 'app.core' })
    const byId = Object.fromEntries(nodes.map(n => [n.id, n]))

    // A group nothing hangs from is not drawn; an absent parent leaves the node at the root.
    expect(byId['group:vacio']).toBeUndefined()
    expect(byId.huerfano.parentId).toBeUndefined()

    expect(byId['group:app'].type).toBe('kimunGroup')
    expect(byId['group:app.ui'].type).toBe('kimunGroup')
    expect(byId['group:app.ui'].parentId).toBe('group:app')
    expect(byId['app.ui.web']).toMatchObject({ type: 'kimun', parentId: 'group:app.ui', extent: 'parent' })
    expect(byId['app.core']).toMatchObject({ parentId: 'group:app', extent: 'parent' })
    expect(byId.DocGuia.type).toBe('kimunGroup')
    expect(byId.DocGuia.data.isGroup).toBe(false)
    expect(byId['at:docs/guia.md'].parentId).toBe('DocGuia')
    expect(byId['app.core'].data.isFocus).toBe(true)
    expect(byId['group:app.ui'].data.label).toBe('ui')

    const index = Object.fromEntries(nodes.map((n, i) => [n.id, i]))
    for (const n of nodes) {
      if (n.parentId) expect(index[n.parentId]).toBeLessThan(index[n.id])
    }
  })

  it('labels edges with the relation name and colours them by root relation', () => {
    const { edges } = toFlowElements(viewAnswer())
    expect(edges.map(e => e.id)).toEqual(['e1', 'e2', 'e3'])
    const [usa, lectura, isa] = edges
    expect(usa.label).toBe('usa')
    expect(lectura.label).toBe('usa.lectura')
    expect(lectura.data.root).toBe('usa')
    expect(lectura.style.stroke).toBe(usa.style.stroke)
    expect(lectura.markerEnd.color).toBe(usa.style.stroke)
    expect(relationColor('isa')).not.toBe(relationColor('ctx/usa'))
    expect(isa.style.stroke).toBe(relationColor('isa'))
    // isa points at the anchor's own container: nesting shows it, the line is hidden.
    expect(edges.map(e => e.hidden)).toEqual([false, false, true])
  })

  it('builds the ELK hierarchy with edges in their lowest common container', () => {
    const graph = elkGraph(toFlowElements(viewAnswer()))
    expect(graph.layoutOptions['elk.hierarchyHandling']).toBe('INCLUDE_CHILDREN')
    expect(graph.layoutOptions['elk.algorithm']).toBe('layered')
    const app = graph.children.find(c => c.id === 'group:app')
    const ui = app.children.find(c => c.id === 'group:app.ui')
    expect(ui.children.map(c => c.id)).toEqual(['app.ui.web'])
    expect(app.edges.map(e => e.id)).toEqual(['e1'])
    // e2 crosses to the root; e3 points at its own container and stays out.
    expect(graph.edges.map(e => e.id)).toEqual(['e2'])
  })

  it('lays nested groups out with elkjs so every child fits inside its parent', async () => {
    const laid = await layoutFlow(toFlowElements(viewAnswer()), new ELK())
    const byId = Object.fromEntries(laid.nodes.map(n => [n.id, n]))
    for (const n of laid.nodes) {
      expect(n.width).toBeGreaterThan(0)
      expect(n.height).toBeGreaterThan(0)
      if (!n.parentId) continue
      const p = byId[n.parentId]
      expect(n.position.x).toBeGreaterThanOrEqual(0)
      expect(n.position.y).toBeGreaterThanOrEqual(0)
      expect(n.position.x + n.width).toBeLessThanOrEqual(p.width)
      expect(n.position.y + n.height).toBeLessThanOrEqual(p.height)
    }
    expect(byId['group:app'].style).toEqual({ width: byId['group:app'].width, height: byId['group:app'].height })
    // Layered left to right: the source of `usa` sits left of its target at the root.
    const abs = id => {
      let x = 0
      for (let n = byId[id]; n; n = byId[n.parentId]) x += n.position.x
      return x
    }
    expect(abs('app.core')).toBeLessThan(abs('DocGuia'))
  })

  it('applyLayout keeps a node the layout does not know untouched', () => {
    const flow = toFlowElements(viewAnswer())
    const out = applyLayout(flow, { children: [{ id: 'huerfano', x: 5, y: 7, width: 200, height: 60 }] })
    const byId = Object.fromEntries(out.nodes.map(n => [n.id, n]))
    expect(byId.huerfano.position).toEqual({ x: 5, y: 7 })
    expect(byId['app.core'].position).toEqual({ x: 0, y: 0 })
  })

  it('marks the selected node and activates its edges only', () => {
    const marked = markSelection(toFlowElements(viewAnswer()), 'DocGuia')
    expect(marked.nodes.filter(n => n.data.isSelected).map(n => n.id)).toEqual(['DocGuia'])
    expect(marked.edges.filter(e => e.className.includes('active')).map(e => e.id)).toEqual(['e2', 'e3'])
  })
})

describe('graph view requests', () => {
  const controls = { depth: 2, direction: 'out', relations: [], types: [] }

  it('focuses on the reference, a doc on its file anchor, with depth and direction', () => {
    expect(viewRequest({ ref: 'app.web', controls })).toEqual({ focus: 'app.web', depth: 2, direction: 'out' })
    expect(viewRequest({ ref: 'doc:docs/guia.md', controls }).focus).toBe('at:docs/guia.md')
    expect(viewRequest({ ref: '', controls })).toBeNull()
  })

  it('asks a declared view by name until a control changes, then merges its spec', () => {
    expect(viewRequest({ ref: 'view:v', controls, touched: false, baseSpec: { focus: 'x' } })).toBe('v')
    expect(viewRequest({
      ref: 'view:v', touched: true, baseSpec: { focus: 'x', depth: 1, relations: ['old'] },
      controls: { ...controls, types: ['T'] },
    })).toEqual({ focus: 'x', depth: 2, direction: 'out', types: ['T'] })
    expect(viewRequest({ ref: 'view:h', touched: true, baseSpec: { hierarchy: 'UI' }, controls }))
      .toEqual({ hierarchy: 'UI' })
  })

  it('a submitted query replaces the focus and keeps the filters', () => {
    expect(viewRequest({ ref: 'app.web', controls: { ...controls, relations: ['ctx/usa'] }, query: '[:find ?e]' }))
      .toEqual({ query: '[:find ?e]', relations: ['ctx/usa'] })
  })

  it('collects the relations and bound types present in an answer', () => {
    expect(filterOptions(viewAnswer())).toEqual({
      relations: ['ctx/usa', 'ctx/usa.lectura', 'isa'],
      types: ['DocGuia', 'Modulo.x'],
    })
  })
})

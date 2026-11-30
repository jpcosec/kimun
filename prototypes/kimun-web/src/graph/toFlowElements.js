import { MarkerType } from '@xyflow/react'

// The answer of POST /api/view (kimun.kernel.query.views/view-data) turned into
// React Flow elements: the nodes grouped by `parent` (groups and nodes with
// children become parent nodes), a hierarchical layout by elkjs (layered,
// INCLUDE_CHILDREN) and edges labelled with their relation and coloured by
// its root relation (docs/v2/drafts/diseno-vistas-y-grafo.md §3.2-3.3).

export const KIND_META = {
  files: { label: 'Patrón', badge: 'info' },
  anchor: { label: 'Anclaje', badge: 'blue' },
  proposition: { label: 'Proposición', badge: 'purple' },
  term: { label: 'Término', badge: 'green' },
  generated: { label: 'Generado', badge: 'teal' },
  literal: { label: 'Literal', badge: 'neutral' },
  fanout: { label: 'Abanico', badge: 'neutral' },
}

// A small fixed palette; a root relation always takes the same colour.
export const RELATION_PALETTE = [
  '#2563eb', '#16a34a', '#d97706', '#9333ea', '#dc2626', '#0891b2', '#db2777', '#65a30d',
]

export const LEAF_HEIGHT = 56
const GROUP_PADDING = '[top=40,left=16,bottom=16,right=16]'

// Spacing is per container in ELK, so groups repeat it; the gap between
// layers leaves room for the relation label.
const SPACING = {
  'elk.layered.spacing.nodeNodeBetweenLayers': '96',
  'elk.spacing.nodeNode': '28',
  'elk.layered.spacing.edgeNodeBetweenLayers': '24',
}

export const ELK_ROOT_OPTIONS = {
  'elk.algorithm': 'layered',
  'elk.direction': 'RIGHT',
  'elk.hierarchyHandling': 'INCLUDE_CHILDREN',
  'elk.padding': '[top=16,left=16,bottom=16,right=16]',
  ...SPACING,
}

// The name of relation `r` after its namespace: "ctx/a.b" -> "a.b".
export function relationName(r) {
  const s = String(r ?? '')
  return s.slice(s.lastIndexOf('/') + 1)
}

// The root relation: the first segment before '.' of the name after '/'.
export function rootRelation(r) {
  return relationName(r).split('.')[0]
}

export function relationColor(r) {
  const root = rootRelation(r)
  let h = 0
  for (const c of root) h = (h * 31 + c.charCodeAt(0)) >>> 0
  return RELATION_PALETTE[h % RELATION_PALETTE.length]
}

export function leafWidth(label) {
  return Math.min(280, Math.max(150, String(label ?? '').length * 7 + 56))
}

function groupLabel(group) {
  return group.label || group.id.replace(/^group:/, '')
}

// More leaves than this hanging from one node by the same relation and
// direction are drawn as one aggregated node '+N <relation>'.
export const FAN_OUT_THRESHOLD = 12

// The key of a fan: hub, relation and direction ('out' when the hub is the
// source).
export function fanKey(hub, relation, direction) {
  return `${hub}|${relation ?? ''}|${direction}`
}

// `{nodes, edges}` of a view answer with every large fan folded into one
// node of kind 'fanout' (unless its key is in `expanded`). A leaf is a node
// with exactly one drawable edge in the answer that is neither the focus
// nor the parent of another node; leaves are grouped by (hub, relation,
// direction) and a group with more than FAN_OUT_THRESHOLD of them folds.
// The aggregated node sits where the hub sits.
// The focus as a set of node ids: `focusId` is one id, a list of them (the
// anchors of a document) or nothing.
export function focusSet(focusId) {
  if (focusId == null) return new Set()
  return new Set(Array.isArray(focusId) ? focusId : [focusId])
}

export function foldFans({ nodes = [], edges = [], focusId, expanded = new Set() }) {
  const focus = focusSet(focusId)
  const nodeIds = new Set(nodes.map(n => n.id))
  const drawable = edges.filter(e => e && nodeIds.has(e.source) && nodeIds.has(e.target) && e.source !== e.target)
  const degree = new Map()
  for (const e of drawable) {
    degree.set(e.source, (degree.get(e.source) ?? 0) + 1)
    degree.set(e.target, (degree.get(e.target) ?? 0) + 1)
  }
  const parents = new Set(nodes.map(n => n.parent).filter(p => p != null))
  const isLeaf = id => degree.get(id) === 1 && !focus.has(id) && !parents.has(id)
  const fans = new Map()
  for (const e of drawable) {
    const sourceLeaf = isLeaf(e.source)
    const targetLeaf = isLeaf(e.target)
    if (sourceLeaf === targetLeaf) continue
    const [hub, leaf, direction] = targetLeaf ? [e.source, e.target, 'out'] : [e.target, e.source, 'in']
    const key = fanKey(hub, e.relation, direction)
    if (!fans.has(key)) fans.set(key, { key, hub, relation: e.relation, direction, leaves: [], edges: [] })
    fans.get(key).leaves.push(leaf)
    fans.get(key).edges.push(e)
  }
  const folded = [...fans.values()].filter(f => f.leaves.length > FAN_OUT_THRESHOLD && !expanded.has(f.key))
  if (!folded.length) return { nodes, edges }
  const gone = new Set(folded.flatMap(f => f.leaves))
  const goneEdges = new Set(folded.flatMap(f => f.edges))
  const byId = new Map(nodes.map(n => [n.id, n]))
  const extraNodes = folded.map(f => ({
    id: 'fan:' + f.key,
    kind: 'fanout',
    label: `+${f.leaves.length} ${relationName(f.relation)}`,
    types: [],
    parent: byId.get(f.hub)?.parent ?? null,
    fan: { key: f.key, count: f.leaves.length },
  }))
  const extraEdges = folded.map(f => ({
    id: 'fan-edge:' + f.key,
    source: f.direction === 'out' ? f.hub : 'fan:' + f.key,
    target: f.direction === 'out' ? 'fan:' + f.key : f.hub,
    relation: f.relation,
  }))
  return {
    nodes: [...nodes.filter(n => !gone.has(n.id)), ...extraNodes],
    edges: [...edges.filter(e => !goneEdges.has(e)), ...extraEdges],
  }
}

// {nodes, edges} of React Flow for a view answer, positions still at 0,0
// (see layoutFlow). Parents come before their children; a parent that is
// not in the answer, or one that would close a cycle, leaves the node at
// the root. Edges whose ends are not nodes of the answer, and self loops,
// are dropped. Large fans are folded first (see foldFans); `expanded` holds
// the keys of the fans to show unfolded.
export function toFlowElements({ nodes: answerNodes = [], edges: answerEdges = [], groups = [], focusId, expanded } = {}) {
  const { nodes, edges } = foldFans({ nodes: answerNodes, edges: answerEdges, focusId, expanded })
  const focus = focusSet(focusId)
  const items = new Map()
  for (const g of groups) items.set(g.id, { id: g.id, parent: g.parent ?? null, isGroup: true, src: g })
  for (const n of nodes) items.set(n.id, { id: n.id, parent: n.parent ?? null, isGroup: false, src: n })

  const parentOf = new Map()
  for (const item of items.values()) {
    let p = item.parent
    if (p != null && (!items.has(p) || p === item.id)) p = null
    parentOf.set(item.id, p)
  }
  // Break cycles: walk up; a revisit cuts the link of the starting node.
  for (const id of items.keys()) {
    const seen = new Set([id])
    let p = parentOf.get(id)
    while (p != null) {
      if (seen.has(p)) {
        parentOf.set(id, null)
        break
      }
      seen.add(p)
      p = parentOf.get(p)
    }
  }
  const hasChildren = new Set([...parentOf.values()].filter(p => p != null))
  const depthOf = id => {
    let d = 0
    for (let p = parentOf.get(id); p != null; p = parentOf.get(p)) d++
    return d
  }

  const ordered = [...items.values()]
    .filter(item => !item.isGroup || hasChildren.has(item.id))
    .map((item, index) => ({ item, index, depth: depthOf(item.id) }))
    .sort((a, b) => a.depth - b.depth || a.index - b.index)

  const flowNodes = ordered.map(({ item, depth }) => {
    const container = hasChildren.has(item.id)
    const parentId = parentOf.get(item.id)
    const src = item.src
    const label = item.isGroup ? groupLabel(src) : (src.label || src.id)
    const node = {
      id: item.id,
      type: container ? 'kimunGroup' : 'kimun',
      position: { x: 0, y: 0 },
      data: {
        id: item.id,
        label,
        kind: item.isGroup ? 'group' : (src.kind || 'term'),
        types: Array.isArray(src.types) ? src.types : [],
        origin: src.origin,
        certainty: item.isGroup ? null : (src.certainty ?? null),
        isGroup: item.isGroup,
        isFocus: !item.isGroup && focus.has(item.id),
        depth,
        ...(src.fan ? { fanKey: src.fan.key, fanCount: src.fan.count } : {}),
      },
      draggable: false,
      connectable: false,
      ariaLabel: label,
    }
    if (!container) {
      node.width = leafWidth(label)
      node.height = LEAF_HEIGHT
    }
    if (parentId != null) {
      node.parentId = parentId
      node.extent = 'parent'
    }
    return node
  })

  // An edge is drawn above the containers of its ends (React Flow raises a
  // child one level over its parent).
  // An edge between a node and one of its own containers is hidden: the
  // nesting already shows it (it still counts for the inspector).
  const isAncestor = (a, id) => {
    for (let p = parentOf.get(id); p != null; p = parentOf.get(p)) if (p === a) return true
    return false
  }
  const nodeIds = new Set(nodes.map(n => n.id))
  const flowEdges = edges
    .filter(e => e && nodeIds.has(e.source) && nodeIds.has(e.target) && e.source !== e.target)
    .map(e => {
      const color = relationColor(e.relation)
      return {
        id: e.id || `${e.source}->${e.relation ?? 'edge'}->${e.target}`,
        source: e.source,
        target: e.target,
        type: 'floating',
        label: relationName(e.relation),
        style: { stroke: color },
        markerEnd: { type: MarkerType.ArrowClosed, width: 14, height: 14, color },
        data: { relation: e.relation, root: rootRelation(e.relation), color, context: e.context, how: e.how ?? null, by: e.by ?? null },
        className: 'kimun-graph-edge',
        zIndex: Math.max(depthOf(e.source), depthOf(e.target)),
        hidden: isAncestor(e.target, e.source) || isAncestor(e.source, e.target),
        selectable: false,
        focusable: false,
        ariaLabel: `${e.source} —${relationName(e.relation)}→ ${e.target}`,
      }
    })

  return { nodes: flowNodes, edges: flowEdges }
}

function ancestorsOf(flowNodes) {
  const parent = new Map(flowNodes.map(n => [n.id, n.parentId ?? null]))
  return id => {
    const out = []
    for (let p = parent.get(id); p != null; p = parent.get(p)) out.push(p)
    return out
  }
}

// The ELK graph of `flow`: containers hold their children, every edge lives
// in the lowest common container of its ends, and an edge between a node and
// one of its own containers is left out of the layout (nesting already shows
// it; React Flow still draws it).
export function elkGraph(flow) {
  const elkNodes = new Map()
  for (const n of flow.nodes) {
    elkNodes.set(n.id, n.type === 'kimunGroup'
      ? { id: n.id, layoutOptions: { 'elk.padding': GROUP_PADDING, ...SPACING }, children: [], edges: [] }
      : { id: n.id, width: n.width, height: n.height })
  }
  const root = { id: '__root__', layoutOptions: { ...ELK_ROOT_OPTIONS }, children: [], edges: [] }
  for (const n of flow.nodes) {
    const host = n.parentId ? elkNodes.get(n.parentId) : root
    host.children.push(elkNodes.get(n.id))
  }
  const ancestors = ancestorsOf(flow.nodes)
  for (const e of flow.edges) {
    const up = ancestors(e.source)
    const vp = ancestors(e.target)
    if (up.includes(e.target) || vp.includes(e.source)) continue
    const common = up.find(a => vp.includes(a))
    const host = common ? elkNodes.get(common) : root
    host.edges.push({ id: e.id, sources: [e.source], targets: [e.target] })
  }
  return root
}

// The points of an ELK edge (its sections in order: start, bends, end)
// moved by `offset`, the absolute position of the edge's container.
function sectionPoints(elkEdge, offset) {
  const points = []
  const push = p => {
    if (!p || !Number.isFinite(p.x) || !Number.isFinite(p.y)) return
    const q = { x: p.x + offset.x, y: p.y + offset.y }
    const last = points[points.length - 1]
    if (!last || last.x !== q.x || last.y !== q.y) points.push(q)
  }
  for (const s of elkEdge.sections ?? []) {
    push(s.startPoint)
    for (const b of s.bendPoints ?? []) push(b)
    push(s.endPoint)
  }
  return points
}

// `flow` with the positions and sizes of an ELK layout result; child
// positions are relative to their parent, as React Flow expects. An edge
// ELK routed becomes a 'routed' edge whose `data.points` are its route in
// absolute flow coordinates (ELK gives them relative to the edge's
// container); the others stay as they were.
export function applyLayout(flow, layout) {
  const boxes = new Map()
  const absolute = new Map([[layout.id, { x: 0, y: 0 }]])
  const routes = new Map()
  const visit = (node, origin) => {
    for (const e of node.edges ?? []) routes.set(e.id, e)
    for (const child of node.children ?? []) {
      boxes.set(child.id, { x: child.x ?? 0, y: child.y ?? 0, width: child.width, height: child.height })
      const abs = { x: origin.x + (child.x ?? 0), y: origin.y + (child.y ?? 0) }
      absolute.set(child.id, abs)
      visit(child, abs)
    }
  }
  visit(layout, { x: 0, y: 0 })
  const routedEdge = e => {
    const r = routes.get(e.id)
    if (!r) return e
    const offset = absolute.get(r.container) ?? { x: 0, y: 0 }
    const points = sectionPoints(r, offset)
    if (points.length < 2) return e
    return { ...e, type: 'routed', data: { ...e.data, points } }
  }
  return {
    nodes: flow.nodes.map(n => {
      const box = boxes.get(n.id)
      if (!box) return n
      return {
        ...n,
        position: { x: box.x, y: box.y },
        width: box.width ?? n.width,
        height: box.height ?? n.height,
        ...(n.type === 'kimunGroup' ? { style: { width: box.width, height: box.height } } : {}),
      }
    }),
    edges: flow.edges.map(routedEdge),
  }
}

export async function layoutFlow(flow, elk) {
  if (!flow.nodes.length) return flow
  return applyLayout(flow, await elk.layout(elkGraph(flow)))
}

// `flow` with node `selectedId` marked and its edges active; the edges that
// do not touch the selected node (or the focus `focusId`, one id or several,
// when nothing is selected) are dimmed. With neither, nothing is dimmed.
export function markSelection(flow, selectedId, focusId) {
  const anchors = selectedId != null ? new Set([selectedId]) : focusSet(focusId)
  return {
    nodes: flow.nodes.map(n => (Boolean(n.data.isSelected) === (n.id === selectedId)
      ? n
      : { ...n, data: { ...n.data, isSelected: n.id === selectedId } })),
    edges: flow.edges.map(e => {
      const active = selectedId != null && (e.source === selectedId || e.target === selectedId)
      const dimmed = anchors.size > 0 && !anchors.has(e.source) && !anchors.has(e.target)
      const className = ['kimun-graph-edge', active && 'active', dimmed && 'dimmed'].filter(Boolean).join(' ')
      return { ...e, className, data: { ...e.data, dimmed } }
    }),
  }
}

// The relation and type filter options present in a view answer.
export function filterOptions(data) {
  const relations = new Set((data?.edges ?? []).map(e => e.relation).filter(Boolean))
  const types = new Set((data?.nodes ?? []).flatMap(n => n.types ?? []))
  return { relations: [...relations].sort(), types: [...types].sort() }
}

// What the graph view asks POST /api/view for: a declared view name (a
// `view:` reference with untouched controls and no query) or a spec. A
// submitted query replaces the focus; depth and direction apply only to a
// neighbourhood, and so does `allEdges` (every edge between the nodes, not
// only the traversal ones). A `doc:` reference goes as it is: the backend
// reads it as the marking of the document (every anchor in that file).
export function viewRequest({ ref, baseSpec, controls, query, touched }) {
  const filters = {}
  if (controls.relations?.length) filters.relations = controls.relations
  if (controls.types?.length) filters.types = controls.types
  if (query) return { query, ...filters }
  if (!ref) return null
  const isView = ref.startsWith('view:')
  if (isView && (!touched || !baseSpec)) return ref.slice(5)
  let base
  if (isView) {
    const { relations: _r, types: _t, ...rest } = baseSpec
    base = rest
  } else {
    base = { focus: ref }
  }
  if ('focus' in base) {
    base = { ...base, depth: controls.depth, direction: controls.direction }
    if (controls.allEdges) base.edges = 'all'
  }
  return { ...base, ...filters }
}

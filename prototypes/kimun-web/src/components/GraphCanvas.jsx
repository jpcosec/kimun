import { createContext, useCallback, useContext, useEffect, useRef } from 'react'
import {
  Background,
  BackgroundVariant,
  Handle,
  Position,
  ReactFlow,
  ReactFlowProvider,
  useReactFlow,
} from '@xyflow/react'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Icon } from '@astryxdesign/core/Icon'
import {
  MagnifyingGlassPlusIcon,
  MagnifyingGlassMinusIcon,
  ArrowsPointingOutIcon,
} from '@heroicons/react/24/outline'
import { readingViewport } from '../graph/readingViewport.js'
import { KIND_META } from '../graph/toFlowElements.js'
import { FloatingEdge } from './FloatingEdge.jsx'
import { RoutedEdge } from './RoutedEdge.jsx'

// Whether the canvas lets the user draw a relation (an onConnect was given).
const ConnectContext = createContext(false)

// The handles of a node. When the canvas connects, the source is a dot on the
// right edge to drag from and the target covers the whole node, so a drop
// anywhere near it lands; a fan or a hierarchy group never connects.
function Handles({ endpoint = true }) {
  const connectable = useContext(ConnectContext) && endpoint
  const cls = connectable ? 'kimun-graph-handle is-connectable' : 'kimun-graph-handle'
  return (
    <>
      <Handle type="target" position={Position.Left} className={connectable ? cls + ' is-drop' : cls} isConnectable={connectable} />
      <Handle type="source" position={Position.Right} className={cls} isConnectable={connectable} title={connectable ? 'Arrastra hasta otro nodo para relacionarlos' : undefined} />
    </>
  )
}

// A node a relation may start or end at: not a folded fan, not a hierarchy group.
function isEndpoint(node) {
  return Boolean(node && !node.data.fanKey && !node.data.isGroup)
}

function KimunGraphNode({ data }) {
  const meta = KIND_META[data.kind] ?? { label: data.kind, badge: 'neutral' }
  const classes = ['kimun-graph-node', data.isFocus && 'is-focus', data.fanKey && 'is-fan'].filter(Boolean).join(' ')
  return (
    <>
      <Handles endpoint={!data.fanKey} />
      <button
        type="button"
        className={classes}
        {...(data.fanKey
          ? { 'data-fan': data.fanKey, title: `Mostrar los ${data.fanCount} nodos` }
          : { 'data-node': data.id, title: data.id })}
        data-kind={data.kind}
        data-certainty={data.certainty ?? undefined}
        aria-current={data.isSelected ? 'true' : 'false'}
      >
        <span className="kimun-graph-node-title">{data.label}</span>
        <span className="kimun-graph-node-meta">
          <Badge label={meta.label} variant={meta.badge} />
          {data.types?.length > 0 && <Badge label={data.types[0]} variant="purple" />}
        </span>
      </button>
    </>
  )
}

// A parent node: a hierarchy group (`group:<prefix>`), or a graph node other
// nodes hang from, which stays selectable and re-focusable.
function KimunGroupNode({ data }) {
  const meta = KIND_META[data.kind]
  const classes = [
    'kimun-graph-group',
    data.isGroup ? 'is-hierarchy' : 'is-node',
    data.isFocus && 'is-focus',
  ].filter(Boolean).join(' ')
  return (
    <div
      className={classes}
      data-group={data.id}
      data-certainty={data.certainty ?? undefined}
      {...(data.isGroup ? {} : { 'data-node': data.id, 'aria-current': data.isSelected ? 'true' : 'false' })}
      title={data.id}
    >
      <Handles endpoint={!data.isGroup} />
      <div className="kimun-graph-group-header">
        <span className="kimun-graph-node-title">{data.label}</span>
        {meta && <Badge label={meta.label} variant={meta.badge} />}
      </div>
    </div>
  )
}

const nodeTypes = { kimun: KimunGraphNode, kimunGroup: KimunGroupNode }
const edgeTypes = { floating: FloatingEdge, routed: RoutedEdge }

function GraphControls({ onFit }) {
  const { zoomIn, zoomOut } = useReactFlow()
  return (
    <div className="kimun-graph-tools" aria-label="Controles del grafo">
      <Button
        label="Acercar grafo"
        isIconOnly
        size="sm"
        variant="secondary"
        icon={<Icon icon={MagnifyingGlassPlusIcon} size="sm" />}
        onClick={() => zoomIn({ duration: 180 })}
      />
      <Button
        label="Alejar grafo"
        isIconOnly
        size="sm"
        variant="secondary"
        icon={<Icon icon={MagnifyingGlassMinusIcon} size="sm" />}
        onClick={() => zoomOut({ duration: 180 })}
      />
      <Button
        label="Ajustar grafo"
        isIconOnly
        size="sm"
        variant="secondary"
        icon={<Icon icon={ArrowsPointingOutIcon} size="sm" />}
        onClick={onFit}
      />
    </div>
  )
}

// The colour of every root relation drawn, from the edges' data.
function RelationLegend({ edges }) {
  const roots = new Map()
  for (const e of edges) if (!roots.has(e.data.root)) roots.set(e.data.root, e.data.color)
  if (!roots.size) return null
  return (
    <div className="kimun-graph-legend" aria-label="Relaciones">
      {[...roots].sort().map(([root, color]) => (
        <span key={root} className="kimun-graph-legend-item">
          <span className="kimun-graph-legend-swatch" style={{ background: color }} />
          {root}
        </span>
      ))}
    </div>
  )
}

// The box of `node` in flow coordinates: its position plus its parents'.
function absoluteBox(nodes, node) {
  if (!node) return undefined
  const byId = new Map(nodes.map(n => [n.id, n]))
  let x = 0
  let y = 0
  for (let n = node; n; n = n.parentId ? byId.get(n.parentId) : undefined) {
    x += n.position.x
    y += n.position.y
  }
  return { x, y, width: node.width, height: node.height }
}

function Flow({ nodes, edges, onSelectNode, onOpenNode, onExpandFan, onConnect }) {
  const { setViewport } = useReactFlow()
  const flowRef = useRef(undefined)
  const nodesRef = useRef(nodes)
  nodesRef.current = nodes
  const layoutKey = nodes.map(node => `${node.id}@${node.position.x},${node.position.y}`).join('|')

  // The layout gives every node its size, so the fit needs no measuring;
  // only the root nodes count: children sit inside them.
  const fit = useCallback(() => requestAnimationFrame(() => {
    const element = flowRef.current
    if (!element) return
    const all = nodesRef.current
    const roots = all.filter(n => !n.parentId)
    const focus = absoluteBox(all, all.find(n => n.data.isFocus))
    setViewport(readingViewport(roots, element.clientWidth, element.clientHeight, { focus }), { duration: 220 })
  }), [setViewport])

  useEffect(() => {
    fit()
  }, [layoutKey, fit])

  useEffect(() => {
    const element = flowRef.current
    if (!element || typeof ResizeObserver === 'undefined') return undefined
    let timer
    const observer = new ResizeObserver(() => {
      clearTimeout(timer)
      timer = setTimeout(fit, 150)
    })
    observer.observe(element)
    return () => {
      observer.disconnect()
      clearTimeout(timer)
    }
  }, [fit])

  return (
    <div className="kimun-graph-flow" ref={flowRef}>
      <ReactFlow
        nodes={nodes}
        edges={edges}
        nodeTypes={nodeTypes}
        edgeTypes={edgeTypes}
        onNodeClick={(_, node) => {
          if (node.data.fanKey) onExpandFan?.(node.data.fanKey)
          else if (!node.data.isGroup) onSelectNode?.(node.id)
        }}
        onNodeDoubleClick={(_, node) => { if (!node.data.isGroup && !node.data.fanKey) onOpenNode?.(node.id) }}
        minZoom={0.2}
        maxZoom={2.5}
        nodesDraggable={false}
        nodesConnectable={Boolean(onConnect)}
        onConnect={onConnect ? c => onConnect({ source: c.source, target: c.target }) : undefined}
        isValidConnection={c => {
          const byId = new Map(nodesRef.current.map(n => [n.id, n]))
          return isEndpoint(byId.get(c.source)) && isEndpoint(byId.get(c.target))
        }}
        connectionRadius={60}
        elementsSelectable={false}
        zoomOnDoubleClick={false}
        preventScrolling
        proOptions={{ hideAttribution: true }}
        aria-label="Grafo por foco de Kimun"
      >
        <Background variant={BackgroundVariant.Dots} gap={20} size={1} />
      </ReactFlow>
      <RelationLegend edges={edges} />
      <GraphControls onFit={fit} />
    </div>
  )
}

// A laid-out graph: click selects a node, double click opens (re-focuses) it;
// a click on a folded fan ('+N') expands it. With `onConnect`, dragging from
// a node to another calls it with {source, target} (node ids).
export function GraphCanvas({ nodes, edges, onSelectNode, onOpenNode, onExpandFan, onConnect }) {
  return (
    <ReactFlowProvider>
      <ConnectContext.Provider value={Boolean(onConnect)}>
        <div className="kimun-graph-canvas" data-testid="kimun-graph-canvas">
          <Flow nodes={nodes} edges={edges} onSelectNode={onSelectNode} onOpenNode={onOpenNode} onExpandFan={onExpandFan} onConnect={onConnect} />
        </div>
      </ConnectContext.Provider>
    </ReactFlowProvider>
  )
}

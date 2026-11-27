import { useCallback, useEffect, useRef } from 'react'
import {
  Background,
  BackgroundVariant,
  Handle,
  Position,
  ReactFlow,
  ReactFlowProvider,
  useNodesInitialized,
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

function KimunGraphNode({ data }) {
  const meta = KIND_META[data.kind] ?? { label: data.kind, badge: 'neutral' }
  return (
    <>
      <Handle type="target" position={Position.Left} className="kimun-graph-handle" isConnectable={false} />
      <button
        type="button"
        className={'kimun-graph-node' + (data.isNeighbor ? ' is-neighbor' : '')}
        data-node={data.id}
        data-kind={data.kind}
        title={data.label}
        aria-current={data.isCurrent ? 'true' : 'false'}
      >
        <span className="kimun-graph-node-title">{data.label}</span>
        <span className="kimun-graph-node-meta">
          <Badge label={meta.label} variant={meta.badge} />
          {data.types?.length > 0 && <Badge label={data.types[0]} variant="purple" />}
        </span>
      </button>
      <Handle type="source" position={Position.Right} className="kimun-graph-handle" isConnectable={false} />
    </>
  )
}

const nodeTypes = { kimun: KimunGraphNode }
const edgeTypes = { floating: FloatingEdge }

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

function Flow({ nodes, edges, onSelectNode }) {
  const { getNodes, setViewport } = useReactFlow()
  const nodesInitialized = useNodesInitialized()
  const flowRef = useRef(undefined)
  const nodeKey = nodes.map(node => node.id).join('|')

  const fit = useCallback(() => requestAnimationFrame(() => {
    const element = flowRef.current
    if (!element) return
    setViewport(readingViewport(getNodes(), element.clientWidth, element.clientHeight), { duration: 220 })
  }), [getNodes, setViewport])

  useEffect(() => {
    if (nodesInitialized) fit()
  }, [nodesInitialized, nodeKey, fit])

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
        onNodeClick={(_, node) => onSelectNode?.(node.id)}
        minZoom={0.25}
        maxZoom={2.5}
        nodesDraggable={false}
        nodesConnectable={false}
        elementsSelectable={false}
        zoomOnDoubleClick={false}
        preventScrolling
        proOptions={{ hideAttribution: true }}
        aria-label="Grafo del Kernel DB de Kimun"
      >
        <Background variant={BackgroundVariant.Dots} gap={20} size={1} />
      </ReactFlow>
      <div className="kimun-graph-legend" aria-label="Tipos de nodo">
        {Object.entries(KIND_META).map(([kind, meta]) => (
          <Badge key={kind} label={meta.label} variant={meta.badge} />
        ))}
      </div>
      <GraphControls onFit={fit} />
    </div>
  )
}

export function GraphCanvas({ nodes, edges, onSelectNode }) {
  return (
    <ReactFlowProvider>
      <div className="kimun-graph-canvas" data-testid="kimun-graph-canvas">
        <Flow nodes={nodes} edges={edges} onSelectNode={onSelectNode} />
      </div>
    </ReactFlowProvider>
  )
}

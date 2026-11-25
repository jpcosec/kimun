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
import '@xyflow/react/dist/style.css'
import { types } from '../demo.js'
import { readingViewport } from '../graph/readingViewport.js'
import { FloatingEdge } from './FloatingEdge.jsx'
import { Icon } from './Icon.jsx'

const nodeTypes = { document: GraphNode }
const edgeTypes = { floating: FloatingEdge }

function GraphNode({ data }) {
  const info = types[data.type] ?? { label: data.type, icon: 'box' }
  return (
    <>
      <Handle type="target" position={Position.Left} className="graph-handle" isConnectable={false} />
      <button
        type="button"
        className={'graph-node' + (data.isNeighbor ? ' is-neighbor' : '')}
        data-node={data.id}
        data-type={data.type}
        title={data.title}
        aria-current={data.isCurrent ? 'true' : 'false'}
      >
        <span className="node-icon"><Icon name={info.icon} /></span>
        <span className="node-text"><strong>{data.title}</strong><small>{info.label}</small></span>
      </button>
      <Handle type="source" position={Position.Right} className="graph-handle" isConnectable={false} />
    </>
  )
}

function ToolButton({ label, glyph, id, onClick }) {
  return (
    <button type="button" className="icon-button" aria-label={label} title={label} id={id} onClick={onClick}>
      <Icon name={glyph} />
    </button>
  )
}

function GraphLegend() {
  return (
    <div className="canvas-legend" aria-label="Tipos de nodo">
      {Object.entries(types).map(([type, info]) => (
        <span key={type} className="legend-item" data-type={type}><span></span>{info.label}</span>
      ))}
    </div>
  )
}

function GraphControls({ onFit }) {
  const { zoomIn, zoomOut } = useReactFlow()
  return (
    <div className="canvas-tools" aria-label="Controles del grafo">
      <ToolButton label="Acercar grafo" glyph="plus" id="zoom-in" onClick={() => zoomIn({ duration: 180 })} />
      <ToolButton label="Alejar grafo" glyph="minus" id="zoom-out" onClick={() => zoomOut({ duration: 180 })} />
      <ToolButton label="Centrar grafo" glyph="maximize" id="fit-graph" onClick={onFit} />
    </div>
  )
}

function Flow({ nodes, edges, onSelectNode }) {
  const { getNodes, setViewport } = useReactFlow()
  const nodesInitialized = useNodesInitialized()
  const flowRef = useRef(undefined)
  const nodeKey = nodes.map(node => node.id).join('|')

  // Same ResizeObserver-driven fit as graph-ui's MapCanvas, but with the map projection's
  // pure readingViewport bounds so the demo's centred node coordinates stay deterministic.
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
    <div className="graph-flow" ref={flowRef}>
      <ReactFlow
        nodes={nodes}
        edges={edges}
        nodeTypes={nodeTypes}
        edgeTypes={edgeTypes}
        onNodeClick={(_, node) => onSelectNode?.(node.id)}
        minZoom={0.55}
        maxZoom={2.5}
        nodesDraggable={false}
        nodesConnectable={false}
        elementsSelectable={false}
        zoomOnDoubleClick={false}
        preventScrolling
        proOptions={{ hideAttribution: true }}
        aria-label="Grafo interactivo de documentos"
      >
        <Background variant={BackgroundVariant.Dots} gap={19} size={0.85} color="#dfdaec" />
      </ReactFlow>
      <GraphLegend />
      <GraphControls onFit={fit} />
      <span className="canvas-tip">Arrastra para mover · Desplaza para acercar</span>
    </div>
  )
}

export function GraphCanvas({ nodes, edges, onSelectNode }) {
  return (
    <ReactFlowProvider>
      <div className="graph-canvas" id="graph-canvas" aria-label="Grafo interactivo de documentos">
        <Flow nodes={nodes} edges={edges} onSelectNode={onSelectNode} />
      </div>
    </ReactFlowProvider>
  )
}

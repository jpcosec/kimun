import { useEffect, useRef } from 'react'
import { types } from '../demo.js'
import { mountGraph } from '../graph.js'
import { Icon } from './Icon.jsx'

function ToolButton({ label, glyph, id }) {
  return (
    <button type="button" className="icon-button" aria-label={label} title={label} id={id}>
      <Icon name={glyph} />
    </button>
  )
}

export function GraphPane({ descriptions, selectedNodeId, onOpenNode }) {
  const graphRef = useRef(undefined)
  const openNodeRef = useRef(onOpenNode)
  openNodeRef.current = onOpenNode

  useEffect(() => {
    graphRef.current = mountGraph(nodeId => openNodeRef.current(nodeId))
  }, [])

  useEffect(() => {
    if (descriptions && selectedNodeId) graphRef.current?.render(descriptions, selectedNodeId)
  }, [descriptions, selectedNodeId])

  return (
    <section className="graph-pane" aria-labelledby="graph-title">
      <div className="graph-header">
        <div><h1 id="graph-title">Grafo del espacio</h1><p id="graph-count"></p></div>
        <button type="button" className="neighborhood" id="neighborhood" aria-pressed="false">
          <Icon name="circle-dot" /> Vecindad
        </button>
      </div>
      <div className="graph-canvas" id="graph-canvas" aria-label="Grafo interactivo de documentos">
        <div className="canvas-legend" aria-label="Tipos de nodo">
          {Object.entries(types).map(([type, info]) => (
            <span key={type} className="legend-item" data-type={type}><span></span>{info.label}</span>
          ))}
        </div>
        <div className="graph-focal" id="graph-focal">
          <div className="graph-stage" id="graph-stage">
            <svg className="edges" id="graph-edges" viewBox="0 0 612 501" aria-hidden="true"></svg>
            <div id="graph-nodes"></div>
          </div>
        </div>
        <div className="canvas-tools" aria-label="Controles del grafo">
          <ToolButton label="Acercar grafo" glyph="plus" id="zoom-in" />
          <ToolButton label="Alejar grafo" glyph="minus" id="zoom-out" />
          <ToolButton label="Centrar grafo" glyph="maximize" id="fit-graph" />
        </div>
        <span className="canvas-tip">Arrastra para mover · Desplaza para acercar</span>
      </div>
      <section className="connections" aria-labelledby="connections-title">
        <div className="connections-heading"><h2 id="connections-title">Conexiones</h2><span id="connections-count"></span></div>
        <div id="connections-list" className="connections-list"></div>
      </section>
    </section>
  )
}

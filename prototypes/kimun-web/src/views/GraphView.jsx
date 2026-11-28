import { useCallback, useEffect, useMemo, useState } from 'react'
import ELK from 'elkjs/lib/elk.bundled.js'
import { Badge } from '@astryxdesign/core/Badge'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Divider } from '@astryxdesign/core/Divider'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { Kbd } from '@astryxdesign/core/Kbd'
import { Layout, LayoutContent, LayoutPanel, VStack, HStack } from '@astryxdesign/core/Layout'
import { MultiSelector } from '@astryxdesign/core/MultiSelector'
import { ResizeHandle, useResizable } from '@astryxdesign/core/Resizable'
import { SegmentedControl, SegmentedControlItem } from '@astryxdesign/core/SegmentedControl'
import { Switch } from '@astryxdesign/core/Switch'
import { Text, Heading } from '@astryxdesign/core/Text'
import { TextArea } from '@astryxdesign/core/TextArea'
import { GraphCanvas } from '../components/GraphCanvas.jsx'
import { RelationDialog } from '../components/RelationDialog.jsx'
import { RefLink } from '../components/RefLink.jsx'
import { useShell } from '../shell/ShellContext.js'
import { provenanceLabel } from '../graph/provenance.js'
import { emptyReasonText, lookedSummary } from '../projections/projectionText.js'
import {
  KIND_META,
  filterOptions,
  layoutFlow,
  markSelection,
  relationName,
  toFlowElements,
  viewRequest,
} from '../graph/toFlowElements.js'

let elkInstance
function elk() {
  elkInstance ??= new ELK()
  return elkInstance
}

// The focus of a view answer: its focus node, or the several nodes at
// distance 0 of a `doc:` focus (the anchors of the document).
function focusOf(value) {
  const nodes = value?.['focus-nodes']
  if (Array.isArray(nodes)) return nodes.length === 1 ? nodes[0] : nodes
  return value?.spec?.focus
}

const DEFAULT_CONTROLS = { depth: 1, direction: 'both', relations: [], types: [], allEdges: false }

function mergeSorted(a, b) {
  return [...new Set([...a, ...b])].sort()
}

// The declared views, each a link that opens it in the graph, and the way to
// pick a focus: the graph is never shown whole.
function StartPanel({ client, open }) {
  const [views, setViews] = useState(null)
  useEffect(() => {
    if (!client) return undefined
    const controller = new AbortController()
    client.listViews(controller.signal).then(setViews, () => setViews([]))
    return () => controller.abort()
  }, [client])
  return (
    <VStack gap={3} padding={4} data-testid="graph-start">
      <EmptyState
        title="Elige un foco"
        description={(
          <span>
            Busca un término, documento o nodo con <Kbd keys="mod+K" /> y ábrelo en el grafo, elige una vista
            declarada o escribe una query Datalog.
          </span>
        )}
      />
      <Heading level={4}>Vistas declaradas</Heading>
      {views === null ? (
        <Text color="secondary">Cargando vistas…</Text>
      ) : views.length === 0 ? (
        <Text color="secondary">No hay vistas declaradas con def-view.</Text>
      ) : (
        <VStack gap={2}>
          {views.map(v => (
            <VStack key={v.name} gap={0}>
              <RefLink refId={'view:' + v.name} label={v.name} open={(_, ref, opts) => open('graph', ref, opts)} />
              {v.doc && <Text type="supporting" color="secondary">{v.doc}</Text>}
            </VStack>
          ))}
        </VStack>
      )}
    </VStack>
  )
}

function EdgeList({ title, edges, otherEnd, open }) {
  return (
    <VStack gap={1}>
      <Text weight="semibold">{title} ({edges.length})</Text>
      {edges.length === 0 && <Text type="supporting" color="secondary">Ninguna</Text>}
      {edges.map(e => (
        <HStack key={e.id + otherEnd} gap={2} vAlign="center" wrap="wrap" data-testid="graph-edge-item">
          <span className="kimun-graph-legend-swatch" style={{ background: e.data.color }} />
          <Text type="supporting">{relationName(e.data.relation)}</Text>
          <RefLink refId={e[otherEnd]} open={open} />
          {provenanceLabel(e.data) && (
            <Text type="supporting" color="secondary" data-testid="graph-edge-provenance">{provenanceLabel(e.data)}</Text>
          )}
        </HStack>
      ))}
    </VStack>
  )
}

function Inspector({ node, edges, open }) {
  if (!node) {
    return <Text type="supporting" color="secondary">Haz clic en un nodo para inspeccionarlo; doble clic lo pone como foco.</Text>
  }
  const meta = KIND_META[node.data.kind]
  return (
    <VStack gap={3} data-testid="graph-inspector">
      <RefLink refId={node.id} open={open} />
      <HStack gap={1} wrap="wrap">
        {meta && <Badge label={meta.label} variant={meta.badge} />}
        {node.data.types.map(t => <Badge key={t} label={t} variant="purple" />)}
        {node.data.isFocus && <Badge label="foco" variant="info" />}
      </HStack>
      <Divider />
      <EdgeList title="Salientes" edges={edges.filter(e => e.source === node.id)} otherEnd="target" open={open} />
      <EdgeList title="Entrantes" edges={edges.filter(e => e.target === node.id)} otherEnd="source" open={open} />
    </VStack>
  )
}

// The graph by focus (docs/v2/drafts/diseno-vistas-y-grafo.md §3.3, §3.5):
// the neighbourhood of the panel's reference, a declared view (`view:name`)
// or a Datalog query, grouped by hierarchy and laid out by elkjs. Controls
// are local state; a double click re-focuses through the URL.
export function GraphView({ ref, open }) {
  const { client, health } = useShell()
  const [controls, setControls] = useState(DEFAULT_CONTROLS)
  const [touched, setTouched] = useState(false)
  const [queryDraft, setQueryDraft] = useState('')
  const [query, setQuery] = useState('')
  const [baseSpec, setBaseSpec] = useState(null)
  const [options, setOptions] = useState({ relations: [], types: [] })
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(false)
  const [flow, setFlow] = useState({ nodes: [], edges: [] })
  const [selectedId, setSelectedId] = useState(null)
  // The keys of the folded fans the user opened; every new answer folds again.
  const [expanded, setExpanded] = useState(() => new Set())
  // A relation being drawn: {source, target} while its dialog is open; a
  // declared one bumps `reload` so the view is asked again.
  const [connecting, setConnecting] = useState(null)
  const [reload, setReload] = useState(0)
  const inspector = useResizable({ defaultSize: 300, minSize: 220, maxSize: 480 })

  // A new reference starts over (during render, so no request leaves with
  // the old state): its own view spec, options and selection; a running
  // query gives way to it. Depth, direction and filters stay.
  const [seenRef, setSeenRef] = useState(ref)
  if (seenRef !== ref) {
    setSeenRef(ref)
    setTouched(false)
    setBaseSpec(null)
    setQuery('')
    setQueryDraft('')
    setOptions({ relations: [], types: [] })
    setSelectedId(null)
  }

  const request = useMemo(
    () => viewRequest({ ref, baseSpec, controls, query, touched }),
    [ref, baseSpec, controls, query, touched],
  )
  const requestKey = JSON.stringify(request)

  useEffect(() => {
    if (!client || request === null) {
      setData(null)
      setError(null)
      setFlow({ nodes: [], edges: [] })
      return undefined
    }
    const controller = new AbortController()
    setLoading(true)
    setError(null)
    client.viewData(request, controller.signal)
      .then(async value => {
        const focusId = focusOf(value)
        const laid = await layoutFlow(toFlowElements({ ...value, focusId }), elk())
        if (controller.signal.aborted) return
        setData(value)
        setExpanded(new Set())
        setFlow(laid)
        if (typeof request === 'string') {
          // A declared view: its spec is the base the controls start from.
          setBaseSpec(value.spec)
          setControls(c => ({ ...c, depth: value.spec.depth ?? 1, direction: value.spec.direction ?? 'both' }))
        }
        setOptions(prev => {
          const found = filterOptions(value)
          return { relations: mergeSorted(prev.relations, found.relations), types: mergeSorted(prev.types, found.types) }
        })
        setSelectedId(prev => (value.nodes.some(n => n.id === prev) ? prev : (typeof focusId === 'string' ? focusId : null)))
        setLoading(false)
      })
      .catch(err => {
        if (controller.signal.aborted) return
        setError(err)
        setData(null)
        setFlow({ nodes: [], edges: [] })
        setLoading(false)
      })
    return () => controller.abort()
  }, [client, requestKey, reload]) // requestKey stands for request

  // Opening a fan lays the answer out again with its leaves unfolded.
  useEffect(() => {
    if (!data || expanded.size === 0) return undefined
    let live = true
    layoutFlow(toFlowElements({ ...data, focusId: focusOf(data), expanded }), elk())
      .then(laid => { if (live) setFlow(laid) })
    return () => { live = false }
  }, [data, expanded])
  const expandFan = useCallback(key => setExpanded(prev => new Set([...prev, key])), [])

  const change = useCallback(patch => {
    setControls(c => ({ ...c, ...patch }))
    setTouched(true)
  }, [])

  const focusId = data ? focusOf(data) : undefined
  const shown = useMemo(() => markSelection(flow, selectedId, focusId), [flow, selectedId, focusId])
  const selectedNode = shown.nodes.find(n => n.id === selectedId && !n.data.isGroup)
  const onOpenNode = useCallback(id => open('graph', id, { where: 'here' }), [open])

  const spec = data?.spec
  // Depth and direction mean something only around a focus.
  const neighbourhood = !query && Boolean(spec ? 'focus' in spec : ref && !ref.startsWith('view:'))
  const nodeCount = data?.nodes?.length ?? 0

  const runQuery = () => {
    const text = queryDraft.trim()
    if (text) setQuery(text)
  }
  const clearQuery = () => {
    setQuery('')
    setQueryDraft('')
  }

  let body
  if (error) {
    body = (
      <EmptyState
        title={error.code === 'ref/unknown' ? 'La referencia no es un nodo del grafo' : 'No se pudo calcular la vista'}
        description={error.message}
      />
    )
  } else if (request === null) {
    body = <StartPanel client={client} open={open} />
  } else if (data && nodeCount === 0) {
    const reason = emptyReasonText(data.looked?.['empty-reason'])
    body = (
      <EmptyState
        title={reason ?? 'La vista no tiene nodos'}
        description={data.rows ? `La query devolvió ${data.rows.length} filas sin nodos del grafo.` : (reason ? (data.looked['empty-reason'] === 'sin-marcado' ? 'Nada del grafo se ancla en este archivo.' : 'No hay un archivo con esa ruta en el proyecto.') : 'Prueba con otros filtros o más profundidad.')}
        data-testid="graph-empty"
      />
    )
  } else {
    body = (
      <div style={{ flex: 1, minHeight: 0 }}>
        <GraphCanvas
          nodes={shown.nodes}
          edges={shown.edges}
          onSelectNode={setSelectedId}
          onOpenNode={onOpenNode}
          onExpandFan={expandFan}
          onConnect={client && health?.writable ? setConnecting : undefined}
        />
      </div>
    )
  }

  return (
    <Layout
      height="fill"
      content={(
        <LayoutContent padding={3}>
          <VStack gap={2} className="kimun-shell-fill">
            <div className="kimun-graph-controls" data-testid="graph-controls">
              <SegmentedControl
                label="Profundidad"
                value={String(controls.depth)}
                onChange={v => change({ depth: Number(v) })}
                size="sm"
                isDisabled={!neighbourhood}
              >
                {[1, 2, 3, 4].map(d => <SegmentedControlItem key={d} value={String(d)} label={String(d)} />)}
              </SegmentedControl>
              <SegmentedControl
                label="Dirección"
                value={controls.direction}
                onChange={v => change({ direction: v })}
                size="sm"
                isDisabled={!neighbourhood}
              >
                <SegmentedControlItem value="both" label="Ambas" />
                <SegmentedControlItem value="out" label="Salientes" />
                <SegmentedControlItem value="in" label="Entrantes" />
              </SegmentedControl>
              <MultiSelector
                label="Relaciones"
                isLabelHidden
                placeholder="Relaciones"
                size="sm"
                width={200}
                hasClear
                triggerDisplay="count"
                options={options.relations.map(r => ({ value: r, label: r }))}
                value={controls.relations}
                onChange={v => change({ relations: v })}
                emptyText="Sin relaciones"
              />
              <MultiSelector
                label="Tipos"
                isLabelHidden
                placeholder="Tipos"
                size="sm"
                width={180}
                hasClear
                triggerDisplay="count"
                options={options.types.map(t => ({ value: t, label: t }))}
                value={controls.types}
                onChange={v => change({ types: v })}
                emptyText="Sin tipos enlazados"
              />
              <Switch
                label="Todas las aristas"
                size="sm"
                value={controls.allEdges}
                isDisabled={!neighbourhood}
                onChange={v => change({ allEdges: v })}
              />
              <Badge
                label={`${nodeCount} nodos · ${data?.edges?.length ?? 0} aristas`}
                variant={loading ? 'neutral' : 'info'}
              />
              {data?.['hidden-edges'] > 0 && (
                <Badge label={`${data['hidden-edges']} aristas ocultas`} variant="warning" />
              )}
              {query && <Badge label="query activa" variant="purple" />}
              {data?.view && <Badge label={`vista ${data.view}`} variant="purple" />}
              <Button
                label="Ver como notación"
                size="sm"
                variant="secondary"
                isDisabled={!ref}
                onClick={() => open('notation', ref, { where: 'side' })}
              />
            </div>
            <HStack gap={2} vAlign="end">
              <div style={{ flex: 1 }} className="kimun-mono-textarea">
                <TextArea
                  label="Query Datalog"
                  isLabelHidden
                  placeholder='[:find ?e :where [?e :type "term"]]  — reemplaza el foco hasta limpiarla'
                  value={queryDraft}
                  onChange={setQueryDraft}
                  rows={1}
                  size="sm"
                  width="100%"
                />
              </div>
              <Button label="Ejecutar query" size="sm" variant="secondary" onClick={runQuery} isDisabled={!queryDraft.trim()} />
              {query && <Button label="Limpiar query" size="sm" variant="ghost" onClick={clearQuery} />}
            </HStack>
            {data?.looked && (
              <Text type="supporting" color="secondary" data-testid="graph-looked">
                {lookedSummary(data.looked, { spec: data.spec, edges: data.edges?.length ?? 0 })}
              </Text>
            )}
            {data?.truncated && (
              <Banner
                status="warning"
                title={`Vista truncada: se muestran ${nodeCount} nodos (límite ${spec?.limit ?? 200}).`}
                description="Baja la profundidad o filtra relaciones y tipos para ver el resto."
              />
            )}
            {body}
            {connecting && (
              <RelationDialog
                client={client}
                source={connecting.source}
                target={connecting.target}
                viewEdges={data?.edges ?? []}
                onClose={() => setConnecting(null)}
                onDone={() => {
                  setConnecting(null)
                  setReload(n => n + 1)
                }}
              />
            )}
          </VStack>
        </LayoutContent>
      )}
      end={(
        <>
          <ResizeHandle direction="horizontal" isReversed hasDivider resizable={inspector.props} label="Redimensionar inspector del grafo" />
          <LayoutPanel resizable={inspector.props} hasDivider padding={3} label="Inspector del nodo">
            <VStack gap={3}>
              <Heading level={3}>Nodo</Heading>
              <Inspector node={selectedNode} edges={shown.edges} open={open} />
            </VStack>
          </LayoutPanel>
        </>
      )}
    />
  )
}

import { useCallback, useEffect, useMemo, useState } from 'react'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { CodeBlock, Code } from '@astryxdesign/core/CodeBlock'
import { Divider } from '@astryxdesign/core/Divider'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import {
  Layout,
  LayoutContent,
  LayoutPanel,
  VStack,
  HStack,
} from '@astryxdesign/core/Layout'
import { List, ListItem } from '@astryxdesign/core/List'
import { MetadataList, MetadataListItem } from '@astryxdesign/core/MetadataList'
import { ResizeHandle, useResizable } from '@astryxdesign/core/Resizable'
import { SegmentedControl, SegmentedControlItem } from '@astryxdesign/core/SegmentedControl'
import { Selector } from '@astryxdesign/core/Selector'
import { Text, Heading } from '@astryxdesign/core/Text'
import { Toolbar } from '@astryxdesign/core/Toolbar'
import { GraphCanvas } from '../components/GraphCanvas.jsx'
import { KIND_META, toFlowElements } from '../graph/toFlowElements.js'

export function GraphWorkspace({ client, focusId, onOpenIde, onOpenAuthor, onSendToRepl, renderRef }) {
  const [graphData, setGraphData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [relationFilter, setRelationFilter] = useState('')
  const [kindFilter, setKindFilter] = useState('all')
  const [neighborhood, setNeighborhood] = useState(false)
  const [selectedId, setSelectedId] = useState(undefined)

  const rightPane = useResizable({ defaultSize: 320, minSize: 240, maxSize: 480 })

  const loadGraph = useCallback((signal) => {
    setLoading(true)
    setError(null)
    return client.getGraph({
      relation: relationFilter || undefined,
      kind: kindFilter === 'all' ? undefined : kindFilter,
      limit: 250,
      signal,
    }).then(data => {
      if (signal?.aborted) return
      setGraphData(data)
      setSelectedId(prev => (data?.nodes?.some(n => n.id === prev) ? prev : data?.nodes?.[0]?.id))
      if (focusId && data?.nodes?.some(n => n.id === focusId)) setSelectedId(focusId)
      setLoading(false)
    }).catch(err => {
      if (!signal?.aborted) {
        setError(err.message)
        setLoading(false)
      }
    })
  }, [client, relationFilter, kindFilter, focusId])

  useEffect(() => {
    const controller = new AbortController()
    loadGraph(controller.signal)
    return () => controller.abort()
  }, [loadGraph])

  const flow = useMemo(() => toFlowElements({
    nodes: graphData?.nodes ?? [],
    edges: graphData?.edges ?? [],
    selectedId,
    neighborhood,
  }), [graphData, selectedId, neighborhood])

  const selectedNode = useMemo(
    () => (graphData?.nodes ?? []).find(n => n.id === selectedId),
    [graphData, selectedId],
  )

  const incident = useMemo(() => {
    if (!selectedNode) return { out: [], in: [] }
    const edges = graphData?.edges ?? []
    return {
      out: edges.filter(e => e.source === selectedNode.id),
      in: edges.filter(e => e.target === selectedNode.id),
    }
  }, [graphData, selectedNode])

  const relationOptions = useMemo(() => {
    const rels = graphData?.stats?.relations ?? []
    return [
      { value: '', label: 'Todas las relaciones' },
      ...rels.map(r => ({ value: r, label: r })),
    ]
  }, [graphData])

  const nodePath = selectedNode?.semantics?.path

  return (
    <Layout
      height="fill"
      content={(
        <LayoutContent padding={3}>
          <VStack gap={3} className="kimun-shell-fill">
            <Toolbar
              label="Filtros del grafo de proposiciones"
              size="sm"
              startContent={(
                <HStack gap={2} vAlign="center">
                  <Selector
                    label="Relación"
                    isLabelHidden
                    options={relationOptions}
                    value={relationFilter}
                    onChange={val => setRelationFilter(val ?? '')}
                    size="sm"
                    width={190}
                  />
                  <SegmentedControl
                    label="Filtrar tipo de nodo"
                    value={kindFilter}
                    onChange={setKindFilter}
                    size="sm"
                  >
                    <SegmentedControlItem value="all" label="Todos" />
                    <SegmentedControlItem value="term" label="Términos" />
                    <SegmentedControlItem value="anchor" label="Anclajes" />
                    <SegmentedControlItem value="files" label="Patrones" />
                  </SegmentedControl>
                </HStack>
              )}
              endContent={(
                <HStack gap={2} vAlign="center">
                  <Badge
                    label={`${flow.nodes.length} nodos · ${flow.edges.length} aristas`}
                    variant="info"
                  />
                  <Button
                    label="Vecindad"
                    size="sm"
                    variant={neighborhood ? 'primary' : 'secondary'}
                    onClick={() => setNeighborhood(v => !v)}
                  />
                  <Button
                    label="Actualizar"
                    size="sm"
                    variant="secondary"
                    isLoading={loading}
                    onClick={() => loadGraph()}
                  />
                </HStack>
              )}
            />

            {error && <Text color="error">{error}</Text>}
            {!error && !loading && flow.nodes.length === 0 ? (
              <EmptyState
                title="Grafo sin nodos para este filtro"
                description="Prueba limpiar los filtros o declara proposiciones en kimun/*.clj."
                actions={<Button label="Mostrar todos" onClick={() => { setRelationFilter(''); setKindFilter('all'); setNeighborhood(false) }} />}
              />
            ) : (
              <div style={{ flex: 1, minHeight: 0 }}>
                <GraphCanvas nodes={flow.nodes} edges={flow.edges} onSelectNode={setSelectedId} />
              </div>
            )}
          </VStack>
        </LayoutContent>
      )}
      end={(
        <>
          <ResizeHandle direction="horizontal" isReversed hasDivider resizable={rightPane.props} label="Redimensionar inspector del grafo" />
          <LayoutPanel resizable={rightPane.props} hasDivider padding={3} label="Inspector del nodo BD">
            <VStack gap={3}>
              <Heading level={3}>Nodo del Kernel DB</Heading>
              {selectedNode ? (
                <>
                  <VStack gap={1}>
                    <Text weight="semibold">{selectedNode.label}</Text>
                    <HStack gap={1}>
                      <Badge
                        label={KIND_META[selectedNode.kind]?.label ?? selectedNode.kind}
                        variant={KIND_META[selectedNode.kind]?.badge ?? 'neutral'}
                      />
                      {(selectedNode.types ?? []).map(t => (
                        <Badge key={t} label={t} variant="purple" />
                      ))}
                    </HStack>
                  </VStack>

                  {renderRef && renderRef(selectedNode.id)}
                  <MetadataList>
                    <MetadataListItem label="ID"><Code>{selectedNode.id}</Code></MetadataListItem>
                    {nodePath && <MetadataListItem label="Archivo"><Code>{nodePath}</Code></MetadataListItem>}
                    <MetadataListItem label="Salientes">{incident.out.length}</MetadataListItem>
                    <MetadataListItem label="Entrantes">{incident.in.length}</MetadataListItem>
                  </MetadataList>

                  {nodePath && (
                    <HStack gap={2}>
                      <Button label="Abrir en IDE" size="sm" variant="primary" onClick={() => onOpenIde(nodePath)} />
                      <Button label="Editar en Autoría" size="sm" variant="secondary" onClick={() => onOpenAuthor(nodePath)} />
                    </HStack>
                  )}

                  {selectedNode.kind === 'term' && (
                    <Button
                      label="Consultar (about ...) en REPL"
                      size="sm"
                      variant="secondary"
                      onClick={() => onSendToRepl(`(about ${selectedNode.semantics?.term ?? selectedNode.label})`)}
                    />
                  )}

                  <Divider />
                  <Heading level={4}>Aristas conectadas</Heading>
                  <List hasDividers>
                    {incident.out.map(e => (
                      <ListItem
                        key={e.id}
                        label={`${e.relation} → ${e.target}`}
                        description={e.context ? `ctx: ${e.context}` : undefined}
                        onClick={() => setSelectedId(e.target)}
                      />
                    ))}
                    {incident.in.map(e => (
                      <ListItem
                        key={e.id}
                        label={`${e.source} → ${e.relation}`}
                        description={e.context ? `ctx: ${e.context}` : undefined}
                        onClick={() => setSelectedId(e.source)}
                      />
                    ))}
                  </List>

                  <CodeBlock
                    code={JSON.stringify(selectedNode.semantics ?? {}, null, 2)}
                    language="json"
                    title="Semántica"
                    width="100%"
                    size="sm"
                  />
                </>
              ) : (
                <Text type="supporting" color="secondary">Haz clic en un nodo del grafo para ver sus proposiciones y tipos.</Text>
              )}
            </VStack>
          </LayoutPanel>
        </>
      )}
    />
  )
}

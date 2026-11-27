import { useEffect, useMemo, useState } from 'react'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { CodeBlock, Code } from '@astryxdesign/core/CodeBlock'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import {
  Layout,
  LayoutContent,
  LayoutPanel,
  HStack,
  VStack,
} from '@astryxdesign/core/Layout'
import { List, ListItem } from '@astryxdesign/core/List'
import { MetadataList, MetadataListItem } from '@astryxdesign/core/MetadataList'
import { TabList, Tab } from '@astryxdesign/core/TabList'
import { Table } from '@astryxdesign/core/Table'
import { Text, Heading } from '@astryxdesign/core/Text'
import { normalizePreviews } from '../projections/blockProvenance.js'
import { formatLocator } from '../services/authoringService.js'

export function CatalogWorkspace({
  client,
  initialTab = 'types',
  onOpenIde,
  onSendToRepl,
}) {
  const [tab, setTab] = useState(initialTab)
  const [typesData, setTypesData] = useState(null)
  const [catalogData, setCatalogData] = useState(null)
  const [pluginsData, setPluginsData] = useState(null)
  const [previews, setPreviews] = useState(null)
  const [selectedRecipePath, setSelectedRecipePath] = useState(undefined)
  const [error, setError] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    setError(null)
    Promise.all([
      client.getTypes(controller.signal),
      client.catalog(controller.signal),
      client.getPlugins(controller.signal),
      client.listPreviews({ signal: controller.signal }),
    ]).then(([t, cat, plugs, prev]) => {
      if (controller.signal.aborted) return
      setTypesData(t)
      setCatalogData(cat)
      setPluginsData(plugs)
      const norm = normalizePreviews(prev ?? [])
      setPreviews(norm)
      setSelectedRecipePath(norm[0]?.path)
    }).catch(err => {
      if (!controller.signal.aborted) setError(err.message)
    })
    return () => controller.abort()
  }, [client])

  const typeRows = useMemo(() => {
    const results = typesData?.validation?.results ?? []
    return results.map((row, idx) => ({
      id: `${idx}:${row.type}`,
      type: row.type,
      targetKind: row['target-kind'] ?? row['binding-kind'] ?? '—',
      path: row.target?.anchor?.path ?? null,
      locatorLabel: row.target?.anchor
        ? `${row.target.anchor.path} · ${formatLocator(row.target.anchor.locator)}`
        : JSON.stringify(row.target),
      lines: row.lines,
      valid: row['valid?'] !== false,
      errors: Array.isArray(row.errors) ? row.errors : [],
    }))
  }, [typesData])

  const sdkRows = useMemo(() => {
    const repl = (catalogData?.repl ?? []).map((item, i) => ({
      id: `repl-${i}`,
      name: item.form,
      category: 'kernel-repl',
      doc: item.doc,
      example: item.form,
      readOnly: true,
    }))
    const sdk = (catalogData?.sdk ?? []).map((item, i) => ({
      id: `sdk-${i}`,
      name: item.signature || item.name,
      category: item.category,
      doc: item.doc,
      example: item.example,
      readOnly: item['read-only'] !== false,
    }))
    return [...sdk, ...repl]
  }, [catalogData])

  const pluginRows = useMemo(() => {
    return (pluginsData?.plugins ?? []).map(p => ({
      id: p.name,
      name: p.name,
      origin: p.origin,
      doc: p.doc || '',
      commandCount: (p.commands ?? []).length,
    }))
  }, [pluginsData])

  const activeRecipe = useMemo(
    () => (previews ?? []).find(r => r.path === selectedRecipePath) ?? previews?.[0] ?? null,
    [previews, selectedRecipePath],
  )

  const typeColumns = [
    {
      key: 'type',
      header: 'Tipo',
      renderCell: row => <Badge label={row.type} variant={row.valid ? 'green' : 'error'} />,
    },
    {
      key: 'locatorLabel',
      header: 'Artefacto / Localizador',
      renderCell: row => <Code>{row.locatorLabel}</Code>,
    },
    {
      key: 'targetKind',
      header: 'Clase',
      renderCell: row => <Text type="supporting">{row.targetKind}</Text>,
    },
    {
      key: 'valid',
      header: 'Estado',
      renderCell: row => (
        <Badge
          label={row.valid ? 'Válido' : (row.errors[0] || 'Inválido')}
          variant={row.valid ? 'success' : 'error'}
        />
      ),
    },
    {
      key: 'actions',
      header: 'Ir',
      renderCell: row => row.path ? (
        <Button
          label="Abrir"
          size="sm"
          variant="ghost"
          onClick={() => onOpenIde(
            row.path,
            Array.isArray(row.lines) && row.lines.length === 2
              ? [row.lines[0] + 1, row.lines[1]]
              : null,
          )}
        />
      ) : null,
    },
  ]

  const sdkColumns = [
    {
      key: 'name',
      header: 'Forma S-expr',
      renderCell: row => <Code>{row.name}</Code>,
    },
    {
      key: 'category',
      header: 'Dominio',
      renderCell: row => <Badge label={row.category} variant={row.readOnly ? 'neutral' : 'warning'} />,
    },
    {
      key: 'doc',
      header: 'Descripción',
      renderCell: row => <Text type="supporting">{row.doc}</Text>,
    },
    {
      key: 'try',
      header: 'REPL',
      renderCell: row => (
        <Button
          label="Probar en REPL"
          size="sm"
          variant="secondary"
          onClick={() => onSendToRepl(row.example)}
        />
      ),
    },
  ]

  const pluginColumns = [
    {
      key: 'name',
      header: 'Plugin',
      renderCell: row => <Text weight="semibold">{row.name}</Text>,
    },
    {
      key: 'origin',
      header: 'Origen',
      renderCell: row => <Badge label={row.origin} variant={row.origin === 'governed' ? 'purple' : 'neutral'} />,
    },
    {
      key: 'commandCount',
      header: 'Comandos',
      renderCell: row => <Text>{row.commandCount}</Text>,
    },
    {
      key: 'doc',
      header: 'Descripción',
      renderCell: row => <Text type="supporting">{row.doc}</Text>,
    },
  ]

  return (
    <Layout
      height="fill"
      content={(
        <LayoutContent padding={3}>
          <div className="kimun-scroll" style={{ height: '100%' }}>
            <VStack gap={3}>
              <TabList value={tab} onChange={setTab} hasDivider>
                <Tab value="types" label={`Tipos Universales (${typeRows.length})`} />
                <Tab value="plugins" label={`Plugins & SDK S-Expr (${sdkRows.length})`} />
                <Tab value="compositions" label={`Composiciones (${previews?.length ?? 0})`} />
              </TabList>

              {error && <Text color="error">{error}</Text>}

              {tab === 'types' && (
                <VStack gap={3}>
                  {typesData?.validation && (
                    <MetadataList orientation="horizontal">
                      <MetadataListItem label="Verificados">{typesData.validation.checked}</MetadataListItem>
                      <MetadataListItem label="Válidos">{typesData.validation.valid}</MetadataListItem>
                      <MetadataListItem label="Inválidos">{typesData.validation.invalid}</MetadataListItem>
                      <MetadataListItem label="Schemas def-type">{Object.keys(typesData.types ?? {}).length}</MetadataListItem>
                    </MetadataList>
                  )}
                  <Table
                    data={typeRows}
                    columns={typeColumns}
                    idKey="id"
                    hasHover
                    density="compact"
                    emptyState={<EmptyState title="Sin vínculos de tipo" description="Declara (type-of (at ...) Tipo) en kimun/*.clj o desde Autoría." />}
                  />
                </VStack>
              )}

              {tab === 'plugins' && (
                <VStack gap={4}>
                  <VStack gap={2}>
                    <Heading level={3}>Catálogo de S-Expressions (SDK + Kernel REPL)</Heading>
                    <Table data={sdkRows} columns={sdkColumns} idKey="id" hasHover density="compact" />
                  </VStack>
                  <VStack gap={2}>
                    <Heading level={3}>Plugins registrados</Heading>
                    <Table data={pluginRows} columns={pluginColumns} idKey="id" hasHover density="compact" />
                  </VStack>
                </VStack>
              )}

              {tab === 'compositions' && (
                !previews?.length ? (
                  <EmptyState
                    title="Este proyecto no tiene recetas"
                    description={'Declara (generated "out/archivo.md" (fn [ask] ...)) en kimun/*.clj para ver vistas compuestas.'}
                  />
                ) : (
                  <Layout
                    height="auto"
                    start={(
                      <LayoutPanel width={260} hasDivider padding={2} label="Recetas">
                        <List hasDividers density="compact">
                          {previews.map(recipe => (
                            <ListItem
                              key={recipe.path}
                              label={recipe.path}
                              isSelected={recipe.path === activeRecipe?.path}
                              onClick={() => setSelectedRecipePath(recipe.path)}
                            />
                          ))}
                        </List>
                      </LayoutPanel>
                    )}
                    content={(
                      <LayoutContent padding={3}>
                        {activeRecipe && (
                          <VStack gap={3}>
                            <CodeBlock
                              code={activeRecipe.text}
                              language="markdown"
                              title={activeRecipe.path}
                              width="100%"
                              size="sm"
                              data-testid="composition-preview-text"
                            />
                            {activeRecipe.blocks.length > 0 && (
                              <VStack gap={2}>
                                <Heading level={3}>Bloques con procedencia ({activeRecipe.blocks.length})</Heading>
                                {activeRecipe.blocks.map(block => (
                                  <Card key={block.id} padding={3} data-block-id={block.id}>
                                    <VStack gap={2}>
                                      <HStack gap={2} vAlign="center">
                                        <Badge label={block.id} variant="blue" />
                                        {block.origin ? (
                                          <>
                                            <Code>{block.origin.path}</Code>
                                            <Button
                                              label="Ver anclaje"
                                              size="sm"
                                              variant="secondary"
                                              onClick={() => onOpenIde(
                                                block.origin.path,
                                                Array.isArray(block.origin.lines) && block.origin.lines.length === 2
                                                  ? [block.origin.lines[0] + 1, block.origin.lines[1]]
                                                  : null,
                                              )}
                                            />
                                          </>
                                        ) : (
                                          <Badge label="Sin origen" variant="neutral" />
                                        )}
                                      </HStack>
                                      <CodeBlock code={block.text} language="plaintext" width="100%" size="sm" />
                                    </VStack>
                                  </Card>
                                ))}
                              </VStack>
                            )}
                          </VStack>
                        )}
                      </LayoutContent>
                    )}
                  />
                )
              )}
            </VStack>
          </div>
        </LayoutContent>
      )}
    />
  )
}

import { useEffect, useMemo, useRef, useState } from 'react'
import { Badge } from '@astryxdesign/core/Badge'
import { CommandPalette, CommandPaletteInput } from '@astryxdesign/core/CommandPalette'
import { HStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import { paletteItems, rankItems } from './paletteSearch.js'

const KIND_LABEL = { doc: 'archivo', term: 'término' }

// Cmd+K / Ctrl+K: search files and terms, then open the result. Enter opens it
// in the active panel, Shift+Enter at the side. Enter with nothing
// highlighted takes the first result.
export function Palette({ isOpen, onOpenChange, client, files, onPick }) {
  const [terms, setTerms] = useState([])
  const shiftRef = useRef(false)

  useEffect(() => {
    if (!isOpen || !client) return undefined
    const controller = new AbortController()
    client.getGraph({ kind: 'term', signal: controller.signal })
      .then(data => setTerms(data?.nodes ?? []))
      .catch(() => {})
    return () => controller.abort()
  }, [isOpen, client])

  const items = useMemo(() => paletteItems(files, terms), [files, terms])
  const source = useMemo(() => ({
    search: query => rankItems(items, query),
    bootstrap: () => rankItems(items, ''),
  }), [items])

  function pick(id, side) {
    shiftRef.current = false
    onPick(id, side ? 'side' : 'here')
  }

  function handleKeyDown(e) {
    shiftRef.current = e.shiftKey
    if (e.key === 'Enter' && !e.nativeEvent.isComposing && !e.currentTarget.getAttribute('aria-activedescendant')) {
      const first = rankItems(items, e.currentTarget.value)[0]
      if (first) {
        e.preventDefault()
        onOpenChange(false)
        pick(first.id, e.shiftKey)
      }
    }
  }

  return (
    <CommandPalette
      isOpen={isOpen}
      onOpenChange={onOpenChange}
      label="Buscar en kimun"
      searchSource={source}
      value=""
      onValueChange={id => pick(id, shiftRef.current)}
      emptySearchText="Sin resultados"
      emptyBootstrapText="Escribe para buscar archivos y términos"
      input={(
        <CommandPaletteInput
          label="Buscar archivos y términos"
          placeholder="Buscar archivos y términos… (Enter abre aquí, Shift+Enter al lado)"
          onKeyDown={handleKeyDown}
        />
      )}
      renderItem={item => (
        <HStack gap={2} vAlign="center">
          <Text maxLines={1}>{item.label}</Text>
          <Badge label={KIND_LABEL[item.auxiliaryData?.kind] ?? item.auxiliaryData?.kind} variant={item.auxiliaryData?.kind === 'term' ? 'purple' : 'neutral'} />
        </HStack>
      )}
    />
  )
}

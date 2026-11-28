import { useEffect, useRef } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { Icon } from '@astryxdesign/core/Icon'
import { HStack } from '@astryxdesign/core/Layout'
import { ResizeHandle, useResizable } from '@astryxdesign/core/Resizable'
import { Text } from '@astryxdesign/core/Text'
import { XMarkIcon } from '@heroicons/react/24/outline'
import { RefLink } from '../components/RefLink.jsx'
import { MAX_PANELS } from './route.js'

export const MIN_PANEL_WIDTH = 280

// The open panels in a row: every panel but the last has a width the handle
// after it resizes; the last one takes the rest. Opening or closing a panel
// shares the width out evenly again.
export function PanelLayout({ route, views, makeOpen, onActivate, onClose }) {
  const containerRef = useRef(null)
  const sizes = [
    useResizable({ defaultSize: 600, minSize: MIN_PANEL_WIDTH }),
    useResizable({ defaultSize: 400, minSize: MIN_PANEL_WIDTH }),
  ]
  const count = route.panels.length
  const sizesRef = useRef(sizes)
  sizesRef.current = sizes

  useEffect(() => {
    const width = containerRef.current?.clientWidth ?? 0
    if (count < 2 || width <= 0) return
    const share = Math.max(MIN_PANEL_WIDTH, Math.floor(width / count))
    for (const s of sizesRef.current) s.resize(share)
  }, [count])

  return (
    <div ref={containerRef} className="kimun-panels" data-testid="kimun-panels">
      {route.panels.map((panel, index) => {
        const view = views.find(v => v.id === panel.view)
        const isLast = index === count - 1
        const isActive = index === route.active
        const Component = view.Component
        return [
          <section
            key={`${index}:${panel.view}`}
            className="kimun-panel"
            data-testid={`panel-${index}`}
            data-view={panel.view}
            data-active={isActive ? 'true' : 'false'}
            aria-label={`Panel ${index + 1}: ${view.title}`}
            style={isLast ? { flex: 1 } : { width: sizes[index].size, flex: 'none' }}
            onPointerDownCapture={() => { if (!isActive) onActivate(index) }}
            onFocusCapture={() => { if (!isActive) onActivate(index) }}
          >
            <div className="kimun-panel-header">
              <HStack gap={2} vAlign="center">
                <Text weight="semibold" maxLines={1}>{view.title}</Text>
                {panel.ref && <RefLink refId={panel.ref} open={makeOpen(index)} hasActions={false} />}
              </HStack>
              {count > 1 && (
                <Button
                  label={`Cerrar panel ${index + 1}`}
                  isIconOnly
                  size="sm"
                  variant="ghost"
                  icon={<Icon icon={XMarkIcon} size="sm" />}
                  onClick={() => onClose(index)}
                />
              )}
            </div>
            <div className="kimun-panel-body">
              <Component ref={panel.ref} open={makeOpen(index)} />
            </div>
          </section>,
          !isLast && index < MAX_PANELS - 1 && (
            <ResizeHandle
              key={`handle-${index}`}
              direction="horizontal"
              hasDivider
              resizable={sizes[index].props}
              label={`Redimensionar panel ${index + 1}`}
            />
          ),
        ]
      })}
    </div>
  )
}

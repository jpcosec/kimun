import { useEffect, useState } from 'react'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Icon } from '@astryxdesign/core/Icon'
import { HStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import { ArrowTopRightOnSquareIcon, ViewColumnsIcon } from '@heroicons/react/24/outline'
import { useShell } from '../shell/ShellContext.js'
import { ORIGIN_META, STATUS_META, refKind } from '../shell/refs.js'

function fallbackLabel(ref) {
  const kind = refKind(ref)
  if (kind === 'term') return ref.startsWith('term:') ? ref.slice(5) : ref
  return ref.slice(ref.indexOf(':') + 1)
}

// Any reference shown as a link: its label, its origin and, for an anchor, its
// status (resolve-ref through the client's cache). A click opens it in its
// natural view in this panel; the two buttons open it at the side or in a
// modal. With `resolve={false}` it asks nothing (a long list of references
// known to exist, such as the document browser) and shows `label` alone.
export function RefLink({ refId, label, open: openProp, hasActions = true, resolve = true }) {
  const shell = useShell()
  const open = openProp ?? shell.open
  const client = shell.client
  const [info, setInfo] = useState(null)
  const [failed, setFailed] = useState(false)
  const [version, setVersion] = useState(0)

  useEffect(() => client?.onSaved(() => setVersion(v => v + 1)), [client])

  useEffect(() => {
    if (!client || !refId || !resolve) return undefined
    let live = true
    setFailed(false)
    client.resolveRefCached(refId).then(
      value => { if (live) setInfo(value) },
      () => { if (live) { setInfo(null); setFailed(true) } },
    )
    return () => { live = false }
  }, [client, refId, version, resolve])

  if (!refId) return null
  const origin = info && ORIGIN_META[info.origin]
  const status = info?.kind === 'anchor' ? STATUS_META[info.status] : null
  const text = label ?? info?.label ?? fallbackLabel(refId)

  return (
    <span className="kimun-ref-link" data-testid="ref-link" data-ref={refId}>
      <HStack gap={1} vAlign="center" wrap="wrap">
        <button
          type="button"
          className="kimun-ref-link-label"
          title={refId}
          onClick={() => open(null, refId, { where: 'here' })}
        >
          <Text maxLines={1} weight="medium">{text}</Text>
        </button>
        {origin && <Badge label={origin.label} variant={origin.variant} />}
        {status && <Badge label={status.label} variant={status.variant} />}
        {failed && <Badge label="sin resolver" variant="neutral" />}
        {hasActions && (
          <>
            <Button
              label="Abrir al lado"
              isIconOnly
              size="sm"
              variant="ghost"
              icon={<Icon icon={ViewColumnsIcon} size="sm" />}
              onClick={() => open(null, refId, { where: 'side' })}
            />
            <Button
              label="Abrir en modal"
              isIconOnly
              size="sm"
              variant="ghost"
              icon={<Icon icon={ArrowTopRightOnSquareIcon} size="sm" />}
              onClick={() => open(null, refId, { where: 'modal' })}
            />
          </>
        )}
      </HStack>
    </span>
  )
}

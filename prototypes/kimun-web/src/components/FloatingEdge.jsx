import { memo } from 'react'
import { BaseEdge, getBezierPath, useStore } from '@xyflow/react'
import { getEdgeParams } from '../graph/edgeGeometry.js'

// Adapted from graph-ui review-workbench L2-canvas/edges/FloatingEdge.tsx. Stores, notation,
// encoding rules, Tailwind and the relation label are deliberately omitted: this prototype
// only needs the floating connector and the edge style/marker supplied by the adapter.
export const FloatingEdge = memo(function FloatingEdge({
  id,
  source,
  target,
  style,
  markerEnd,
  className,
}) {
  const sourceNode = useStore(store => store.nodeLookup.get(source))
  const targetNode = useStore(store => store.nodeLookup.get(target))

  if (!sourceNode || !targetNode) return null

  const params = getEdgeParams(sourceNode, targetNode)
  const [path] = getBezierPath({
    sourceX: params.sx,
    sourceY: params.sy,
    sourcePosition: params.sourcePosition,
    targetX: params.tx,
    targetY: params.ty,
    targetPosition: params.targetPosition,
  })

  return (
    <BaseEdge
      id={id}
      path={path}
      style={style}
      markerEnd={markerEnd}
      className={className}
    />
  )
})

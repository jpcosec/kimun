import { memo } from 'react'
import { BaseEdge, getBezierPath, useInternalNode } from '@xyflow/react'
import { getEdgeParams } from '../graph/edgeGeometry.js'

export const FloatingEdge = memo(function FloatingEdge({
  id,
  source,
  target,
  label,
  style,
  markerEnd,
  className,
}) {
  const sourceNode = useInternalNode(source)
  const targetNode = useInternalNode(target)

  if (!sourceNode || !targetNode) return null

  const params = getEdgeParams(sourceNode, targetNode)
  const [path, labelX, labelY] = getBezierPath({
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
      label={label}
      labelX={labelX}
      labelY={labelY}
      labelStyle={{ fontSize: 11, fill: 'var(--color-text-secondary)' }}
      labelBgStyle={{ fill: 'var(--color-background-card)', fillOpacity: 0.9 }}
      style={style}
      markerEnd={markerEnd}
      className={className}
    />
  )
})

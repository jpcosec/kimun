import { memo } from 'react'
import { BaseEdge } from '@xyflow/react'

// The SVG path through `points`: straight segments whose corners are rounded
// by up to `radius` (ELK routes layered edges orthogonally).
export function routedPath(points, radius = 8) {
  if (!points?.length) return ''
  let d = `M ${points[0].x},${points[0].y}`
  for (let i = 1; i < points.length - 1; i++) {
    const prev = points[i - 1]
    const p = points[i]
    const next = points[i + 1]
    const inLen = Math.hypot(p.x - prev.x, p.y - prev.y)
    const outLen = Math.hypot(next.x - p.x, next.y - p.y)
    const r = Math.min(radius, inLen / 2, outLen / 2)
    if (r <= 0) {
      d += ` L ${p.x},${p.y}`
      continue
    }
    const a = { x: p.x - ((p.x - prev.x) / inLen) * r, y: p.y - ((p.y - prev.y) / inLen) * r }
    const b = { x: p.x + ((next.x - p.x) / outLen) * r, y: p.y + ((next.y - p.y) / outLen) * r }
    d += ` L ${a.x},${a.y} Q ${p.x},${p.y} ${b.x},${b.y}`
  }
  const last = points[points.length - 1]
  return `${d} L ${last.x},${last.y}`
}

// The point halfway along the polyline `points`, for the label.
export function midpoint(points) {
  const lengths = points.slice(1).map((p, i) => Math.hypot(p.x - points[i].x, p.y - points[i].y))
  let left = lengths.reduce((a, b) => a + b, 0) / 2
  for (let i = 0; i < lengths.length; i++) {
    if (left <= lengths[i] && lengths[i] > 0) {
      const t = left / lengths[i]
      return { x: points[i].x + (points[i + 1].x - points[i].x) * t, y: points[i].y + (points[i + 1].y - points[i].y) * t }
    }
    left -= lengths[i]
  }
  return points[points.length - 1]
}

// An edge drawn along the route ELK computed (`data.points`, absolute).
export const RoutedEdge = memo(function RoutedEdge({ id, data, label, style, markerEnd }) {
  const points = data?.points ?? []
  if (points.length < 2) return null
  const mid = midpoint(points)
  return (
    <BaseEdge
      id={id}
      path={routedPath(points)}
      label={label}
      labelX={mid.x}
      labelY={mid.y}
      labelStyle={{ fontSize: 11, fill: 'var(--color-text-secondary)' }}
      labelBgStyle={{ fill: 'var(--color-background-card)', fillOpacity: 0.9 }}
      style={style}
      markerEnd={markerEnd}
    />
  )
})

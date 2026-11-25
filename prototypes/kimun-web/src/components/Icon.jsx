import { iconSvg } from '../icons.js'

export function Icon({ name }) {
  return (
    <span
      className="icon"
      aria-hidden="true"
      dangerouslySetInnerHTML={{ __html: iconSvg(name) }}
    />
  )
}

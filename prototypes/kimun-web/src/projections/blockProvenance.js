export function normalizePreviews(files) {
  return files.map(file => ({
    path: file.path,
    text: file.text,
    blocks: (file.blocks ?? []).map(({ id, text, origin }) => ({ id, text, origin })),
  }))
}

function sameLocator(left, right) {
  if (left === right) return true
  if (Array.isArray(left) || Array.isArray(right)) {
    return Array.isArray(left) && Array.isArray(right) && left.length === right.length
      && left.every((item, index) => sameLocator(item, right[index]))
  }
  if (!left || !right || typeof left !== 'object' || typeof right !== 'object') return false
  const keys = Object.keys(left)
  return keys.length === Object.keys(right).length
    && keys.every(key => Object.hasOwn(right, key) && sameLocator(left[key], right[key]))
}

function normalizeAnchorPath(path) {
  return path?.replace(/^(\.\/)+/, '')
}

export function findMatchingAnchorIndex(anchors, origin) {
  if (!origin) return -1
  return anchors.findIndex(item => item.kind === origin.kind
    && normalizeAnchorPath(item.anchor?.path) === normalizeAnchorPath(origin.path)
    && sameLocator(item.anchor.locator ?? null, origin.locator ?? null))
}

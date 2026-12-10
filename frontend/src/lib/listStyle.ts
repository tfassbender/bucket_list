/** The fixed icon and color sets of a list (see doc/api.md, "Lists"). */
export const LIST_ICONS = [
  'plane', 'mountain-sun', 'umbrella-beach', 'earth-europe', 'person-hiking', 'tent', 'car', 'bicycle', 'ship',
  'city', 'landmark', 'bolt', 'utensils', 'wine-glass', 'mug-hot', 'music', 'guitar', 'film', 'book',
  'graduation-cap', 'palette', 'camera', 'dumbbell', 'gamepad', 'heart', 'gift', 'star', 'seedling', 'paw', 'house',
] as const

export const LIST_COLORS = ['sky', 'coral', 'amber', 'mint', 'violet', 'pink', 'lime'] as const

/** CSS custom property value for an accent color; unknown values fall back to sky. */
export function colorVar(color: string): string {
  const known = (LIST_COLORS as readonly string[]).includes(color) ? color : 'sky'
  return `var(--c-${known})`
}

export function iconClass(icon: string): string {
  const known = (LIST_ICONS as readonly string[]).includes(icon) ? icon : 'star'
  return `fa-solid fa-${known}`
}

/** A stable accent color per user, so the same person always gets the same avatar color. */
export function personColor(userId: string): string {
  let hash = 0
  for (const char of userId) hash = (hash * 31 + char.charCodeAt(0)) | 0
  return colorVar(LIST_COLORS[Math.abs(hash) % LIST_COLORS.length])
}

/** Tags get a color derived from their text, so a tag looks the same everywhere. */
export function tagColor(tag: string): string {
  return personColor(tag.toLowerCase())
}

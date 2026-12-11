/**
 * Router state that opens the target page (list or item) directly in edit mode, e.g. after adding an item.
 * Kept in the history entry rather than the URL, so a shared or bookmarked link always opens read-only.
 */
export const OPEN_IN_EDIT_MODE = { editing: true } as const

export function opensInEditMode(state: unknown): boolean {
  return typeof state === 'object' && state !== null && (state as { editing?: unknown }).editing === true
}

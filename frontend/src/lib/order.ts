/** Mirrors the server's "move X after Y" (null = to the top) on the local order of items or lists. */
export function moveAfter<T extends { id: string }>(entries: T[], id: string, afterId: string | null): T[] {
  const moving = entries.find((entry) => entry.id === id)
  if (!moving) return entries
  const rest = entries.filter((entry) => entry.id !== id)
  const index = afterId === null ? 0 : rest.findIndex((entry) => entry.id === afterId) + 1
  return [...rest.slice(0, index), moving, ...rest.slice(index)]
}

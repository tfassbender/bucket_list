/** React Query cache keys, in one place so invalidations match the queries. */
export const queryKeys = {
  me: ['me'] as const,
  authConfig: ['authConfig'] as const,
  spaces: ['spaces'] as const,
  space: (spaceId: string) => ['space', spaceId] as const,
  list: (spaceId: string, listId: string) => ['list', spaceId, listId] as const,
  item: (spaceId: string, listId: string, itemId: string) => ['item', spaceId, listId, itemId] as const,
  invite: (token: string) => ['invite', token] as const,
}

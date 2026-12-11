import { api } from './client'
import type {
  InviteCreated, InvitePreview, Item, ItemDetail, ItemFields, ListDetail, ListFields, SpaceDetail, SpaceSummary,
} from './types'

const space = (spaceId: string) => `/spaces/${encodeURIComponent(spaceId)}`
const list = (spaceId: string, listId: string) => `${space(spaceId)}/lists/${encodeURIComponent(listId)}`
const item = (spaceId: string, listId: string, itemId: string) =>
  `${list(spaceId, listId)}/items/${encodeURIComponent(itemId)}`

export const spacesApi = {
  list: () => api<SpaceSummary[]>('GET', '/spaces'),
  create: (name: string) => api<SpaceDetail>('POST', '/spaces', { name }),
  get: (spaceId: string) => api<SpaceDetail>('GET', space(spaceId)),
  rename: (spaceId: string, name: string) => api<SpaceDetail>('PATCH', space(spaceId), { name }),
  leave: (spaceId: string, newOwnerId: string | null) =>
    api<void>('POST', `${space(spaceId)}/leave`, { newOwnerId }),
  createInvite: (spaceId: string) => api<InviteCreated>('POST', `${space(spaceId)}/invites`),
  previewInvite: (token: string) => api<InvitePreview>('GET', `/invites/${encodeURIComponent(token)}`),
  acceptInvite: (token: string) => api<SpaceDetail>('POST', `/invites/${encodeURIComponent(token)}/accept`),
}

export const listsApi = {
  create: (spaceId: string, fields: ListFields) => api<ListDetail>('POST', `${space(spaceId)}/lists`, fields),
  get: (spaceId: string, listId: string) => api<ListDetail>('GET', list(spaceId, listId)),
  /** Position within the space (afterListId null = to the top); `move` moves to another space. */
  reorder: (spaceId: string, listId: string, afterListId: string | null) =>
    api<void>('POST', `${list(spaceId, listId)}/reorder`, { afterListId }),
  update: (spaceId: string, listId: string, baseVersion: number, fields: ListFields) =>
    api<ListDetail>('PATCH', list(spaceId, listId), { baseVersion, ...fields }),
  remove: (spaceId: string, listId: string) => api<void>('DELETE', list(spaceId, listId)),
  move: (spaceId: string, listId: string, targetSpaceId: string) =>
    api<ListDetail>('POST', `${list(spaceId, listId)}/move`, { targetSpaceId }),
}

export const itemsApi = {
  create: (spaceId: string, listId: string, fields: Partial<ItemFields> & { title: string }) =>
    api<Item>('POST', `${list(spaceId, listId)}/items`, fields),
  get: (spaceId: string, listId: string, itemId: string) => api<ItemDetail>('GET', item(spaceId, listId, itemId)),
  update: (spaceId: string, listId: string, itemId: string, baseVersion: number, fields: ItemFields) =>
    api<Item>('PATCH', item(spaceId, listId, itemId), { baseVersion, ...fields }),
  setDone: (spaceId: string, listId: string, itemId: string, done: boolean) =>
    api<Item>('POST', `${item(spaceId, listId, itemId)}/done`, { done }),
  move: (spaceId: string, listId: string, itemId: string, afterItemId: string | null) =>
    api<void>('POST', `${item(spaceId, listId, itemId)}/move`, { afterItemId }),
  remove: (spaceId: string, listId: string, itemId: string) => api<void>('DELETE', item(spaceId, listId, itemId)),
  addImage: (spaceId: string, listId: string, itemId: string, image: Blob, thumbnail: Blob) => {
    const form = new FormData()
    form.append('image', image, 'image.jpg')
    form.append('thumbnail', thumbnail, 'thumbnail.jpg')
    return api<Item>('POST', `${item(spaceId, listId, itemId)}/images`, form)
  },
  removeImage: (spaceId: string, listId: string, itemId: string, imageId: string) =>
    api<Item>('DELETE', `${item(spaceId, listId, itemId)}/images/${encodeURIComponent(imageId)}`),
}

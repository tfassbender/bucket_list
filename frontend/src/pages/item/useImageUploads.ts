import { useEffect, useRef, useState } from 'react'
import { ApiError } from '../../api/client'
import { itemsApi } from '../../api/spaces'
import type { Item, ItemDetail } from '../../api/types'
import { prepareImage } from '../../lib/resizeImage'

/** Keep in sync with Item.MAX_IMAGES in the backend. */
export const MAX_IMAGES_PER_ITEM = 20

export interface PendingUpload {
  key: number
  /** Local preview of the picked file, shown while it is resized and uploaded. */
  previewUrl: string
  error: unknown
}

/**
 * Uploads picked photos one after another (resized in the browser first). Each one shows up as a pending
 * tile until the server has it; failed ones keep their tile with the error until dismissed.
 */
export function useImageUploads(detail: ItemDetail, onUploaded: (item: Item) => void) {
  const { spaceId, listId, item } = detail
  const [pending, setPending] = useState<PendingUpload[]>([])
  const queue = useRef<Promise<void>>(Promise.resolve())
  const nextKey = useRef(0)
  const previewUrls = useRef(new Set<string>())

  // Free the local previews when the page is left.
  useEffect(() => () => previewUrls.current.forEach((url) => URL.revokeObjectURL(url)), [])

  const room = MAX_IMAGES_PER_ITEM - item.images.length - pending.length

  /** Returns false if some files were skipped because the item would exceed the limit. */
  function add(files: File[]): boolean {
    for (const file of files.slice(0, Math.max(0, room))) {
      const upload: PendingUpload = { key: nextKey.current++, previewUrl: URL.createObjectURL(file), error: null }
      previewUrls.current.add(upload.previewUrl)
      setPending((current) => [...current, upload])
      queue.current = queue.current.then(() => send(upload, file))
    }
    return files.length <= room
  }

  async function send(upload: PendingUpload, file: File) {
    try {
      const prepared = await prepareImage(file).catch(() => {
        throw new ApiError(0, 'IMAGE_UNREADABLE', null)
      })
      onUploaded(await itemsApi.addImage(spaceId, listId, item.id, prepared.image, prepared.thumbnail))
      dismiss(upload)
    } catch (error) {
      setPending((current) => current.map((other) => (other.key === upload.key ? { ...other, error } : other)))
    }
  }

  function dismiss(upload: PendingUpload) {
    URL.revokeObjectURL(upload.previewUrl)
    previewUrls.current.delete(upload.previewUrl)
    setPending((current) => current.filter((other) => other.key !== upload.key))
  }

  return { pending, room, add, dismiss }
}

import { useRef, useState, type ChangeEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { itemsApi } from '../../api/spaces'
import type { Item, ItemDetail, ItemImage } from '../../api/types'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { useErrorText } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import { Lightbox } from './Lightbox'
import { MAX_IMAGES_PER_ITEM, useImageUploads, type PendingUpload } from './useImageUploads'
import styles from './Gallery.module.css'

interface ItemGalleryProps {
  detail: ItemDetail
  editing: boolean
  /** Called with the item the server returns after adding or removing an image. */
  onItemChange: (item: Item) => void
}

/** Thumbnails of the item's photos; edit mode adds upload and delete (doc/design.md, "Images"). */
export function ItemGallery({ detail, editing, onItemChange }: ItemGalleryProps) {
  const { t } = useTranslation()
  const { images } = detail.item
  const uploads = useImageUploads(detail, onItemChange)
  const lightbox = useLightboxIndex()
  const [toRemove, setToRemove] = useState<ItemImage | null>(null)
  const [limitHit, setLimitHit] = useState(false)

  if (!editing && images.length === 0) return null

  async function removeImage(image: ItemImage) {
    onItemChange(await itemsApi.removeImage(detail.spaceId, detail.listId, detail.item.id, image.id))
  }

  return (
    <section className={ui.section} data-testid="item-gallery">
      <h2 className={ui.sectionTitle}>{t('item.images.titleWithCount', { count: images.length })}</h2>
      <div className={styles.gallery}>
        {images.map((image, index) => (
          <div key={image.id} className={styles.thumb} data-testid="gallery-image">
            <button type="button" className={styles.thumbButton} onClick={() => lightbox.open(index)}
              aria-label={t('item.images.open', { n: index + 1 })}>
              <img className={styles.thumbImage} src={image.thumbnailUrl} alt="" loading="lazy" />
            </button>
            {editing && (
              <button type="button" className={`${styles.overlayButton} ${styles.remove}`} onClick={() => setToRemove(image)}
                aria-label={t('item.images.remove')} data-testid="gallery-image-remove">
                <Icon name="xmark" />
              </button>
            )}
          </div>
        ))}
        {uploads.pending.map((upload) => <PendingTile key={upload.key} upload={upload} onDismiss={uploads.dismiss} />)}
        {editing && uploads.room > 0 && <AddTile onFiles={(files) => setLimitHit(!uploads.add(files))} />}
      </div>
      {limitHit && <p className={ui.muted} role="status">{t('item.images.limit', { max: MAX_IMAGES_PER_ITEM })}</p>}
      {lightbox.index !== null && images[lightbox.index] && (
        <Lightbox images={images} index={lightbox.index} people={detail.people} onShow={lightbox.show}
          onClose={lightbox.close} />
      )}
      {toRemove && (
        <ConfirmDialog title={t('item.images.removeTitle')} message={t('item.images.removeMessage')}
          confirmLabel={t('common.delete')} onConfirm={() => removeImage(toRemove)} onClose={() => setToRemove(null)} />
      )}
    </section>
  )
}

function PendingTile({ upload, onDismiss }: { upload: PendingUpload; onDismiss: (upload: PendingUpload) => void }) {
  const { t } = useTranslation()
  const errorText = useErrorText()
  return (
    <div className={`${styles.thumb} ${styles.pending}`} data-testid="gallery-pending">
      <img className={styles.thumbImage} src={upload.previewUrl} alt="" />
      {upload.error ? (
        <div className={styles.pendingError}>
          <span role="alert">{errorText(upload.error)}</span>
          <button type="button" className={`${styles.overlayButton} ${styles.remove}`} onClick={() => onDismiss(upload)}
            aria-label={t('common.close')}>
            <Icon name="xmark" />
          </button>
        </div>
      ) : (
        <span className={styles.spinner} role="status" aria-label={t('item.images.uploading')}>
          <Icon name="spinner fa-spin" />
        </span>
      )}
    </div>
  )
}

/** A label around a hidden file input: on phones it offers the camera and the photo library. */
function AddTile({ onFiles }: { onFiles: (files: File[]) => void }) {
  const { t } = useTranslation()
  function onChange(event: ChangeEvent<HTMLInputElement>) {
    onFiles(Array.from(event.target.files ?? []))
    event.target.value = '' // picking the same photo again must fire another change
  }
  return (
    <label className={`${styles.thumb} ${styles.add}`}>
      <Icon name="camera" />
      {t('item.images.add')}
      <input type="file" accept="image/*" multiple className="visually-hidden" onChange={onChange}
        data-testid="gallery-add-input" />
    </label>
  )
}

/**
 * The open image lives in the history entry, so the phone's back button closes the lightbox instead of
 * leaving the item page. Previous/next replace the entry, so one "back" always closes it.
 */
function useLightboxIndex() {
  const location = useLocation()
  const navigate = useNavigate()
  const pushedHere = useRef(false)
  const state = (typeof location.state === 'object' && location.state) || {}
  const index = (state as { image?: unknown }).image
  const go = (image: number | undefined, replace: boolean) =>
    navigate(location.pathname, { state: { ...state, image }, replace })

  return {
    index: typeof index === 'number' ? index : null,
    open: (image: number) => {
      pushedHere.current = true
      go(image, false)
    },
    show: (image: number) => go(image, true),
    close: () => {
      // After a reload the entry was not pushed by this page, so going back would leave it.
      if (pushedHere.current) {
        pushedHere.current = false
        navigate(-1)
      } else {
        go(undefined, true)
      }
    },
  }
}

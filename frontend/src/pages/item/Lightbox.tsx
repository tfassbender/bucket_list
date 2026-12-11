import { useEffect, useRef, type PointerEvent } from 'react'
import { useTranslation } from 'react-i18next'
import type { ItemImage, People } from '../../api/types'
import { Icon } from '../../components/Icon'
import styles from './Gallery.module.css'

/** A horizontal swipe longer than this switches the image. */
const SWIPE_DISTANCE = 50

interface LightboxProps {
  images: ItemImage[]
  index: number
  people: People
  onShow: (index: number) => void
  onClose: () => void
}

/** Full-screen view of one image; previous/next by swipe, arrow keys or buttons, closed with × or Escape. */
export function Lightbox({ images, index, people, onShow, onClose }: LightboxProps) {
  const { t } = useTranslation()
  const swipeStart = useRef<number | null>(null)
  const image = images[index]
  const count = images.length
  const show = (offset: number) => onShow((index + offset + count) % count)

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose()
      else if (event.key === 'ArrowLeft') onShow((index - 1 + count) % count)
      else if (event.key === 'ArrowRight') onShow((index + 1) % count)
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [index, count, onShow, onClose])

  function onPointerUp(event: PointerEvent) {
    if (swipeStart.current === null) return
    const distance = event.clientX - swipeStart.current
    swipeStart.current = null
    if (count > 1 && Math.abs(distance) > SWIPE_DISTANCE) show(distance < 0 ? 1 : -1)
  }

  const name = people[image.createdBy] ?? t('common.someone')
  return (
    <div className={styles.lightbox} role="dialog" aria-modal="true" aria-label={t('item.images.title')}
      data-testid="lightbox">
      <button type="button" className={`${styles.overlayButton} ${styles.close}`} onClick={onClose}
        aria-label={t('item.images.close')} data-testid="lightbox-close">
        <Icon name="xmark" />
      </button>
      <img className={styles.lightboxImage} src={image.url} alt={t('item.images.alt', { n: index + 1 })}
        draggable={false} onPointerDown={(event) => { swipeStart.current = event.clientX }} onPointerUp={onPointerUp}
        data-testid="lightbox-image" />
      <div className={styles.lightboxBar}>
        <span data-testid="lightbox-counter">{t('item.images.counter', { n: index + 1, total: count, name })}</span>
        {count > 1 && (
          <span className={styles.lightboxNav}>
            <button type="button" className={styles.overlayButton} onClick={() => show(-1)}
              aria-label={t('item.images.previous')} data-testid="lightbox-previous">
              <Icon name="chevron-left" />
            </button>
            <button type="button" className={styles.overlayButton} onClick={() => show(1)}
              aria-label={t('item.images.next')} data-testid="lightbox-next">
              <Icon name="chevron-right" />
            </button>
          </span>
        )}
      </div>
    </div>
  )
}

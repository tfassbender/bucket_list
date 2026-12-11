import type { CSSProperties } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Item } from '../../api/types'
import { Icon } from '../../components/Icon'
import type { DragProps } from '../../components/SortableList'
import ui from '../../components/ui.module.css'
import { tagColor } from '../../lib/listStyle'
import styles from './ItemRow.module.css'

interface ItemRowProps {
  item: Item
  href: string
  editing: boolean
  onToggleDone: () => void
  onDelete: () => void
  drag?: DragProps
  /** Changed by someone else meanwhile (doc/sync.md, "Changed-meanwhile banner"). */
  changed?: boolean
}

/**
 * Read-only: check button and a link to the item page. Checking off is allowed outside edit mode because
 * it is the most frequent action on the phone. Edit mode adds the drag handle and delete.
 */
export function ItemRow({ item, href, editing, onToggleDone, onDelete, drag, changed = false }: ItemRowProps) {
  const { t } = useTranslation()
  const className = [styles.item, item.done && styles.done, changed && styles.changed, drag?.dragging && styles.dragging]
    .filter(Boolean).join(' ')
  return (
    <div className={className} data-testid="item-row" data-item-id={item.id} data-changed={changed || undefined}>
      {editing && drag && (
        <button type="button" ref={drag.handleRef} className={styles.handle} {...drag.handleProps}
          aria-label={t('item.dragHandle', { title: item.title })} data-testid="item-drag-handle">
          <Icon name="grip-vertical" />
        </button>
      )}
      <button type="button" className={styles.check} aria-pressed={item.done} onClick={onToggleDone}
        aria-label={t(item.done ? 'item.markOpen' : 'item.markDone', { title: item.title })} data-testid="item-checkbox">
        <Icon name="check" />
      </button>
      <Link className={styles.link} to={href} data-testid="item-link-row">
        <ItemBody item={item} />
        {!editing && <Icon name="chevron-right" className={styles.chevron} />}
      </Link>
      {editing && (
        <button type="button" className={styles.delete} onClick={onDelete}
          aria-label={t('item.delete', { title: item.title })} data-testid="item-delete">
          <Icon name="fa-regular fa-trash-can" />
        </button>
      )}
    </div>
  )
}

function ItemBody({ item }: { item: Item }) {
  const content = (
    <>
      <span className={styles.title} data-testid="item-title">{item.title}</span>
      {item.images.length > 0 && <PhotoCount count={item.images.length} />}
      {item.tags.length > 0 && (
        <span className={styles.tags}>
          {item.tags.map((tag) => (
            <span key={tag} className={ui.tag} style={{ '--tag': tagColor(tag) } as CSSProperties}>{tag}</span>
          ))}
        </span>
      )}
    </>
  )
  return <span className={styles.body}>{content}</span>
}

function PhotoCount({ count }: { count: number }) {
  const { t } = useTranslation()
  return (
    <span className={styles.photos} aria-label={t('item.images.rowCount', { count })} data-testid="item-photo-count">
      <Icon name="camera" /> {count}
    </span>
  )
}

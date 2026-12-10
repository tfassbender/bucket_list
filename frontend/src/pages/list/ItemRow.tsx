import type { CSSProperties, HTMLAttributes, Ref } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Item } from '../../api/types'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import { tagColor } from '../../lib/listStyle'
import styles from './ItemRow.module.css'

export interface DragProps {
  handleRef: Ref<HTMLButtonElement>
  handleProps: HTMLAttributes<HTMLButtonElement>
  dragging: boolean
}

interface ItemRowProps {
  item: Item
  href: string
  editing: boolean
  onToggleDone: () => void
  onDelete: () => void
  drag?: DragProps
}

/** Read-only: the whole row links to the item page. Edit mode: handle, check button, title link, delete. */
export function ItemRow({ item, href, editing, onToggleDone, onDelete, drag }: ItemRowProps) {
  const { t } = useTranslation()
  const className = [styles.item, item.done && styles.done, drag?.dragging && styles.dragging].filter(Boolean).join(' ')
  if (!editing) {
    return (
      <Link className={className} to={href} data-testid="item-row" data-item-id={item.id}>
        <span className={styles.check} role="img" aria-label={t(item.done ? 'item.statusDone' : 'item.statusOpen')}>
          <Icon name="check" />
        </span>
        <ItemBody item={item} />
        <Icon name="chevron-right" className={styles.chevron} />
      </Link>
    )
  }
  return (
    <div className={className} data-testid="item-row" data-item-id={item.id}>
      {drag && (
        <button type="button" ref={drag.handleRef} className={styles.handle} {...drag.handleProps}
          aria-label={t('item.dragHandle', { title: item.title })} data-testid="item-drag-handle">
          <Icon name="grip-vertical" />
        </button>
      )}
      <button type="button" className={styles.check} aria-pressed={item.done} onClick={onToggleDone}
        aria-label={t(item.done ? 'item.markOpen' : 'item.markDone', { title: item.title })} data-testid="item-checkbox">
        <Icon name="check" />
      </button>
      <Link className={styles.body} to={href}><ItemBody item={item} inner /></Link>
      <button type="button" className={styles.delete} onClick={onDelete}
        aria-label={t('item.delete', { title: item.title })} data-testid="item-delete">
        <Icon name="fa-regular fa-trash-can" />
      </button>
    </div>
  )
}

function ItemBody({ item, inner = false }: { item: Item; inner?: boolean }) {
  const content = (
    <>
      <span className={styles.title} data-testid="item-title">{item.title}</span>
      {item.tags.length > 0 && (
        <span className={styles.tags}>
          {item.tags.map((tag) => (
            <span key={tag} className={ui.tag} style={{ '--tag': tagColor(tag) } as CSSProperties}>{tag}</span>
          ))}
        </span>
      )}
    </>
  )
  return inner ? content : <span className={styles.body}>{content}</span>
}

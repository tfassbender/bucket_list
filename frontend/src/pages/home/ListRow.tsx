import type { CSSProperties } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { ListSummary } from '../../api/types'
import { Icon } from '../../components/Icon'
import type { DragProps } from '../../components/SortableList'
import { percent } from '../../components/ProgressBar'
import { colorVar, iconClass } from '../../lib/listStyle'
import styles from './ListRow.module.css'

interface ListRowProps {
  spaceId: string
  list: ListSummary
  /** Set in the home page's edit mode: the row gets a drag handle next to it. */
  drag?: DragProps
}

export function ListRow({ spaceId, list, drag }: ListRowProps) {
  const { t } = useTranslation()
  const style = { '--c': colorVar(list.color), '--p': `${percent(list.doneCount, list.itemCount)}%` } as CSSProperties
  if (!drag) return <ListCard spaceId={spaceId} list={list} style={style} />
  // The handle sits outside the link: a button inside an <a> is invalid HTML and would also open the list.
  return (
    <div className={`${styles.sortable} ${drag.dragging ? styles.dragging : ''}`} style={style}>
      <button type="button" ref={drag.handleRef} className={styles.handle} {...drag.handleProps}
        aria-label={t('home.dragHandle', { title: list.title })} data-testid="list-drag-handle">
        <Icon name="grip-vertical" />
      </button>
      <ListCard spaceId={spaceId} list={list} style={style} />
    </div>
  )
}

function ListCard({ spaceId, list, style }: { spaceId: string; list: ListSummary; style: CSSProperties }) {
  const { t } = useTranslation()
  const complete = list.itemCount > 0 && list.doneCount === list.itemCount
  return (
    <Link className={styles.row} style={style} to={`/spaces/${spaceId}/lists/${list.id}`} data-testid="list-row"
      data-list-id={list.id}>
      <span className={styles.icon}><i className={iconClass(list.icon)} aria-hidden="true" /></span>
      <span className={styles.body}>
        <span className={styles.title} data-testid="list-row-title">{list.title}</span>
        {list.description && <span className={styles.description}>{list.description}</span>}
      </span>
      <span className={styles.count} aria-label={t('list.progress', { done: list.doneCount, total: list.itemCount })}>
        {list.doneCount}/{list.itemCount}
        {complete && <> <Icon name="check" /></>}
      </span>
      <Icon name="chevron-right" className={styles.chevron} />
      <span className={styles.progress} aria-hidden="true" />
    </Link>
  )
}

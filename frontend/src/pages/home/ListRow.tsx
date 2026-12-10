import type { CSSProperties } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { ListSummary } from '../../api/types'
import { Icon } from '../../components/Icon'
import { percent } from '../../components/ProgressBar'
import { colorVar, iconClass } from '../../lib/listStyle'
import styles from './ListRow.module.css'

export function ListRow({ spaceId, list }: { spaceId: string; list: ListSummary }) {
  const { t } = useTranslation()
  const complete = list.itemCount > 0 && list.doneCount === list.itemCount
  const style = { '--c': colorVar(list.color), '--p': `${percent(list.doneCount, list.itemCount)}%` } as CSSProperties
  return (
    <Link className={styles.row} style={style} to={`/spaces/${spaceId}/lists/${list.id}`} data-testid="list-row"
      data-list-id={list.id}>
      <span className={styles.icon}><i className={iconClass(list.icon)} aria-hidden="true" /></span>
      <span className={styles.body}>
        <span className={styles.title}>{list.title}</span>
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

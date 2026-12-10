import { useTranslation } from 'react-i18next'
import type { ListDetail } from '../../api/types'
import { Icon } from '../../components/Icon'
import { iconClass } from '../../lib/listStyle'
import { spaceName } from '../home/spaceName'
import styles from './ListPage.module.css'

export function ListHeader({ detail }: { detail: ListDetail }) {
  const { t } = useTranslation()
  const { list } = detail
  const space = { name: detail.spaceName, personal: detail.spacePersonal }
  return (
    <section className={styles.head}>
      <div className={styles.icon}><i className={iconClass(list.icon)} aria-hidden="true" /></div>
      <div>
        <h1 className={styles.title} data-testid="list-title">{list.title}</h1>
        {list.description && <p className={styles.description}>{list.description}</p>}
        <span className={styles.spaceBadge}>
          <Icon name={detail.spacePersonal ? 'lock' : 'user-group'} /> {spaceName(space, t)}
        </span>
      </div>
    </section>
  )
}

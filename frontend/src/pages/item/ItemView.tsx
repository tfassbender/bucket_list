import type { CSSProperties, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { Item, People } from '../../api/types'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import { displayUrl, formatDate, formatLocalDate, isHttpUrl } from '../../lib/format'
import { tagColor } from '../../lib/listStyle'
import styles from './ItemPage.module.css'

/** The read-only item page. */
export function ItemView({ item, people }: { item: Item; people: People }) {
  const { t } = useTranslation()
  return (
    <>
      <h1 className={styles.title} data-testid="item-title">{item.title}</h1>
      <div className={styles.statusRow}>
        <span className={`${styles.status} ${item.done ? styles.statusDone : ''}`} data-testid="item-status">
          <Icon name={item.done ? 'circle-check' : 'fa-regular fa-circle'} />
          {t(item.done ? 'item.statusDone' : 'item.statusOpen')}
        </span>
        {item.tags.map((tag) => (
          <span key={tag} className={ui.tag} style={{ '--tag': tagColor(tag) } as CSSProperties}>{tag}</span>
        ))}
      </div>
      {item.notes && (
        <section className={ui.section}>
          <h2 className={ui.sectionTitle}>{t('item.fields.notes')}</h2>
          <p className={styles.notes} data-testid="item-notes">{item.notes}</p>
        </section>
      )}
      <section className={ui.section}>
        <h2 className={ui.sectionTitle}>{t('item.details')}</h2>
        <ItemFacts item={item} people={people} />
      </section>
    </>
  )
}

function ItemFacts({ item, people }: { item: Item; people: People }) {
  const { t, i18n } = useTranslation()
  const name = (userId: string | null) => (userId && people[userId]) || t('common.someone')
  return (
    <dl className={styles.facts}>
      {item.targetDate && (
        <Fact icon="fa-regular fa-calendar" label={t('item.fields.targetDate')}>
          {formatLocalDate(item.targetDate, i18n.language)}
          <small className={styles.small}>{t('item.fields.targetDate')}</small>
        </Fact>
      )}
      {item.location && <Fact icon="location-dot" label={t('item.fields.location')}>{item.location}</Fact>}
      {item.link && isHttpUrl(item.link) && (
        <Fact icon="link" label={t('item.fields.link')}>
          <a href={item.link} target="_blank" rel="noopener noreferrer" data-testid="item-link">{displayUrl(item.link)}</a>
        </Fact>
      )}
      {item.done && item.doneAt && (
        <Fact icon="circle-check" label={t('item.statusDone')}>
          {t('item.doneBy', { name: name(item.doneBy), date: formatDate(item.doneAt, i18n.language) })}
        </Fact>
      )}
      <Fact icon="fa-regular fa-user" label={t('item.attribution')}>
        {t('item.addedBy', { name: name(item.createdBy) })}
        <small className={styles.small}>
          {formatDate(item.createdAt, i18n.language)}
          {item.updatedAt !== item.createdAt &&
            ` · ${t('item.changedBy', { name: name(item.updatedBy), date: formatDate(item.updatedAt, i18n.language) })}`}
        </small>
      </Fact>
    </dl>
  )
}

function Fact({ icon, label, children }: { icon: string; label: string; children: ReactNode }) {
  return (
    <div className={styles.fact}>
      <dt><Icon name={icon} /><span className="visually-hidden">{label}</span></dt>
      <dd>{children}</dd>
    </div>
  )
}

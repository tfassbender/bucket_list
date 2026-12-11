import { useTranslation } from 'react-i18next'
import type { People } from '../api/types'
import type { Changes } from '../sync/changes'
import { Icon } from './Icon'
import styles from './ChangedBanner.module.css'

interface ChangedBannerProps {
  changes: Changes
  people: People
  /** Which page it is on, for the wording ("diese Liste" / "diesen Eintrag"). */
  subject: 'list' | 'item'
  onDismiss: () => void
}

/** Tells the user that someone else changed what they are looking at (doc/sync.md). */
export function ChangedBanner({ changes, people, subject, onDismiss }: ChangedBannerProps) {
  const { t, i18n } = useTranslation()
  const names = changes.authors.map((userId) => people[userId] ?? t('common.someone'))
  const message = names.length > 0
    ? t(`sync.changedBy.${subject}`, {
      names: new Intl.ListFormat(i18n.language, { type: 'conjunction' }).format(names),
      count: names.length,
    })
    : t(`sync.changed.${subject}`)
  return (
    <div className={styles.banner} role="status" data-testid="changed-banner">
      <Icon name="arrows-rotate" />
      <span className={styles.text}>{message}</span>
      <button type="button" className={styles.dismiss} onClick={onDismiss} aria-label={t('sync.dismiss')}
        data-testid="changed-banner-dismiss">
        <Icon name="xmark" />
      </button>
    </div>
  )
}

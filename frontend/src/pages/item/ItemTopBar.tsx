import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { ItemDetail } from '../../api/types'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import { OPEN_IN_EDIT_MODE } from '../../lib/editState'
import { iconClass } from '../../lib/listStyle'
import styles from './ItemPage.module.css'

interface ItemTopBarProps {
  detail: ItemDetail
  backToEditMode: boolean
  editing: boolean
  onEdit: () => void
  onDone: () => void
}

/** Back to the list (named with its icon, as in the mockup) and the read-only/edit switch. */
export function ItemTopBar({ detail, backToEditMode, editing, onEdit, onDone }: ItemTopBarProps) {
  const { t } = useTranslation()
  return (
    <header className={ui.topbar}>
      <Link className={ui.backPill} to={`/spaces/${detail.spaceId}/lists/${detail.listId}`}
        state={backToEditMode ? OPEN_IN_EDIT_MODE : undefined}
        aria-label={t('item.backToList', { title: detail.listTitle })} data-testid="back-button">
        <Icon name="arrow-left" />
        <span className={styles.dot}><i className={iconClass(detail.listIcon)} aria-hidden="true" /></span>
        <span className={ui.backPillText}>{detail.listTitle}</span>
      </Link>
      {editing ? (
        <button type="button" className={ui.doneButton} onClick={onDone} data-testid="edit-done">
          <Icon name="check" /> {t('common.done')}
        </button>
      ) : (
        <button type="button" className={ui.iconButton} onClick={onEdit} aria-label={t('common.edit')}
          data-testid="edit-toggle">
          <Icon name="pen" />
        </button>
      )}
    </header>
  )
}

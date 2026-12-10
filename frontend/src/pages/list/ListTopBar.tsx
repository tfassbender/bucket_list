import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'

interface ListTopBarProps {
  editing: boolean
  onEdit: () => void
  onDone: () => void
  backTo?: string
  backLabel?: string
}

/** Back button plus the read-only/edit switch shared by the list and item pages. */
export function EditTopBar({ editing, onEdit, onDone, backTo = '/', backLabel }: ListTopBarProps) {
  const { t } = useTranslation()
  return (
    <header className={ui.topbar}>
      <Link className={ui.iconButton} to={backTo} aria-label={backLabel ?? t('common.back')} data-testid="back-button">
        <Icon name="arrow-left" />
      </Link>
      <div className={ui.topbarActions}>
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
      </div>
    </header>
  )
}

export const ListTopBar = EditTopBar

import { useTranslation } from 'react-i18next'
import { Dialog, DialogText } from './Dialog'
import ui from './ui.module.css'

interface ConflictDialogProps {
  changedBy: string
  onKeepMine: () => void
  onTakeTheirs: () => void
  onClose: () => void
}

/** Shown when the user and someone else changed the same field (doc/sync.md, "Handling a conflict"). */
export function ConflictDialog({ changedBy, onKeepMine, onTakeTheirs, onClose }: ConflictDialogProps) {
  const { t } = useTranslation()
  return (
    <Dialog title={t('conflict.title')} onClose={onClose} testId="conflict-dialog">
      <DialogText>{t('conflict.message', { name: changedBy })}</DialogText>
      <div className={ui.formActions}>
        <button type="button" className={ui.button} onClick={onTakeTheirs} data-testid="conflict-take-theirs">
          {t('conflict.takeTheirs')}
        </button>
        <button type="button" className={ui.primary} onClick={onKeepMine} data-testid="conflict-keep-mine">
          {t('conflict.keepMine')}
        </button>
      </div>
    </Dialog>
  )
}

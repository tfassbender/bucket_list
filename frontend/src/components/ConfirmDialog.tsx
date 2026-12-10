import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Dialog, DialogText } from './Dialog'
import { ErrorMessage } from './ErrorMessage'
import ui from './ui.module.css'

interface ConfirmDialogProps {
  title: string
  message: string
  confirmLabel: string
  onConfirm: () => Promise<unknown> | void
  onClose: () => void
}

/** Every delete goes through this dialog (doc/accounts_and_sharing.md, "Deleting"). */
export function ConfirmDialog({ title, message, confirmLabel, onConfirm, onClose }: ConfirmDialogProps) {
  const { t } = useTranslation()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>(null)

  async function confirm() {
    setBusy(true)
    setError(null)
    try {
      await onConfirm()
      onClose()
    } catch (caught) {
      setError(caught)
      setBusy(false)
    }
  }

  return (
    <Dialog title={title} onClose={onClose} testId="confirm-dialog">
      <DialogText>{message}</DialogText>
      <ErrorMessage error={error} />
      <div className={ui.formActions}>
        <button type="button" className={ui.button} onClick={onClose} data-testid="confirm-dialog-cancel">
          {t('common.cancel')}
        </button>
        <button type="button" className={ui.danger} onClick={confirm} disabled={busy} data-testid="confirm-dialog-confirm">
          {confirmLabel}
        </button>
      </div>
    </Dialog>
  )
}

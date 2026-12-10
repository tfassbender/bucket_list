import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { spacesApi } from '../../api/spaces'
import type { SpaceDetail } from '../../api/types'
import { Dialog } from '../../components/Dialog'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'

interface CreateSpaceDialogProps {
  onCreated: (space: SpaceDetail) => void
  onClose: () => void
}

export function CreateSpaceDialog({ onCreated, onClose }: CreateSpaceDialogProps) {
  const { t } = useTranslation()
  const [name, setName] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    try {
      onCreated(await spacesApi.create(name))
    } catch (caught) {
      setError(caught)
      setBusy(false)
    }
  }

  return (
    <Dialog title={t('space.createTitle')} onClose={onClose}>
      <form className={ui.panel} onSubmit={submit}>
        <div className={ui.field}>
          <label className={ui.fieldLabel} htmlFor="create-space-name">{t('space.name')}</label>
          <input id="create-space-name" className={ui.input} value={name} maxLength={50} autoFocus
            onChange={(event) => setName(event.target.value)} data-testid="create-space-name" />
        </div>
        <ErrorMessage error={error} />
        <div className={ui.formActions}>
          <button type="button" className={ui.button} onClick={onClose}>{t('common.cancel')}</button>
          <button type="submit" className={ui.primary} disabled={busy} data-testid="create-space-submit">
            {t('common.create')}
          </button>
        </div>
      </form>
    </Dialog>
  )
}

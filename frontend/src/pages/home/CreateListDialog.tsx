import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { listsApi } from '../../api/spaces'
import type { ListDetail, ListFields } from '../../api/types'
import { Dialog } from '../../components/Dialog'
import { ErrorMessage } from '../../components/ErrorMessage'
import { ListFieldsEditor } from '../../components/ListFieldsEditor'
import ui from '../../components/ui.module.css'
import { emptyToNull } from '../../lib/format'

interface CreateListDialogProps {
  spaceId: string
  onCreated: (list: ListDetail) => void
  onClose: () => void
}

const INITIAL: ListFields = { title: '', description: '', icon: 'star', color: 'sky' }

export function CreateListDialog({ spaceId, onCreated, onClose }: CreateListDialogProps) {
  const { t } = useTranslation()
  const [fields, setFields] = useState<ListFields>(INITIAL)
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    try {
      onCreated(await listsApi.create(spaceId, { ...fields, description: emptyToNull(fields.description ?? '') }))
    } catch (caught) {
      setError(caught)
      setBusy(false)
    }
  }

  return (
    <Dialog title={t('list.createTitle')} onClose={onClose}>
      <form className={ui.panel} onSubmit={submit}>
        <ListFieldsEditor value={fields} onChange={(field, value) => setFields({ ...fields, [field]: value })} />
        <ErrorMessage error={error} />
        <div className={ui.formActions}>
          <button type="button" className={ui.button} onClick={onClose}>{t('common.cancel')}</button>
          <button type="submit" className={ui.primary} disabled={busy} data-testid="list-form-submit">
            {t('common.create')}
          </button>
        </div>
      </form>
    </Dialog>
  )
}

import { useTranslation } from 'react-i18next'
import type { SaveStatus as Status } from '../sync/useAutoSavedDraft'
import ui from './ui.module.css'

/** A small "Saving … / Saved" hint for autosaved forms; errors are shown by the page's ErrorMessage. */
export function SaveStatus({ status }: { status: Status }) {
  const { t } = useTranslation()
  if (status === 'idle' || status === 'error') return null
  const label = status === 'saved' ? t('common.saved') : t('common.saving')
  return <span className={ui.saveStatus} role="status" data-testid="save-status" data-status={status}>{label}</span>
}

import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { queryKeys } from '../../api/queryKeys'
import { spacesApi } from '../../api/spaces'
import type { SpaceDetail } from '../../api/types'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'
import styles from './SpaceSettingsPage.module.css'

export function RenameSection({ space }: { space: SpaceDetail }) {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const [name, setName] = useState(space.name)
  const [error, setError] = useState<unknown>(null)
  const [saved, setSaved] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    try {
      const renamed = await spacesApi.rename(space.id, name)
      queryClient.setQueryData(queryKeys.space(space.id), renamed)
      void queryClient.invalidateQueries({ queryKey: queryKeys.spaces })
      setSaved(true)
    } catch (caught) {
      setError(caught)
    }
  }

  return (
    <section className={ui.section}>
      <form className={ui.field} onSubmit={submit}>
        <label className={ui.fieldLabel} htmlFor="space-name">{t('space.name')}</label>
        <div className={styles.renameRow}>
          <input id="space-name" className={ui.input} value={name} maxLength={50}
            onChange={(event) => { setName(event.target.value); setSaved(false) }} data-testid="space-name-input" />
          <button type="submit" className={ui.primary} disabled={name.trim() === space.name}
            data-testid="space-rename-submit">
            {t('common.save')}
          </button>
        </div>
        {saved && <span className={ui.muted} role="status">{t('common.saved')}</span>}
        <ErrorMessage error={error} />
      </form>
    </section>
  )
}

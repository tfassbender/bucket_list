import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import styles from './QuickAdd.module.css'

/**
 * One field and Enter (doc/design.md, "Fast capture"); the caller then opens the new item for details.
 * An empty field still adds an item, with a default title that is replaced on the item page.
 */
export function QuickAdd({ onAdd }: { onAdd: (title: string) => Promise<unknown> }) {
  const { t } = useTranslation()
  const [title, setTitle] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (busy) return
    setBusy(true)
    setError(null)
    try {
      await onAdd(title.trim() || t('item.defaultTitle'))
      setTitle('')
    } catch (caught) {
      setError(caught)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <form className={styles.quickAdd} onSubmit={submit}>
        <input className={styles.input} value={title} maxLength={200} placeholder={t('list.quickAddPlaceholder')}
          aria-label={t('list.quickAddLabel')} onChange={(event) => setTitle(event.target.value)}
          data-testid="quick-add-input" />
        <button type="submit" className={styles.submit} aria-label={t('common.add')} data-testid="quick-add-submit">
          <Icon name="plus" />
        </button>
      </form>
      <ErrorMessage error={error} />
    </>
  )
}

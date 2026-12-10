import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { ErrorMessage } from './ErrorMessage'
import ui from './ui.module.css'

/** Shown when a page's data is gone (deleted meanwhile, or the user left the space), with the way back. */
export function NotFoundNotice({ error, backTo }: { error: unknown; backTo: string }) {
  const { t } = useTranslation()
  return (
    <main className={ui.page}>
      <div className={ui.panel}>
        <ErrorMessage error={error} />
        <Link className={ui.button} to={backTo} data-testid="not-found-back">{t('common.back')}</Link>
      </div>
    </main>
  )
}

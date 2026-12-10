import { useTranslation } from 'react-i18next'
import ui from './ui.module.css'

export function Loading() {
  const { t } = useTranslation()
  return (
    <main className={ui.page}>
      <p className={ui.muted} role="status">
        {t('common.loading')}
      </p>
    </main>
  )
}

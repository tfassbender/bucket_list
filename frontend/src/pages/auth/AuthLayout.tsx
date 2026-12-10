import type { FormEvent, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import ui from '../../components/ui.module.css'
import styles from './AuthLayout.module.css'

interface AuthLayoutProps {
  title: string
  children: ReactNode
  links?: ReactNode
  onSubmit?: (event: FormEvent<HTMLFormElement>) => void
}

/** Frame of the logged-out pages: brand, a card with the form, links below. */
export function AuthLayout({ title, children, links, onSubmit }: AuthLayoutProps) {
  const { t } = useTranslation()
  return (
    <main className={styles.page}>
      <div className={styles.brand}>
        <i className={`fa-solid fa-mountain-sun ${styles.brandIcon}`} aria-hidden="true" /> {t('app.name')}
      </div>
      <form className={styles.card} onSubmit={onSubmit} noValidate>
        <h1 className={styles.title}>{title}</h1>
        {children}
      </form>
      {links && <div className={styles.links}>{links}</div>}
    </main>
  )
}

export function AuthInfo({ children }: { children: ReactNode }) {
  return <p className={styles.info}>{children}</p>
}

interface TextFieldProps {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  type?: string
  autoComplete?: string
  testId?: string
}

export function TextField({ id, label, value, onChange, type = 'text', autoComplete, testId }: TextFieldProps) {
  return (
    <div className={ui.field}>
      <label className={ui.fieldLabel} htmlFor={id}>{label}</label>
      <input id={id} className={ui.input} type={type} value={value} autoComplete={autoComplete}
        onChange={(event) => onChange(event.target.value)} data-testid={testId} />
    </div>
  )
}

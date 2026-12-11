import { useId, type CSSProperties } from 'react'
import { useTranslation } from 'react-i18next'
import type { ListFields } from '../api/types'
import { colorVar, iconClass, LIST_COLORS, LIST_ICONS } from '../lib/listStyle'
import styles from './ListFieldsEditor.module.css'
import ui from './ui.module.css'

interface ListFieldsEditorProps {
  value: ListFields
  onChange: <K extends keyof ListFields>(field: K, value: ListFields[K]) => void
}

/** Title, description, icon and color of a list; used when creating and when editing a list. */
export function ListFieldsEditor({ value, onChange }: ListFieldsEditorProps) {
  const { t } = useTranslation()
  const titleId = useId()
  const descriptionId = useId()
  return (
    <>
      <div className={ui.field}>
        <label className={ui.fieldLabel} htmlFor={titleId}>{t('list.fields.title')}</label>
        <input id={titleId} className={ui.input} value={value.title} maxLength={100} required
          onChange={(event) => onChange('title', event.target.value)} data-testid="list-form-title" />
      </div>
      <div className={ui.field}>
        <label className={ui.fieldLabel} htmlFor={descriptionId}>{t('list.fields.description')}</label>
        <textarea id={descriptionId} className={ui.input} value={value.description ?? ''} maxLength={2000}
          onChange={(event) => onChange('description', event.target.value)} data-testid="list-form-description" />
      </div>
      <IconPicker icon={value.icon} onSelect={(icon) => onChange('icon', icon)} />
      <ColorPicker color={value.color} onSelect={(color) => onChange('color', color)} />
    </>
  )
}

function IconPicker({ icon, onSelect }: { icon: string; onSelect: (icon: string) => void }) {
  const { t } = useTranslation()
  return (
    <div className={ui.field} role="group" aria-label={t('list.fields.icon')}>
      <span className={ui.fieldLabel}>{t('list.fields.icon')}</span>
      <div className={styles.iconGrid}>
        {LIST_ICONS.map((name) => (
          <button key={name} type="button" className={styles.iconChoice} aria-pressed={name === icon}
            aria-label={t(`list.icons.${name}`)} onClick={() => onSelect(name)} data-testid={`icon-choice-${name}`}>
            <i className={iconClass(name)} aria-hidden="true" />
          </button>
        ))}
      </div>
    </div>
  )
}

function ColorPicker({ color, onSelect }: { color: string; onSelect: (color: string) => void }) {
  const { t } = useTranslation()
  return (
    <div className={ui.field} role="group" aria-label={t('list.fields.color')}>
      <span className={ui.fieldLabel}>{t('list.fields.color')}</span>
      <div className={styles.swatches}>
        {LIST_COLORS.map((name) => (
          <button key={name} type="button" className={styles.swatch} aria-pressed={name === color}
            style={{ '--swatch': colorVar(name) } as CSSProperties} aria-label={t(`list.colors.${name}`)}
            onClick={() => onSelect(name)} data-testid={`color-choice-${name}`} />
        ))}
      </div>
    </div>
  )
}

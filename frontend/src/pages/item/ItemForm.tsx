import { useEffect, useId, useRef, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { Item } from '../../api/types'
import { Icon } from '../../components/Icon'
import { TagEditor } from '../../components/TagEditor'
import ui from '../../components/ui.module.css'
import type { ItemDraft } from './useItemEditor'
import styles from './ItemPage.module.css'

interface ItemFormProps {
  item: Item
  draft: ItemDraft
  onChange: <K extends keyof ItemDraft>(field: K, value: ItemDraft[K]) => void
  onToggleDone: () => void
  onDelete: () => void
  /** Focuses and selects the title, so typing replaces a default title. */
  selectTitle?: boolean
  /** The photo section; images are saved on their own, not with the fields. */
  gallery?: ReactNode
}

/** Edit mode of the item page. Check-off is sent at once; the other fields are saved with "Fertig". */
export function ItemForm({ item, draft, onChange, onToggleDone, onDelete, selectTitle = false, gallery }: ItemFormProps) {
  const { t } = useTranslation()
  const id = useId()
  return (
    <>
      <button type="button" className={styles.toggleDone} onClick={onToggleDone} data-testid="item-toggle-done">
        <Icon name={item.done ? 'rotate-left' : 'check'} /> {t(item.done ? 'item.markOpenAction' : 'item.markDoneAction')}
      </button>
      <div className={styles.form}>
        <TextInput id={`${id}-title`} label={t('item.fields.title')} value={draft.title} maxLength={200}
          className={styles.titleInput} onChange={(value) => onChange('title', value)} testId="item-form-title"
          autoSelect={selectTitle} />
        <div className={ui.field}>
          <label className={ui.fieldLabel} htmlFor={`${id}-tags`}>{t('item.fields.tags')}</label>
          <TagEditor id={`${id}-tags`} tags={draft.tags} onChange={(tags) => onChange('tags', tags)} />
        </div>
        <div className={ui.field}>
          <label className={ui.fieldLabel} htmlFor={`${id}-notes`}>{t('item.fields.notes')}</label>
          <textarea id={`${id}-notes`} className={ui.input} value={draft.notes} maxLength={20000}
            onChange={(event) => onChange('notes', event.target.value)} data-testid="item-form-notes" />
        </div>
        <div className={styles.twoCol}>
          <TextInput id={`${id}-date`} label={t('item.fields.targetDate')} type="date" value={draft.targetDate}
            onChange={(value) => onChange('targetDate', value)} testId="item-form-target-date" />
          <TextInput id={`${id}-location`} label={t('item.fields.location')} value={draft.location} maxLength={1000}
            onChange={(value) => onChange('location', value)} testId="item-form-location" />
        </div>
        <TextInput id={`${id}-link`} label={t('item.fields.link')} type="url" value={draft.link} maxLength={2000}
          placeholder="https://" onChange={(value) => onChange('link', value)} testId="item-form-link" />
      </div>
      {gallery}
      <div className={styles.deleteRow}>
        <button type="button" className={ui.danger} onClick={onDelete} data-testid="item-delete">
          <Icon name="fa-regular fa-trash-can" /> {t('item.deleteAction')}
        </button>
      </div>
    </>
  )
}

interface TextInputProps {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  type?: string
  maxLength?: number
  placeholder?: string
  className?: string
  testId: string
  autoSelect?: boolean
}

function TextInput({ id, label, value, onChange, type = 'text', maxLength, placeholder, className, testId,
  autoSelect = false }: TextInputProps) {
  const inputRef = useRef<HTMLInputElement>(null)
  // Only when the input appears, not on every change, or typing would keep selecting the text.
  useEffect(() => {
    if (autoSelect) inputRef.current?.select()
  }, [autoSelect])
  return (
    <div className={ui.field}>
      <label className={ui.fieldLabel} htmlFor={id}>{label}</label>
      <input ref={inputRef} id={id} className={className ? `${ui.input} ${className}` : ui.input} type={type} value={value}
        maxLength={maxLength} placeholder={placeholder} onChange={(event) => onChange(event.target.value)}
        data-testid={testId} />
    </div>
  )
}

import { useState, type CSSProperties, type KeyboardEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { tagColor } from '../lib/listStyle'
import styles from './TagEditor.module.css'
import ui from './ui.module.css'

const MAX_TAGS = 10
const MAX_TAG_LENGTH = 30

/** Adds a tag unless it is empty or already there (ignoring case, as the server does). */
export function addTag(tags: string[], candidate: string): string[] {
  const tag = candidate.trim().replace(/^#/, '').slice(0, MAX_TAG_LENGTH)
  if (!tag || tags.length >= MAX_TAGS) return tags
  if (tags.some((existing) => existing.toLowerCase() === tag.toLowerCase())) return tags
  return [...tags, tag]
}

interface TagEditorProps {
  id: string
  tags: string[]
  onChange: (tags: string[]) => void
}

/** Tags are added with Enter or a comma, removed with their x button or Backspace in the empty input. */
export function TagEditor({ id, tags, onChange }: TagEditorProps) {
  const { t } = useTranslation()
  const [input, setInput] = useState('')

  function commit() {
    onChange(addTag(tags, input))
    setInput('')
  }

  function onKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    if (event.key === 'Enter' || event.key === ',') {
      event.preventDefault()
      commit()
    } else if (event.key === 'Backspace' && input === '' && tags.length > 0) {
      onChange(tags.slice(0, -1))
    }
  }

  return (
    <div className={styles.editor}>
      {tags.map((tag) => (
        <span key={tag} className={`${ui.tag} ${styles.tag}`} style={{ '--tag': tagColor(tag) } as CSSProperties}>
          {tag}
          <button type="button" className={styles.remove} aria-label={t('item.removeTag', { tag })}
            onClick={() => onChange(tags.filter((other) => other !== tag))}>
            <i className="fa-solid fa-xmark" aria-hidden="true" />
          </button>
        </span>
      ))}
      <input id={id} className={styles.input} value={input} placeholder={t('item.addTagPlaceholder')}
        onChange={(event) => setInput(event.target.value)} onKeyDown={onKeyDown} onBlur={commit}
        data-testid="item-form-tags" />
    </div>
  )
}

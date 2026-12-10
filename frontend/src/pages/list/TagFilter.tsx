import { useTranslation } from 'react-i18next'
import type { Item } from '../../api/types'
import styles from './TagFilter.module.css'

/** All tags of a list, sorted, each with the number of items carrying it. */
export function tagCounts(items: Item[]): [string, number][] {
  const counts = new Map<string, number>()
  for (const tag of items.flatMap((item) => item.tags)) counts.set(tag, (counts.get(tag) ?? 0) + 1)
  return [...counts.entries()].sort(([a], [b]) => a.localeCompare(b))
}

interface TagFilterProps {
  items: Item[]
  selected: string | null
  onSelect: (tag: string | null) => void
}

export function TagFilter({ items, selected, onSelect }: TagFilterProps) {
  const { t } = useTranslation()
  const tags = tagCounts(items)
  if (tags.length === 0) return null
  return (
    <div className={styles.filters} role="group" aria-label={t('list.filterLabel')}>
      <button type="button" className={styles.filter} aria-pressed={selected === null} onClick={() => onSelect(null)}
        data-testid="tag-filter-all">
        {t('list.filterAll', { count: items.length })}
      </button>
      {tags.map(([tag, count]) => (
        <button key={tag} type="button" className={styles.filter} aria-pressed={selected === tag}
          onClick={() => onSelect(selected === tag ? null : tag)} data-testid="tag-filter" data-tag={tag}>
          #{tag} ({count})
        </button>
      ))}
    </div>
  )
}

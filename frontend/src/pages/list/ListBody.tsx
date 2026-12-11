import { useState } from 'react'
import { Trans, useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import type { Item, ListDetail } from '../../api/types'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { SortableList, type DragProps } from '../../components/SortableList'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import { OPEN_IN_EDIT_MODE } from '../../lib/editState'
import { ProgressBar } from '../../components/ProgressBar'
import { ItemRow } from './ItemRow'
import { QuickAdd } from './QuickAdd'
import { TagFilter } from './TagFilter'
import { useItemActions } from './useItemActions'
import listStyles from './ItemList.module.css'
import styles from './ListPage.module.css'

interface ListBodyProps {
  detail: ListDetail
  editing: boolean
  /** Items someone else changed since the user last saw the list; highlighted until the banner is closed. */
  changedIds: string[]
}

/** Progress, quick add, tag filter, the open items and the collapsible done section. */
export function ListBody({ detail, editing, changedIds }: ListBodyProps) {
  const { t } = useTranslation()
  const { spaceId, list } = detail
  const navigate = useNavigate()
  const actions = useItemActions(spaceId, list.id)
  const [tag, setTag] = useState<string | null>(null)
  const [showDone, setShowDone] = useState(false)
  const [toDelete, setToDelete] = useState<Item | null>(null)
  const [error, setError] = useState<unknown>(null)

  const visible = tag ? list.items.filter((item) => item.tags.includes(tag)) : list.items
  const open = visible.filter((item) => !item.done)
  const done = visible.filter((item) => item.done)
  const report = (promise: Promise<void>) => promise.then(() => setError(null), setError)

  const itemPath = (itemId: string) => `/spaces/${spaceId}/lists/${list.id}/items/${itemId}`
  // A new item usually gets details next, so it opens right away in edit mode.
  async function addAndOpen(title: string): Promise<void> {
    const item = await actions.add(title)
    navigate(itemPath(item.id), { state: OPEN_IN_EDIT_MODE })
  }

  const renderItem = (item: Item, drag?: DragProps) => (
    <ItemRow item={item} href={itemPath(item.id)} editing={editing} drag={drag} changed={changedIds.includes(item.id)}
      onToggleDone={() => report(actions.setDone(item, !item.done))} onDelete={() => setToDelete(item)} />
  )
  // Reordering a filtered view would be ambiguous, so drag handles only appear on the unfiltered list.
  const sortable = editing && tag === null

  return (
    <>
      <div className={styles.progress}>
        <ProgressBar done={list.doneCount} total={list.itemCount} fill="var(--list)" />
        <span className={styles.progressLabel} data-testid="list-progress">
          <Trans i18nKey="list.progressLabel" values={{ done: list.doneCount, total: list.itemCount }}
            components={{ b: <b /> }} />
        </span>
      </div>
      {editing && <QuickAdd onAdd={addAndOpen} />}
      <ErrorMessage error={error} />
      <TagFilter items={list.items} selected={tag} onSelect={setTag} />
      {list.items.length === 0 && <p className={styles.empty}>{t(editing ? 'list.emptyEditing' : 'list.empty')}</p>}
      {sortable ? (
        <SortableList items={open} renderItem={renderItem} className={listStyles.items}
          onMove={(itemId, afterItemId) => report(actions.move(itemId, afterItemId))} />
      ) : (
        <ul className={listStyles.items}>{open.map((item) => <li key={item.id}>{renderItem(item)}</li>)}</ul>
      )}
      {done.length > 0 && (
        <>
          <button type="button" className={styles.doneToggle} aria-expanded={showDone}
            onClick={() => setShowDone(!showDone)} data-testid="done-section-toggle">
            <Icon name="chevron-down" className={styles.toggleIcon} /> {t('list.doneSection', { count: done.length })}
          </button>
          {showDone && <ul className={listStyles.items}>{done.map((item) => <li key={item.id}>{renderItem(item)}</li>)}</ul>}
        </>
      )}
      {toDelete && (
        <ConfirmDialog title={t('item.deleteTitle')} message={t('item.deleteMessage', { title: toDelete.title })}
          confirmLabel={t('common.delete')} onConfirm={() => actions.remove(toDelete.id)} onClose={() => setToDelete(null)} />
      )}
    </>
  )
}

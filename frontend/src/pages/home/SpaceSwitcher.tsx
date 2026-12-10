import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { SpaceSummary } from '../../api/types'
import { AvatarStack } from '../../components/Avatar'
import { Icon } from '../../components/Icon'
import { spaceName } from './spaceName'
import styles from './SpaceSwitcher.module.css'

interface SpaceSwitcherProps {
  spaces: SpaceSummary[]
  current: SpaceSummary
  onSelect: (spaceId: string) => void
  onCreateSpace: () => void
  onInvite: () => void
  onSettings: () => void
}

/** Bottom sheet on phones, dropdown on desktop (doc/design.md, "Space switcher"). */
export function SpaceSwitcher({ spaces, current, onSelect, onCreateSpace, onInvite, onSettings }: SpaceSwitcherProps) {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const run = (action: () => void) => () => {
    setOpen(false)
    action()
  }

  return (
    <div className={styles.switcher}>
      <button type="button" className={styles.summary} aria-expanded={open} aria-haspopup="true"
        onClick={() => setOpen(!open)} data-testid="space-switcher">
        <SpaceLead space={current} />
        <span className={styles.label}>
          <span className={styles.eyebrow}>{t('space.eyebrow')}</span>
          <span className={styles.name} data-testid="current-space-name">{spaceName(current, t)}</span>
        </span>
        <Icon name="chevron-down" className={styles.caret} />
      </button>
      {open && (
        <>
          <div className={styles.backdrop} onClick={() => setOpen(false)} aria-hidden="true" />
          <div className={styles.panel} role="menu" aria-label={t('space.switch')}>
            <div className={styles.grip} aria-hidden="true" />
            <p className={styles.title}>{t('space.switch')}</p>
            <ul className={styles.spaces}>
              {spaces.map((space) => (
                <li key={space.id}>
                  <SpaceOption space={space} current={space.id === current.id} onSelect={run(() => onSelect(space.id))} />
                </li>
              ))}
            </ul>
            <div className={styles.actions}>
              <SwitcherAction icon="plus" label={t('space.create')} onClick={run(onCreateSpace)} testId="create-space-button" />
              {!current.personal && (
                <SwitcherAction icon="user-plus" label={t('space.invite')} onClick={run(onInvite)} testId="invite-members-button" />
              )}
              <SwitcherAction icon="gear" label={t('space.settings')} onClick={run(onSettings)} testId="space-settings-button" />
            </div>
          </div>
        </>
      )}
    </div>
  )
}

function SpaceLead({ space }: { space: SpaceSummary }) {
  if (!space.personal) return <span className={styles.lead}><AvatarStack members={space.members} /></span>
  return (
    <span className={styles.lead}>
      <span className={styles.spaceIcon}><Icon name="lock" /></span>
    </span>
  )
}

function SpaceOption({ space, current, onSelect }: { space: SpaceSummary; current: boolean; onSelect: () => void }) {
  const { t } = useTranslation()
  const who = space.personal ? t('space.onlyYou') : t('space.memberCount', { count: space.members.length })
  return (
    <button type="button" role="menuitem" className={`${styles.space} ${current ? styles.current : ''}`}
      onClick={onSelect} data-testid="space-option" data-space-id={space.id} aria-current={current}>
      <SpaceLead space={space} />
      <span className={styles.body}>
        <span className={styles.spaceName}>{spaceName(space, t)}</span>
        <span className={styles.meta}>{who} · {t('space.listCount', { count: space.listCount })}</span>
      </span>
      {current && <i className={`fa-solid fa-check ${styles.check}`} aria-label={t('space.current')} />}
    </button>
  )
}

function SwitcherAction({ icon, label, onClick, testId }: { icon: string; label: string; onClick: () => void; testId: string }) {
  return (
    <button type="button" role="menuitem" className={styles.action} onClick={onClick} data-testid={testId}>
      <Icon name={icon} className={styles.actionIcon} /> {label}
    </button>
  )
}

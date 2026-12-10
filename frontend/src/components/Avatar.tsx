import type { CSSProperties } from 'react'
import type { Member } from '../api/types'
import { personColor } from '../lib/listStyle'
import styles from './Avatar.module.css'

export function initial(name: string): string {
  return name.trim().charAt(0).toUpperCase() || '?'
}

export function Avatar({ userId, name }: { userId: string; name: string }) {
  const style = { '--person': personColor(userId) } as CSSProperties
  return (
    <span className={styles.avatar} style={style} title={name} aria-hidden="true">
      {initial(name)}
    </span>
  )
}

/** Up to three avatars, then "+n". */
export function AvatarStack({ members }: { members: Member[] }) {
  const shown = members.slice(0, members.length > 3 ? 2 : 3)
  const hidden = members.length - shown.length
  return (
    <span className={styles.stack}>
      {shown.map((member) => (
        <Avatar key={member.userId} userId={member.userId} name={member.displayName} />
      ))}
      {hidden > 0 && <span className={`${styles.avatar} ${styles.more}`}>+{hidden}</span>}
    </span>
  )
}

export { styles as avatarStyles }

import type { CSSProperties } from 'react'
import styles from './ProgressBar.module.css'

export function percent(done: number, total: number): number {
  return total === 0 ? 0 : Math.round((done / total) * 100)
}

/** Decorative; the done/total numbers next to it are the accessible information. */
export function ProgressBar({ done, total, fill }: { done: number; total: number; fill?: string }) {
  const style = { '--progress': `${percent(done, total)}%`, ...(fill ? { '--fill': fill } : {}) } as CSSProperties
  return (
    <div className={styles.bar} aria-hidden="true">
      <span className={styles.fill} style={style} />
    </div>
  )
}

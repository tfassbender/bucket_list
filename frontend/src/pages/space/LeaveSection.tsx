import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { queryKeys } from '../../api/queryKeys'
import { spacesApi } from '../../api/spaces'
import type { SpaceDetail } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Dialog, DialogText } from '../../components/Dialog'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import { setCurrentSpaceId } from '../../lib/currentSpace'

export function LeaveSection({ space }: { space: SpaceDetail }) {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  return (
    <section className={ui.section}>
      <button type="button" className={ui.danger} onClick={() => setOpen(true)} data-testid="leave-space-button">
        <Icon name="right-from-bracket" /> {t('space.leave')}
      </button>
      {open && <LeaveDialog space={space} onClose={() => setOpen(false)} />}
    </section>
  )
}

/**
 * Leaving rules (doc/accounts_and_sharing.md, "Leaving a space"): the owner hands the space over to another
 * member; the last member leaving deletes the space with all its lists.
 */
function LeaveDialog({ space, onClose }: { space: SpaceDetail; onClose: () => void }) {
  const { t } = useTranslation()
  const { me } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const others = space.members.filter((member) => member.userId !== me?.userId)
  const mustTransfer = space.myRole === 'OWNER' && others.length > 0
  const [newOwnerId, setNewOwnerId] = useState(others[0]?.userId ?? '')
  const [error, setError] = useState<unknown>(null)

  async function leave() {
    try {
      await spacesApi.leave(space.id, mustTransfer ? newOwnerId : null)
      setCurrentSpaceId(null)
      queryClient.removeQueries({ queryKey: queryKeys.space(space.id) })
      await queryClient.invalidateQueries({ queryKey: queryKeys.spaces })
      navigate('/', { replace: true })
    } catch (caught) {
      setError(caught)
    }
  }

  const message = others.length === 0 ? t('space.leaveLastMember') : mustTransfer ? t('space.leaveOwner') : t('space.leaveMember')
  return (
    <Dialog title={t('space.leaveTitle', { name: space.name })} onClose={onClose} testId="leave-dialog">
      <DialogText>{message}</DialogText>
      {mustTransfer && (
        <div className={ui.field}>
          <label className={ui.fieldLabel} htmlFor="leave-new-owner">{t('space.newOwner')}</label>
          <select id="leave-new-owner" className={ui.input} value={newOwnerId}
            onChange={(event) => setNewOwnerId(event.target.value)} data-testid="leave-new-owner">
            {others.map((member) => <option key={member.userId} value={member.userId}>{member.displayName}</option>)}
          </select>
        </div>
      )}
      <ErrorMessage error={error} />
      <div className={ui.formActions}>
        <button type="button" className={ui.button} onClick={onClose} data-testid="confirm-dialog-cancel">{t('common.cancel')}</button>
        <button type="button" className={ui.danger} onClick={leave} data-testid="confirm-dialog-confirm">
          {t(others.length === 0 ? 'space.leaveAndDelete' : 'space.leave')}
        </button>
      </div>
    </Dialog>
  )
}

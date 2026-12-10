import { useState } from 'react'
import type { SpaceSummary } from '../../api/types'
import { getCurrentSpaceId, setCurrentSpaceId } from '../../lib/currentSpace'

/** The space shown on the home page: the remembered one if the user is still a member, else the personal space. */
export function useCurrentSpace(spaces: SpaceSummary[] | undefined) {
  const [selectedId, setSelectedId] = useState<string | null>(getCurrentSpaceId)
  const current = spaces?.find((space) => space.id === selectedId) ?? spaces?.find((space) => space.personal) ?? spaces?.[0]

  function select(spaceId: string) {
    setCurrentSpaceId(spaceId)
    setSelectedId(spaceId)
  }

  return { current, select }
}

const CURRENT_SPACE_KEY = 'bucketlist.currentSpace'

export function getCurrentSpaceId(): string | null {
  return localStorage.getItem(CURRENT_SPACE_KEY)
}

export function setCurrentSpaceId(spaceId: string | null): void {
  if (spaceId) localStorage.setItem(CURRENT_SPACE_KEY, spaceId)
  else localStorage.removeItem(CURRENT_SPACE_KEY)
}

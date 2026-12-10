import type { TFunction } from 'i18next'

/** A personal space has no stored name (`""`); it is shown with a translated label. */
export function spaceName(space: { name: string; personal: boolean }, t: TFunction): string {
  return space.personal ? t('space.personal') : space.name
}

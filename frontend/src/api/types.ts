// Types mirroring doc/api.md.

export type Language = 'de' | 'en'

export interface Me {
  userId: string
  email: string
  displayName: string
  emailVerified: boolean
  language: string | null
  theme: string | null
}

export interface AuthResponse extends Me {
  token: string | null
}

export interface AuthConfig {
  emailDisabled: boolean
}

export type Role = 'OWNER' | 'MEMBER'

export interface Member {
  userId: string
  displayName: string
  role: Role
}

/** userId → display name of everyone referenced by createdBy/updatedBy/doneBy. */
export type People = Record<string, string>

export interface SpaceSummary {
  id: string
  name: string
  personal: boolean
  myRole: Role
  members: Member[]
  listCount: number
  itemCount: number
  doneCount: number
}

export interface ListSummary {
  id: string
  title: string
  description: string | null
  icon: string
  color: string
  version: number
  itemCount: number
  doneCount: number
  createdBy: string
  createdAt: string
  updatedBy: string
  updatedAt: string
}

export interface SpaceDetail {
  id: string
  name: string
  personal: boolean
  myRole: Role
  members: Member[]
  lists: ListSummary[]
  people: People
}

export interface Item {
  id: string
  title: string
  notes: string | null
  done: boolean
  doneAt: string | null
  doneBy: string | null
  tags: string[]
  targetDate: string | null
  link: string | null
  location: string | null
  images: ItemImage[]
  version: number
  createdBy: string
  createdAt: string
  updatedBy: string
  updatedAt: string
}

/** The URLs are signed and expire after about a day (doc/design.md, "Images"); they need no token. */
export interface ItemImage {
  id: string
  url: string
  thumbnailUrl: string
  createdBy: string
  createdAt: string
}

export interface BucketList extends ListSummary {
  items: Item[]
}

export interface ListDetail {
  spaceId: string
  spaceName: string
  spacePersonal: boolean
  list: BucketList
  people: People
}

export interface ItemDetail {
  spaceId: string
  spaceName: string
  listId: string
  listTitle: string
  listIcon: string
  listColor: string
  item: Item
  people: People
}

export interface InviteCreated {
  token: string
  expiresAt: string
}

export interface InvitePreview {
  spaceId: string
  spaceName: string
  invitedBy: string
  expiresAt: string
  alreadyMember: boolean
}

/** The editable fields of a list (create and versioned update). */
export interface ListFields {
  title: string
  description: string | null
  icon: string
  color: string
}

/** The editable fields of an item (create and versioned update). */
export interface ItemFields {
  title: string
  notes: string | null
  tags: string[]
  targetDate: string | null
  link: string | null
  location: string | null
}

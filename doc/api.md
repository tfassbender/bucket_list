# REST API (milestone 1)

The contract between the backend and its clients (the web SPA and the Android app). All endpoints are
under `/api`, send and receive JSON, and, except where marked *public*, need
`Authorization: Bearer <jwt>`.

## Conventions

- **Errors** are `{ "code": "SOME_CODE", "message": "for logs only" }`. Clients translate `code`
  (`error.SOME_CODE`) and never show `message`.
- Any `401` means the token is missing, expired or revoked (`TOKEN_REVOKED` after "log out on all
  devices" or a password change): drop it and show the login page.
- Space-scoped endpoints return **404 `SPACE_NOT_FOUND`** when the caller isn't a member.
- **Versioned updates** send `baseVersion`. If the stored version is newer, the response is
  **409** `{ "code": "VERSION_CONFLICT", "message": "…", "current": <the current list or item> }`.
- Ids are UUID strings. Timestamps are ISO-8601 instants (`2026-12-10T08:15:00Z`), `targetDate` is a
  local date (`2027-06-30`).
- Strings are trimmed by the server. Empty optional strings are stored as `null`.

## Auth (`/api/auth`)

| Method | Path | Body | Response |
|---|---|---|---|
| POST | `/register` *public* | `{ email, displayName, password }` | 201 `AuthResponse` (token `null` while verification is pending) |
| POST | `/login` *public* | `{ email, password }` | `AuthResponse` |
| GET | `/me` | | `Me` |
| GET | `/config` *public* | | `{ emailDisabled }` |
| POST | `/verify-email` *public* | `{ token }` | `AuthResponse` |
| POST | `/resend-verification` *public* | `{ email }` | 204 (also for unknown emails) |
| POST | `/forgot-password` *public* | `{ email }` | 204 (also for unknown emails) |
| POST | `/reset-password` *public* | `{ token, newPassword }` | `AuthResponse` (revokes all older tokens) |
| POST | `/change-password` | `{ currentPassword, newPassword }` | `AuthResponse` (revokes all older tokens) |
| POST | `/logout-all` | | `AuthResponse` with a fresh token (revokes all older tokens) |
| PUT | `/language` | `{ language }` (`de` or `en`) | `Me` |
| PUT | `/theme` | `{ theme }` (`system`, `dark` or `light`) | `Me` |
| PUT | `/display-name` | `{ displayName }` | `Me` |

```
Me           { userId, email, displayName, emailVerified, language, theme }
AuthResponse { userId, email, displayName, emailVerified, language, theme, token }
```

Display names: 3 to 15 characters, letters (incl. äöüÄÖÜß), digits, `_`, `-`; unique ignoring case.
Passwords: at least 8 characters, at most 72 bytes. Email flows return **503
`EMAIL_FEATURES_DISABLED`** in dev/test mode (registration then verifies automatically and returns a token).

Auth error codes: `INVALID_EMAIL`, `INVALID_DISPLAY_NAME`, `PASSWORD_TOO_SHORT`, `PASSWORD_TOO_LONG`,
`EMAIL_TAKEN`, `DISPLAY_NAME_TAKEN`, `MISSING_CREDENTIALS`, `INVALID_CREDENTIALS`, `EMAIL_NOT_VERIFIED`,
`INVALID_RESET_TOKEN`, `INVALID_VERIFICATION_TOKEN`, `EMAIL_FEATURES_DISABLED`, `USER_NOT_FOUND`,
`INVALID_LANGUAGE`, `INVALID_THEME`.

## Spaces

| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/spaces` | | `SpaceSummary[]`; personal space first, then shared spaces by name. Creates the personal space on first call. |
| POST | `/spaces` | `{ name }` | 201 `SpaceDetail` (a new shared space, caller is `OWNER`) |
| GET | `/spaces/{spaceId}` | | `SpaceDetail` |
| PATCH | `/spaces/{spaceId}` | `{ name }` | `SpaceDetail` (shared spaces only) |
| POST | `/spaces/{spaceId}/leave` | `{ newOwnerId? }` | 204. Owner must name another member as `newOwnerId`; the last member leaving deletes the space. |
| POST | `/spaces/{spaceId}/invites` | | 201 `{ token, expiresAt }`; single use, valid 7 days. The client builds the link `/invite/{token}`. |
| GET | `/invites/{token}` | | `{ spaceId, spaceName, invitedBy, expiresAt, alreadyMember }` |
| POST | `/invites/{token}/accept` | | `SpaceDetail` |

```
SpaceSummary { id, name, personal, myRole, members: Member[], listCount, itemCount, doneCount }
SpaceDetail  { id, name, personal, myRole, members: Member[], lists: ListSummary[], people }
Member       { userId, displayName, role }            // role: OWNER | MEMBER
people       { "<userId>": "<displayName>", … }        // everyone referenced by createdBy/updatedBy/doneBy
```

`name` of a personal space is `""`; clients show a translated label instead.

## Lists

| Method | Path | Body | Response |
|---|---|---|---|
| POST | `/spaces/{spaceId}/lists` | `{ title, description?, icon, color }` | 201 `ListDetail` |
| GET | `/spaces/{spaceId}/lists/{listId}` | | `ListDetail` |
| PATCH | `/spaces/{spaceId}/lists/{listId}` | `{ baseVersion, title, description?, icon, color }` | `ListDetail` or 409 |
| DELETE | `/spaces/{spaceId}/lists/{listId}` | | 204 |
| POST | `/spaces/{spaceId}/lists/{listId}/move` | `{ targetSpaceId }` | `ListDetail` (now in the target space; caller must be a member of both) |
| POST | `/spaces/{spaceId}/lists/{listId}/reorder` | `{ afterListId }` (`null` = to the top) | 204 (position within the space; no version check) |

```
ListSummary { id, title, description, icon, color, version, itemCount, doneCount,
              createdBy, createdAt, updatedBy, updatedAt }
ListDetail  { spaceId, spaceName, spacePersonal, list: List, people }
List        { …ListSummary fields, items: Item[] }      // items in display order
```

- `icon` is one of: `plane`, `mountain-sun`, `umbrella-beach`, `earth-europe`, `person-hiking`, `tent`,
  `car`, `bicycle`, `ship`, `city`, `landmark`, `bolt`, `utensils`, `wine-glass`, `mug-hot`, `music`,
  `guitar`, `film`, `book`, `graduation-cap`, `palette`, `camera`, `dumbbell`, `gamepad`, `heart`,
  `gift`, `star`, `seedling`, `paw`, `house` (Font Awesome solid names without `fa-`).
- `color` is one of: `sky`, `coral`, `amber`, `mint`, `violet`, `pink`, `lime`.
- The list `version` changes only when the list's own fields change, not when items are added, edited
  or moved, so editing a list never conflicts with item changes.

## Items

| Method | Path | Body | Response |
|---|---|---|---|
| POST | `/spaces/{s}/lists/{l}/items` | `{ title, notes?, tags?, targetDate?, link?, location? }` | 201 `Item` (appended at the end) |
| GET | `/spaces/{s}/lists/{l}/items/{i}` | | `ItemDetail` |
| PATCH | `/spaces/{s}/lists/{l}/items/{i}` | `{ baseVersion, title, notes?, tags, targetDate?, link?, location? }` | `Item` or 409 |
| POST | `/spaces/{s}/lists/{l}/items/{i}/done` | `{ done }` | `Item` (no version check) |
| POST | `/spaces/{s}/lists/{l}/items/{i}/move` | `{ afterItemId }` (`null` = to the top) | 204 (no version check) |
| DELETE | `/spaces/{s}/lists/{l}/items/{i}` | | 204 |
| POST | `/spaces/{s}/lists/{l}/items/{i}/images` | multipart: `image`, `thumbnail` (JPEG files) | 201 `Item` (no version check) |
| DELETE | `/spaces/{s}/lists/{l}/items/{i}/images/{imageId}` | | `Item` (no version check; an unknown image changes nothing) |
| GET | `/images/{imageId}?size=full\|thumb&exp=…&sig=…` *public* | | the JPEG, or 404 for a wrong/expired signature |

```
Item       { id, title, notes, done, doneAt, doneBy, tags, targetDate, link, location, images: ItemImage[],
             version, createdBy, createdAt, updatedBy, updatedAt }
ItemImage  { id, url, thumbnailUrl, createdBy, createdAt }   // urls are signed, expire after ~24 h
ItemDetail { spaceId, spaceName, listId, listTitle, listIcon, listColor, item: Item, people }
```

Images: the client resizes before uploading (doc/design.md, "Images"). The image URLs need no bearer token;
they are only handed out to space members and are valid until `exp` (24 h, rounded up to the next hour).

Every change of an item (edit, check off, adding or removing an image) increases its `version`. A move whose `afterItemId` no longer
exists returns 404 `ITEM_NOT_FOUND`; the client refetches.

## Limits and space error codes

| Field | Rule | Error code |
|---|---|---|
| space name | 1 to 50 characters | `INVALID_SPACE_NAME` |
| list title | 1 to 100 characters | `INVALID_TITLE` |
| list description | at most 2000 characters | `INVALID_DESCRIPTION` |
| icon, color | from the sets above | `INVALID_ICON`, `INVALID_COLOR` |
| item title | 1 to 200 characters | `INVALID_TITLE` |
| notes | at most 20000 characters | `INVALID_NOTES` |
| tags | at most 10, each 1 to 30 characters, duplicates (ignoring case) removed | `INVALID_TAGS` |
| link | `http://` or `https://`, at most 2000 characters | `INVALID_LINK` |
| images | at most 20 per item | `TOO_MANY_IMAGES` |
| image upload | JPEG; image ≤ 5 MB, thumbnail ≤ 512 KB | `INVALID_IMAGE`, `IMAGE_TOO_LARGE` |
| location | at most 1000 characters | `INVALID_LOCATION` |

Other codes: `SPACE_NOT_FOUND`, `LIST_NOT_FOUND`, `ITEM_NOT_FOUND` (404); `INVITE_NOT_FOUND` (404,
also for expired or used invites); `PERSONAL_SPACE` (400, the action isn't possible on a personal
space); `NEW_OWNER_REQUIRED`, `INVALID_NEW_OWNER` (400); `ALREADY_MEMBER` (409); `VERSION_CONFLICT`
(409); `INVALID_REQUEST` (400, malformed body).

## Other

| Method | Path | Response |
|---|---|---|
| GET | `/health` *public* | `{ status, service, version }` |

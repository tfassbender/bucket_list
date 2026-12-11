# Product & UI design (initial draft)

Everything here is a **draft** to start from and will be refined as we build. Loose feature ideas
(for example images, item details and reordering) are collected in [ideas.md](ideas.md).

## Core concepts

- **User**: an account (email, display name, password hash). See [accounts_and_sharing.md](accounts_and_sharing.md).
- **Space**: a container that is visible to its members. Each user has one personal space and can
  create or join shared spaces.
- **Bucket list**: a named list inside a space (for example "Travel", "Experiences", "Food to try").
- **Item**: one bucket-list entry.

## Domain model (draft)

```
User        { id, email, displayName, passwordHash, emailVerified, createdAt, ... }

Space       { id, name, personal: Boolean, createdAt,
              members: [ Membership { userId, role: OWNER|MEMBER, joinedAt } ],
              invites: [ Invite { tokenHash, expiresAt, createdBy } ],
              lists:   [ BucketList ] }

BucketList  { id, title, description?, version,
              createdBy, createdAt, updatedBy, updatedAt,
              items: [ Item ]            // array order = display order
              images: [ ImageRef ] }

Item        { id, title, notes?, done: Boolean, doneAt?, doneBy?,
              tags: [String], targetDate?, link?, location?, version,
              createdBy, createdAt, updatedBy, updatedAt,
              images: [ ImageRef ] }

ImageRef    { id, contentType, width, height, uploadedBy, uploadedAt }
```

The whole `Space` is persisted as one JSON file and the image binaries as separate files (see
[tech_stack.md](tech_stack.md#storage-json-files--image-files-decided)). `version` is used for
optimistic locking (see [sync.md](sync.md)). Ids are UUID strings, typed in Kotlin as
`@JvmInline value class`es (`UserId`, `SpaceId`, …).

Ideas for later (images, comments, activity feed, …) are listed in [ideas.md](ideas.md).

## Screens (first version)

What is in milestone 1 is defined in [milestones.md](milestones.md); images and recent activity
shown in the mockups come later.

1. **Login / register** (plus verify email and reset password).
2. **Home** (mockup `mockup/home.html`): shows one space at a time.
   - **Space switcher**: a button showing the current space (name + member avatars). It opens a list
     of all the user's spaces, each with member and list count, plus "create space", "invite members"
     and "space settings". On phones it opens as a bottom sheet, on desktop as a dropdown. This scales
     to any number of spaces.
   - Progress across the current space ("21 of 53 done") with a progress bar.
   - **Lists as full-width rows**: the list's icon and color, title, a one-line description (cut off
     with an ellipsis), the done/total count and a thin progress line along the bottom edge. A dashed
     "new list" row at the end.
   - **Edit mode for the order of the lists** (pen button next to "Listen", shown from two lists on;
     closed with "Fertig"): drag handles next to the rows, as for items on the list page. The edit mode
     belongs to the current space and ends when switching spaces.
   - **Recent activity** in this space: who added, checked off or created what.
3. **List view** (mockup `mockup/list.html`): a compact list of items showing only the status, title,
   tags and the first image (if any). It has a tag filter and a collapsible "done" section. Tapping an
   item opens the item page.
   - **Read-only is the default.** The only change possible is **checking items off** (the most frequent
     action on the phone); no adding, reordering or deleting.
   - **Edit mode** (pen button, closed with "Fertig"): quick-add, check off, drag-and-drop reordering
     (also on touch) and delete. Editing the list's name, description, icon and color (plus moving and
     deleting the list) sits in a collapsed "Listendetails bearbeiten" section, since edit mode is mostly
     used to add items. **Adding an item opens it right away in edit mode** on the item page, so details
     can be filled in; its back button returns to the list, still in edit mode.
4. **Item page** (mockup `mockup/item.html`): all details of one item: the first image large, title,
   status, tags, notes, target date, location, link, who added or changed it, and a gallery of all
   images, which enlarge when clicked. Read-only by default too; edit mode turns the fields into
   inputs and allows checking off, adding or removing images, and deleting the item.
5. **Space settings**: rename the space, see members, create an invite link, leave the space.
6. **Account**: display name, change password, log out.

**List icons and colors:** every list has an icon and a color. The icon is picked from a fixed set of
about 30 Font Awesome Free icons (travel, nature, food, music, learning, …; see the picker in
`mockup/list.html`). The color is one of the seven accent colors.

## UX principles

- **Works on desktop, optimized for mobile.** Most use will be on a phone (adding an idea on the go), so
  layouts are single column and work from about 360px wide, with large tap targets. Desktop gets the same
  layout with more room.
- **German UI by default**, English available; all texts come from translation files.
- **Fast capture.** Adding an item takes one field and Enter; it then opens in edit mode for optional details.
  With an empty field, the item is created as "Neues Ziel" and its title is selected on the item page.
- **Clear attribution.** Small "added by …" / "done by …" hints in shared spaces.
- **Dark and light theme** (Decided). A setting on the account page: "same as device" (default), dark
  or light. Stored in the account like the language, so it follows the user to every device; the last
  theme is also remembered per device and applied before the first paint, so there is no flash.
- Icons are Font Awesome; no emoji used as UI icons.
- PWA (installable on the home screen) is a likely follow-up and is cheap with a static SPA.

## Images

**Decided** and implemented: a photo gallery per **item** (no list covers), with a lightbox, as in
`mockup/item.html`. Images are loaded through **short-lived signed URLs**.

### Upload
- The **client resizes and re-encodes** every photo before uploading, because phone photos are 5 to
  10 MB: a JPEG with at most 2000 px on the long edge (quality 0.85) plus a thumbnail of at most 480 px.
  Drawing the photo on a canvas applies the EXIF orientation and drops all EXIF data, including the
  GPS position. iOS Safari already turns HEIC into JPEG when a photo is picked.
- One multipart request with both parts (`image`, `thumbnail`). The server does **no image
  processing**. It only checks the type (JPEG magic bytes) and the size (image ≤ 5 MB, thumbnail ≤ 512 KB).
- At most **20 images per item**. Picking several photos uploads them one by one, each with a progress
  indicator.
- Adding and removing an image are **intent operations** (doc/sync.md). They don't need a `baseVersion`,
  so they never conflict with someone editing the text fields. They do raise the item's `version`.

### Storage
- Files: `data/images/<imageId>.jpg` and `<imageId>.thumb.jpg`. They are flat, not per space, so
  **moving a list** to another space doesn't touch them, and a URL doesn't need the space id.
- The item stores the metadata: `images: [{ id, createdBy, createdAt }]`, in upload order.
- Deleting an item, a list or a space deletes its image files, after the space file is saved.
- The files are written before the item JSON. If saving the item fails, the files are removed again.

### Serving: signed URLs
- Every item in an API response carries, for each image, a `url` and a `thumbnailUrl`, for example
  `/api/images/<imageId>?size=thumb&exp=<epochSeconds>&sig=<HMAC-SHA256>`. They are only
  handed to space members, so the signature replaces the membership check, and `<img src>` works without a
  bearer token. The Android app can use them with its image loader the same way.
- Expiry is **24 h**, with `exp` rounded up to the next full hour. The URLs therefore stay the same for an
  hour and the browser cache can hit (`Cache-Control: private, max-age` = remaining lifetime).
- Signing key: `bucketlist.images.signing-key`. If it isn't set, a random key is generated at startup,
  which only invalidates the URLs that have been issued; clients refetch anyway.
- Trade-off: someone who leaves a space can still open image URLs they already received, for up to 24 h.

### UI
- Item page, read mode: thumbnail grid. Tapping opens the lightbox: full image, previous/next by
  swipe or arrow keys, closed with ×, Escape or the back button. The open image is kept in the history
  entry, so "back" closes the lightbox instead of leaving the page.
- Edit mode: "Add photos" (`<input type="file" accept="image/*" multiple>`; phones offer the camera),
  and a delete button per image, with a confirmation dialog.
- List page: items with photos show a small camera icon with the count.

### Not now
Captions, reordering images, list covers, video.

## REST API sketch

```
/api/auth/...                                    see accounts_and_sharing.md
GET    /api/spaces                               spaces I'm a member of
POST   /api/spaces                               create a shared space
GET    /api/spaces/{spaceId}                     space incl. lists (+ items)
PATCH  /api/spaces/{spaceId}                     rename
POST   /api/spaces/{spaceId}/invites             create invite → returns link
POST   /api/invites/{token}/accept               join a space
POST   /api/spaces/{spaceId}/leave               { newOwnerId? } leave (owner must name a new owner)
POST   /api/spaces/{spaceId}/lists               create list
PATCH  /api/spaces/{spaceId}/lists/{listId}      edit / move to other space
DELETE /api/spaces/{spaceId}/lists/{listId}
POST   /api/spaces/{spaceId}/lists/{listId}/items
PATCH  /api/spaces/{spaceId}/lists/{listId}/items/{itemId}       { baseVersion, … } → 200 | 409
POST   /api/spaces/{spaceId}/lists/{listId}/items/{itemId}/move  { afterItemId | null }
DELETE /api/spaces/{spaceId}/lists/{listId}/items/{itemId}
```

Updates carry a `baseVersion` and get **409 `VERSION_CONFLICT`** if the data on the server is newer;
check-off, delete and move are sent as intent and always apply. See [sync.md](sync.md).

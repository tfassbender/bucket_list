# Data model

Describes the persisted domain model as implemented in the backend's `model` packages
(`auth/model/User.kt`, `space/model/*.kt`). This file documents the current code; decisions behind it are in
`design.md`, `accounts_and_sharing.md` and `sync.md`.

## Overview

```mermaid
classDiagram
    direction LR

    class User {
        UserId id
        String email  «unique, lowercase»
        String displayName  «unique, case-insensitive»
        String passwordHash  «BCrypt»
        Boolean emailVerified
        String? verificationTokenHash
        Instant? verificationTokenExpiresAt
        String? passwordResetTokenHash
        Instant? passwordResetTokenExpiresAt
        Instant createdAt
        String language  «de | en»
        String theme  «system | dark | light»
        Instant? tokensValidAfter
    }

    class Space {
        SpaceId id
        String name  «1..50, empty if personal»
        Boolean personal
        Instant createdAt
    }

    class Membership {
        UserId userId
        Role role
        Instant joinedAt
    }

    class Role {
        <<enumeration>>
        OWNER
        MEMBER
    }

    class Invite {
        String tokenHash  «SHA-256»
        UserId createdBy
        Instant createdAt
        Instant expiresAt
    }

    class BucketList {
        ListId id
        String title  «1..100»
        String? description  «≤2000»
        String icon  «ListAppearance.ICONS»
        String color  «ListAppearance.COLORS»
        Long version
        UserId createdBy
        Instant createdAt
        UserId updatedBy
        Instant updatedAt
    }

    class Item {
        ItemId id
        String title  «1..200»
        String? notes  «≤20000»
        Boolean done
        Instant? doneAt
        UserId? doneBy
        List~String~ tags  «≤10, each ≤30»
        LocalDate? targetDate
        String? link  «http(s), ≤2000»
        String? location  «≤1000»
        List~ItemImage~ images  «≤20, upload order»
        Long version
        UserId createdBy
        Instant createdAt
        UserId updatedBy
        Instant updatedAt
    }

    class ItemImage {
        ImageId id
        UserId createdBy
        Instant createdAt
    }

    Space "1" *-- "1..*" Membership : members
    Space "1" *-- "0..*" Invite : invites
    Space "1" *-- "0..*" BucketList : lists (ordered)
    BucketList "1" *-- "0..*" Item : items (ordered)
    Item "1" *-- "0..20" ItemImage : images
    Membership --> Role
    Membership ..> User : userId
    Invite ..> User : createdBy
    BucketList ..> User : createdBy / updatedBy
    Item ..> User : createdBy / updatedBy / doneBy
```

- Filled diamonds (`*--`) mean **containment**: the child is stored inside the parent's JSON file.
- Dotted arrows (`..>`) are **references by id** across files; there are no foreign-key checks.

## Storage: two aggregates, two kinds of files

There is no database (see `tech_stack.md`). Each aggregate is one JSON file, written atomically
(`storage/AtomicJsonFile.kt`).

```mermaid
flowchart LR
    subgraph data["backend/data/"]
        subgraph users["users/"]
            U1["&lt;userId&gt;.json<br/>User"]
        end
        subgraph spaces["spaces/"]
            S1["&lt;spaceId&gt;.json<br/>Space<br/>├ members[]<br/>├ invites[]<br/>└ lists[]<br/>&nbsp;&nbsp;&nbsp;└ items[]<br/>&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;└ images[]"]
        end
        subgraph images["images/"]
            I1["&lt;imageId&gt;.jpg<br/>&lt;imageId&gt;.thumb.jpg"]
        end
    end
    S1 -. "members[].userId,<br/>createdBy, updatedBy, doneBy" .-> U1
    S1 -. "images[].id" .-> I1
```

| Aggregate | File | Lookups |
|---|---|---|
| `User` | `users/<userId>.json` | by id: direct file; by email, display name, token hash: directory scan |
| `Space` | `spaces/<spaceId>.json` | all spaces cached in memory after first access; "my spaces" and invite lookup scan the cache |
| image files | `images/<imageId>.jpg`, `images/<imageId>.thumb.jpg` | by id; the metadata lives in `Item.images` |

Consequences:

- A user does **not** store which spaces they belong to; membership lives only in `Space.members`.
- Lists and items have no files of their own; every change to a list or item rewrites the whole space file.
- Display names for `createdBy` etc. are resolved at read time via `Space.referencedUsers()`.
- Image files are flat, not per space, so moving a list to another space doesn't touch them. They are
  deleted after the space file is saved (item, list or space deleted), so a failure leaves at most an
  unreferenced file.

## Ids

All ids are UUID strings wrapped in Kotlin value classes (`UserId`, `SpaceId`, `ListId`, `ItemId`, `ImageId`) and
serialized as bare strings. `UserId` is also the JWT subject.

## Rules and invariants

**User**
- Only hashes are stored: BCrypt for the password, SHA-256 for verification and reset tokens.
- `tokensValidAfter` revokes all JWTs issued before it (password change/reset, "log out everywhere").

**Space**
- Every user has exactly one **personal** space: `name` is empty, one `OWNER`, cannot be renamed,
  shared (invited to) or left.
- A **shared** space has at least one member. An owner leaving must name a new owner; the last member
  leaving deletes the space (`leave` returns `null`).
- Invites are single-use and expire; expired invites are dropped on the next invite change.
- Non-members get `SPACE_NOT_FOUND` (404), so a space's existence isn't revealed.

**BucketList / Item: optimistic locking** (`sync.md`)

```mermaid
flowchart TB
    L["BucketList.version<br/>covers title, description, icon, color"]
    I["Item.version<br/>covers all item fields incl. done"]
    O["List order of items / spaces' lists<br/>no version: moves are sent as intent<br/>(move item X after Y)"]
```

- `edit(baseVersion, …)` throws `VersionConflictException` (→ 409 with the current state) if
  `baseVersion` is outdated; otherwise it increments `version`.
- Item changes do not bump the list's version, so editing a list and editing its items never conflict.
- Checking off (`markDone`) is idempotent intent: it always applies and does not need a base version.
- Order of items is the order of `BucketList.items`; `moveItem` inserts after a given item or at the top.

## Not in the model (yet)

- Images (not in milestone 1, see `milestones.md`).
- Item/list details from `ideas.md` that haven't been refined into `design.md`.

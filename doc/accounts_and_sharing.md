# Accounts, authentication and sharing

Goal: several people can use the app, and two (or more) accounts can work **together** on bucket lists,
but nobody can see anything they weren't explicitly given access to. Detailed permissions come later.

## Authentication (Decided: same approach as `../mr_right_puzzle` / `../avalons_final_stand`)

Both sibling projects implement the same user management. **`../mr_right_puzzle` is the primary
reference** because it uses the same simple feature-package structure we want here:
`backend/src/main/kotlin/com/tfassbender/mrright/auth/` and `rest/AuthResource.kt`, `rest/AuthDtos.kt`.
`../avalons_final_stand` (`application/auth/`, `adapter/security/JwtTokenIssuer.kt`) is the original,
with a hexagonal layout. Take the code over and adapt it (package names, config prefix `bucketlist.`).

- **Login with email + password.** The email is normalised to lowercase; the display name is unique
  regardless of case.
- Passwords are hashed with **BCrypt** (`at.favre.lib:bcrypt`, cost 10). Validate the 72-byte limit before
  hashing.
- Sessions are **HS256 JWTs** issued with `quarkus-smallrye-jwt-build` and verified by `quarkus-smallrye-jwt`.
  The user id is the `upn`/`sub` claim and the `user` group goes with `@RolesAllowed("user")`. A dev JWK is
  committed to the repo; production overrides the key location.
- **Long-lived tokens: valid for 365 days**, for the web app and the Android app alike (`mr_right_puzzle`
  uses 30 days). This is not a security-critical app, and logging in again on the phone is annoying.
  There are no refresh tokens; after a year the user logs in again.
- The account stores the chosen UI **language** (default `de`).
- The SPA keeps the token in `localStorage` and sends it as `Authorization: Bearer …`.
- The **Android app** (milestone 2) uses the same endpoints and sends the token the same way. It stores
  the token in DataStore, encrypted with an AES key from the **Android Keystore** (via Tink), so it
  never lies in plain text on the device and isn't readable from a backup. The password is never stored.
  On 401 the app drops the token and shows the login screen.
- **Revoking tokens** (Decided): because tokens live for a year, each account stores a
  `tokensValidAfter` timestamp. Change password, reset password and "log out on all devices" set it to
  now, and tokens issued before it are rejected. A normal logout only deletes the token on the client.
- Email flows: email verification, resend verification, forgot/reset password and change password.
  Raw tokens are only ever emailed; only their **SHA-256 hashes** and expiry times are stored.
  "Resend" and "forgot" always respond silently, so nobody can probe which emails are registered.
- **Dev/test mode without real email** (hard requirement): `bucketlist.auth.email-disabled=true` in the
  `%dev`, `%test` and `%e2e` profiles. In that mode registration verifies automatically and returns a
  token, and the mailer is mocked. Production keeps real verification.
- Endpoints under `/api/auth`: `register`, `login`, `me`, `verify-email`, `resend-verification`,
  `forgot-password`, `reset-password`, `change-password`, `config`.

## Sharing model

### Options considered

| Option | How it works | Verdict |
|---|---|---|
| A. One shared account | Both people log in with the same credentials. | No: no record of who changed what, a shared password, nothing can be private. |
| B. Connected accounts | Two accounts are "linked"; each sees everything the other created. | Simple, but all-or-nothing: no private lists, and it gets unclear with a third person (does A see C's lists through B?). |
| C. Share each list | Every list has its own access list of users. | Flexible, but you have to share every new list by hand, which is tedious for a couple. |
| **D. Shared spaces** | Lists belong to a **space**. Every member of a space sees and edits all of its lists. | **Recommended.** |

### Decided: shared spaces (option D)

- On registration, every user automatically gets a **personal space** that only they can see.
- A user can create a **shared space** (for example "Tobias & partner") and **invite** someone.
  Everything inside that space is visible to both, which gives the "connected accounts" feeling of
  option B without its drawbacks:
  - private lists stay possible (they live in the personal space),
  - visibility is explicit and never transitive,
  - it also works for other groups later (family, friends' trip).
- **Invitations by code or link**: the owner generates a single-use invite token that expires (only its
  hash is stored, like the auth tokens) and sends it over any messenger. The invitee opens the link
  while logged in and joins. In the Android app the invitee pastes the link (or just the token) into
  "Mit Einladungslink beitreten" in the space switcher; the app has no App Links. No email sending is needed, so it works in dev mode too. Inviting by email
  can come later.
- Every list and item records **`createdBy` / `updatedBy` / timestamps**, so each person can see who
  added or changed what. A small "recent activity" view per space is a possible follow-up.
- Working on the same space at the same time is handled by refetching and version numbers, not live
  updates. See [sync.md](sync.md).
- Lists can be **moved** between spaces (for example, start a list privately and move it to the shared
  space).

### Authorization rule (first version)

- Every space-scoped endpoint checks **"is the caller a member of this space?"**. If not, it returns
  **404** rather than 403, so the existence of a space isn't revealed.
- For now all members are equal (they can read, create, edit and delete). The data model still stores
  a role on each membership (`OWNER` / `MEMBER`) so that finer permissions (for example only the owner
  can delete the space or remove members, or a read-only `VIEWER` role) can be added later without a
  migration.

### Leaving a space (Decided)

- Any member can leave a **shared** space. The personal space can't be left.
- If the **owner** leaves, they **transfer ownership**: the leave dialog asks them to pick one of the
  remaining members as the new owner, and both happen in one request.
- If the leaving user is the **last member**, the space and all its lists are deleted (after a
  confirmation dialog).

### Deleting (Decided)

Deleting a list, an item or a space (by leaving it as the last member) asks for **confirmation** in a
dialog. There is no trash and no undo.

### Members per space (Decided)

There is no limit on the number of members of a space.


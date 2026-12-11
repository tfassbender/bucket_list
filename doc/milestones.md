# Milestones

Status of each decision: **Decided**, **Proposed** or **Open** (see [tech_stack.md](tech_stack.md)).

| Milestone | Content | Status |
|---|---|---|
| 1 | Web app: backend + SPA | **Done** (2026-12-11; scope below) |
| 2 | Android app, using the same REST API (see [tech_stack.md](tech_stack.md#android-app-decided-stack-proposed)) | Decided |
| later | The items under "Not in milestone 1" | Open |

## Milestone 1: web app (Done)

Completed on 2026-12-11. The production test happens after the first deployment.

### Accounts
- Register, log in, log out (see [accounts_and_sharing.md](accounts_and_sharing.md)).
- **Email flows**: verify email, resend verification, forgot/reset password. SMTP is configured in
  production; dev/test run with email disabled.
- Account page: display name, language (de/en), change password, log out, **log out on all devices**
  (token revocation via `tokensValidAfter`).

### Spaces
- Personal space, created on registration.
- Create a shared space, rename it, see its members.
- **Invite link** (single-use, expiring) and joining through it.
- Leave a shared space; the owner transfers ownership when leaving, the last member deletes the space
  ([details](accounts_and_sharing.md#leaving-a-space-decided)).
- Space switcher on the home page.

### Lists
- Create, edit and delete lists: title, description, icon, color.
- Progress per list and per space (done / total).
- **Move a list to another space.**
- **Reorder the lists** of a space with drag and drop (edit mode on the home page).

### Items
- Add (quick-add), edit, check off / un-check, delete (with a confirmation dialog).
- **Reorder** with drag and drop, also on touch.
- Details: **notes, tags, target date, link, location** (free text, no map).
- **Tag filter** in the list view; collapsible "done" section.
- Attribution: who added, changed or checked off an item.

### Cross-cutting
- Read-only by default, edit mode per page (as in the mockups).
- Refetch on page enter / tab visible, optimistic locking with 409 handling ([sync.md](sync.md)).
- German (default) and English, dark theme, mobile-first.
- Theme setting per account: same as device, dark or light ([design.md](design.md#ux-principles)).
- Deployable as a standard Quarkus build (`backend/build/quarkus-app/`) that also serves the SPA.
- Tests: unit + REST tests in the backend, Vitest in the frontend, Playwright e2e for the main flows
  (register, create list, add/check off item, invite and join a shared space).

### Images (added to milestone 1 on 2026-12-11)
- Photo gallery per item: upload (resized in the browser), lightbox, delete
  ([design.md](design.md#images)).

### Not in milestone 1
- Recent activity on the home page. The `createdBy` / `updatedBy` fields are still stored.
- PWA (installable app).
- Comments, random pick, cost/priority, map view and the other ideas in [ideas.md](ideas.md).

Hosting, domain and the SMTP provider are handled by the owner outside this repo.

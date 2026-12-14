# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repository is

A small web app for maintaining bucket lists, built so that the owner and their partner (and possibly
others later) can work on lists together. Accounts are isolated by default; content is only visible to
members of the **space** it belongs to (see `doc/accounts_and_sharing.md`).

**Status: milestone 1 (web app) done** (2026-12-11). **Milestone 2 (Android app, `android/`) implemented**
(2026-12-14); first release `android-v1.0.0` (2026-12-14); the owner's test on a real device is open. The REST contract is `doc/api.md`.

## Documentation (`doc/`)

`doc/` holds Markdown files that record decisions. Keep them up to date when a decision is made or
changes. Each decision is marked **Decided**, **Proposed** or **Open**.

- `doc/tech_stack.md`: backend, frontend, storage, i18n and testing choices, with the alternatives that
  were considered.
- `doc/accounts_and_sharing.md`: authentication and the sharing model (personal and shared spaces,
  invite links, membership check).
- `doc/sync.md`: refetching data when a page is entered, and optimistic locking with per-item/per-list
  version numbers (409 on conflict).
- `doc/api.md`: the REST contract (endpoints, DTOs, error codes, limits) shared by the SPA and the
  later Android app. Keep it in sync with the `rest` package.
- `doc/milestones.md`: milestones and the agreed feature scope of milestone 1.
- `doc/data_model.md`: Mermaid diagrams of the implemented domain model and its JSON file layout. Keep it
  in sync with the `model` packages.
- `doc/design.md`: domain model, screens, UX principles, image storage and REST API sketch (draft).
- `doc/ideas.md`: loose feature ideas (item/list details, reordering, images, …). These are **not
  requirements yet**; don't implement them until they've been refined into `design.md`.

`mockup/` (in the project root) holds static HTML/CSS mockups (`home.html`, `list.html`, `item.html`),
each a self-contained file with inline CSS and no JavaScript. Dark theme with bright accent colors;
German UI text. Read-only and edit mode are switched by a hidden checkbox (`#edit-mode`), and the
image lightbox uses `:target`, and the space switcher is a `<details>` element; these are mockup
tricks, not the real implementation. Sample people: Tobias and his partner Eva.

Don't hard-code anything marked **Open**, and don't silently turn **Proposed** into **Decided**. Ask
first, then update the doc.

## Decided so far

- **Backend:** Quarkus + Kotlin, Gradle Kotlin DSL, JVM 21. Base package `com.tfassbender.bucketlist`.
  Ports: backend 4724, Vite 5175 (siblings use 4711 to 4720 and 5174).
- **Frontend:** React + TypeScript + Vite + React Router, built as a static SPA served by Quarkus. Other
  frontend libraries (data fetching, drag-and-drop, i18n, …) are only candidates; decide them when the
  feature needs them.
- **Styling:** plain CSS, no Tailwind. Use CSS Modules (`Component.module.css`) and the design tokens in
  `src/styles/tokens.css` (CSS custom properties, with a dark theme). No raw hex colors or pixel spacing
  in component styles. Mobile-first: base styles for the phone, `min-width` media queries for desktop.
- **Storage:** JSON files (`users/<id>.json`, `spaces/<id>.json`) plus plain image files, **no database**.
- **Auth:** email + password, BCrypt, HS256 JWT, taken over from `../mr_right_puzzle`. Tokens are
  long-lived (365 days) for web and Android; no refresh tokens. They can be revoked through a per-account
  `tokensValidAfter` timestamp (set on password change/reset and "log out on all devices").
- **Sharing:** shared spaces; every space endpoint checks membership and returns 404 to non-members.
- **No live updates:** data is refetched when a page is entered or the tab becomes visible; lost updates
  are prevented with version numbers (`doc/sync.md`).
- **i18n:** translation files, **German is the default**, English second. Never hard-code user-facing
  text; every new key goes into both `de.json` and `en.json`.
- **Platform:** works on desktop, **optimized for mobile** (~360 to 390 px wide, touch).
- **Repo layout:** one Gradle project with the modules `backend` / `frontend` / `e2e`. The Android app
  goes into `android/` as a **separate Gradle build** in the same repo (not a module of the root build,
  not a git submodule), so the Quarkus-pinned Kotlin version and the Android toolchain stay independent.
- **Android app:** native Kotlin app, a second client of the same REST API and login, behaving like the web
  app. Compose + Material 3, hand-rolled back stack, Retrofit + kotlinx.serialization with hand-written DTOs,
  manual DI, Coil, JUnit 4 + MockWebServer (same stack as `../../android_studio_workspace/shopping_list_android`).
  Token in DataStore, encrypted with Tink (Keystore master key). de/en via string resources **generated from the
  web translations** (`android/scripts/sync_strings.py`; never edit `values*/strings.xml` or `ErrorStrings.kt` by
  hand). Icons from `android/scripts/sync_icons.py`. Invites: share the link, join by pasting it; no App Links.
  Details: `android/README.md`.
- **Backend structure:** packages by feature (`auth`, `space`, `image`, plus `storage` and `rest`),
  loosely hexagonal. Each feature's `model` subpackage is pure Kotlin (no Quarkus, Jakarta, Jackson or
  file I/O); only `rest` knows HTTP. A small ArchUnit `ArchitectureTest` enforces this (rules in
  `doc/tech_stack.md`). Don't add interfaces/ports unless there's a second implementation.
- **Testing:** JUnit 5 + RestAssured + ArchUnit (backend), Vitest (frontend), Playwright Java (e2e),
  JUnit 4 + MockWebServer + an integration test against the local backend (Android).
- **Milestones:** 1 = web app (backend + SPA), 2 = Android app. The scope of milestone 1 is in
  `doc/milestones.md`; don't implement anything listed there under "Not in milestone 1" (e.g. PWA, recent activity).
- **Leaving / deleting:** an owner leaving a shared space transfers ownership; the last member leaving
  deletes the space. Deletes ask for confirmation in a dialog; no trash/undo.
- **Hosting, domain, SMTP:** handled by the owner outside this repo; don't plan or ask about them.

## Sibling reference projects (read-only)

Next to this repo in `D:\intelliJ_workspace\` are related projects. Never modify them from here.

- **`../mr_right_puzzle`** is the closest reference: Quarkus + Kotlin, packages by feature, ArchUnit,
  mobile-first, de/en, and Preact (whose API matches React). Look at:
  - user management: `backend/src/main/kotlin/com/tfassbender/mrright/auth/`, `rest/AuthResource.kt`, `rest/AuthDtos.kt`;
  - storage: `storage/AtomicJsonFile.kt`, `storage/JsonMapper.kt`;
  - SPA routing / error mapping: `rest/SpaRouting.kt`, `rest/RestExceptionMapper.kt`;
  - optimistic locking with `version` + 409: `doc/architecture.md`, section "Saving & Sync";
  - Gradle/Kotlin/Quarkus build setup (the Kotlin plugin version must match the Quarkus BOM).
- **`../avalons_final_stand`**: the original of the same auth code (hexagonal layout).
- **`../todo_organizer_2`**: reload on tab return, as described in `doc/sync.md`. See commit `e64b9af`
  (`visibilitychange`/`pageshow` reload, flushing pending saves when the tab is hidden, not overwriting
  unsaved edits).
- `../capture_royale`, `../avalon`: older siblings (Java backend, React frontend).
- **`D:\android_studio_workspace\shopping_list_android`** (and `homeautomation` next to it): the Android
  reference for the app's setup (versions, back stack, sortable column, API client, release signing).

## Build, run & test commands

| Task | Command |
|---|---|
| Backend dev server (port 4724, email disabled) | `./gradlew :backend:quarkusDev` |
| Frontend dev server (port 5175, proxies `/api`) | `cd frontend && npm run dev` (or `./gradlew :frontend:npmDev`) |
| Backend tests (unit, REST, ArchUnit) | `./gradlew :backend:test` |
| Frontend tests (Vitest) | `cd frontend && npm test` |
| Frontend type check + build | `cd frontend && npm run build` |
| E2E tests (both dev servers running) | `./gradlew :e2e:e2eTest` (once: `./gradlew :e2e:installBrowsers`) |
| Start both dev servers in new windows | `./gradlew :e2e:startE2eServers` |
| Production build incl. SPA (`backend/build/quarkus-app/`) | `./gradlew :backend:quarkusBuild` |
| Android: build / install debug app (emulator → `10.0.2.2:4724`) | `cd android && ./gradlew assembleDebug` / `installDebug` |
| Android: unit + integration tests (integration needs the backend) | `cd android && ./gradlew testDebugUnitTest` |
| Android: regenerate texts / icons from the web app | `python android/scripts/sync_strings.py` / `sync_icons.py` |

Dev data lives in `backend/data/` (gitignored); test data in `backend/build/test-data/`.

## Working conventions

- Solo project; the main branch is `main`.
- New user-facing text goes into the web's `de.json`/`en.json` first, then `sync_strings.py` for the app; app-only
  texts go into `android/app/src/main/res/values*/strings_app.xml` (both languages).
- A behavior change normally touches both clients: keep the ported logic in `android/…/sync/` and `domain/` in
  step with `frontend/src/sync/` and `lib/` (their tests mirror each other).
- The backend sends language-neutral data: error **codes**, never texts. The frontend translates them.
- Models, services and repositories are tested as plain JUnit 5 (no `@QuarkusTest`); use `@QuarkusTest` +
  RestAssured only for the REST layer.
- E2E tests create their own disposable users (email-disabled dev/test mode), run in desktop and mobile
  viewports, and never depend on debug endpoints in production code.

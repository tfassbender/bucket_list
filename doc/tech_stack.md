# Tech stack

Status of each decision: **Decided** (settled, build on it), **Proposed** (recommendation, waiting for
a final OK) or **Open** (not decided yet, don't hard-code).

## Overview

| Area | Choice | Status |
|---|---|---|
| Backend | Quarkus + Kotlin, Gradle Kotlin DSL, JVM 21 | Decided |
| Frontend | React + TypeScript + Vite (static SPA served by Quarkus), React Router | Decided |
| Styling | Plain CSS: CSS Modules + design tokens as CSS custom properties | Decided |
| Storage | File-based JSON + plain image files, **no database** | Decided |
| Auth | Email + password, BCrypt, HS256 JWT, as in `../mr_right_puzzle` / `../avalons_final_stand` | Decided |
| Sharing | Shared spaces (see [accounts_and_sharing.md](accounts_and_sharing.md)) | Decided |
| Realtime | **No live updates.** Refetch when the page is entered; optimistic locking against lost updates (see [sync.md](sync.md)) | Decided |
| i18n | Translation files with react-i18next; **German is the default**, English second, more languages possible later | Decided |
| Platform | Works on desktop, **optimized for mobile** | Decided |
| Repo layout | One Gradle project with the modules `backend` / `frontend` / `e2e`, like the siblings; the Android app lives in `android/` as a separate Gradle build in the same repo | Decided |
| Backend structure | Packages by feature, loosely hexagonal, guarded by a few ArchUnit tests | Decided |
| Testing | JUnit 5 + RestAssured, ArchUnit, Vitest, Playwright (Java) | Decided |
| Android app | Native Kotlin app (Compose), second client of the same REST API and login (see [below](#android-app-decided)) | Decided |
| Deployment | Standard Quarkus build (`backend/build/quarkus-app/`, started with `quarkus-run.jar`) that also serves the built SPA | Decided |
| Hosting / domain / SMTP | Handled by the owner outside this repo | — |
| Milestones | **1: web app** (backend + SPA). **2: Android app.** Scope in [milestones.md](milestones.md) | Decided |

## Backend: Quarkus + Kotlin (Decided)

- Same setup as `../mr_right_puzzle` and `../avalons_final_stand`:
  - `kotlin("jvm")` + `kotlin("plugin.allopen")` (open classes for `@Path`, `@ApplicationScoped`, `@QuarkusTest`),
  - `quarkus-kotlin`, `quarkus-rest-jackson`, `jackson-module-kotlin`, `compilerOptions.javaParameters = true`,
  - **the Kotlin plugin version must match the Kotlin version that the Quarkus BOM enforces** (see the comment
    in `../avalons_final_stand/gradle.properties`, where a version mismatch caused `NoSuchMethodError`s).
- Scaffold with `quarkus create app --kotlin --gradle-kotlin-dsl` or code.quarkus.io; don't write the
  build files by hand.
- Base package: `com.tfassbender.bucketlist`.
- Ports: backend **4724**, Vite dev server **5175**, which proxies `/api` to the backend. Siblings
  already use 4711 to 4720, and `mr_right_puzzle` uses 5174.
- The backend sends **language-neutral data**: error *codes*, not texts. All texts are rendered by the
  frontend, so a backend error code `X` maps to a message key such as `error.X`.

## Repo layout (Decided)

One Gradle project (Kotlin DSL), shaped like `../mr_right_puzzle` and `../avalons_final_stand`:

```
bucket_list/
├── backend/    Quarkus + Kotlin
├── frontend/   React + Vite (npm, wrapped by Gradle tasks); the build output is served by the backend
├── e2e/        Playwright (Java/Kotlin) tests against running dev servers
├── android/    Android app (milestone 2), a separate Gradle build, see below
└── doc/        decision documents
```

`android/` is **in the same repo but not part of the root Gradle build** (it has its own
`settings.gradle.kts` and wrapper):
- one repo, because the API and both clients change together and share the decision docs; with two
  repos they have to be kept in step by hand;
- a separate build, because the Kotlin version of the backend is pinned by the Quarkus BOM, while the
  Android Gradle Plugin and the Compose compiler have their own Kotlin/Gradle requirements. Keeping the
  builds apart lets each side upgrade on its own, and the backend build doesn't need the Android SDK;
- Android Studio opens `android/`, IntelliJ opens the root project.
- No git submodule: it would add a second repo plus pointer bumps without any benefit here.

## Backend structure (Decided: by feature, loosely hexagonal)

The code is organized **by feature**, with the main idea of hexagonal architecture but without strict
ports and adapters everywhere: the core of each feature (model + rules) knows nothing about HTTP,
Quarkus or the file format. The project is small, so we don't add interfaces just to have them.

```
com.tfassbender.bucketlist
├── auth/            accounts, login, tokens: service + repository
├── space/           spaces, members, invites, lists, items: service + repository
├── image/           image upload/storage (later)
│   └── …/model/     each feature's domain model: plain Kotlin data classes and rules
├── storage/         shared file infrastructure (AtomicJsonFile, JSON mapper)
└── rest/            REST resources, DTOs, exception mapper (the only place that knows HTTP)
```

- **Model** (`<feature>.model`): pure Kotlin; no Quarkus, Jakarta, Jackson or file I/O. Domain rules
  (for example "move item X after item Y", version increments) live here and are unit-tested directly.
- **Service** (`<feature>`): the use cases; checks permissions (space membership), takes the lock and
  calls the repository. It is the boundary the REST layer talks to.
- **Repository** (`<feature>`): a plain class reading and writing that feature's JSON files through
  `storage`. It can be unit-tested against a temp directory. Add an interface only if a second
  implementation actually appears.
- **`rest`**: translates HTTP to service calls and maps model objects to DTOs. DTOs never leak into the
  feature packages.

### ArchUnit rules

A small `ArchitectureTest` (plain JUnit 5, no `@QuarkusTest`) keeps this structure clean:

1. No dependency cycles between the top-level packages.
2. `<feature>.model` doesn't depend on Quarkus, Jakarta, Jackson, Vert.x or `java.nio.file`.
3. Feature packages (`auth`, `space`, `image`) and `storage` don't depend on `rest`.
4. Only `rest` uses JAX-RS (`jakarta.ws.rs..`).
5. `storage` doesn't depend on any feature package (it's plain infrastructure).

Keep the set small; add a rule only when a real violation shows that it's needed.

## Frontend: React (Decided)

### Why React and not Svelte?

React is a good fit. Size doesn't decide it:
- React 19 + ReactDOM add roughly **60 kB gzipped** of runtime once. Svelte compiles to almost none,
  and Preact is about 4 kB. For an app with a handful of screens that's a small one-time download, and
  the service worker caches it after the first visit.
- The real differences are boilerplate and ecosystem. Svelte needs a bit less code for forms; React has
  the larger ecosystem, which is exactly what this app needs: mature, touch-friendly drag-and-drop for
  reordering, data fetching with refetch on focus, and i18n.
- `../avalon` and `../capture_royale` use React. `../mr_right_puzzle` uses **Preact**, which has the
  React API at 4 kB, so its code is still a useful reference.

There's no strong argument for Svelte here, so **React** it is.

### Libraries

Decided (chosen from the candidates when milestone 1 was implemented):

| Concern | Choice | Notes |
|---|---|---|
| Build | Vite + TypeScript | |
| Routing | React Router | |
| Server state | TanStack Query | Refetch on mount, window focus and reconnect covers most of [sync.md](sync.md); `pageshow` is added by hand. |
| Reordering | dnd-kit (`@dnd-kit/sortable`) | Touch and keyboard sensors. |
| i18n | react-i18next | `src/locales/de.json` (reference) and `src/locales/en.json`; a test keeps the keys in sync. |
| Icons | Font Awesome Free (solid) | No emoji as icons. |
| Tests | Vitest + Testing Library | |

Still a candidate: **vite-plugin-pwa** (installable app), not in milestone 1.

### Styling (Decided: plain CSS)

| Option | Pros | Cons |
|---|---|---|
| **Plain CSS: CSS Modules + custom properties** | No extra dependency (Vite supports `*.module.css` out of the box); styles are scoped per component; light/dark theme is just a second set of custom properties; JSX stays readable; `../mr_right_puzzle` does the same. | You name classes yourself; consistency in spacing and colors relies on discipline (the tokens help). |
| Tailwind CSS | Fast to write, consistent spacing/colors from the default scale, good responsive utilities. | Another tool and its class vocabulary; long `className` strings in JSX; for a handful of screens its main advantage (consistency across a large team or codebase) barely matters. |

Decision: **plain CSS**, because the app has only a few screens:
- `src/styles/tokens.css` defines colors, spacing, radii and font sizes as CSS custom properties, with the
  dark theme as default and a light-theme override under `:root[data-theme='light']` (the account setting
  "system" is resolved to dark/light in `src/lib/theme.ts`);
- `src/styles/global.css` holds the reset, base element styles and the layout shell;
- one `Component.module.css` per component, using only the tokens (no raw hex colors or pixel spacing);
- mobile-first: base styles target the phone, `@media (min-width: …)` adds desktop enhancements.

If it starts to feel repetitive, adding Tailwind later is a cheap change.

### Internationalization

- **German is the default**, English is available. The language is chosen in the user menu, saved to the
  account and falls back to the browser language.
- **No hard-coded user-facing strings**; every text goes through a translation key. Keep the effort
  small for now (de + en only), but keep the structure ready for more languages: one JSON file per
  locale, plus a test that checks the keys stay in sync.

## Android app (Decided)

A native Android app as a **second client** next to the web frontend. It uses the **same REST
endpoints and the same login** (email + password, JWT); the backend gets no Android-specific endpoints.
It was built in **milestone 2** and behaves like the web app: the same pages, texts, colors and rules.

Decided:
- Lives in `android/` as a separate Gradle build (see [Repo layout](#repo-layout-decided)). How to build,
  run and release it: [android/README.md](../android/README.md).
- **Token storage:** the JWT is stored in **DataStore**, encrypted with an AES key kept in the
  **Android Keystore** (via Tink). The password is never stored. `EncryptedSharedPreferences` is
  not used because it is deprecated. Details in
  [accounts_and_sharing.md](accounts_and_sharing.md#authentication-decided-same-approach-as-mr_right_puzzle--avalons_final_stand).
- **i18n:** Android string resources, German in the default `values/strings.xml`, English in
  `values-en/strings.xml`. Backend error codes map to resources such as `error_VERSION_CONFLICT`.
  The account's language setting is applied with per-app locales (`AppCompatDelegate.setApplicationLocales`).
  The shared texts are **generated from the web app's translations** (`android/scripts/sync_strings.py`,
  which also writes the error-code mapping); texts only the app needs live in `strings_app.xml`.
- **Sync:** the same rules as the web app (see [sync.md](sync.md#android-app)).

Stack (Decided on 2026-12-14, the same as the sibling app `shopping_list_android`):

| Concern | Choice | Notes |
|---|---|---|
| UI | Kotlin + Jetpack Compose, Material 3 | Material only for building blocks (sheets, menus, date picker); the look comes from the web's design tokens (`ui/theme/Theme.kt`). |
| Navigation | A small hand-rolled back stack (`ui/navigation/Navigator.kt`) | Screens mirror the web routes; ViewModels live per back stack entry. No Navigation Compose. |
| HTTP | Retrofit + OkHttp + kotlinx.serialization | DTOs written by hand (`data/remote/Dtos.kt`), mirroring `frontend/src/api/types.ts`. If they drift, an OpenAPI spec generated by Quarkus is the fallback. |
| DI | Manual (`AppContainer`) | |
| Images | Coil 3; photos are resized with `ImageDecoder` before upload | Same limits as the web (2000 px + 480 px thumbnail, JPEG 85, no EXIF). |
| Icons | Font Awesome Free as vector drawables | Generated from the frontend's `node_modules` (`android/scripts/sync_icons.py`). |
| Tests | JUnit 4 + kotlinx-coroutines-test + MockWebServer | JUnit 4, not 5: the Android Gradle plugin runs JVM unit tests on JUnit 4 out of the box. Plus an integration test against a running local backend (skipped without one). |

Differences from the web app, because a native app works differently:
- Invite links point to the web app. The app shares them through the Android share sheet and joins a space
  through a **pasted link or token** ("Mit Einladungslink beitreten" in the space switcher). Email links
  (verify email, reset password) open in the browser, as before. No App Links (they would need an
  `assetlinks.json` on the server).
- Photos are added from the system photo picker or the camera (a small menu), where the web uses a file input.
- The target date is picked with a date picker and can be removed with an ×.

## Storage: JSON files + image files (Decided)

No database. The data directory is configured with `bucketlist.data.dir`:

```
data/
├── users/<userId>.json         one file per account
├── spaces/<spaceId>.json       one file per space: members, invites, lists, items
└── images/<imageId>.jpg (+ .thumb.jpg)  uploaded images, metadata in the space JSON
```

- All JSON writes go through an `AtomicJsonFile` helper (write a temp file, then move it into place),
  as in the sibling projects.
- A per-space lock serializes concurrent writes to the same space file.
- **Images** are plain files; the space JSON holds only metadata (id, item/list reference, size, who
  uploaded it). Deleting an item or space also deletes its image files. Backups remain "copy the `data/`
  directory". Upload and serving details are in [design.md](design.md#images).

## Realtime: none (Decided)

No SSE or WebSockets. Fresh data comes from refetching when a page is opened or the tab becomes visible
again, and lost updates are prevented with version numbers. See [sync.md](sync.md).

## Testing (Decided)

- Backend: JUnit 5. Models, services and repositories are plain unit tests; REST endpoints use
  `@QuarkusTest` + RestAssured. ArchUnit for the architecture rules above.
- Frontend: Vitest + Testing Library.
- E2E: Playwright (Java) in an `e2e` Gradle module, run in a desktop and a mobile viewport. Tests register
  their own disposable users through the email-disabled dev mode.
- Android: JUnit 4 unit tests for the sync logic, the domain helpers and the API client (MockWebServer), plus an
  integration test against the local backend. They mirror the web's tests where the logic is ported.

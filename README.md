# Bucket List

A small web app for keeping bucket lists and working on them together, for example as a couple.
Lists live in **spaces**: everyone has a private personal space and can invite others into a shared
space, where all members see and edit the same lists. It works on desktop and is optimized for mobile.

> **Status:** milestone 1 (web app) done; milestone 2 (Android app in [`android/`](android/)) implemented. The decisions are documented in [`doc/`](doc/).

## Development

```
./gradlew :backend:quarkusDev      # backend on http://localhost:4724
cd frontend && npm run dev         # SPA on http://localhost:5175
./gradlew :backend:test            # backend tests
cd frontend && npm test            # frontend tests
./gradlew :e2e:e2eTest             # e2e tests (both servers running)
```

Android app (a separate Gradle build, see [android/README.md](android/README.md)):

```
cd android && ./gradlew installDebug       # debug app on the emulator, talks to the local backend
cd android && ./gradlew testDebugUnitTest  # unit tests (+ integration test if the backend runs)
```

## Production configuration

`./gradlew :backend:quarkusBuild` builds the standard Quarkus layout in `backend/build/quarkus-app/` (deploy the whole
folder, start it with `java -jar quarkus-run.jar`), which also serves the
SPA. Everything environment-specific is configurable; put the overrides into `config/application.properties`
next to the working directory of the JAR (gitignored as `backend/config/application.properties`), or pass
them as environment variables / `-D` system properties.

| Property | Purpose |
|---|---|
| `bucketlist.data.dir` | Directory for `users/`, `spaces/` and `images/` (default `data`) |
| `smallrye.jwt.sign.key.location`, `smallrye.jwt.verify.key.location` | Your own HS256 JWK; the committed `jwt-dev-secret.jwk` is for development only |
| `bucketlist.auth.jwt.expiration-hours` | Token lifetime (default 8760 = 365 days) |
| `quarkus.mailer.from`, `quarkus.mailer.host`, `quarkus.mailer.port`, `quarkus.mailer.username`, `quarkus.mailer.password`, `quarkus.mailer.tls` / `quarkus.mailer.start-tls` | SMTP for verification and password-reset emails |
| `bucketlist.auth.email-verification.link-base-url` | Public URL of the `/verify-email` page used in emails |
| `bucketlist.auth.password-reset.link-base-url` | Public URL of the `/reset-password` page used in emails |
| `bucketlist.auth.email-disabled` | `true` skips email verification (default `false` in production) |
| `bucketlist.invites.ttl-days` | How long invite links stay valid (default 7) |
| `bucketlist.images.signing-key` | Secret for signing image URLs; if unset, a random key per start (issued image URLs then expire on restart) |
| `quarkus.http.port` | HTTP port (default 4724) |

## Tech stack

- **Backend:** Quarkus + Kotlin, Gradle (Kotlin DSL)
- **Frontend:** React + TypeScript + Vite, React Router, plain CSS
- **Android app:** native Kotlin app (Jetpack Compose) in `android/`, using the same REST API
- **Storage:** JSON files and image files, no database
- **Auth:** email + password, JWT
- **i18n:** German (default) and English
- **Tests:** JUnit 5, RestAssured, ArchUnit, Vitest, Playwright; JUnit 4 + MockWebServer for the Android app

## Documentation

- [doc/tech_stack.md](doc/tech_stack.md): tech stack, repo layout and backend structure
- [doc/accounts_and_sharing.md](doc/accounts_and_sharing.md): accounts and sharing
- [doc/sync.md](doc/sync.md): refreshing data and avoiding lost updates
- [doc/api.md](doc/api.md): REST API
- [doc/milestones.md](doc/milestones.md): milestones and their scope
- [android/README.md](android/README.md): building, testing and releasing the Android app
- [doc/design.md](doc/design.md): domain model, screens, API sketch
- [doc/ideas.md](doc/ideas.md): feature ideas
- [mockup/](mockup/): HTML/CSS mockups

# Bucket List – Android app

The native Android client (milestone 2): the same pages, texts, colors and rules as the web app, talking to the
same REST API (`doc/api.md`). Decisions: `doc/tech_stack.md` ("Android app"), sync rules: `doc/sync.md`.

This is a **separate Gradle build** (not part of the root build): open `android/` in Android Studio.
Kotlin + Compose + Material 3, minSdk 31, targetSdk 36, Java 11, AGP 9 (Gradle 9.4.1 via the wrapper).

## Commands

Run from `android/` (with Android Studio's JDK, e.g. `JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"`):

```sh
./gradlew assembleDebug          # build the debug app (…bucketlist.debug, "Bucket List (Debug)")
./gradlew installDebug           # install it on the running emulator / device
./gradlew testDebugUnitTest      # unit tests (+ the integration test if a backend runs on localhost:4724)
./gradlew lintDebug
./gradlew assembleRelease        # release APK; signed with signing/, see below
```

The debug app talks to the local dev backend (`./gradlew :backend:quarkusDev` in the repo root, port 4724, email
verification off). The emulator reaches it at `http://10.0.2.2:4724/` (the default). On a real device run
`adb reverse tcp:4724 tcp:4724` and build with `-PdevApiBaseUrl=http://localhost:4724/`. Plain HTTP only works for
these local hosts in debug builds (`src/debug/res/xml/network_security_config.xml`).

Integration test against another server: `./gradlew testDebugUnitTest -Dbucketlist.it.baseUrl=http://localhost:4733/`.

## Keeping it in step with the web app

- **Texts:** `python android/scripts/sync_strings.py` (from the repo root) turns `frontend/src/locales/de.json` and
  `en.json` into `values/strings.xml` (German, default) and `values-en/strings.xml`, and writes
  `ui/common/ErrorStrings.kt` (error code → text). Never edit those files by hand. App-only texts:
  `res/values*/strings_app.xml`.
- **Icons:** `python android/scripts/sync_icons.py` converts the Font Awesome icons the web uses (from
  `frontend/node_modules`, run `npm install` there first) into `res/drawable/fa_*.xml`.
- **API:** the DTOs in `data/remote/Dtos.kt` and the endpoints in `data/remote/BucketListApi.kt` mirror
  `frontend/src/api/types.ts` and `spaces.ts`/`auth.ts`. Change them together with the backend's `rest` package.
- **Ported logic** (keep both sides in step, the tests mirror the web's): `sync/Sync.kt` (`merge.ts`, `changes.ts`),
  `sync/AutoSavedDraft.kt` (`useDraft`, `useVersionedSave`, `useAutoSavedDraft`), `domain/Domain.kt` (`lib/`),
  `data/ImagePreparer.kt` (`resizeImage.ts`).

## Structure

`com.tfassbender.bucketlist`:

- `data/remote/` – Retrofit API, hand-written DTOs, `ApiResult`/`ApiError` (stable error codes), OkHttp client with
  `AuthInterceptor` (token only to the API host, only over HTTPS or to a local dev host, 401 → logout).
- `data/local/` – `TokenCipher` (Tink, Keystore master key) + `SessionStore` (encrypted token in DataStore),
  `DevicePreferences` (current space, last theme).
- `data/repo/` – `AuthRepository` (session, account), `BucketRepository` (spaces, lists, items, images with an
  in-memory cache, like TanStack Query in the web app).
- `sync/` – autosave drafts, three-way merge, changed-meanwhile diff. `domain/` – pure helpers.
- `ui/` – one package per page (`auth`, `home`, `list`, `item`, `space`, `invite`, `account`), `common/` (shared
  components, refresh/flush effects, sortable column), `navigation/` (back stack), `theme/` (the web's tokens).
- `AppContainer` – manual dependency injection.

## Release

1. Server: `releaseApiBaseUrl` in `gradle.properties` (default `https://bucket-list.tobias-fassbender.com/`); change it
   there or per build with `-PreleaseApiBaseUrl=https://…/`. The release build refuses to run without an https URL.
2. Signing: put the keystore and `keystore.properties` into `android/signing/` (gitignored, the repo is public; keep
   a backup elsewhere). Every update must be signed with the same key.

   ```properties
   storeFile=signing/release.jks
   storePassword=…
   keyAlias=bucketlist
   keyPassword=…
   ```

   Create a key once with `keytool -genkeypair -v -keystore signing/release.jks -alias bucketlist -keyalg RSA -keysize 4096 -validity 36500`.
   Without `signing/` the release APK is unsigned. The current `signing/` is the shared key of the owner's other apps
   (alias `shopping-list`).
3. Raise `appVersion` in `app/build.gradle.kts` (versionCode is derived from it), then `./gradlew assembleRelease`.

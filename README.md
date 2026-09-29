# Zenny

Personal expense tracker (JPY). Kotlin Multiplatform with a shared Compose Multiplatform UI: Android and
iOS render the same composables. See [CLAUDE.md](./CLAUDE.md) for architecture, conventions and gotchas.

## Layout

- [`shared/`](./shared/src) is the data layer, domain and all UI (`commonMain`), plus thin `androidMain` / `iosMain` pieces.
- [`androidApp/`](./androidApp) is the Android entry point.
- [`iosApp/`](./iosApp) is the Xcode project; it wraps `MainViewController` from the `Shared` framework.

## Running

- Android: `./gradlew :androidApp:installDebug`. Debug talks to `http://10.0.2.2:8000/` (the host machine from the emulator).
- iOS: open [`iosApp/`](./iosApp) in Xcode and run. The API URL is `ZENNY_BASE_URL` in `iosApp/Configuration/Config.xcconfig`.
- Release (Android): `./gradlew :androidApp:assembleRelease -Pzenny.releaseBaseUrl=https://your.api/`. R8 and resource shrinking are on.
  The APK is unsigned; add a signing config before distributing.

## Checks

- `./gradlew :shared:compileKotlinIosSimulatorArm64` shows real iOS compile errors.
- `./gradlew :shared:testAndroidHostTest` and `./gradlew :shared:iosSimulatorArm64Test` run the tests (same suite, in `commonTest`).
- CI (GitHub Actions, `.github/workflows/ci.yml`) runs both test suites and the Android debug/release and Xcode builds on every push to `main` and every pull request.

Seeded backend login for local development: `test@example.com` / `password`.

# Audit Fixes Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix what the 2026-12-09 KMP / Android-skills audit found: debug tooling in the release APK, the CSV export's main-thread disk write, two layout/colour reads in composition, missing CI checks, and the missing Baseline Profile.

**Architecture:** Build-file and CI changes, one `expect`/`actual` signature change (the file sharer becomes `suspend`), two modifier swaps, and a new `:baselineprofile` test module that drives the **preview** variant (sample data at release speed) and merges its profile into `androidApp/src/main`.

**Tech Stack:** Gradle 9.1 / AGP 9.0.1 / Kotlin 2.4.10 / Compose Multiplatform 1.11.1; androidx.baselineprofile 1.5.0, benchmark-macro-junit4 1.5.0, uiautomator 2.4.1, profileinstaller 1.4.1.

**Spec:** No spec document. The source is the audit given in the session on 2026-12-09. Its findings are restated here:
1. `shared/build.gradle.kts` puts `compose.uiTooling` in `androidMain` `implementation`. The release APK then carries `ui-tooling:1.11.1`, and its merged manifest declares `androidx.compose.ui.tooling.PreviewActivity` with `android:exported="true"`.
2. These are declared but unused: the catalog's `androidx-appcompat`, `androidx-core-ktx`, `androidx-espresso`, `androidx-testExt`, `junit` and `kotlin-testJunit`; `withDeviceTestBuilder` with no device tests; and `uiToolingPreview` in `androidMain` and in `androidApp`.
3. `kotlinx-coroutines-core` is used but only arrives transitively. Lifecycle is on `2.11.0-beta01`, and `2.11.0` is stable.
4. The CSV export (`MainRoute.kt:113-118` → `ShareFile.android.kt:17-21`, and the same on iOS) builds the CSV and writes the file on the main thread.
5. `AddSheet.kt:132,162` use `onGloballyPositioned` only to keep live `LayoutCoordinates` for later. `ChipRow` reads an animated background colour in composition.
6. CI runs no Android Lint, and builds an APK although release ships as an App Bundle.
7. There is no Baseline Profile.

## Global Constraints

- Default everything to `commonMain`; a platform source set only when the compiler forces it.
- `androidx.*` in `commonMain` must be an `org.jetbrains.androidx.*` mirror.
- Never wrap Ktor in `withContext(Dispatchers.IO)`. Plain file I/O may use it.
- Any broad `catch (e: Throwable)` rethrows `CancellationException` first.
- New user-visible strings go in both `values/` and `values-ja/` (this plan adds none).
- Test names are legal on Kotlin/Native: no `,` `(` `)` `.` `:` in backtick names.
- No mocks of our own classes.
- Release never uses `SampleServer` (`SAMPLE_DATA` stays `false` for `release`).
- Words never travel; tap targets work mid-animation. Don't change any animation's look.

## Review Focus

1. **Export tapped twice quickly** → one share sheet. A second run must not `deleteRecursively` the folder while the first is still writing. Task 2 Step 4 covers this.
2. **Signing out while the CSV is being written** → the coroutine is cancelled. Nothing crashes, and no share sheet appears over sign-in. Task 2 Step 4 covers this.
3. **A dependency later brings back `ui-tooling`** → CI fails. Task 1's guard step covers this.
4. **Android Studio previews** still find `ui-tooling` on the debug classpath, so adding an `@Preview` later works. Task 1 Step 4 covers this.
5. **The Baseline Profile's generated build types** (`nonMinifiedPreview`, `benchmarkPreview`) keep sample data, while `release` keeps `SAMPLE_DATA=false`. Task 5 Step 6 covers this.

---

### Task 1: Keep debug tooling out of release; tidy dependencies

**Files:**
- Modify: `shared/build.gradle.kts` (androidMain deps, `withDeviceTestBuilder`, commonMain deps)
- Modify: `androidApp/build.gradle.kts` (drop `uiToolingPreview`)
- Modify: `gradle/libs.versions.toml`
- Modify: `.github/workflows/ci.yml`

**Interfaces:** Produces the catalog alias `libs.kotlinx.coroutines.core`.

- [ ] **Step 1: Write the guard, and confirm it fails today.** Add a CI step to the android job, after "Test and build":
  ```yaml
  - name: Release carries no Compose debug tooling
    run: |
      if ./gradlew -q :androidApp:dependencies --configuration releaseRuntimeClasspath | grep -q 'compose.ui:ui-tooling:'; then
        echo "ui-tooling is on the release classpath (it ships an exported PreviewActivity)"; exit 1
      fi
  ```
  Run the same shell locally. Expected: it prints the message and exits 1.
- [ ] **Step 2: Fix the build files.**
  - In `shared`:
    - Remove `implementation(libs.compose.uiTooling)` and `implementation(libs.compose.uiToolingPreview)` from `androidMain`.
    - Keep the `androidRuntimeClasspath(libs.compose.uiTooling)` block, which IDE previews use.
    - Remove `withDeviceTestBuilder { … }`.
    - Add `implementation(libs.kotlinx.coroutines.core)` to `commonMain`.
  - In `androidApp`, remove `implementation(libs.compose.uiToolingPreview)`.
  - In the catalog:
    - Add `kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "kotlinxCoroutines" }`.
    - Delete the six unused libraries and the version keys only they use: `androidx-appcompat`, `androidx-core`, `androidx-espresso`, `androidx-testExt`, `junit`.
    - Set `androidx-lifecycle = "2.11.0"`.
- [ ] **Step 3: Run the guard again.** Expected: exit 0. Then check the merged manifest:
  ```bash
  ./gradlew :androidApp:processReleaseManifest && ! grep -q PreviewActivity androidApp/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml
  ```
  Expected: exit 0.
- [ ] **Step 4: Check that debug still has tooling, and that everything builds.**
  ```bash
  ./gradlew -q :androidApp:dependencies --configuration debugRuntimeClasspath | grep -c 'compose.ui:ui-tooling:'
  ./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug :androidApp:assembleRelease :shared:compileKotlinIosSimulatorArm64
  ```
  Expected: a count ≥ 1, and BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `build: keep Compose debug tooling out of release; drop unused dependencies`

### Task 2: Export the CSV off the main thread

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/settings/ShareFile.kt`
- Modify: `shared/src/androidMain/kotlin/com/faceentry/zenny/ui/settings/ShareFile.android.kt`
- Modify: `shared/src/iosMain/kotlin/com/faceentry/zenny/ui/settings/ShareFile.ios.kt`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/MainRoute.kt:82-118`

**Interfaces:** Produces `expect fun rememberFileSharer(): suspend (name: String, text: String) -> Unit`. Call it from a coroutine on the main dispatcher. It writes on `Dispatchers.IO`, then opens the share sheet on the caller's dispatcher.

No unit test is possible: CLAUDE.md lists composables and the platform share code as untested. `transactionsCsv` already has tests. Verification is the compile on both platforms plus the manual checks in Step 4.

- [ ] **Step 1: Change the `expect` and both `actual`s to the suspend type.**
  - Android: wrap the folder delete/mkdirs and `writeText` in `withContext(Dispatchers.IO)`. Create the URI and intent, and call `startActivity`, after it returns.
  - iOS: wrap `writeToFile` in `withContext(Dispatchers.IO)` (import `kotlinx.coroutines.IO`). Look up `topViewController()` and present the sheet after it returns.
- [ ] **Step 2: Launch the export from `MainRoute`.**
  - Add `val scope = rememberCoroutineScope()` and `val exporting = remember { arrayOfNulls<Job>(1) }`, following the file's `arrayOfNulls` style. Add `scope` to the `remember(vm, share, onSignOut)` keys.
  - In the `"csv"` branch, when there are entries and `exporting[0]?.isActive != true`, set `exporting[0] = scope.launch { share(name, withContext(Dispatchers.Default) { transactionsCsv(…) }) }`.
  - Read the three repository values before launching, so the CSV matches what was on screen when tapped.
- [ ] **Step 3: Build.** Run `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug :shared:compileKotlinIosSimulatorArm64`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Manual check** on the emulator, debug build with sample data:
  - Settings → Export to CSV opens the share sheet once, with `zenny-<date>.csv` attached.
  - Tapping it twice quickly still opens only one sheet.
  - Tapping it and signing out at once leaves no crash in logcat.
- [ ] **Step 5: Commit** `fix(export): write the CSV off the main thread`

### Task 3: Stop reading positions and colours in composition

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/transaction/AddSheet.kt:132,162`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/components/Controls.kt:150-155`

**Interfaces:** No signature changes. `AddActions.onButtonPlaced` and `onScan` still receive live `LayoutCoordinates`.

- [ ] **Step 1: In `AddSheet`, replace both `onGloballyPositioned` calls with `onPlaced`.** Both only keep the live coordinates object, which is queried later, so the callback type is identical.
- [ ] **Step 2: In `ChipRow`, draw the chip background in the draw phase.**
  - Replace `.background(back, RoundedCornerShape(12.dp))` with `.drawBehind { drawRoundRect(back, cornerRadius = CornerRadius(12.dp.toPx())) }`, keeping it at the same place in the chain.
  - Leave the chip's `onGloballyPositioned` alone. It is attached only when a chip is chosen, and `onPlaced` would not fire on that change.
- [ ] **Step 3: Build.** Run `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug :shared:compileKotlinIosSimulatorArm64`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Manual check** with `animator_duration_scale 8`, then set it back to `1`:
  - Scan grows out of the Scan button.
  - Saving shrinks into the entry from the Save button.
  - Chip selection fades its background as it did before.
- [ ] **Step 5: Commit** `perf: read chip colour and sheet positions outside composition`

### Task 4: Lint and the App Bundle in CI

**Files:**
- Modify: `.github/workflows/ci.yml`
- Possibly modify: whatever `lintRelease` reports as an error

- [ ] **Step 1: Run `./gradlew :androidApp:lintRelease` locally.** Read the report at `androidApp/build/reports/lint-results-release.html`. Fix real errors in the code. Do not add a baseline file: a baseline hides findings.
- [ ] **Step 2: Update CI.** In the android job's "Test and build" step, change `:androidApp:assembleRelease` to `:androidApp:bundleRelease` and add `:androidApp:lintRelease`. Add `**/build/reports/lint-results-*.html` to the failure artifact paths.
- [ ] **Step 3: Run `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug :androidApp:bundleRelease :androidApp:lintRelease`.** Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** `ci: run Android Lint and build the release App Bundle`

### Task 5: Baseline Profile

**Files:**
- Create: `baselineprofile/build.gradle.kts`, `baselineprofile/src/main/AndroidManifest.xml`
- Create: `baselineprofile/src/main/kotlin/com/faceentry/zenny/baselineprofile/BaselineProfileGenerator.kt`
- Modify: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `androidApp/build.gradle.kts`
- Generated (commit it): `androidApp/src/main/generated/baselineProfiles/baseline-prof.txt`
- Modify: `CLAUDE.md` (Commands, plus one line under Modules)

**Interfaces:**
- Catalog plugins: `androidTest = com.android.test` (`agp`) and `baselineprofile = androidx.baselineprofile` (`1.5.0`).
- Catalog libraries: `androidx-benchmark-macro-junit4` 1.5.0, `androidx-uiautomator` 2.4.1, `androidx-testExt-junit` 1.3.0 and `androidx-profileinstaller` 1.4.1.

- [ ] **Step 1: Add the `:baselineprofile` module.** It applies `androidTest` and `baselineprofile`, with:
  - `targetProjectPath = ":androidApp"`
  - `namespace = "com.faceentry.zenny.baselineprofile"`
  - `minSdk = 28`, the same `compileSdk`, and JVM 11
  - `experimentalProperties["android.experimental.self-instrumenting"] = true`
  - `baselineProfile { useConnectedDevices = true }`

  Its dependencies are `androidx-testExt-junit`, `androidx-uiautomator` and `androidx-benchmark-macro-junit4`. Include it in `settings.gradle.kts`, and add both plugins to the root's `apply false` list.
- [ ] **Step 2: Consume the profile in `androidApp`.**
  - Apply `baselineprofile`.
  - Add `implementation(libs.androidx.profileinstaller)`. This is needed because the app is sideloaded, not installed from Play.
  - Add `baselineProfile(project(":baselineprofile"))`.
  - Add `baselineProfile { mergeIntoMain = true; saveInSrc = true; automaticGenerationDuringBuild = false }`.
- [ ] **Step 3: Write `BaselineProfileGenerator`.** It is a `@RunWith(AndroidJUnit4::class)` class with `@get:Rule val rule = BaselineProfileRule()` and one test, `generate`, that calls `rule.collect(packageName = "com.faceentry.zenny.preview", includeInStartupProfile = true)`. The journey:
  1. `pressHome(); startActivityAndWait()`.
  2. Wait up to 5 s for two `By.clazz("android.widget.EditText")` objects. Type `me@example.com` and `password` into them, then click `By.text("Sign in")`. Sample data accepts any password except `wrongpass`.
  3. Wait up to 10 s for `By.text("Activity")`. Click `Activity`, `Stats`, `Settings` and `Home` in turn, with `device.waitForIdle()` after each.
  4. Click `By.desc("Add transaction")`, wait for idle, then `device.pressBack()`.

  The texts are the English strings `login_action_btn`, `tab_*` and `action_add_transaction`, so the emulator must be in English.
- [ ] **Step 4: Boot the emulator and generate.**
  ```bash
  ~/Library/Android/sdk/emulator/emulator -avd Medium_Phone_API_36.1 -no-snapshot-save &
  adb wait-for-device
  ./gradlew :androidApp:generatePreviewBaselineProfile
  ```
  Expected: BUILD SUCCESSFUL, and `androidApp/src/main/generated/baselineProfiles/baseline-prof.txt` exists and contains `Lcom/faceentry/zenny/` rules.
- [ ] **Step 5: Check that release picks it up.** Run `./gradlew :androidApp:assembleRelease`. Expected: BUILD SUCCESSFUL, and `unzip -l androidApp/build/outputs/apk/release/*.apk | grep baseline.prof` lists `assets/dexopt/baseline.prof`.
- [ ] **Step 6: Check that sample data stays out of release.** Run `grep SAMPLE_DATA androidApp/build/generated/source/buildConfig/release/com/faceentry/zenny/BuildConfig.java`. Expected: `false`.
- [ ] **Step 7: Update CLAUDE.md.**
  - Add `./gradlew :androidApp:generatePreviewBaselineProfile   # needs an English emulator; commit the profile` to Commands.
  - Add one line to the module tree: `baselineprofile/ ← generates androidApp's startup profile from the Preview build`.
- [ ] **Step 8: Commit** `perf: baseline profile for startup and the four tabs`

## Not in this plan

- The scored R8 analysis needs AGP ≥ 9.3, or R8 9.4.34 or later temporarily set in `settings.gradle.kts`. AGP 9.5.3 is stable, but the upgrade is its own change.
- Material3 1.13 requires a matching Compose Multiplatform upgrade.
- Predictive-back progress driving the overlays' shrink is a feature, not a fix.
- Dependabot or Renovate would open PRs on GitHub. That is the owner's call.

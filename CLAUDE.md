# Zenny

Personal expense and income tracker. Kotlin Multiplatform with **shared Compose Multiplatform UI** —
Android and iOS render the same composables. Currency is JPY: amounts are whole yen,
stored as `Long`, never a decimal type.

One user: its owner. No accounts for others, no sharing, no public release.

**What it should look like and do** is in `docs/superpowers/specs/2026-12-08-zenny-redesign-design.md`, drawn in the mockup
`../zenny-mock/ink-calm/index.html`. Where they differ the spec wins. (`Zenny.dc.html` is the old design.)

## Modules

```
zenny-mobile/
├── shared/         ← everything: data layer, domain, and the Compose UI
├── androidApp/     ← MainActivity, ZennyApplication, res/, manifest. Nothing else.
├── baselineprofile/ ← generates androidApp's Baseline Profile (startup and the four tabs) on sample data
└── iosApp/         ← Xcode project; ContentView wraps MainViewControllerKt
```

`androidApp` and `iosApp` are thin entry points. If a screen or a repository is being
added there, it belongs in `shared` instead.

The Baseline Profile is generated from the plugin's non-minified release build, which (like `benchmarkRelease`)
answers from `SampleServer` so the journey can sign in; Preview ships the same profile. Regenerate it after big UI
changes. ui-tooling stays out of release: never `implementation` it in `androidMain` (CI checks).

## Source sets

```
shared/src/
├── commonMain/kotlin/com/faceentry/zenny/
│   ├── data/
│   │   ├── remote/      ZennyApi, ZennyHttpClient, TokenStore, dto/
│   │   ├── local/       PreferencesStore (theme, language, Home's layout …); no database yet
│   │   ├── mapper/      DTO ↔ domain
│   │   ├── repository/  AuthRepository, CategoryRepository, …, ServerList
│   │   ├── receipt/     reading a receipt's text;  export/ the CSV;  sample/ SampleServer
│   │   └── UndoCenter, WaitingEdits
│   ├── data/domain/     Category, Transaction, PaydayBudget … — no Compose, no Ktor imports
│   ├── di/              AppContainer, LocalAppContainer
│   ├── ui/theme/        Graphite (the palette), Type, Motion, Blur, AppLocale, ReducedMotion
│   ├── ui/stage/        the moving blocks
│   ├── ui/figure/       Hairline port: engine, six figures, HairlineFigure; fixtures from `node hairline/fixtures.mjs`; MIT notice in `Iso.kt` and `hairline/LICENSE`
│   ├── ui/welcome/      first-run welcome pages driven by pager swipe
│   ├── ui/main/         AppFrame (sign-in ↔ app), the four tabs, overlays
│   ├── ui/components/   pieces more than one screen uses
│   └── ui/<feature>/    Screen + ViewModel + Route, one package per feature
├── commonMain/composeResources/   drawable/, values/, font/
├── androidMain/  HttpEngine.android.kt (OkHttp), KeystoreTokenStore, SharedPreferencesStore, PlatformLog, ReceiptScanner (ML Kit), ShareFile
└── iosMain/      HttpEngine.ios.kt (Darwin), KeychainTokenStore, UserDefaultsStore, PlatformLog, ReceiptScanner (Vision), ShareFile, MainViewController.kt
```

**Default everything to `commonMain`.** Only demote to a platform source set when the
compiler forces it. `iosX64` is deliberately not a target — Compose Multiplatform no
longer publishes for the Intel simulator.

## Layering

UI → repository → (api | local). Rules:

- A ViewModel imports from `repository` and `domain` only. If it imports `data.remote`, a DTO has leaked.
- `domain/` types carry no Compose or Ktor types. Colours are `Long` ARGB, icons are stable `String` names, dates are ISO strings at the wire boundary.
- Repositories are the single source of truth and hold state in a `StateFlow`. One instance each, in `AppContainer`. Never construct one per screen — that would also mean one `HttpClient` per screen.
- Every list from the server is kept in a `ServerList`. It fetches again when something was saved while a list was on its way, and drops a list that arrives after `clear()`. `clear()` must never wait for a lock: a 401 calls it from inside the request that holds one.
- A POST without an answer may still have been saved. `TransactionRepository.create` and `RecurringRepository.logDue` look for that entry before sending it again.
- Screen state (`SignInUiState`) stays in its feature package; only genuinely shared types go in `domain/`.

## Conventions

**Results.** The API returns `ApiResult<T>` (`Success`/`Failure`), not `kotlin.Result`.
Failures are `ZennyError`, a sealed **interface** — not a `Throwable`. A `Throwable`
subclass must never be an `object`: its constructor captures a stack trace once and its
cause is mutable shared state. `ZennyError.Unexpected` *has* a cause; it isn't one.

**Coroutines.** `viewModelScope.launch` for calls; validate *before* launching. Never
wrap Ktor in `withContext(Dispatchers.IO)` — it suspends without blocking. Any broad
`catch (e: Throwable)` must rethrow `CancellationException` first.

**State.** `_state.update { it.copy(…) }`, never `_state.value = _state.value.copy(…)`.
Text fields use `TextFieldState` held on the ViewModel, outside the UI state data class.

**Screens are stateless.** `XScreen(state, callbacks)` + `XRoute()` that owns the
ViewModel and reads `LocalAppContainer`. Previews target `XScreen`.

**Design tokens only.** Colors come from `ZennyTheme.graphite` (`paper`, `ink`, `old`, `soft`, `tile`, `rest`, `line`),
never a raw hex in a screen. There is no accent and no error red: errors are words in ink, next to the field.
Category colors are stored but never shown.

**Typography and fonts.** Read `MaterialTheme.typography` (built once in `ZennyTheme`); never call
`ZennyTypography.build()` in a screen. Only Manrope ships — Japanese glyphs fall back to the platform
CJK font (checked on Android and the iOS simulator).

**Accessibility.** Tappable non-text things get a `contentDescription` (string resource) and a
`Role` (`clickable(role = Role.Button)`, `selectable(role = Role.RadioButton)`, tabs `Role.Tab`).
Decorative icons next to a text label stay `null`.

**Shared pieces** live in `ui/components/`: `OverlayPage` (a screen over the tabs), `EditPage` + `EditLine` / `TypeOver` /
`TypeYen` (lists edited in place), `Segments`, `ChipRow`, `MainButton`, `QuietButton`, `InkSwitch`, `InkField`, `Swap` /
`SwapText` (words that change in place) and `RollingYen`. Reuse them rather than copying.

**Errors to copy** go through `toMessage()` (`data/remote/ApiResult.kt`). A screen with a more specific
message handles that case first and falls through.

## Resources

Compose Resources, not Android `res/`. Files go in
`shared/src/commonMain/composeResources/`; accessors generate on build.

- **Icons: Android XML vector drawables, not SVG** — Compose Multiplatform supports SVG everywhere *except* Android. New ones match the `ic_line_*` set.
- Filenames lowercase with underscores: `ic_mail.xml` → `Res.drawable.ic_mail`.
- Category, payment and settings icons are the `ic_line_*` set; the bottom bar's icons are drawn in `BottomBar.kt`, because they move.
- Strip any `android:tint` from the XML; `Icon(tint = …)` supplies it. Newer exports fill with `@android:color/white`,
  which Compose Resources can't parse (it crashes when the icon is drawn): change it to `#000000`.
- `androidApp/res/` holds only what the OS reads before Kotlin runs: launcher icon, `app_name`, and the window theme/background.
- The logo (a receipt with a Z cut out) has its sources in `../zenny-mock/zenny-assets/` (SVGs, 1024 px PNG). White on
  graphite. In the app `ReceiptLogo` draws it. The launcher icon is an adaptive icon
  (`drawable/ic_launcher_foreground` + `_monochrome`, `values/ic_launcher_background`); the `mipmap-*` PNGs only serve
  API 24–25 and are resized from the 1024 PNG, the round ones clipped to a circle. iOS uses the same PNG (no alpha).

## Languages

English (`values/`) and Japanese (`values-ja/`). Settings has a switch; until it's used, the UI follows the phone's language, or the per-app
language in system settings: Android 13+ reads `androidApp/res/xml/locales_config.xml`, iOS reads `CFBundleLocalizations`
in `Info.plist` (and only runs in a language the bundle declares). Add every new string to **both** files.
The switch goes through `PlatformLanguage` (`ui/theme/AppLocale.kt`). It must change the words in place: anything that rebuilds
the content below it throws away the open tab.

- Dates go through `ui/components/Dates.kt` (`fullDate`, `dayHeading`, `monthYear`…) with `dateStyle()`,
  never a `LocalDate.Format` in a screen: Japanese isn't translated month names but a different shape, 2026年9月30日(水).
  `dateStyle()` reads the `date_style` string, so dates always match the language the strings resolved to.
- Plurals are `_one`/`_many` pairs; Japanese has no plural, so both read the same there.
- Copy that can wrap to a second line (messages, notes, empty states, dialog bodies) goes through
  `ui/components/LineBreaks.kt`: `stringResource(…).withJapaneseLineBreaks()`. It adds word joiners so a line never
  starts with ー, a small kana or 、。 (禁則). On iOS, Compose ignores the text's locale and `LineBreak` strictness, so this
  is the only thing that stops "カ / ード". Short one-line labels don't need it; English passes through unchanged.
- iOS strings the OS shows (the camera permission prompt) live in `iosApp/iosApp/<lang>.lproj/InfoPlist.strings`.
- The Japanese copy hasn't had a native speaker's review yet.
- Category names are data from the backend, so they stay in whatever language they were created in.

## Moving around

There is no navigation library. Three layers, bottom to top:

- **`AppFrame`** shows sign-in, the waiting logo or the app, by `AppPhase` (Starting, SignedOut, Loading, Failed, Ready,
  Leaving). The welcome shows while signed out until finished or the app has been Ready (`SettingsRepository.welcomed`). The logo prints while loading and the blocks burst out of it; signing out gathers them back. Each session gets its
  own ViewModel store, cleared when it ends. The logo is skipped when loading takes under 0.3 s.
- **The tabs** (`MainScreen`, `MainViewModel`) are plain state. Each is a `…Scene`: a pure function from state to a layout of
  blocks and labels. Scenes have tests.
- **Overlays** (`Overlay`, `OverlayStack`, `OverlayHost`) are the screens on top: a purchase, the add sheet, scanning, the
  Settings pages. They grow out of the row that opened them and shrink back into it, or into the entry they made. Each opening
  has its own ViewModel store, so Add always opens blank. The stack is `@Serializable` and survives the app being restored.

Back closes the top overlay, then goes to Home, then leaves (`NavigationBackHandler`).

**The block stage** (`ui/stage/`). One layer owns every block. The same `BlockKey` in two scenes is the same block, so it
travels. `planMoves` decides what flies (about 60 at most, only what starts or ends on screen), `StageEngine` steps the
springs, `StageDrawing` draws. It reads positions while drawing, never while composing: keep it that way, or every frame
recomposes. The engine has no Compose state of its own and is tested directly. Rows off screen don't exist.

**Motion rules.** Blocks travel; words never do, they blur and fade in place (`Swap`, `focusIn`). A tap works at once, also
mid-animation. Durations go through `inkTween`, which jumps when the phone asks for less motion or Animations is off in Settings. `canBlur()` is false where
blur is slow. To look closely, run `adb shell settings put global animator_duration_scale 8` (0 is reduced motion), then set it back to `1`.

**Undo** (`UndoCenter`). Adding, deleting and marking a bill as paid show a message with Undo for 5 seconds, and nothing asks
"are you sure?". A delete is only hidden until then; the server is told when the message goes, the app leaves the screen, or
you sign out. Saves run in `undo.work { }`, not `viewModelScope`, so closing a screen never loses one halfway. `WaitingEdits`
shows an edit before the server has answered.

## Sample data and builds

Debug and **Zenny Preview** builds answer every call from `SampleServer`, inside the app: any sign-in works except the
password `wrongpass`, and the data starts fresh each time. Release never does. `-Pzenny.sampleData=false` makes an Android
debug build talk to the local backend (on iOS, `ZENNY_SAMPLE_DATA` in the Xcode project). Preview runs at release speed next
to the real app: judge smoothness there, never in a debug build.

## Tests

Everything is in `shared/src/commonTest` so one suite runs on the JVM (`:shared:testAndroidHostTest`) and on the
iOS simulator (`:shared:iosSimulatorArm64Test`). It covers mappers, the HTTP client's real
plugin pipeline, all repositories, every ViewModel, undo, the sample server, the CSV, the payday sum, the recurring schedule, the
block stage (packing, planning, springs, engine), the Hairline figure engine and per-figure JS fixtures (`hairline/*.js` stays the source; regenerate fixtures with `node hairline/fixtures.mjs`), the scenes, dates, Japanese line breaks and the receipt reader.

- **No mocks of our own classes.** `testing/TestHttp.kt` builds the production client with a Ktor `MockEngine`
  (`ZennyHttpClient.create(engine = …)`), so tests exercise the real Accept/bearer/401/retry behaviour. Use
  `testApi { json(…) }`, `RecordedRequests` and the `categoryJson`/`listJson` fixtures (they mimic Laravel: integer ids,
  `{"data": …}` envelope).
- **ViewModel tests** extend `MainDispatcherTest` (swaps `Dispatchers.Main`) and wait for results from the mock
  engine's threads with `state.awaitState { … }` (real-time timeout; a plain `withTimeout` inside `runTest` is virtual).
- **Test names must be legal on Kotlin/Native:** no `,` `(` `)` `.` `:` etc. in backtick names. The Android run won't warn
  about this; `:shared:compileTestKotlinIosSimulatorArm64` will.
- Avoid GET failures with a 5xx in tests that use real time (ViewModels): the client retries them with a
  multi-second exponential delay. Use a 403 instead. `runTest` skips the delay.
- Not covered: `KeystoreTokenStore` / `KeychainTokenStore` (need a device or simulator), the platform `ReceiptScanner`s (camera and OCR need a device), and composable UI.
- Receipt parser tests are OCR text as the recognisers return it. When a real receipt reads wrong, add its text as a test before changing a rule.

CI (`.github/workflows/ci.yml`): Android job runs the tests plus debug and release (R8) builds; iOS job runs the
simulator tests, then `xcodebuild -target iosApp` to exercise the Swift host, `Info.plist` and the Gradle build phase.

## KMP gotchas

- **`androidx.*` in `commonMain` is Android-only** unless JetBrains publishes an `org.jetbrains.androidx.*` mirror. navigationevent, lifecycle and Compose all need the JetBrains coordinates; versions do not match the androidx ones.
- Kotlin top-level functions become `<FileName>Kt.function()` in Swift.
- Framework `baseName = "Shared"` — the `import Shared` in Swift is case-sensitive.
- `gradlew` needs the execute bit committed (`git update-index --chmod=+x gradlew`) or Xcode's build phase fails.
- Use `api(...)` not `implementation(...)` for anything whose types Swift must see.

## Commands

```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64   # real iOS compile errors
./gradlew :androidApp:assembleDebug
./gradlew :androidApp:installPreview                    # Zenny Preview on a phone
./gradlew :androidApp:assembleRelease -Pzenny.releaseBaseUrl=https://…   # R8 + shrinkResources, unsigned
./gradlew :shared:allTests
./gradlew :androidApp:generateReleaseBaselineProfile   # English emulator/phone connected; commit androidApp/src/release/generated/
```

Xcode swallows Gradle failures into "PhaseScriptExecution failed" — run the link task
directly to see the actual error.

**Session.** The 401 hook is a `handleResponseExceptionWithRequest` in `ZennyHttpClient`, not `validateResponse`: with
`expectSuccess` Ktor's built-in validator throws first, so a `validateResponse` block never runs. Sign-in opts out of the Auth
plugin with `AuthCircuitBreaker` (otherwise a wrong password is re-sent with the old token). `AuthRepository.sessionEnded` fires on sign-out and on any 401 except the sign-in call itself; `AppViewModel` listens and goes to `SignedOut`. Anything user-specific that a repository caches must be cleared in `AppContainer.clearSessionState()`. A screen that reacts to a one-shot state flag (`SignInUiState.signedIn`) still consumes it.

Logging is gated by `ZennyLog.enabled`, set from `ZennyConfig.enableLogging` (debug builds only), so
release builds print nothing. Logcat filters: `tag:HttpClient` for requests/responses (Ktor's `Logging` is routed there
through `platformLog`; its default SLF4J logger prints nothing on Android) and `tag:ZennyApi`
for failures caught by `safeCall`, with the status and a 300-character slice of the error
body. Logging is capped at `LogLevel.HEADERS`; never ship `BODY` (tokens and amounts).

Backend (Laravel): every payload is wrapped as `{"data": ...}` (`DataEnvelope`), and the
client must send `Accept: application/json` or an unauthenticated call becomes a 500
("Route [login] not defined"). Only idempotent requests are retried; never retry a POST.

## Unsettled

- **The backend** (`../zenny-backend`, Laravel) is a friend's, built for fun as backend practice, and is being finished at its own pace; local-only is off the table. It lags the app: on 2026-10-05 it served only `auth/login` and list/create/edit for categories and payment methods, with expense-only migrations. The target schema is `../zenny-mock/expense-tracker-erd.mermaid`, kept in step with `Dtos.kt`; there is no formal contract document. Until an endpoint exists, its DTO field names and path in `data/remote/` are assumptions: check `routes/api.php` and the migrations, and when they differ, agree which side changes rather than silently following either.
- Transactions: the app models expenses and income as one `Transaction` with a `TransactionType`; categories carry a type too, and a transaction only uses its own type's categories. The wire is still the backend's `api/expenses` resource (`ExpenseDto` and friends in `data/remote/` keep that name) plus an optional `type` field: a reply without one is an expense, so a backend that only knows expenses keeps working. Create (`POST api/expenses`, sends `type`), list (`GET api/expenses`), edit (`PATCH api/expenses/{id}`, only changed fields; `""` clears merchant/memo; the type can't change once saved, so the form hides the switch) and delete (`DELETE api/expenses/{id}`) are wired. Edit reuses the add sheet. Income defaults to a `PaymentType.Bank` method. Refunds (linked to the expense they reverse) are in the ERD but not built; recurring expenses and income are under Recurring below. Expenses can carry line items (`TransactionItem`: name, whole-yen unit price, a `Double` quantity for 0.5 kg and the like, an optional 8/10 tax rate), assumed nested in the expense payload as `items` and sent whole when they change. They may cover part of the amount but not more; the rest shows as "Not itemised". The form's rows (`ItemFields`) hold `TextFieldState`s, so they live on the ViewModel. There is no receipt image yet. The list fetches everything — no paging or month query until the backend contract is known. Amounts go out as whole-yen `Long`; the column is `decimal(12,2)`, so replies are parsed leniently. Dates are `kotlinx.datetime.LocalDate` in the domain, ISO at the wire.
- Receipt scanning is on-device. `ui/scan/ReceiptScanner.kt` is an `expect` composable (launching needs the Activity / a view controller): Android uses Play Services' document scanner (crop, flatten, gallery import; needs Google Play Services) and ML Kit's Japanese text model, bundled; iOS uses VisionKit's document camera (the photo picker on the simulator) and Vision (`ja-JP`, `en-US`). Both return positioned `TextFragment`s; everything after is shared in `data/receipt/`: `assembleLines` rejoins a row the recogniser split (item left, price right), `normalizeReceiptText` makes full-width ASCII and half-width katakana comparable, and `parseReceipt` takes the 合計 (never 小計, お預り or お釣り), the date (Western, 2-digit and 令和), the merchant from the header, and items with quantities, 値引 discounts and reduced-rate (8%) marks. `ScanScreen` draws the lines that were read, lifts them into their fields, and lets you check everything before adding. The photo isn't kept: there's no receipt storage yet. The OCR native library ships per ABI (~11 MB each), so release as an App Bundle. iOS needs `NSCameraUsageDescription` (in `iosApp/Info.plist`).
- Local persistence is only the token so far: `KeystoreTokenStore` (Android, AES-GCM key in the Keystore, ciphertext in private prefs, excluded from backup) and `KeychainTokenStore` (iOS). Both are passed into `AppContainer` from the platform entry point. There is no local database yet; when one comes it is an offline cache of the server (SQLDelight or Room KMP, undecided), not a replacement for it.
- Everything on Home, Activity and Stats is computed on the phone from the full list (`MonthLedger`, `monthStats`). A *bill* is an
  expense with a `recurringId`; *everyday spending* is every other expense. This month compares with the same days last month,
  a past month with the whole month before it. The "left until payday" line is `PaydayBudget`; the spec has its rules.
- Recurring (`ui/recurring/`, `RecurringRepository`): bills, subscriptions and salary, modelled on the ERD's
  `recurring_transactions` at an assumed `api/recurring-transactions` (GET/POST/PATCH/DELETE, only changed fields on a
  PATCH; turning the reminder off is sent as `remind_days_before: 0`). **The app creates nothing on its own.** Anything
  past `next_due_on` shows under Still to come, and **Mark as paid** POSTs an ordinary expense/income with `recurring_transaction_id`, then
  PATCHes `next_due_on` forward (or `is_active: false` past `end_date`). The two calls aren't atomic: a repeat log finds
  the transaction already saved for that date and only retries the PATCH, and the phone remembers a bill paid early until the
  server has moved its date on. A server-side scheduler is the intended end
  state; once it runs, nothing is ever overdue and the button never appears. Occurrences are counted from `start_date`
  (the 31st → Feb 28 → Mar 31), never stepped from the last one. A new item whose first charge is in the past is first due
  on or after today (no backfill); editing the date or frequency re-anchors the schedule there. The form offers Weekly /
  Monthly / Yearly with an interval of 1. Nothing sends reminders, so the form has no switch for them.
  The monthly figure in Settings is active expenses only.
- Theme mode is persisted (`SettingsRepository` over `PreferencesStore`: SharedPreferences / UserDefaults) and applied in `App` and, like the language and Home's layout, stays on the phone; until the user picks one the UI follows the system. `App(onDarkThemeChange)` lets each platform match its status bar.

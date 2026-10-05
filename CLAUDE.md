# Zenny

Personal expense and income tracker. Kotlin Multiplatform with **shared Compose Multiplatform UI** —
Android and iOS render the same composables. Currency is JPY: amounts are whole yen,
stored as `Long`, never a decimal type.

Planned scope: expense and income tracking, OCR receipt scan, auto-categorization, search & filter,
monthly summaries and charts, payment method tracking, subscription/recurring tracking.

## Modules

```
zenny-mobile/
├── shared/         ← everything: data layer, domain, and the Compose UI
├── androidApp/     ← MainActivity, ZennyApplication, res/, manifest. Nothing else.
└── iosApp/         ← Xcode project; ContentView wraps MainViewControllerKt
```

`androidApp` and `iosApp` are thin entry points. If a screen or a repository is being
added there, it belongs in `shared` instead.

## Source sets

```
shared/src/
├── commonMain/kotlin/com/faceentry/zenny/
│   ├── data/
│   │   ├── remote/      ZennyApi, ZennyHttpClient, TokenStore, dto/
│   │   ├── local/       PreferencesStore (theme …); no database yet
│   │   ├── mapper/      DTO ↔ domain
│   │   └── repository/  AuthRepository, CategoryRepository, …
│   ├── data/domain/     Category, ZennyThemeMode — no Compose, no Ktor imports
│   ├── ui/theme/        Color, Shape, Type, Theme (design tokens); category colours/icons live in ui/category/
│   ├── di/              AppContainer, LocalAppContainer
│   ├── navigation/      NavKeys
│   └── ui/<feature>/    Screen + ViewModel + Route, one package per feature
├── commonMain/composeResources/   drawable/, values/, font/
├── androidMain/  HttpEngine.android.kt (OkHttp), KeystoreTokenStore, SharedPreferencesStore, PlatformLog, ReceiptScanner (ML Kit)
└── iosMain/      HttpEngine.ios.kt (Darwin), KeychainTokenStore, UserDefaultsStore, PlatformLog, ReceiptScanner (Vision), MainViewController.kt
```

**Default everything to `commonMain`.** Only demote to a platform source set when the
compiler forces it. `iosX64` is deliberately not a target — Compose Multiplatform no
longer publishes for the Intel simulator.

## Layering

UI → repository → (api | local). Rules:

- A ViewModel imports from `repository` and `domain` only. If it imports `data.remote`, a DTO has leaked.
- `domain/` types carry no Compose or Ktor types. Colours are `Long` ARGB, icons are stable `String` names, dates are ISO strings at the wire boundary.
- Repositories are the single source of truth and hold state in a `StateFlow`. One instance each, in `AppContainer`. Never construct one per screen — that would also mean one `HttpClient` per screen.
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

**Design tokens only.** `ZennyTheme.colors.surface`, `ZennyTheme.shapes.Field`,
`ZennyTheme.spacing.screen`. Never a raw hex in a screen. One-off sizes from the
prototype (14.5sp, 10.5sp captions) may stay inline; anything reused becomes a token.
`Zenny.dc.html` (the Claude Design prototype) is the source of truth for measurements.

**Typography and fonts.** Read `MaterialTheme.typography` (built once in `ZennyTheme`); never call
`ZennyTypography.build()` in a screen. Only Manrope ships — Japanese glyphs fall back to the platform
CJK font (checked on Android and the iOS simulator).

**Accessibility.** Tappable non-text things get a `contentDescription` (string resource) and a
`Role` (`clickable(role = Role.Button)`, `selectable(role = Role.RadioButton)`, tabs `Role.Tab`).
Decorative icons next to a text label stay `null`.

**Shared pieces** for Settings sub-screens live in `ui/components/`: `DetailHeader` + `LoadError` (`DetailScreen.kt`)
and `SheetTextField` / `SheetLabel` / `SheetActions` for edit sheets (`Sheet.kt`). Full-screen forms (Add transaction, New
recurring) share `FormParts.kt`: `FormHeader`, `AmountBlock`, `TileGrid` with `CategoryTile` / `PaymentTile`, `DateRow`,
`SaveBar`. Reuse them rather than copying.

**Errors to copy** go through `ui/common/toMessage()`. A screen with a more specific
message handles that case first and falls through.

## Resources

Compose Resources, not Android `res/`. Files go in
`shared/src/commonMain/composeResources/`; accessors generate on build.

- **Icons: Android XML vector drawables, not SVG** — Compose Multiplatform supports SVG everywhere *except* Android. Export from fonts.google.com/icons, style **Rounded**, weight 300.
- Filenames lowercase with underscores: `ic_mail.xml` → `Res.drawable.ic_mail`.
- Tab icons need outlined + filled pairs (`ic_home`, `ic_home_filled`) — static exports can't animate the `FILL` axis.
- Strip any `android:tint` from the XML; `Icon(tint = …)` supplies it. Newer exports fill with `@android:color/white`,
  which Compose Resources can't parse (it crashes when the icon is drawn): change it to `#000000`.
- `androidApp/res/` holds only what the OS reads before Kotlin runs: launcher icon, `app_name`, and the window theme/background.
- The logo (a receipt with a Z cut out) has its sources in `../zenny-mock/zenny-assets/` (SVGs, 1024 px PNG). In the app it's
  `Res.drawable.zenny_mark`, tinted like any icon, on Sign-in and the Home header. The launcher icon is an adaptive icon
  (`drawable/ic_launcher_foreground` + `_monochrome`, `values/ic_launcher_background`); the `mipmap-*` PNGs only serve
  API 24–25 and are resized from the 1024 PNG, the round ones clipped to a circle. iOS uses the same PNG (no alpha).

## Languages

English (`values/`) and Japanese (`values-ja/`). The UI follows the phone's language, or the per-app language
in system settings: Android 13+ reads `androidApp/res/xml/locales_config.xml`, iOS reads `CFBundleLocalizations`
in `Info.plist` (and only runs in a language the bundle declares). Add every new string to **both** files.

- Dates go through `ui/components/Dates.kt` (`fullDate`, `dayHeading`, `monthDay`, `monthYear`…) with `dateStyle()`,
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

## Navigation

Navigation 3 (`NavDisplay`, no `NavController`). Two back stacks:

- **Root** (`App.kt`): `SignIn`, `MainShell`, and anything that should cover the nav bar — `AddTransaction`, `EditTransaction(id)`, `TransactionDetail(id)`, `ScanReceipt` (not built), `Categories`, `PaymentMethods`, `Recurring`, `AddRecurring`, `EditRecurring(id)`.
- **Tabs** (`MainShell.kt`): `Home`, `Transactions` (labelled "Activity"), `Stats`, `Settings`.

**Transitions** live in `navigation/ZennyMotion.kt`. Navigation 3's Android default is a 700 ms crossfade for
everything, so we override it: tabs and sign-in <-> app use `fadeThrough()`; a screen that opens on top of another
(Categories, PaymentMethods, AddTransaction, TransactionDetail, EditTransaction, Recurring and its form) declares `push()`/`pop()` (a short shared-axis slide) in its `entry<…>(metadata = …)`. Nav3 reads the spec
from the top-most entry — the new screen on a push, the outgoing one on a pop. To eyeball motion on an emulator, run
`adb shell settings put global animator_duration_scale 10` and set it back to `1` afterwards.

A key is registered in exactly one of them. The Scaffold lives in `MainShell` and nowhere
else; feature screens return a `Column`/`LazyColumn`.

Keys implement `NavKey`, are `@Serializable`, and descend from a sealed `ZennyRoute`
registered in `ZennyNavConfig` — iOS has no reflection-based serialization, so
`rememberNavBackStack` needs the explicit `SavedStateConfiguration`.

## Tests

Everything is in `shared/src/commonTest` so one suite runs on the JVM (`:shared:testAndroidHostTest`) and on the
iOS simulator (`:shared:iosSimulatorArm64Test`). It covers mappers, the HTTP client's real plugin pipeline, `ZennyApi`
error mapping, all repositories, and the Sign-in, Category, PaymentMethod, Settings, AddTransaction (add and edit), TransactionList, TransactionDetail, Home, Stats, Recurring and RecurringEdit ViewModels, plus the pure summaries behind Home and Stats (`summarizeMonth`, `monthStats`, `monthTotals`), the recurring schedule (`occurrenceAfter`, `dueOn`, `monthlyYen`), the date formats, Japanese line breaks, and the receipt reader (`normalizeReceiptText`, `assembleLines`, `parseReceipt`).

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

- **`androidx.*` in `commonMain` is Android-only** unless JetBrains publishes an `org.jetbrains.androidx.*` mirror. navigation3, lifecycle and Compose all need the JetBrains coordinates; versions do not match the androidx ones.
- The CMP build can lag androidx signatures. `NavDisplay.onBack` is `() -> Unit` here, not `(Int) -> Unit`.
- Kotlin top-level functions become `<FileName>Kt.function()` in Swift.
- Framework `baseName = "Shared"` — the `import Shared` in Swift is case-sensitive.
- `gradlew` needs the execute bit committed (`git update-index --chmod=+x gradlew`) or Xcode's build phase fails.
- Use `api(...)` not `implementation(...)` for anything whose types Swift must see.

## Commands

```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64   # real iOS compile errors
./gradlew :androidApp:assembleDebug
./gradlew :androidApp:assembleRelease -Pzenny.releaseBaseUrl=https://…   # R8 + shrinkResources, unsigned
./gradlew :shared:allTests
```

Xcode swallows Gradle failures into "PhaseScriptExecution failed" — run the link task
directly to see the actual error.

**Session.** The 401 hook is a `handleResponseExceptionWithRequest` in `ZennyHttpClient`, not `validateResponse`: with
`expectSuccess` Ktor's built-in validator throws first, so a `validateResponse` block never runs. Sign-in opts out of the Auth
plugin with `AuthCircuitBreaker` (otherwise a wrong password is re-sent with the old token). `AuthRepository.sessionEnded` fires on sign-out and on any 401 except the sign-in call itself; `App` listens and resets the root back stack to `SignIn`. Anything user-specific that a repository caches must be cleared in `AppContainer.clearSessionState()`. Root back-stack entries get their own ViewModel store (`rememberViewModelStoreNavEntryDecorator` in `App`), cleared when the entry is popped, so Add transaction opens blank each time. Tab screens share the `MainShell` entry's store and outlive tab switches. A screen that reacts to a one-shot state flag (`SignInUiState.signedIn`, `AddTransactionUiState.saved`) still consumes it.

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
- Transactions: the app models expenses and income as one `Transaction` with a `TransactionType`; categories carry a type too, and a transaction only uses its own type's categories. The wire is still the backend's `api/expenses` resource (`ExpenseDto` and friends in `data/remote/` keep that name) plus an optional `type` field: a reply without one is an expense, so a backend that only knows expenses keeps working. Create (`POST api/expenses`, sends `type`), list (`GET api/expenses`, the Activity tab: grouped by day, All / Expenses / Income switch, client-side search and filters, pull-to-refresh), edit (`PATCH api/expenses/{id}`, only changed fields; `""` clears merchant/memo; the type can't change once saved, so the form hides the switch) and delete (`DELETE api/expenses/{id}`, confirmed in a dialog) are wired. Edit reuses `AddTransactionRoute(transactionId = …)`. Income defaults to a `PaymentType.Bank` method. Refunds (linked to the expense they reverse) are in the ERD but not built; recurring expenses and income are under Recurring below. Expenses can carry line items (`TransactionItem`: name, whole-yen unit price, a `Double` quantity for 0.5 kg and the like, an optional 8/10 tax rate), assumed nested in the expense payload as `items` and sent whole when they change. They may cover part of the amount but not more; the rest shows as "Not itemised". The form's rows (`ItemFields`) hold `TextFieldState`s, so they live on the ViewModel; each row is two lines rather than the prototype's one so the name keeps its width on a 360dp phone. There is no receipt image yet. The list fetches everything — no paging or month query until the backend contract is known. Amounts go out as whole-yen `Long`; the column is `decimal(12,2)`, so replies are parsed leniently. Dates are `kotlinx.datetime.LocalDate` in the domain, ISO at the wire.
- Receipt scanning is on-device. `ui/scan/ReceiptScanner.kt` is an `expect` composable (launching needs the Activity / a view controller): Android uses Play Services' document scanner (crop, flatten, gallery import; needs Google Play Services) and ML Kit's Japanese text model, bundled; iOS uses VisionKit's document camera (the photo picker on the simulator) and Vision (`ja-JP`, `en-US`). Both return positioned `TextFragment`s; everything after is shared in `data/receipt/`: `assembleLines` rejoins a row the recogniser split (item left, price right), `normalizeReceiptText` makes full-width ASCII and half-width katakana comparable, and `parseReceipt` takes the 合計 (never 小計, お預り or お釣り), the date (Western, 2-digit and 令和), the merchant from the header, and items with quantities, 値引 discounts and reduced-rate (8%) marks. The add form's scan button (header, expenses only) fills what was found and notes the rest. The photo isn't kept: there's no receipt storage yet. The OCR native library ships per ABI (~11 MB each), so release as an App Bundle. iOS needs `NSCameraUsageDescription` (in `iosApp/Info.plist`).
- Local persistence is only the token so far: `KeystoreTokenStore` (Android, AES-GCM key in the Keystore, ciphertext in private prefs, excluded from backup) and `KeychainTokenStore` (iOS). Both are passed into `AppContainer` from the platform entry point. There is no local database yet; when one comes it is an offline cache of the server (SQLDelight or Room KMP, undecided), not a replacement for it.
- Transaction filters (`ui/transaction/TransactionFilter.kt`) are client-side and apply live: the type (its own switch above the list, not counted as a filter and kept by Reset; switching drops category picks of the other type), categories and payment methods (any of those picked), a date range (all time, this month, this month plus the two before, or custom), and a min/max amount. They live in `TransactionListViewModel`, so they survive tab switches but not a restart.
- Home is computed client-side from the full list, expenses only (`ui/home/MonthSummary.kt`); income shows in its recent list but not in the month card: this month's total, the change against last month up to the same day, daily average, top-5 category bars. The month starts on the 1st; nothing reads a custom month start yet. Home leaves out the prototype's scan and "See all" (Stats) links until those exist. Below the month card, a Recurring row says how many are due (or what's next) and opens Recurring; it's hidden when nothing is set up, and a failed recurring load never becomes Home's error.
- Stats (`ui/stats/`) is computed the same way, also expenses only, and shares `categoryShares` with Home. The current month compares with last month up to the same day (like Home); a past month compares with the whole month before it. Months step back to the first expense or the start of the 6-month trend chart, whichever is earlier, and forward to the current month. The donut is a `Canvas`; the per-category list carries the numbers for screen readers.
- Recurring (`ui/recurring/`, `RecurringRepository`): bills, subscriptions and salary, modelled on the ERD's
  `recurring_transactions` at an assumed `api/recurring-transactions` (GET/POST/PATCH/DELETE, only changed fields on a
  PATCH; turning the reminder off is sent as `remind_days_before: 0`). **The app creates nothing on its own.** Anything
  past `next_due_on` shows as due, and **Log** POSTs an ordinary expense/income with `recurring_transaction_id`, then
  PATCHes `next_due_on` forward (or `is_active: false` past `end_date`). The two calls aren't atomic: a repeat log finds
  the transaction already saved for that date and only retries the PATCH. A server-side scheduler is the intended end
  state; once it runs, nothing is ever overdue and the button never appears. Occurrences are counted from `start_date`
  (the 31st → Feb 28 → Mar 31), never stepped from the last one. A new item whose first charge is in the past is first due
  on or after today (no backfill); editing the date or frequency re-anchors the schedule there. The form offers Weekly /
  Monthly / Yearly with an interval of 1. The reminder switch is saved but nothing sends a notification. The monthly figure
  (Recurring card, Settings row) is active expenses only.
- Theme mode is persisted (`SettingsRepository` over `PreferencesStore`: SharedPreferences / UserDefaults) and applied in `App`; until the user picks one the UI follows the system. `App(onDarkThemeChange)` lets each platform match its status bar. Accent is still hardcoded `Teal` — nothing lets the user change it.

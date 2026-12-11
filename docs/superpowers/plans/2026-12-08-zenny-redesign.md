# Zenny Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace every Zenny screen with the approved graphite design, in which blocks sized by yen rearrange as you move around the app.

**Architecture:** Pure functions turn the month's entries into a `StageLayout` (blocks and labels with positions in dp). One `BlockStage` composable animates from the last layout to the next with springs. One `MainViewModel` feeds Home, Activity, Stats and Settings. Repositories, mappers and the receipt parser stay.

**Tech Stack:** Kotlin 2.4.10, Compose Multiplatform 1.11.1, Ktor 3.5.2, kotlinx-datetime 0.8.0, kotlin.test. One dependency moves from test to main: `ktor-client-mock`.

**Spec:** `docs/superpowers/specs/2026-12-08-zenny-redesign-design.md`. Visual source of truth: `../zenny-mock/ink-calm/index.html`, called "the mockup" below. Open it in a browser before any UI task.

## Global Constraints

- **Never change or write backend code** (owner, 2026-12-08). `../zenny-backend` is read-only: no edits, commits, branches or pull requests there. If the app needs something the server lacks, tell the owner. `SampleServer` is app code that fakes replies inside the app; it is not a backend.
- Branch `feat/redesign`, created from `feat/app-logo`. Commit after each task. Do not push unless the owner asks.
- Amounts are whole yen in `Long`. The month is the calendar month.
- A *bill* is an expense with `recurringId != null`. *Everyday spending* is every other expense.
- Colors, light / dark: paper `#FFFFFF`/`#161618`, ink `#36373A`/`#E9E9EB`, old `#707277`/`#8E9095`, soft `#696B70`/`#9B9DA2`, tile `#EFF0F1`/`#28292C`, rest `#B9BBBF`/`#55575C`, line `#E2E3E5`/`#333437`. No accent, no error red, no shadows.
- Manrope weights 500, 600, 650, 700. Totals 46sp/700, body 15sp, small 13sp, tabular digits. Edge 20dp, rows 60dp, touch targets at least 44dp. Corners: tiles and fields 12dp, buttons 16dp, sheet 28dp, Home blocks up to 14dp.
- Springs as (response seconds, damping): blocks 0.5/0.86, open 0.44/0.94, close 0.40/0.95. Words fade and blur in place: out 180ms, in 400ms. Below Android 12 there is no blur, only the fade.
- Reduced motion: everything jumps to its place.
- A tap always works at once. No animation may delay input or a server call.
- Every string goes in both `values/strings.xml` and `values-ja/strings.xml`. Copy comes from `WORDS` in the mockup unless a task gives it. Wrapping copy uses `withJapaneseLineBreaks()`. Dates go through `Dates.kt`.
- Screens are stateless and ViewModels never import `data.remote` DTOs. `CLAUDE.md` rules hold.
- Test names in backticks use letters, digits and spaces only (Kotlin/Native).
- Min SDK 24. iOS is built and tested on this Mac with Xcode 27.2. `xcode-select` points at the command line tools, so run `export DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer` first; do not change the system setting.

Paths below are relative to `shared/src/commonMain/kotlin/com/faceentry/zenny/`, and tests to the same folder under `commonTest`, unless they start with another module.

**Test command**, called "run tests X": `./gradlew :shared:testAndroidHostTest --tests "com.faceentry.zenny.X"`. **Full check**: `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug`, expected `BUILD SUCCESSFUL`. Baseline on 2026-12-08: 285 tests, 0 failures.

**iOS check**, at the end of every task: `./gradlew :shared:iosSimulatorArm64Test "-Pzenny.iosSimulatorDevice=<UDID>"`, with an iPhone's UDID from `xcrun simctl list devices available`, then `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphonesimulator -destination 'id=<UDID>' CODE_SIGNING_ALLOWED=NO build`. Expected: `BUILD SUCCESSFUL` and `BUILD SUCCEEDED`. Baseline on 2026-12-08: both pass, 285 tests, 0 failures.

**Visual check**, for UI tasks: install debug on the `Medium_Phone_API_36.1` emulator, screenshot with `adb exec-out screencap -p`, and compare with the mockup in light, dark, English and Japanese. Also check 360dp width and font scale 1.3: amounts are never cut off, names may end in "…". Then run it once on an iPhone simulator (screenshot with `xcrun simctl io <UDID> screenshot`). SDK tools are in `~/Library/Android/sdk/`.

## Review Focus

1. Slow network and an impatient double tap on Add or Mark as paid: one entry is created. (Tasks 7, 9)
2. A category that costs almost nothing next to a large one: its tiny block can still be tapped. (Task 2)
3. The app left open over midnight or the end of the month: "today" and the current month move on when it comes back. (Task 6)
4. An entry whose category or payment method no longer exists: shown under "Other", counted in totals, no crash. (Task 3)
5. An empty month, or a month with bills only: ¥0 or the bills, "Nothing in December", no division by zero. (Task 3)

## File Structure

| Files | Job |
|---|---|
| `data/sample/SampleServer.kt` | In-memory server for debug and preview builds |
| `data/domain/PaydayBudget.kt`, `HomeConfig.kt`, `AppLanguage.kt` | New pure domain types |
| `data/export/TransactionsCsv.kt` | CSV text |
| `data/UndoCenter.kt` | The 5-second message and its undo |
| `ui/stage/` | `BlockModel`, `PackBlocks`, `PlanMoves`, `Springs`, `BlockStage` |
| `ui/main/` | `MonthLedger`, the four scenes, `MainViewModel`, `MainScreen`, `MainRoute`, `Overlay`, `OverlayHost` |
| `ui/theme/`, `ui/components/` | Graphite tokens and new shared controls |
| `ui/transaction/`, `ui/scan/`, `ui/recurring/`, `ui/category/`, `ui/payment/`, `ui/auth/` | ViewModels kept and adjusted, screens rewritten |

Old screens keep working until their task replaces them, so the app runs after every task.

---

# Part 1: Prove the blocks are smooth

### Task 1: Sample data and a preview build

**Files:**
- Create: `data/sample/SampleServer.kt`
- Modify: `di/AppContainer.kt`, `shared/build.gradle.kts`, `androidApp/build.gradle.kts`, `androidApp/src/main/kotlin/com/faceentry/zenny/ZennyApplication.kt`, `shared/src/iosMain/kotlin/com/faceentry/zenny/MainViewController.kt`, `iosApp/iosApp/Info.plist`, `iosApp/iosApp.xcodeproj/project.pbxproj`
- Test: `data/sample/SampleServerTest.kt`

**Interfaces:**
- Produces: `class SampleServer(today: LocalDate, latency: Duration = 400.milliseconds) { val engine: HttpClientEngine }`; `ZennyConfig(baseUrl, enableLogging = false, sampleData = false)`.

- [ ] **Step 1: Create the branch.** `git switch -c feat/redesign`, then `git add docs && git commit -m "docs: redesign design and build plan"`.
- [ ] **Step 2: Write failing tests** against `ZennyApi(ZennyHttpClient.create(engine = SampleServer(LocalDate(2026, 12, 8), Duration.ZERO).engine, …))`:
  - `every list loads`: categories include 7 expense and 4 income ones, 5 payment methods, 5 recurring items, expenses not empty.
  - `november has 150 purchases`: entries dated 2026-11 with no `recurring_transaction_id` and type expense number 150.
  - `nothing is dated after today`: no expense has `spentOn > 2026-12-08`.
  - `a created expense can be changed and deleted`: POST, PATCH amount to 900, GET shows 900, DELETE, GET no longer has it.
  - `recurring items point at their next due date`: Rent 2027-01-01, Netflix 2026-12-15, Electricity 2026-12-20, Phone 2026-12-25, Salary 2026-12-25.
  - `the password wrongpass is rejected`: sign-in returns `ZennyError.Unauthorized`; any other password succeeds.
- [ ] **Step 3: Run tests `data.sample.*`.** Expected: compile failure, `SampleServer` unresolved.
- [ ] **Step 4: Implement.** Use `MockEngine`; move `ktor-client-mock` to `commonMain` dependencies. Names, amounts and categories come from the mockup's `months`, repeated over seven months ending today with `Random(7)`. November is filled to 150. Bills and salary are logged for every past due date, with Salary at 268,000.
- [ ] **Step 5: Wire it.** `AppContainer` passes the sample engine when `config.sampleData` is true. Android `BuildConfig.SAMPLE_DATA`: `false` in release; in debug the Gradle property `zenny.sampleData`, default `true`. Add build type `preview`: `initWith(release)`, debug signing, `applicationIdSuffix ".preview"`, label "Zenny Preview", `SAMPLE_DATA = true`. iOS: `Info.plist` gets `ZennySampleData` = `$(ZENNY_SAMPLE_DATA)`, and sample data is on only when it reads `YES`. The build setting is `YES` in Debug, `NO` in Release. Add a `Preview` configuration copied from Release: `ZENNY_SAMPLE_DATA = YES`, `KOTLIN_FRAMEWORK_BUILD_TYPE = release`, bundle id suffix `.preview`, name "Zenny Preview".
- [ ] **Step 6: Verify.** Run tests `data.sample.*`: PASS. `./gradlew :androidApp:assembleDebug :androidApp:assemblePreview :androidApp:assembleRelease`: `BUILD SUCCESSFUL`. The iOS project also builds for the simulator in `Preview`. The current app signs in on the emulator and the iPhone simulator and lists sample entries.
- [ ] **Step 7: Commit** `feat(sample): in-memory server and preview build`.

### Task 2: Block geometry

**Files:**
- Create: `ui/stage/BlockModel.kt`, `ui/stage/PackBlocks.kt`, `ui/stage/PlanMoves.kt`
- Test: `ui/stage/PackBlocksTest.kt`, `ui/stage/PlanMovesTest.kt`

**Interfaces (all produced here):**

```kotlin
sealed interface BlockKey {
    data class Entry(val id: String) : BlockKey          // one transaction
    data class Group(val id: String) : BlockKey          // "cat:3", "pay:2", "day:2026-12-08", "month:2026-12", "bills", "due:<ruleId>:<date>", "set:<page>"
}
data class BlockRect(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float)   // dp
enum class BlockLook { Tile, Outline, Solid, Rest }
data class BlockSpec(
    val key: BlockKey, val rect: BlockRect, val look: BlockLook,
    val shade: Float = 0f,                    // Solid only: 0 = ink, 1 = old
    val icon: String? = null,                 // categoryIcon name
    val label: String? = null, val amount: String? = null,
    val spoken: String,                       // screen reader text
    val members: List<String> = emptyList(),  // transaction ids a group stands for
    val rowWidth: Float? = null               // set for rows: the whole row is the touch target
)
enum class LabelStyle { Row, Heading, Quiet, Rule, Centered }
data class LabelSpec(val id: String, val x: Float, val y: Float, val w: Float, val text: String = "", val sub: String? = null, val amount: String? = null, val style: LabelStyle = LabelStyle.Row)
data class StageLayout(val blocks: List<BlockSpec>, val labels: List<LabelSpec>, val height: Float)

fun packBlocks(amounts: List<Pair<BlockKey, Long>>, x: Float, y: Float, w: Float, h: Float, gap: Float = 4f): Map<BlockKey, BlockRect>
fun blockAt(blocks: List<BlockSpec>, x: Float, y: Float): BlockSpec?
enum class MoveKind { Travel, Split, Grow, Gather, Shrink, Fade }
data class BlockMove(val spec: BlockSpec, val kind: MoveKind, val from: BlockRect, val to: BlockRect)
fun planMoves(old: List<BlockSpec>, new: List<BlockSpec>, oldScroll: Float, newScroll: Float, viewport: Float, limit: Int = 60): List<BlockMove>
```

- [ ] **Step 1: Write failing pack tests.**
  - `areas match amounts`: with gap 0, amounts 4000, 2000, 1000, 1000 in 350×200; each area is within 0.5 of `amount * 70000 / 8000`.
  - `blocks never overlap or leave the box`: 40 amounts from `Random(1)`, every pair disjoint, all inside.
  - `nothing to pack gives nothing`: empty list, and all-zero amounts, both return an empty map.
- [ ] **Step 2: Write failing tap tests.**
  - `a tiny block beside a big one can be tapped`: big 300×200 at 0,0 and a 6×6 block at 304,100; a tap at (318, 103) returns the tiny one, a tap at (100, 100) the big one.
  - `the whole row is tappable`: a tile at 0,10 sized 40×40 with `rowWidth = 350`; a tap at (300, 30) returns it.
- [ ] **Step 3: Write failing move tests.**
  - `a category splits into its purchases`: old `Group("cat:1", members = [a, b])`, new `Entry(a)`, `Entry(b)`; both are `Split` with `from` = the group's rect, and the group is `Fade`.
  - `purchases gather into their day`: the reverse; entries are `Gather` with `to` = the group's rect.
  - `a block in both layouts travels`: same key gives one `Travel`.
  - `something new grows from its own middle`: `Grow` with `from` zero-sized at the centre of `to`. A removed entry with no group gives `Shrink`, the mirror image.
  - `off screen blocks do not move`: an entry that starts and ends outside the viewport gives no move.
  - `at most sixty blocks move`: 200 visible changes give 60 non-`Fade` moves, largest areas first, the rest `Fade`.
  - `scrolling does not cause a jump`: with `oldScroll = 500`, `newScroll = 0`, a block at y 520 starts from y 20.
- [ ] **Step 4: Run tests `ui.stage.*`.** Expected: compile failure.
- [ ] **Step 5: Implement.** `packBlocks` is the squarified treemap in the mockup's `pack()`. `blockAt` grows every block to at least 44×44 around its centre (rows: full `rowWidth` × 60), then picks the smallest real area containing the point.
- [ ] **Step 6: Run tests `ui.stage.*`.** Expected: PASS. **Commit** `feat(stage): block packing, taps and move planning`.

### Task 3: The month's numbers and three layouts

**Files:**
- Create: `data/domain/HomeConfig.kt`, `ui/main/MonthLedger.kt`, `ui/main/SceneWords.kt`, `ui/main/HomeScene.kt`, `ui/main/ActivityScene.kt`, `ui/main/StatsScene.kt`
- Test: `ui/main/MonthLedgerTest.kt`, `ui/main/ScenesTest.kt`

**Interfaces:**
- Consumes: Task 2 types; `MonthTotal`, `monthTotals`, `monthStart` from `ui/stats/MonthStats.kt`.
- Produces:

```kotlin
enum class HomeSection { Everyday, Bills, Latest, Days }
data class HomeConfig(val order: List<HomeSection> = HomeSection.entries, val hidden: Set<HomeSection> = setOf(HomeSection.Days), val showLeft: Boolean = true)

data class LedgerGroup(val key: BlockKey.Group, val name: String?, val icon: String?, val totalYen: Long, val entries: List<Transaction>)  // name null = "Other"
data class UpcomingBill(val rule: RecurringTransaction, val dueOn: LocalDate, val canMark: Boolean)
data class MonthCompare(val diffYen: Long, val month: LocalDate, val samePeriod: Boolean)
data class MonthLedger(
    val month: LocalDate, val today: LocalDate, val spentYen: Long, val everydayYen: Long, val billsYen: Long, val incomeYen: Long,
    val compare: MonthCompare?, val byCategory: List<LedgerGroup>, val byPayment: List<LedgerGroup>, val byDay: List<LedgerGroup>,
    val bills: LedgerGroup?, val upcoming: List<UpcomingBill>, val latest: List<Transaction>
)
fun monthLedger(transactions: List<Transaction>, categories: List<Category>, payments: List<PaymentMethod>, rules: List<RecurringTransaction>, month: LocalDate, today: LocalDate): MonthLedger
fun RecurringTransaction.previousDue(): LocalDate          // in RecurringTransaction.kt: the occurrence before nextDueOn, or one period earlier if it is the first
fun RecurringTransaction.canLog(today: LocalDate): Boolean // isActive && today > previousDue()

sealed interface ActivityFilter { data object All; data class OfCategory(val id: String); data class OfPayment(val id: String); data object Bills; data object Income }  // all implement it
data class ActivityDay(val date: LocalDate, val spentYen: Long, val entries: List<Transaction>)
fun activityDays(transactions: List<Transaction>, categories: List<Category>, payments: List<PaymentMethod>, month: LocalDate, filter: ActivityFilter, query: String): List<ActivityDay>

enum class StatsMode { Category, Day, Paid }
data class SceneWords(…)   // resolved strings, plus yen: (Long) -> String, day: (LocalDate) -> String, monthShort: (LocalDate) -> String, title/sub: (Transaction) -> String, icon: (Transaction) -> String
fun homeScene(ledger: MonthLedger, config: HomeConfig, words: SceneWords, width: Float): StageLayout
fun activityScene(days: List<ActivityDay>, upcoming: List<UpcomingBill>, words: SceneWords, width: Float): StageLayout
fun statsScene(ledger: MonthLedger, trend: List<MonthTotal>, mode: StatsMode, day: LocalDate?, words: SceneWords, width: Float): StageLayout
```

- [ ] **Step 1: Write failing ledger tests** (today 2026-12-08):
  - `bills are not everyday spending`: rent 78,000 with a `recurringId` and coffee 380 give spent 78,380, everyday 380, bills 78,000.
  - `this month compares with the same days of last month`: November 5 is counted, November 20 is not, `samePeriod` true.
  - `a past month compares with the whole month before` and `nothing to compare with gives null`.
  - `an entry in a missing category or method is grouped as other`: its groups have `name == null`, and it is in every total.
  - `an empty month is all zeros`: no groups, `bills == null`, `compare == null` when the month before is empty too.
  - `upcoming lists this month and overdue`: Netflix due the 15th and Gym due November 30 are listed, the January bill is not; for a past month the list is empty.
  - `only the oldest unpaid one can be marked`: a weekly bill due the 10th and 17th gives `canMark` true, false.
  - `previous due of a first occurrence is one period earlier`: monthly, start and next due 2026-12-25, gives 2026-11-25.
- [ ] **Step 2: Write failing scene tests** (width 350, words that return plain text):
  - `home follows the chosen order and hides sections`: order Latest, Everyday with the others hidden puts the "Latest" heading above "Everyday spending", with no bills row.
  - `home blocks fill 200 dp exactly by amount`.
  - `every purchase in activity is one row of 60 dp` and `unpaid bills come first and are outlined`.
  - `search covers every month and no search covers one`: a November entry is found by name while December is shown, and absent with an empty query.
  - `search matches shop note category and payment method`, ignoring case.
  - `stats longest bar is full width`, and others are proportional with a minimum of 8dp.
  - `an empty month lays out without blocks`: all scenes return, Activity and Stats hold the "Nothing in December" label, every coordinate is finite.
- [ ] **Step 3: Run tests `ui.main.*`.** Expected: compile failure.
- [ ] **Step 4: Implement.** Positions come from `lays.home/list/stats` and `kit` in the mockup. Two differences: there are no hidden "under" blocks, since groups carry `members`; and Stats in Category mode ends with the six-month chart, keys `month:yyyy-MM`, 110dp high, shown month `Solid` and the others `Rest`, after the bills row.
- [ ] **Step 5: Run tests `ui.main.*`.** Expected: PASS. **Commit** `feat(main): month ledger and scene layouts`.

### Task 4: The stage, and the go or no-go

**Files:**
- Create: `ui/stage/Springs.kt`, `ui/stage/BlockStage.kt`, `ui/theme/Graphite.kt`, `ui/theme/ReducedMotion.kt` (`expect`, with `actual` in `androidMain` and `iosMain`), `ui/main/StageProof.kt` (temporary)
- Modify: `App.kt`, `ui/category/CategoryIcons.kt`
- Test: `ui/stage/SpringsTest.kt`

**Interfaces:**
- Consumes: `planMoves`, the scenes, `SampleServer`.
- Produces:

```kotlin
class Springs {                                     // pure, no Compose
    fun place(key: BlockKey, at: BlockRect)         // jump, zero speed
    fun aim(key: BlockKey, to: BlockRect, response: Float, damping: Float, delaySeconds: Float = 0f)  // keeps current speed
    fun step(seconds: Float): Boolean               // false once everything rests
    operator fun get(key: BlockKey): BlockRect?
    fun remove(key: BlockKey)
}
@Stable class StageState { fun rectInRoot(key: BlockKey): BlockRect?; var hidden: BlockKey? }
@Composable fun rememberStageState(): StageState
@Composable fun BlockStage(layout: StageLayout, sceneKey: Any, state: StageState, onTap: (BlockKey) -> Unit, modifier: Modifier = Modifier)  // a new sceneKey resets scroll
data class GraphiteColors(val paper: Color, val ink: Color, val old: Color, val soft: Color, val tile: Color, val rest: Color, val line: Color)
object Graphite { val light: GraphiteColors; val dark: GraphiteColors }
@Composable expect fun prefersReducedMotion(): Boolean
```

- [ ] **Step 1: Write failing spring tests.**
  - `a spring arrives and rests`: 0 to 100 at 0.5/0.86, stepped at 1/60s, rests exactly on target within 1.2s.
  - `a new aim keeps the speed`: re-aim at 0.1s; the next step moves within 15% of the distance of the previous one, and not backwards.
  - `a long pause does not explode`: `step(2f)` leaves every value between start −20% and target +20%.
- [ ] **Step 2: Run tests `ui.stage.SpringsTest`** (compile failure), **implement** the integrator from the mockup's `tick` (substeps of at most 6ms, size channels 3.6× stiffer for tiles), **run again**: PASS.
- [ ] **Step 3: Implement `BlockStage`.**
  - One `withFrameNanos` loop, running only while something moves.
  - All block shapes are drawn in one `drawBehind`. The frame counter is read only in draw and placement, so moving blocks never recompose or remeasure.
  - Icons and words are children measured once at their target size and placed with `placeWithLayer`.
  - Only blocks and labels within one screen above and below the viewport are composed.
  - Labels changing text blur and fade in place. With reduced motion, everything uses `place`.
  - Semantics: one node per block with `spoken` and `Role.Button`, in reading order.
- [ ] **Step 4: Build `StageProof`**: Home, Activity and Stats buttons, month arrows, a theme toggle, sample data. `App` shows it when `sampleData` is on.
- [ ] **Step 5: Measure** on the owner's phone with the Preview build: show November (150 purchases), then switch tabs 20 times. Janky frames must be under 5%. An emulator or simulator result does not count.
  - Android: `./gradlew :androidApp:assemblePreview`, install, read `adb shell dumpsys gfxinfo com.faceentry.zenny.preview`.
  - iPhone: the owner signs in to Xcode with their Apple ID, picks their team and turns on Developer Mode. Run the `Preview` configuration and record with the Animation Hitches template in Instruments. Count late frames against all frames.
- [ ] **Step 6: Commit** `feat(stage): animated block stage with proof screen`.
- [ ] **Step 7: STOP. The owner tries it on their phone and decides.** Smooth: go on. Not smooth: profile once (composition count, draw time, block limit 60 → 30) and measure again. Still not smooth: stop here and bring the owner approach 2 from the spec. Do not start Task 5 without their yes.

---

# Part 2: The four tabs

### Task 5: Graphite theme, controls and bottom bar

**Files:**
- Modify: `ui/theme/Theme.kt`, `Color.kt`, `Shape.kt`, `Type.kt`
- Create: `ui/components/RollingYen.kt`, `SwapText.kt`, `Controls.kt`, `BottomBar.kt`
- Test: `ui/components/RollingYenTest.kt`

**Interfaces:**
- Produces: `ZennyTheme.graphite: GraphiteColors`; `@Composable RollingYen(yen: Long, style: TextStyle, prefix: String = "")`; `rollSlots(yen: Long): List<Char>`; `SwapText(text: String, style: TextStyle, color: Color)`; `Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit)`; `ChipRow(options, selected, onSelect)`; `MainButton(text, enabled, busy, onClick)`; `QuietButton(text, onClick)`; `InkSwitch(on, label, onChange)`; `InkField(state: TextFieldState, placeholder, label, error)`; `enum class MainTab { Home, Activity, Stats, Settings }`; `BottomBar(tab: MainTab, adding: Boolean, onTab, onAdd)`.

- [ ] **Step 1: Write and run a failing test**: `digits keep their place from the right`: `rollSlots(114720)` is `¥114,720`, and going to 98,000 keeps the last four slots' types (`digit`, `digit`, `digit`, `,`) so they roll rather than swap.
- [ ] **Step 2: Implement the tokens.** Map the old `ZennyColors` roles onto graphite values so screens not yet replaced turn monochrome at once. Add weights 500 and 650 to the font family. Turn on tabular digits with `fontFeatureSettings = "tnum"`.
- [ ] **Step 3: Implement the controls and bar**, sizes and timings from the mockup's CSS (`.seg`, `.chips`, `.go`, `.act`, `.sw`, `.fld`, `.bar`, `.tab`, `.plus`). The five icons are drawn in `Canvas` from the mockup's SVG paths and play once when chosen. + turns 135° while `adding`.
- [ ] **Step 4: Verify.** Run tests `ui.components.*`: PASS. Full check. Visual check with previews in light and dark.
- [ ] **Step 5: Commit** `feat(theme): graphite tokens, controls and animated bottom bar`.

### Task 6: Home, Activity and Stats for real

**Files:**
- Create: `data/domain/PaydayBudget.kt`, `ui/main/MainViewModel.kt`, `MainScreen.kt`, `MainRoute.kt`
- Modify: `data/repository/SettingsRepository.kt`, `App.kt`
- Delete: `ui/main/StageProof.kt`, `ui/components/MainShell.kt`, `ui/home/` (its `categoryShares` and `percentOf` move to `ui/stats/MonthStats.kt` only if still used), `ui/stats/StatsScreen.kt`, `StatsRoute.kt`, `StatsViewModel.kt`, `ui/transaction/TransactionList*.kt`, `TransactionFilter*.kt`, and their tests
- Test: `data/domain/PaydayBudgetTest.kt`, `ui/main/MainViewModelTest.kt`, `data/repository/SettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: Tasks 3 to 5.
- Produces:

```kotlin
sealed interface PaydayBudget {
    data object NoSalary : PaydayBudget
    data class StartsOn(val payday: LocalDate) : PaydayBudget
    data class AskReceived(val ruleId: String, val dueOn: LocalDate) : PaydayBudget
    data class Left(val leftYen: Long, val salaryYen: Long, val salaryOn: LocalDate, val otherIncomeYen: Long, val spentYen: Long, val billsYen: Long, val payday: LocalDate) : PaydayBudget
}
fun paydayBudget(transactions: List<Transaction>, rules: List<RecurringTransaction>, today: LocalDate): PaydayBudget

data class MainUiState(val tab: MainTab, val ledger: MonthLedger, val days: List<ActivityDay>, val trend: List<MonthTotal>, val budget: PaydayBudget, val home: HomeConfig,
    val filter: ActivityFilter, val statsMode: StatsMode, val statsDay: LocalDate?, val canGoBack: Boolean, val canGoForward: Boolean,
    val hasEntries: Boolean, val loading: Boolean, val refreshing: Boolean, val error: StringResource?)
class MainViewModel(transactions, categories, paymentMethods, recurring, settings, today: () -> LocalDate) {
    val search: TextFieldState
    fun showTab(tab: MainTab); fun openActivity(filter: ActivityFilter); fun showDay(day: LocalDate); fun showMonth(month: LocalDate)
    fun setStatsMode(mode: StatsMode); fun setFilter(filter: ActivityFilter); fun onSearchChanged(); fun refresh(); fun retry(); fun onResume()
}
// SettingsRepository
val homeConfig: StateFlow<HomeConfig>; fun setHomeConfig(config: HomeConfig)   // key "home_config"
```

- [ ] **Step 1: Write failing budget tests** (salary 268,000, rule monthly on the 25th):
  - `counts from the last salary to the next`: logged Nov 25; spent 60,000 after it, refund 2,400, unpaid bills 8,390 due Dec 15 and 20; today Dec 8: left 202,010, payday Dec 25.
  - `a bill due on payday belongs to the next period` and `an overdue bill still counts`.
  - `a weekly bill counts every time it falls before payday`: 1,000 due Dec 10, 17, 24 adds 3,000.
  - `spending before the salary is ignored`, `below zero is negative`, `works across new year` (logged Dec 25, today Jan 3, payday Jan 25).
  - `salary logged early starts the period early`: logged Dec 23, rule next due Jan 25.
  - `due today and not logged asks`, `never logged and not due starts on payday`, `no repeating income means no salary`, `a paused salary does not count`, `the largest of two salaries wins`.
- [ ] **Step 2: Run tests `data.domain.PaydayBudgetTest`** (compile failure), **implement**, **run again**: PASS.
- [ ] **Step 3: Write failing ViewModel tests**, reusing the setup in the old `HomeViewModelTest`:
  - `loads and shows this month`; `a failed load shows an error`; `a missing recurring route does not hide the month` (404 on recurring only, `error == null`).
  - `months stop at the first entry and at today`.
  - `tapping a category opens activity filtered to it`, and choosing the Activity tab afterwards resets the filter to All.
  - `coming back after midnight on the last day moves to the new month`: today changes from Nov 30 to Dec 1, `onResume()`, ledger month is December. A past month the user chose stays.
  - `the home layout is saved and restored`, and an unreadable saved value gives the default.
- [ ] **Step 4: Run them** (fail), **implement** `MainViewModel` and `setHomeConfig`, **run again**: PASS.
- [ ] **Step 5: Implement `MainScreen`** from the mockup's `.app`, `.head` and `.panel`: shared month header, one `BlockStage`, pull to refresh, `BottomBar`. Until later tasks land, Settings shows the old `SettingsRoute`, and +, a purchase and bills open the old screens on the root stack. Back goes to Home first, then leaves. New copy (EN / JA):
  - Starts on payday, %s / 給料日(%s)から表示します
  - Did your salary arrive? / 給料は入りましたか?
  - Add your first purchase / 最初の支出を追加しましょう
  - Other / その他
  - Last 6 months / 過去6か月
- [ ] **Step 6: Verify.** Full check. Visual check of all three tabs, an empty month, and TalkBack reading order. **Commit** `feat(main): Home, Activity and Stats on the block stage`.

---

# Part 3: Entries

### Task 7: Undo, and paying bills early

**Files:**
- Create: `data/UndoCenter.kt`
- Modify: `data/repository/TransactionRepository.kt`, `RecurringRepository.kt`, `di/AppContainer.kt`, `ui/recurring/RecurringViewModel.kt` (pass `today()` to `logDue`)
- Test: `data/UndoCenterTest.kt`, `TransactionRepositoryTest.kt`, `RecurringRepositoryTest.kt`

**Interfaces:**
- Produces:

```kotlin
data class UndoMessage(val text: StringResource, val args: List<String>, val canUndo: Boolean)
class UndoCenter(scope: CoroutineScope, window: Duration = 5.seconds) {
    val message: StateFlow<UndoMessage?>
    fun offer(text: StringResource, args: List<String>, undo: suspend () -> ApiResult<Unit>, commit: suspend () -> ApiResult<Unit> = { ApiResult.Success(Unit) })
    fun say(text: StringResource, args: List<String> = emptyList())
    fun undo(); suspend fun flush()
}
// TransactionRepository: `transactions` leaves out hidden entries
fun hide(id: String); fun unhide(id: String); suspend fun commitDelete(id: String): ApiResult<Unit>
// RecurringRepository(api, transactions, paymentMethods, preferences: PreferencesStore = InMemoryPreferencesStore())
data class LoggedDue(val transactionId: String, val before: RecurringTransaction)
suspend fun logDue(id: String, on: LocalDate, today: LocalDate): ApiResult<LoggedDue?>   // null: nothing to do
suspend fun undoLog(logged: LoggedDue): ApiResult<Unit>
```

- [ ] **Step 1: Write failing undo tests** (virtual time):
  - `the action is final after five seconds`: commit runs once, message becomes null. `undo within five seconds skips the commit`.
  - `a second message finishes the first`: the first commit runs at once.
  - `flush finishes what is waiting`, and returns only when commit has.
  - `a failed commit or undo says so`: message becomes `err_generic`'s text with `canUndo` false.
- [ ] **Step 2: Write failing repository tests.**
  - `a hidden entry stays hidden through a refresh`; `unhide brings it back in order`.
  - `a failed delete brings the entry back`; `deleting what is already gone is fine` (404 is success).
  - `paying early records today`: due Dec 15, today Dec 8, POST has `spent_on` 2026-12-08, PATCH has `next_due_on` 2027-01-15. `paying late records the due date`.
  - `two quick taps log once`: two concurrent `logDue` calls, one POST.
  - `a retry after a failed patch does not log twice`, for an early payment, also with a new repository over the same preferences.
  - `changing a bill's date never hides a real one`: entry logged Nov 25, rule re-anchored to Dec 20; `logDue` still POSTs.
  - `undo deletes the entry and restores the due date`, and restores `is_active` after a last occurrence.
- [ ] **Step 3: Run tests `data.*`.** Expected: new ones fail.
- [ ] **Step 4: Implement.** `logDue` writes `ruleId|dueDate|transactionId` under preference `recurring_unfinished` after the POST and clears it after the PATCH. An occurrence counts as already logged if that record matches and the entry still exists, or an entry from the rule is dated on the due date. `undoLog` writes the record, PATCHes the rule back, deletes the entry, then clears it. `AppContainer` owns one `UndoCenter`; sign-out calls `flush()` before ending the session, and so does `ON_STOP` in `MainRoute`.
- [ ] **Step 5: Add the test** `signing out sends a waiting delete first` in `AuthRepositoryTest`: DELETE is recorded with the old token before the token is cleared.
- [ ] **Step 6: Verify.** Full check. **Commit** `feat(data): undo window and early bill payment`.

### Task 8: Opening things, and the purchase screen

**Files:**
- Create: `ui/main/Overlay.kt`, `ui/main/OverlayHost.kt`, `ui/components/UndoBar.kt`, `ui/main/LeftScreen.kt`, `ui/recurring/DueScreen.kt`
- Modify: `ui/main/MainRoute.kt`, `ui/transaction/TransactionDetailViewModel.kt`, `TransactionDetailScreen.kt`, `TransactionDetailRoute.kt`
- Test: `ui/transaction/TransactionDetailViewModelTest.kt`

**Interfaces:**
- Consumes: `StageState.rectInRoot`, `UndoCenter`, `logDue`.
- Produces:

```kotlin
@Serializable sealed interface Overlay {
    data class Purchase(val id: String); data class Due(val ruleId: String, val on: LocalDate); data object Left
    data class Add(val editId: String? = null, val income: Boolean = false); data object Scan
    data object Categories; data object Payments; data object Bills; data class BillForm(val id: String? = null, val income: Boolean = false); data object EditHome
}   // all implement it and are @Serializable
@Composable fun OverlayHost(stack: List<Overlay>, origin: (Overlay) -> BlockRect?, onClose: () -> Unit, content: @Composable (Overlay) -> Unit)
```

- [ ] **Step 1: Change the detail ViewModel tests.** Drop the confirm dialog cases. Add `delete hides the entry and offers undo`: no DELETE request before the window ends, and `deleted` is true at once.
- [ ] **Step 2: Run them** (fail), **implement**, **run again**: PASS.
- [ ] **Step 3: Implement `OverlayHost`.** The origin rect grows to full screen, its content fading in, and closes back into the row's current place, or fades if the row is gone. The stack is saved with `rememberSaveable`. Back uses `NavigationBackHandler` from navigationevent-compose; add that dependency if Navigation 3 does not already expose it. Each overlay gets its own `ViewModelStore`, held in a parent ViewModel so it survives rotation, and cleared on close.
- [ ] **Step 4: Build the screens** from the mockup's `show()`:
  - Purchase: icon, name, total, category, payment method, date, shop, note, items, Edit and Delete.
  - Due: Mark as paid, or Mark as received. Disabled with "Due %s" when `canMark` is false.
  - Left: the sum part by part.
  - `UndoBar` sits above the bottom bar and is announced politely to screen readers.
- [ ] **Step 5: Verify.** Full check. Visual check, including Back, rotation and tapping during the animation. **Commit** `feat(main): open rows in place, purchase screen, undo bar`.

### Task 9: Adding and editing

**Files:**
- Create: `ui/transaction/AddSheet.kt`, `ui/transaction/DetailsFields.kt`
- Modify: `ui/transaction/AddTransactionViewModel.kt`, `AddTransactionRoute.kt`, `ui/main/MainRoute.kt`
- Delete: `ui/transaction/AddTransactionScreen.kt`
- Test: `ui/transaction/AddTransactionViewModelTest.kt`

**Interfaces:**
- Consumes: `Overlay.Add`, Task 5 controls, `AmountKeypad`.
- Produces: `AddTransactionUiState.detailsOpen: Boolean` and `savedId: String?` (replaces `saved`); `fun toggleDetails()`.

- [ ] **Step 1: Write failing tests.**
  - `two quick taps on add save once`: two `save()` calls while the first is in flight, one POST.
  - `a failed save keeps everything typed`: amount, shop, note and items unchanged, `saveError` set.
  - `opening details closes the keypad and tapping the amount brings it back`.
  - `editing starts with details open`.
  - `adding offers undo that deletes it`.
- [ ] **Step 2: Run them** (fail), **implement**, **run again**: PASS.
- [ ] **Step 3: Build the sheet** from the mockup's `.add`. "Add details" / 詳細を追加 is a 44dp line above the keypad. Closed, it shows what was filled in, such as "Doutor, yesterday". Open, it replaces the keypad with shop (or "From"), date, note and items, using the existing date picker and `ItemFields`. The button reads "Adding…" / 追加中… while saving, then its rect is where the new row grows from. Everything fits at 360×640dp.
- [ ] **Step 4: Verify.** Full check. Visual check, including the text keyboard over details. **Commit** `feat(add): new add and edit sheet`.

### Task 10: Receipt scan

**Files:**
- Create: `ui/scan/ScanViewModel.kt`, `ui/scan/ScanScreen.kt`, `ui/scan/ReceiptDrawing.kt`
- Modify: `ui/transaction/AddTransactionViewModel.kt` (scan code moves out), `ui/main/MainRoute.kt`
- Test: `ui/scan/ScanViewModelTest.kt`; move the scan cases out of `AddTransactionViewModelTest.kt`

**Interfaces:**
- Consumes: `rememberReceiptScanner`, `assembleLines`, `parseReceipt`, `ItemFields`.
- Produces: `sealed interface ScanStage { Camera; Reading; Review(val needsTotal: Boolean); NothingRead; Unavailable; Closed }`; `ScanViewModel.onReading()`, `onResult(ScanResult)`, `save()`, `unitemisedYen: Long`.

- [ ] **Step 1: Write failing tests**, reusing OCR text from `ReceiptParserTest`:
  - `a good receipt goes to review filled in`; `no total asks for it` (`needsTotal` true, other fields filled).
  - `no text offers another try`; `a scanner that cannot run says so`; `cancelling closes`.
  - `items over the total cannot be saved`; `items under it leave a remainder`.
- [ ] **Step 2: Run them** (fail), **implement**, **run again**: PASS.
- [ ] **Step 3: Build the screen** from the mockup's `.scan` and `.rev`. While reading, a blank drawn receipt with the sweeping line. Then it shows only lines that were really read, which fly to their fields. No photo is shown. The sweep runs at least 0.6s, and not at all with reduced motion. New copy (EN / JA):
  - Couldn't read this receipt / レシートを読み取れませんでした
  - Scan again / もう一度スキャン
  - Type it in / 手入力する
  - The scanner isn't available on this phone / このスマホではスキャナーを使えません
- [ ] **Step 4: Verify.** Full check. Visual check with a fake `ScanResult` for each stage. The owner scans two real receipts on their phone. **Commit** `feat(scan): new scan and review screens`.

---

# Part 4: Settings, sign-in, finish

### Task 11: Settings tab, language, theme and Edit Home

**Files:**
- Create: `data/domain/AppLanguage.kt`, `ui/main/SettingsScene.kt`, `ui/theme/AppLocale.kt` (`expect`, with `actual` in `androidMain` and `iosMain`), `ui/settings/EditHomeScreen.kt`
- Modify: `data/repository/SettingsRepository.kt`, `App.kt`, `MainActivity.kt`, `ui/main/MainScreen.kt`, `ui/auth/SignInViewModel.kt`
- Delete: the other files in `ui/settings/` and `SettingsViewModelTest.kt`
- Test: `SettingsRepositoryTest.kt`, `ui/main/ScenesTest.kt`, `ui/auth/SignInViewModelTest.kt`

**Interfaces:**
- Produces: `enum class AppLanguage(val tag: String) { English("en"), Japanese("ja") }`; `SettingsRepository.language: StateFlow<AppLanguage?>`, `setLanguage(AppLanguage)`, `setThemeMode(ZennyThemeMode?)` (null = Auto), `accountEmail: StateFlow<String?>`, `setAccountEmail(String?)`; `HomeConfig.moved(section: HomeSection, to: Int): HomeConfig`; `settingsScene(rows, words, width): StageLayout`.

- [ ] **Step 1: Write failing tests**: `auto theme clears the saved choice`; `the language is saved`; `no language follows the phone`; `the email is kept after sign in and cleared when the session ends`; `moving a section keeps the others in order`; `settings rows are 60 dp tiles`.
- [ ] **Step 2: Run them** (fail), **implement**, **run again**: PASS.
- [ ] **Step 3: Language.** Use the JetBrains pattern for overriding the resource locale: Android sets `LocalConfiguration` and the default `Locale`, iOS sets `AppleLanguages`. Tab, overlay stack, ViewModels and scroll live above the point that recomposes, so switching stays on Settings and words blur to the other language.
- [ ] **Step 4: Settings tab and Edit Home** from the mockup's settings panel, `lays.settings` and `page('homes')`. The row for bills reads "Bills and salary" / 固定費と給料. Drag to reorder, plus Move up and Move down accessibility actions.
- [ ] **Step 5: Verify.** Full check. Visual check: switch language and theme, restart, both kept. **Commit** `feat(settings): settings tab, language, theme and Edit Home`.

### Task 12: Categories, payment methods, bills and salary

**Files:**
- Rewrite: `ui/category/CategoryScreen.kt`, `ui/payment/PaymentMethodScreen.kt`, `ui/recurring/RecurringScreen.kt`, `ui/recurring/RecurringEditScreen.kt`, and their routes as overlays
- Modify: the four ViewModels
- Delete: `CategoryEditSheet.kt`, `PaymentMethodEditSheet.kt`, `CategoryColors.kt`
- Test: the four existing ViewModel tests

**Interfaces:**
- Produces: `CategoryViewModel.rename(id: String, name: String)`, `setIcon(id: String, icon: String)`, `add(name: String)`; `PaymentMethodViewModel.rename(id, name)`, `setDetails(id, type, note, makeDefault)`, `add(name, type)`; `RecurringViewModel.setAmount(id: String, yen: Long)`.

- [ ] **Step 1: Write failing tests.**
  - `a rename sends only the name`; `a failed rename puts the old name back`; `a blank name changes nothing`.
  - `a new category sends the default color`: POST has `"color":"#E4572E"`.
  - `a new bill amount leaves paid ones alone`: one PATCH to the rule, none to expenses. `an amount of zero changes nothing`.
  - `saving the form keeps the stored reminder`: the reminder switch is gone, and `remind_days_before` is never sent on edit.
  - `deleting a bill needs no dialog and keeps its entries`: delete waits for the undo window, like an entry. `RecurringRepository` gets `hide`, `unhide` and `commitDelete`, matching Task 7.
- [ ] **Step 2: Run them** (fail), **implement**, **run again**: PASS.
- [ ] **Step 3: Build the pages** from the mockup's `page('cats')`, `page('pays')` and `page('bills')`. Tapping an icon opens the rest in place: 9 expense or 8 income icons; or type, note and default. Bills and salary has two lists, Bills and Income, with paused ones last in each, and Mark as paid or received on any with `canLog(today)`. The form has name, amount, category, payment method, how often, next date, pause and delete.
- [ ] **Step 4: Verify.** Full check. Visual check. **Commit** `feat(settings): categories, payment methods, bills and salary`.

### Task 13: Export to CSV

**Files:**
- Create: `data/export/TransactionsCsv.kt`, `ui/settings/ShareFile.kt` (`expect`, with `actual` in `androidMain` and `iosMain`), `androidApp/src/main/res/xml/shared_files.xml`
- Modify: `androidApp/src/main/AndroidManifest.xml` (a `FileProvider` over `cache/export/`), `ui/main/MainRoute.kt`
- Test: `data/export/TransactionsCsvTest.kt`

**Interfaces:**
- Produces: `fun transactionsCsv(transactions: List<Transaction>, categories: List<Category>, payments: List<PaymentMethod>): String`; `@Composable expect fun rememberFileSharer(): (name: String, text: String) -> Unit`.

- [ ] **Step 1: Write failing tests**: `starts with a byte order mark and the columns`, exactly `﻿date,type,amount,category,payment method,shop,note,items`; `commas quotes and new lines are quoted` (`He said "hi", ok` becomes `"He said ""hi"", ok"`); `japanese stays as it is`; `items are listed in one cell` (`牛乳 ¥238; 卵 x2 ¥596`); `oldest first with CRLF line ends`; `a missing category is empty`.
- [ ] **Step 2: Run them** (fail), **implement**, **run again**: PASS.
- [ ] **Step 3: Share** as `zenny-2026-12-08.csv` through the phone's share sheet. With no entries, `UndoCenter.say("Nothing to export yet" / まだ書き出す記録がありません)`.
- [ ] **Step 4: Verify.** Full check. Share to Files on the emulator and open it. **Commit** `feat(export): share everything as CSV`.

### Task 14: Sign-in, sign-out and starting up

**Files:**
- Rewrite: `App.kt`, `ui/auth/SignInScreen.kt`, `SignInRoute.kt`
- Create: `ui/auth/ReceiptLogo.kt`, `ui/main/AppPhase.kt`
- Modify: `ui/auth/SignInViewModel.kt`, `ui/stage/BlockStage.kt`, `ui/main/MainViewModel.kt`
- Delete: `navigation/`
- Test: `ui/main/AppPhaseTest.kt`, `SignInViewModelTest.kt`

**Interfaces:**
- Produces: `sealed interface AppPhase { Starting; SignedOut(val expired: Boolean); Loading; Failed(val message: StringResource); Ready }`; `class AppViewModel(container) { val phase: StateFlow<AppPhase>; fun onSignedIn(); fun signOut(); fun retry() }`; `StageState.gather(into: BlockRect)`, `StageState.burst(from: BlockRect)`.

- [ ] **Step 1: Write failing tests**: `a saved session loads then is ready`; `no session shows sign in`; `a failed load can be retried`; `signing out is not called expired`; `a rejected token is`; `wrong password and no connection are form errors` (shown above the button, not under a field).
- [ ] **Step 2: Run them** (fail), **implement**, **run again**: PASS.
- [ ] **Step 3: Build it** from the mockup's `.sign`, `signOut`, `print` and `glide`. The logo prints while signing in and loading, then bursts into Home's blocks. On a normal start it appears only after 0.3s of loading. Failed shows the reason and Try again. Expired shows "Please sign in again" / もう一度サインインしてください. With nothing recorded yet, the logo fades out and Home fades in. Email and password fields support the phone's autofill.
- [ ] **Step 4: Remove Navigation 3**: the two dependencies, `NavKeys`, `ZennyMotion` and the serializer config. Keep `lifecycle-viewmodel-compose` and navigationevent.
- [ ] **Step 5: Verify.** Full check. Visual check: sign in, `wrongpass`, sign out, airplane mode at start, reduced motion. **Commit** `feat(auth): receipt logo sign-in and startup`.

### Task 15: Icon, cleanup and final check

**Files:**
- Modify: `androidApp/src/main/res/values/ic_launcher_background.xml`, `mipmap-*` PNGs, the window colors in `values` and `values-night`, the iOS app icon, `../zenny-mock/zenny-assets/` sources, `CLAUDE.md`, `README.md`
- Delete: every unused drawable, string and component

- [ ] **Step 1: Icon.** Background `#36373A`, mark `#FFFFFF`, in all Android sizes, the 1024px iOS PNG (no alpha) and the source SVGs. Window backgrounds become `#FFFFFF` and `#161618`.
- [ ] **Step 2: Delete leftovers.** `./gradlew :androidApp:lintDebug`, plus a script that lists `Res.string` and `Res.drawable` names never referenced. Both string files must hold the same keys. `grep -rn "0xFF" shared/src/commonMain` finds colors only in `ui/theme/`, apart from the stored default category color.
- [ ] **Step 3: Update `CLAUDE.md`**: the mockup and spec as source of truth, the stage, overlays, undo, language, sample data, preview build, and no Navigation 3.
- [ ] **Step 4: Full verification.** `./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug :androidApp:assemblePreview :androidApp:assembleRelease`, then the iOS check. Repeat Task 4's frame measurement on the phone. Walk through every screen in the spec in light and dark, English and Japanese, 360dp, font scale 1.3, TalkBack, animations off, and an Android 11 emulator.
- [ ] **Step 5: Commit** `feat: graphite icon, cleanup and docs`.
- [ ] **Step 6: Ask the owner** whether to push and open a pull request. CI then repeats the Android and iOS checks on a clean machine. Fix what it finds before calling the redesign done.

# Motion Polish Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the five motion defects found by recording, give `ChipRow` a stretching ink fill, and add an Animations setting that turns all motion off.

**Architecture:** The setting feeds the existing reduced-motion flag (`ZennyTheme.reducedMotion`), which nearly every animation already obeys. The stage fixes live in `StageEngine` / `StageDrawing` and are tested on the engine directly. The overlay hand-over, the chip ink and the sheet curve each get a small pure function in `commonMain` that is unit-tested; the composables only read them while drawing.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform 1.11.1, kotlin.test in `commonTest`.

**Spec:** `docs/superpowers/specs/2026-12-10-motion-polish-design.md` (and the redesign spec's Motion section, which still holds).

## Global Constraints

- Shared code in `commonMain`; every new string in both `values/strings.xml` and `values-ja/strings.xml`.
- Tests in `shared/src/commonTest`, no mocks of our own classes; backtick test names without `, ( ) . :`.
- Spec timings stay: blocks 0.5 s / damping 0.86; opening 0.44 s / 0.94; closing 0.40 s / 0.95; words out 0.18 s, in about 0.4 s.
- A tap works at once, also mid-animation. Words never fly. The stage reads positions while drawing, never while composing.
- With animations off (or the phone asking for less motion) nothing moves or blurs, and everything still ends where it would.
- Colours from `ZennyTheme.graphite` only. Icons are `ic_line_*` vector XML, `#000000` stroke, no tint.
- Judge motion on Zenny Preview (`./gradlew :androidApp:installPreview`), never a debug build.
- Run before every commit: `./gradlew :shared:testAndroidHostTest` (all pass). Before the last commit also `./gradlew :shared:compileTestKotlinIosSimulatorArm64`.

## Review Focus

1. **A second tap on a chip mid-move** should carry the ink on from where it is drawn, never snap back first. Pinned in Task 8 (`a move that starts from a stretched ink begins exactly there`).
2. **The chip list changes under a pick** (Purchase ↔ Income in the add sheet swaps every category; a reload re-orders them): the ink should jump to the new place, never fly from a chip that is gone. Checked by hand in Task 8, step 6.
3. **Turning Animations off while blocks are mid-flight**: everything should land at once. Pinned in Task 3 (`a layout shown with reduced motion lands blocks that were mid flight`).
4. **The phone asks for less motion while the switch is on**: motion stays off. Pinned in Task 1 (`the phone asking for less motion wins over the switch`).
5. **A purchase closes after its row has gone** (deleted, or its month changed): no row to hand back to, so the page fades as today and no block stays hidden. Pinned in Task 6 (`a screen with no row never hides one`) and checked by hand.

---

### Task 1: Animations setting, saved and applied

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/data/repository/SettingsRepository.kt`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/theme/Theme.kt`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/App.kt`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/MainViewModel.kt`
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/data/repository/SettingsRepositoryTest.kt`
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/main/MainViewModelTest.kt`
- Create test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/theme/MotionTest.kt`

**Interfaces:**
- Produces: `SettingsRepository.animations: StateFlow<Boolean>` (default `true`), `SettingsRepository.setAnimations(on: Boolean)`, saved under key `"animations"` as `"on"` / `"off"`.
- Produces: `internal fun reduceMotion(phoneAsks: Boolean, animations: Boolean): Boolean` in `Theme.kt`; `ZennyTheme(darkTheme, fontFamily, animations: Boolean = true, content)`.
- Produces: `MainUiState.animations: Boolean = true`, `MainViewModel.setAnimations(on: Boolean)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// SettingsRepositoryTest
@Test
fun `animations are on until turned off`() {
    assertEquals(true, SettingsRepository(InMemoryPreferencesStore()).animations.value)
}

@Test
fun `turning animations off is saved`() {
    val prefs = InMemoryPreferencesStore()
    SettingsRepository(prefs).setAnimations(false)

    assertEquals("off", prefs.getString("animations"))
    assertEquals(false, SettingsRepository(prefs).animations.value)
}

// MainViewModelTest
@Test
fun `turning animations off shows at once`() = runTest {
    val vm = viewModel()
    vm.loaded()

    vm.setAnimations(false)

    assertEquals(false, vm.state.awaitState { !it.animations }.animations)
}

// MotionTest (new, package com.faceentry.zenny.ui.theme)
@Test
fun `the phone asking for less motion wins over the switch`() {
    assertEquals(true, reduceMotion(phoneAsks = true, animations = true))
    assertEquals(true, reduceMotion(phoneAsks = false, animations = false))
    assertEquals(false, reduceMotion(phoneAsks = false, animations = true))
}
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*SettingsRepositoryTest*' --tests '*MainViewModelTest*' --tests '*MotionTest*'`
Expected: compile errors for `animations`, `setAnimations`, `reduceMotion`.

- [ ] **Step 3: Implement**

`SettingsRepository`: same shape as the theme (a `MutableStateFlow` read from `getString("animations")`; anything but `"off"` is on). `MainViewModel`: add `settings.animations` to the `merge(...)` in `init`, set `animations = settings.animations.value` where `theme` is set in the rebuild, and `fun setAnimations(on: Boolean) = settings.setAnimations(on)`. `Theme.kt`: `LocalReducedMotion provides reduceMotion(prefersReducedMotion(), animations)`; update the KDoc on `ZennyTheme.reducedMotion` to "The phone asks for less motion, or Animations is off in Settings". `App.kt`: collect `settingsRepository.animations` with `collectAsStateWithLifecycle()` and pass it to `ZennyTheme`.

- [ ] **Step 4: Run the tests and see them pass**

Run: the command from Step 2. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat(settings): keep an Animations choice and apply it as reduced motion"
```

### Task 2: The Animations row in Settings

The head above Settings has a fixed 136 dp that Language and Theme already fill (two 44 dp rows and the gap), and every tab shares that height so the stage never jumps. So the setting is a **Settings row** like Edit Home, with its value on the right ("On" / "Off"), and a tap flips it. This replaces the design's "InkSwitch under Theme"; Step 5 updates the design doc.

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/SettingsScene.kt`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/MainScreen.kt` (`settingsRows`)
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/MainRoute.kt` (the `"set"` branch)
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/category/CategoryIcons.kt` (`otherIcons`)
- Create: `shared/src/commonMain/composeResources/drawable/ic_line_motion.xml`
- Modify: `shared/src/commonMain/composeResources/values/strings.xml`, `values-ja/strings.xml`
- Modify: `docs/superpowers/specs/2026-12-10-motion-polish-design.md`, `docs/superpowers/specs/2026-12-08-zenny-redesign-design.md` (Motion), `CLAUDE.md` (Motion rules)
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/main/ScenesTest.kt`

**Interfaces:**
- Consumes: `MainUiState.animations`, `MainViewModel.setAnimations` (Task 1).
- Produces: `SettingsRow(id, icon, title, sub, value: String? = null)`; the row's block key is `BlockKey.Group("set:motion")`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun `a settings row can show its value on the right`() {
    val layout = settingsScene(listOf(SettingsRow("motion", "motion", "Animations", "sub", value = "On")), ledger(month), words, width)

    assertEquals("On", layout.labels.single { it.rides == BlockKey.Group("set:motion") }.amount)
}
```

Also change the existing settings test's `ids` to `listOf("cats", "pays", "bills", "home", "motion", "csv", "out")` and its gaps to `listOf(60f, 60f, 60f, 60f, 84f, 60f)`.

- [ ] **Step 2: Run and see it fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ScenesTest*'`
Expected: compile error, no `value` parameter.

- [ ] **Step 3: Implement**

`settingsScene` passes `amount = row.value`. In `settingsRows`, add after `"home"`: `SettingsRow("motion", "motion", stringResource(Res.string.settings_animations), stringResource(Res.string.settings_animations_sub), stringResource(if (state.animations) Res.string.settings_on else Res.string.settings_off))`. In `MainRoute`'s `"set"` branch: `"motion" -> vm.setAnimations(!vm.state.value.animations)`. Register `"motion" to Res.drawable.ic_line_motion` in `otherIcons`.

Strings (exact copy):

| name | values | values-ja |
|---|---|---|
| `settings_animations` | Animations | アニメーション |
| `settings_animations_sub` | Blocks that move, words that fade | ブロックの動きと文字のフェード |
| `settings_on` | On | オン |
| `settings_off` | Off | オフ |

`ic_line_motion.xml`: copy `ic_line_tune.xml`'s header and stroke attributes (20 dp, viewport 20, `#000000`, width 1.7, round caps and joins) with
`android:pathData="M2.5 7h4M1.5 10h5M2.5 13h4M16.5 10a3.500 3.500 0 1 1-7 0a3.500 3.500 0 0 1 7 0"`.

- [ ] **Step 4: Run and see it pass**

Run: `./gradlew :shared:testAndroidHostTest --tests '*ScenesTest*'`. Expected: PASS.

- [ ] **Step 5: Update the docs**

Design doc, "Animations switch": replace the first bullet with "Settings, a row after Edit Home: **Animations**, with On / Off on the right; a tap flips it. The head above the tabs has no room for a third control without moving the stage." Redesign spec, Motion, last bullet: add "or Settings' Animations is off". CLAUDE.md, "Motion rules": "Durations go through `inkTween`, which jumps when the phone asks for less motion or Animations is off in Settings."

- [ ] **Step 6: Look at it**

`./gradlew :androidApp:installPreview`, open Settings in English and in Japanese: the row reads "Animations … On", the icon matches the others, a tap flips it to Off and a tab switch then jumps instead of moving. Tap again: motion is back.

- [ ] **Step 7: Commit**

```bash
git add shared/src docs CLAUDE.md
git commit -m "feat(settings): an Animations row that turns motion off"
```

### Task 3: Everything obeys the flag

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/scan/ReceiptDrawing.kt:131-132`
- Modify: any other hit from Step 1
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/stage/StageEngineTest.kt`

**Interfaces:**
- Consumes: `ZennyTheme.reducedMotion` (now including the setting).

- [ ] **Step 1: List what ignores the flag**

Run: `grep -rnE 'tween\(|spring\(|animateTo\(|animateScrollTo\(|infiniteRepeatable' shared/src/commonMain/kotlin | grep -v inkTween`
For each hit, check the surrounding code snaps when `ZennyTheme.reducedMotion` (often held as `still`) is true. Known gap: `ReceiptDrawing` line 132, `tween(250, order * 45, LinearEasing)`. `ChipRow`'s `animateScrollTo` is rewritten in Task 8. Leave `BlockStage`'s frame loop alone (the engine settles).

- [ ] **Step 2: Write the failing engine test**

```kotlin
@Test
fun `a layout shown with reduced motion lands blocks that were mid flight`() {
    val engine = engine(row("1", 100f))
    engine.tick(1L)
    engine.show(listOf(row("1", 400f)))
    engine.tick(1L + 100_000_000L)

    engine.show(StageLayout(listOf(row("1", 500f)), emptyList(), 800f), "home", 0f, 0f, 800f, true)

    assertEquals(500f, engine.springs[BlockKey.Entry("1")]?.y)
}
```

- [ ] **Step 3: Run it**

Run: `./gradlew :shared:testAndroidHostTest --tests '*StageEngineTest*'`
Expected: PASS already (`settle` re-places every block). Keep it as a guard. If it fails, make `settle` place every block at its layout rect.

- [ ] **Step 4: Fix each gap from Step 1** so it snaps when `ZennyTheme.reducedMotion` is true (`snap()`, `snapTo`, or `scrollTo` for a scroll).

- [ ] **Step 5: Run all tests, then commit**

```bash
./gradlew :shared:testAndroidHostTest
git add shared/src
git commit -m "fix(motion): every animation jumps when motion is off"
```

### Task 4: A splitting group's words leave with it

Cause (read, not yet proven by a test): when a group splits into its purchases, `moveBlocks` drops the group actor at once (its key is neither in the new layout nor in `moves`). Its words go with it in one frame, and the purchase that takes its place starts with no `was`. Old contents fade over 0.1 s, faster than any other words (0.18 s).

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/stage/StageEngine.kt` (`arrive`, `Actor`)
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/stage/StageDrawing.kt:110-114`
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/stage/StageEngineTest.kt`

**Interfaces:**
- Produces: `Actor.oldContents(clock: Float): Float` (1 → 0 over `Actor.WORDS_OUT = 0.18f` from `changedAt`; 0 when `was == null`), `Actor.newContents(clock: Float): Float` (today's `((since - 0.16f) / 0.3f)`, 1 when `changedAt < 0`). `drawActors` uses both instead of its inline maths.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test
fun `a group's words leave with the first purchase that comes out of it`() {
    val group = bar("cat:1", y = 100f, w = 240f, members = listOf("a", "b")).copy(label = "Groceries", rect = BlockRect(0f, 100f, 240f, 120f, 14f))
    val engine = StageEngine()
    engine.show(StageLayout(listOf(group), emptyList(), 800f), "home", 0f, 0f, 800f, false)

    engine.show(StageLayout(listOf(row("a", 300f), row("b", 360f)), emptyList(), 800f), "activity", 0f, 0f, 800f, false)

    assertEquals("Groceries", engine[BlockKey.Entry("a")]?.was?.label)
    assertNull(engine[BlockKey.Entry("b")]?.was, "only one carries the words")
}

@Test
fun `old words fade out as slowly as other words`() {
    val engine = engine(row("1", 100f))
    var nanos = 1L
    engine.tick(nanos)
    engine.show(listOf(row("1", 100f).copy(look = BlockLook.Solid, label = "Groceries")))
    // Frame by frame: the engine caps a single long frame.
    repeat(8) { nanos += 16_000_000L; engine.tick(nanos) }

    val actor = engine[BlockKey.Entry("1")]!!
    assertTrue(actor.oldContents(engine.clock) in 0.2f..0.5f, "about a third left at 0.128 s")
}
```

- [ ] **Step 2: Run and see them fail**

Run: `./gradlew :shared:testAndroidHostTest --tests '*StageEngineTest*'`
Expected: the first fails (`was` is null); the second doesn't compile.

- [ ] **Step 3: Implement**

In `arrive`, for a new actor with `MoveKind.Split`: if `spec.key == move.group?.members?.firstOrNull()?.let(BlockKey::Entry)`, set `actor.was = move.group`. Add `oldContents` / `newContents` to `Actor` and use them in `drawActors`. If the first test still fails because `planMoves` gives a different kind for this case, adjust the test's layouts to the case the recording showed (one group whose only on-screen purchase becomes a tile) and note it in the commit.

- [ ] **Step 4: Run and see them pass**, then the whole suite.

- [ ] **Step 5: Commit**

```bash
git add shared/src
git commit -m "fix(stage): a group's words fade out with the purchase that leaves it"
```

### Task 5: A block's colour turns as it travels

`Actor.change` blends the fill linearly over `LOOK_TIME = 0.35f`. On a light block shrinking into a dark tile that reads as "turns after it lands": at 0.3 s it is still visibly light, while the tile's size is already there (`TILE_SIZE_BOOST`).

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/stage/StageEngine.kt` (`Actor.change`, `LOOK_TIME`)
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/stage/StageEngineTest.kt`

**Interfaces:**
- Produces: `Actor.change(clock)` stays 0 → 1, now eased out (cubic: `1 - (1 - t)^3`) over `LOOK_TIME = 0.22f`. Still used for fill and outline in `drawActors`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun `a block has nearly its new colour a fifth of a second into a move`() {
    val engine = engine(row("1", 100f))
    var nanos = 1L
    engine.tick(nanos)
    engine.show(listOf(row("1", 400f).copy(look = BlockLook.Solid)))
    repeat(12) { nanos += 16_000_000L; engine.tick(nanos) }

    assertTrue(engine[BlockKey.Entry("1")]!!.change(engine.clock) >= 0.95f)
}
```

- [ ] **Step 2: Run and see it fail** (`--tests '*StageEngineTest*'`; today about 0.55).

- [ ] **Step 3: Implement** the eased `change` and `LOOK_TIME = 0.22f`.

- [ ] **Step 4: Run all stage tests and see them pass.** `busyFor(Actor.LOOK_TIME)` callers need no change.

- [ ] **Step 5: Commit**

```bash
git add shared/src
git commit -m "fix(stage): a block's colour turns while it travels, not after"
```

### Task 6: No blank moment between tabs

`LabelGroup`: old words fade over `LEAVE = 0.18f`; new ones wait `WAIT = 0.06f`, then take `ARRIVE = 0.36f` starting at 6 dp of blur. Halfway through the old words' fade, the new ones are about 16 % in and fully blurred, so for about 0.1 s nothing reads.

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/stage/StageEngine.kt` (`LabelGroup`)
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/stage/StageEngineTest.kt`

**Interfaces:**
- Produces: `LabelGroup` with `WAIT = 0f`, `ARRIVE = 0.36f`, `LEAVE = 0.18f`; arriving blur steps 4 dp (sharpness < 0.3), 2 dp (< 0.6), else 0; leaving blur unchanged (6 / 4 / 2 / 0).

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun `new words are already showing while the old ones go`() {
    val coming = LabelGroup(emptyList(), 0f, 0f, startedAt = 0f, alphaFrom = 0f, arriving = true)
    val going = LabelGroup(emptyList(), 0f, 0f, startedAt = 0f, alphaFrom = 1f, arriving = false)

    assertTrue(coming.alpha(0.09f) >= 0.35f)
    assertTrue(going.alpha(0.09f) > 0f)
    assertTrue(coming.blur(0.09f) <= going.blur(0.09f))
    assertEquals(1f, coming.alpha(0.36f))
}
```

- [ ] **Step 2: Run and see it fail.**

- [ ] **Step 3: Implement** the constants and the arriving blur steps.

- [ ] **Step 4: Run all tests and see them pass.**

- [ ] **Step 5: Commit**

```bash
git add shared/src
git commit -m "fix(stage): new words start while the old ones fade, so tabs never go blank"
```

### Task 7: A purchase hands back to its row

The row is hidden while its screen exists, and the screen is a plain tile at the start of opening and the end of closing, so the row's icon is missing for a frame on opening and about 0.1 s on closing. Instead, below `HANDOVER` the screen fades and the real row shows through it.

**Files:**
- Create: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/Handover.kt`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/OverlayHost.kt` (`OverlayHost`'s `hidden` side effect, `GrowingLayer`)
- Create test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/main/HandoverTest.kt`

**Interfaces:**
- Produces: `internal const val HANDOVER = 0.15f`; `internal fun windowAlpha(grown: Float): Float = (grown / HANDOVER).coerceIn(0f, 1f)`; `internal fun covers(grown: Float): Boolean = grown >= HANDOVER`; `internal fun hiddenRow(rows: List<BlockKey?>, covering: Set<Long>, keys: List<Long>): BlockKey?` returns the first row whose overlay key is in `covering`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test
fun `a growing screen is see-through until it covers its row`() {
    assertEquals(0f, windowAlpha(0f))
    assertEquals(0.5f, windowAlpha(0.075f), 0.001f)
    assertEquals(1f, windowAlpha(0.15f))
    assertEquals(1f, windowAlpha(1.04f), "a spring going past the end")
    assertEquals(0f, windowAlpha(-0.02f), "or short of the start")
    assertFalse(covers(0.149f))
    assertTrue(covers(0.15f))
}

@Test
fun `a screen with no row never hides one`() {
    assertNull(hiddenRow(rows = listOf(null), covering = setOf(7L), keys = listOf(7L)))
    assertEquals(BlockKey.Entry("a"), hiddenRow(listOf(null, BlockKey.Entry("a")), setOf(7L, 8L), listOf(7L, 8L)))
    assertNull(hiddenRow(listOf(BlockKey.Entry("a")), covering = emptySet(), keys = listOf(7L)))
}
```

- [ ] **Step 2: Run and see them fail** (`--tests '*HandoverTest*'`).

- [ ] **Step 3: Implement `Handover.kt`.**

- [ ] **Step 4: Use it in `OverlayHost`**

`OverlayHost` keeps `val covering = remember { mutableStateSetOf<Long>() }` and computes `stage.hidden = hiddenRow(shown.map(::block), covering, shown.map { it.key })` in its `SideEffect`. `GrowingLayer(..., onCovering: (Boolean) -> Unit)` reports `snapshotFlow { covers(grown.value) }.distinctUntilChanged()` from a `LaunchedEffect(Unit)`; the host adds or removes `open.key`. Remove the key in `onGone` too. In the `graphicsLayer` with a `from` rect, set `alpha = windowAlpha(grown.value)`. With reduced motion, `grown` snaps, so `covers` flips at once. A screen with no `from` keeps today's plain fade.

- [ ] **Step 5: Look at it.** Install Preview, record opening and closing "Train to Yokohama" from Home's Latest (the journey in "How it's checked" below) and step through the frames: the row's icon is never missing, on either opening or closing.

- [ ] **Step 6: Run all tests, commit**

```bash
git add shared/src
git commit -m "fix(overlay): a screen fades into its row instead of landing on an empty tile"
```

### Task 8: The chip ink stretches

**Files:**
- Create: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/components/ChipInk.kt`
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/components/Controls.kt` (`ChipRow`)
- Create test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/components/ChipInkTest.kt`

**Interfaces:**
- Produces: `data class Span(val left: Float, val right: Float)`; `fun inkAt(from: Span, to: Span, t: Float): Span`; `const val INK_MILLIS = 480`.

`inkAt` is the mockup's timeline. Keyframe at `t = 0.42`: the leading edge (the one on the side it moves toward) is 82 % of the way, the trailing edge 18 %. From 0 to 0.42 both edges ease with `CubicBezierEasing(.4f, 0f, .6f, 1f)`; from 0.42 to 1 with `CubicBezierEasing(.3f, 1.2f, .4f, 1f)` (a small overshoot). `t` is clamped to 0..1.

- [ ] **Step 1: Write the failing tests**

```kotlin
private val a = Span(0f, 80f)
private val far = Span(300f, 360f)

@Test
fun `the ink starts and ends on its chips`() {
    assertEquals(a, inkAt(a, far, 0f))
    assertEquals(far, inkAt(a, far, 1f))
}

@Test
fun `the front edge leads and the back follows`() {
    val right = inkAt(a, far, 0.42f)
    assertEquals(80f + 0.82f * 280f, right.right, 0.5f)
    assertEquals(0.18f * 300f, right.left, 0.5f)
    val left = inkAt(far, a, 0.42f)
    assertEquals(300f - 0.82f * 300f, left.left, 0.5f)
    assertEquals(360f - 0.18f * 280f, left.right, 0.5f)
}

@Test
fun `halfway it reaches over both chips`() {
    val mid = inkAt(a, far, 0.42f)
    assertTrue(mid.right - mid.left > far.right - far.left)
}

@Test
fun `a move that starts from a stretched ink begins exactly there`() {
    val stretched = inkAt(a, far, 0.3f)
    assertEquals(stretched, inkAt(stretched, Span(100f, 180f), 0f))
}
```

- [ ] **Step 2: Run and see them fail** (`--tests '*ChipInkTest*'`).

- [ ] **Step 3: Implement `inkAt`.**

- [ ] **Step 4: Rewrite `ChipRow`'s fill**

- Each chip records its span with `Modifier.onPlaced { spans[value] = Span(x, x + width) }` (position in the `Row`, px) into a `mutableStateMapOf<T, Span>()`. This replaces today's `pick` state; the bring-into-view effect reads `spans[selected]` and uses `scrollTo` instead of `animateScrollTo` when `ZennyTheme.reducedMotion`.
- One `Animatable(1f)` for progress, plus `from` / `to` spans and the span drawn last, held in a remembered plain class (not Compose state: they are only read while drawing).
- When `selected`'s span changes: jump (`snapTo(1f)`, `from = to = target`) if nothing has been drawn yet, `ZennyTheme.reducedMotion` is true, or `options` changed since the last pick; otherwise `from = drawn span`, `to = target`, `snapTo(0f)`, then `animateTo(1f, tween(INK_MILLIS, easing = LinearEasing))`. `selected == null` draws nothing.
- The `Row` (after `padding(edge)`) gets `drawBehind { inkAt(from, to, progress.value)`, store it as the drawn span, then `drawRoundRect(colors.ink, Offset(left, 0f), Size(right - left, size.height), CornerRadius(12.dp.toPx())) }`. Remove the per-chip `back` colour and its `drawBehind`. Keep the per-chip text colour (`front`, 200 ms).

- [ ] **Step 5: Run all tests.**

- [ ] **Step 6: Look at it.** On Preview, in the add sheet: pick categories near and far, tap again mid-move, pick one scrolled out of view, switch Purchase ↔ Income (the ink jumps), turn Animations off (it jumps). Then the same in Activity's filter row and the payment-type picker (Settings → Payment methods → a method).

- [ ] **Step 7: Commit**

```bash
git add shared/src
git commit -m "feat(chips): the ink stretches over to the new pick"
```

### Task 9: The add sheet slides the whole way

`InkMotion.SheetIn` is `CubicBezierEasing(.2f, 1f, .3f, 1f)` over 520 ms: 60 % of the way at 15 % of the time. The sheet's content is composed in that first frame, so the first frame shown is already far up, and the rest creeps.

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/theme/Motion.kt` (`SheetIn`)
- Modify: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/main/OverlayHost.kt` (`SheetLayer`)
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/theme/MotionTest.kt`

**Interfaces:**
- Produces: `InkMotion.SheetIn = CubicBezierEasing(.4f, .8f, .2f, 1f)`, used over 460 ms.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun `the sheet comes up gradually and is nearly there by halfway`() {
    assertTrue(InkMotion.SheetIn.transform(0.15f) in 0.25f..0.40f)
    assertTrue(InkMotion.SheetIn.transform(0.5f) >= 0.9f)
}
```

- [ ] **Step 2: Run and see it fail** (today 0.60 at 0.15).

- [ ] **Step 3: Implement.** New curve and 460 ms. In `SheetLayer`'s opening branch, wait two frames before `animateTo` (`repeat(2) { withFrameNanos { } }`, as `ScanScreen` does) so the sheet's own first composition isn't counted as animation time. Closing doesn't wait. Reduced motion still snaps without waiting.

- [ ] **Step 4: Run all tests, look at it on Preview** (the sheet rises steadily, no jump in its first frames), **commit**

```bash
git add shared/src
git commit -m "fix(sheet): the add sheet rises the whole way instead of jumping"
```

### Task 10: Check the whole thing

- [ ] **Step 1:** `./gradlew :shared:testAndroidHostTest :shared:compileTestKotlinIosSimulatorArm64 :androidApp:assembleDebug`. All green.
- [ ] **Step 2:** On Preview, record the journey below and step through the frames for each of the five defects, comparing with the recording from 2026-12-09: no empty tile, no cut label, colour turned before landing, no blank moment, the sheet rising steadily.
- [ ] **Step 3:** By eye, in light and dark, English and Japanese: everything with Animations off; everything with `adb shell settings put global animator_duration_scale 0` and the switch on (then set it back to `1`).
- [ ] **Step 4:** If Settings or the add sheet changed shape, regenerate the Baseline Profile (`./gradlew :androidApp:generateReleaseBaselineProfile`, English emulator) and commit `androidApp/src/release/generated/`.

## How it's checked (the recording journey)

`adb shell screenrecord --bit-rate 20000000 --time-limit 40 /sdcard/z.mp4` while: signing in; Home → Activity → Stats → Home; opening "Train to Yokohama" from Latest and pressing Back; tapping the Groceries block and pressing Back; opening the add sheet, picking Coffee and Suica, closing it. Pull the file and step through it at 30 fps (on a Mac without ffmpeg, an `AVAssetImageGenerator` script writing a contact sheet of frames works).

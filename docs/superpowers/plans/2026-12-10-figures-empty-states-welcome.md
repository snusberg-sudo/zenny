# Figures: empty states and a welcome page — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Port the Hairline figure engine and its six figures to Kotlin, show them in Zenny's empty places, and add a four-page welcome before the first sign-in.

**Architecture:** `ui/figure/` holds a pure-Kotlin port of `kernel.js` (geometry, springs, tweens) and one `FigureModel` per figure that outputs back-to-front shapes; a `HairlineFigure` composable steps and draws a model on frames only. Correctness of the port is pinned by fixtures generated from the JS with node. The stage carries a figure as a new kind of label, so it comes and goes like words. A `welcomed` flag in `SettingsRepository` gates `WelcomePages` in `AppFrame`.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (`commonMain`), kotlin.test, node (fixture generation only).

**Spec:** `docs/superpowers/specs/2026-12-10-figures-empty-states-welcome-design.md` (and `CLAUDE.md`, which still holds).

## Global Constraints

- Everything in `shared/src/commonMain` / `commonTest`; nothing in `androidApp` or `iosApp`.
- Colours only from `ZennyTheme.graphite`; no raw hex in UI code; no colour, no pure black.
- Figures read moving numbers while drawing, never while composing; a figure never makes the stage recompose per frame.
- Reduced motion and the Animations switch (`ZennyTheme.reducedMotion`): springs and tweens land at once; nothing moves on its own.
- Every new string in both `values/strings.xml` and `values-ja/strings.xml`; copy that can wrap goes through `.withJapaneseLineBreaks()`.
- Figures are decorative: no semantics, no `contentDescription`.
- Test names legal on Kotlin/Native (no `,` `(` `)` `.` `:` in backtick names); check with `./gradlew :shared:compileTestKotlinIosSimulatorArm64`.
- The JS (`hairline/*.js`, `.agents/skills/hairline-create/kernel.js`) is the source; never edit it. Port literally, including its rounding/quantising (e.g. pegs' `Math.round(h * 40) / 40`), so fixtures match.
- MIT: the ported engine file starts with the hairline copyright and permission notice.
- Viewbox is 400 × 320; each figure's slider value is fixed at the middle of its `range`; the touch "leave" pause is 1400 ms.

## Review Focus

1. A finger lifts and touches again within 1400 ms: the figure must not relax in between (Task 3 test `touching again within the pause keeps the answer`).
2. A pointer outside the figure (dragging off its edge) behaves like rest, not a crash or a stuck answer (Task 2 test `a point off the board is rest`).
3. Signing out after the app was Ready, or killing the app halfway through the welcome: the welcome shows again only in the second case (Task 11 tests).
4. Reduced motion: figures sit at rest and the welcome's swipe moves no figure (Task 1 spring/tween tests, Task 12 `reduced motion drives nothing`).
5. Switching tabs or clearing a search on an empty month: the figure leaves and arrives in place with the words, by id, never travels (Task 9 test `a figure label swaps in place like words`).

---

## File Structure

```
hairline/fixtures.mjs                                  node: runs kernel + figures on a fake DOM, writes FigureFixtures.kt
hairline/LICENSE                                       the engine's MIT licence
shared/src/commonMain/kotlin/com/faceentry/zenny/ui/figure/
  Iso.kt            geometry port (Pt, Sample, Outline, Cam, rrect … ghost)  — MIT header here
  FigureMotion.kt   Spring, Tween, bezier, EASE_LIFT
  FigureModel.kt    FigureShape, FigureModel, FigureKind, FigureRunner
  PegsFigure.kt  FeedFigure.kt  LoupeFigure.kt  ScannerFigure.kt  BlocksFigure.kt  GatesFigure.kt
  HairlineFigure.kt the composable, FigureDrive, FigurePalette
shared/src/commonMain/kotlin/com/faceentry/zenny/ui/welcome/
  WelcomePages.kt   the pager UI
  WelcomePointer.kt entry(), welcomePointer()
shared/src/commonTest/kotlin/com/faceentry/zenny/ui/figure/
  FigureFixtures.kt (generated)  FixtureShapes.kt (parser + compare)  IsoTest.kt  FigureMotionTest.kt
  FigureRunnerTest.kt  FiguresTest.kt
shared/src/commonTest/kotlin/com/faceentry/zenny/ui/welcome/WelcomePointerTest.kt
Modified: ui/stage/BlockModel.kt, ui/stage/StageDrawing.kt, ui/stage/BlockStage.kt, ui/main/SceneKit.kt,
  ui/main/MonthLedger.kt, ui/main/HomeScene.kt, ui/main/ActivityScene.kt, ui/main/StatsScene.kt,
  ui/recurring/RecurringScreen.kt, ui/scan/ScanScreen.kt, data/repository/SettingsRepository.kt,
  ui/main/AppPhase.kt (AppViewModel), ui/main/AppFrame.kt, both strings.xml, BaselineProfileGenerator.kt, CLAUDE.md
```

Test command used below (JVM): `./gradlew :shared:testAndroidHostTest --tests "<pattern>"`.

---

### Task 1: Fixture generator and the engine port

**Files:**
- Create: `hairline/fixtures.mjs`, `hairline/LICENSE`
- Create: `shared/src/commonMain/kotlin/com/faceentry/zenny/ui/figure/Iso.kt`, `FigureMotion.kt`
- Create (generated): `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/figure/FigureFixtures.kt`
- Test: `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/figure/FixtureShapes.kt`, `IsoTest.kt`, `FigureMotionTest.kt`

**Interfaces:**
- Produces (`Iso.kt`, package `com.faceentry.zenny.ui.figure`, all `Double`):
  - `data class Pt(val x: Double, val y: Double)`; `data class Sample(val u: Double, val v: Double, val nu: Double, val nv: Double)`
  - `data class Polyline(val points: List<Pt>, val closed: Boolean)`; `typealias Outline = List<Polyline>`
  - `class Cam(azDeg: Double, val k: Double, val s: Double) { val az: Double; var ox: Double; var oy: Double }`
  - `fun interface Projector { operator fun invoke(x: Double, y: Double, z: Double): Pt }`
  - `fun Cam.fit(points: List<DoubleArray>, cx: Double, cy: Double)`, `fun Cam.proj(): Projector`, `fun Cam.unproj(sx: Double, sy: Double, z: Double): Pt` (world x, y), `fun Cam.facing(): (Sample) -> Boolean`
  - `fun rrect(u0: Double, v0: Double, u1: Double, v1: Double, r: Double, n: Int = 4): List<Sample>`, `fun circ(r: Double, n: Int = 96): List<Sample>`, `fun rings(x0: Double, y0: Double, x1: Double, y1: Double, r: Double, b: Double): Pair<List<Sample>, List<Sample>>`
  - `fun hull(points: List<Pt>): List<Pt>`, `fun ringAt(p: Projector, ring: List<Sample>, z: Double): List<Pt>`, `fun run(ring: List<Sample>, keep: (Sample) -> Boolean): List<Sample>`
  - `data class Prism(val sil: Outline, val crease: Outline)`; `fun prism(p: Projector, front: (Sample) -> Boolean, ring: List<Sample>, inner: List<Sample>?, z0: Double, z1: Double): Prism`
  - `fun extremes(p: Projector, ring: List<Sample>): Triple<Sample, Sample, Sample>`, `fun fillet(points: List<Pt>, radii: List<Double>, n: Int = 4): List<Pt>`
  - `data class GhostPath(val outline: Outline, val y0: Double, val y1: Double)`; `fun ghost(p: Projector, front: (Sample) -> Boolean, ring: List<Sample>, z0: Double, depth: Double): GhostPath`
  - `fun poly(points: List<Pt>): Outline`, `fun open(points: List<Pt>): Outline` (empty below 2 points), `fun seg(a: Pt, b: Pt): Outline`, `fun clamp(v: Double, a: Double, b: Double)`, `fun lerp(a: Double, b: Double, t: Double)`, `fun rad(deg: Double)`
- Produces (`FigureMotion.kt`):
  - `class Spring(x: Double, val k: Double = 100.0, val c: Double = 18.0, val m: Double = 1.0, val eps: Double = 0.01) { var x; var v; var t }` and `fun Spring.step(dt: Double, reduced: Boolean): Boolean`
  - `fun bezier(x1: Double, y1: Double, x2: Double, y2: Double): (Double) -> Double`; `val EASE_LIFT: (Double) -> Double` = `bezier(0.32, 0.72, 0.0, 1.0)`
  - `class Tween(v: Double, val dur: Double = 700.0) { var from; var to; var t0 = -1e9 }` with `fun Tween.value(now: Double, reduced: Boolean): Double`, `fun Tween.set(to: Double, now: Double, delay: Double)`, `fun Tween.done(now: Double, reduced: Boolean): Boolean`
- Produces (test side): `internal object FigureFixtures` (generated) with `val kernel: Map<String, String>` and `val poses: Map<String, String>` keyed `"<figure>:<pose>"`; `FixtureShapes.kt` with `fun parseFixture(text: String): List<FixtureShape>` and `fun assertShapesMatch(expected: List<FixtureShape>, actual: List<FigureShape>, tolerance: Double = 0.011)` (the latter compiles once Task 2 adds `FigureShape`; write it in Task 2 if you prefer).

- [ ] **Step 1: Fetch the licence.** Run `gh api repos/lucasmarkes/hairline/contents/LICENSE --jq .content | base64 -d > hairline/LICENSE`. Expected: an MIT text naming its copyright holder.

- [ ] **Step 2: Write `hairline/fixtures.mjs`.** Node ESM, no dependencies. It:
  - loads `.agents/skills/hairline-create/kernel.js` with `new Function` after installing a fake `document` (`createElementNS` returning nodes with `setAttribute`, `getAttribute`, `appendChild`, `replaceChildren`, `classList.add/remove/toggle/contains`, `textContent`), a fake `performance.now()` returning a controllable `now`, and a no-op `window.setTimeout`;
  - builds `HL2 = { ...HL, register: (stage, tick) => { ticks.push(tick); return { wake() {}, unregister() {} } }, pointer: (stage, on) => { handlers = on; return () => {} } }` (kernel exports are getters, so spread into a new object), then evaluates each `hairline/<name>.js` with `new Function("HL", "hairline", src)(HL2, def => figure = def)`;
  - mounts with `figure.mount({ stage, svg, read }, figure.range[1])`;
  - **the protocol** (Kotlin tests repeat it exactly): `now = 10000`; settle = 180 frames, each `now += 1000 / 60` then every tick `(1 / 60, now)`; capture pose `rest` after one settle; for `i` in `0, 1`: `handlers.move(tour[i])` (at the current `now`), settle, capture pose `at<i>`; then `handlers.leave()`, settle, capture pose `left`. Pegs also captures `off` after `handlers.move([5, 5])` from rest, then settle;
  - a capture walks the svg tree depth-first and emits one line per `path`/`polygon`/`circle`/`ellipse`/`line`, skipping `defs`/`mask`/`linearGradient`/`stop`/`rect`: `path|<class>|<d>`, `circle|<class>|<cx> <cy> <r>`, `ellipse|<class>|<cx> <cy> <rx> <ry>`; a path inside a `g.ghost` is `ghost|ghost|<d>|<y1 of its gradient>|<y2 of its gradient>` (resolve the group's `mask="url(#id)"` → `#idg` gradient);
  - kernel cases, one line each, into `kernel`: `ease:<t>` for t in 0.1, 0.25, 0.5, 0.75, 0.9; `proj` = `P(10, 20, 5)` after `fit(Cam(45, 0.5, 1.66), [[0,0,-6],[124,110,-6],[124,0,0],[0,110,0],[0,0,38],[118,110,30]], 200, 166)`; `unproj` = `unproj(C, 210, 150, 8)` on that camera; `prism` = the `sil` and `crease` of `prism(P, facing(C), ...rings(0, 0, 124, 110, 9, 2), -6, 0)`; `fillet` = `fillet([[0,0],[40,0],[40,30],[0,30]], [4,4,4,4])` as `open` path; `spring` = `x` of `spring(0)` with `.t = 10` after 30 `stepS(sp, 1/60)`;
  - writes `shared/src/commonTest/kotlin/com/faceentry/zenny/ui/figure/FigureFixtures.kt`: a `// Generated by hairline/fixtures.mjs — do not edit.` header and `internal object FigureFixtures` with one raw-string `val` per pose (each under 60 000 chars) collected into `poses`, and `kernel`.

- [ ] **Step 3: Run it.** `node hairline/fixtures.mjs`. Expected: the file is written with poses `pegs:rest`, `pegs:at0`, `pegs:at1`, `pegs:left`, `pegs:off` and the same four for the other five figures; running it twice gives an identical file (`git diff --stat` empty on the second run).

- [ ] **Step 4: Write the failing tests** in `IsoTest.kt` and `FigureMotionTest.kt`, reading `FigureFixtures.kernel`:
  - `ease lift matches the kernel` — `EASE_LIFT(t)` equals `ease:<t>` within 1e-6 for each t.
  - `projection and fit match the kernel` / `unproj matches the kernel` / `prism matches the kernel` / `fillet matches the kernel` — within 0.011 (the JS rounds path numbers to 2 decimals).
  - `unproj undoes proj` — for `(10.0, 20.0, 5.0)`, `unproj(proj(...), z = 5)` returns `(10, 20)` within 1e-9.
  - `spring matches the kernel after 30 steps`; `a spring lands at once with reduced motion` — `step(dt, reduced = true)` returns false and `x == t`.
  - `a tween lands at once with reduced motion` — after `set(5.0, now = 0.0, delay = 0.0)`, `value(1.0, true) == 5.0` and `done(1.0, true)`.
  - `a tween set to its own target again does nothing` — `t0` unchanged.
  - `parseFixture` round-trips one line of each kind (in `FixtureShapes.kt`'s own small test).

- [ ] **Step 5: Run to see them fail.** `./gradlew :shared:testAndroidHostTest --tests "com.faceentry.zenny.ui.figure.*"`. Expected: compilation failure (types missing).

- [ ] **Step 6: Implement `Iso.kt` and `FigureMotion.kt`** as literal ports of `kernel.js` lines 154–354 (`iso.ts` and `motion.ts`). `Iso.kt` starts with the hairline copyright and MIT permission notice from `hairline/LICENSE` and one line saying it is a port of `@lucasmarkes/hairline`'s core. `Spring.step` substeps at `ceil(dt * 240)` like `stepS`. No Compose imports in either file.

- [ ] **Step 7: Run the tests.** Same command. Expected: PASS.

- [ ] **Step 8: Commit.** `git add hairline/fixtures.mjs hairline/LICENSE shared/src/commonMain/kotlin/com/faceentry/zenny/ui/figure shared/src/commonTest/kotlin/com/faceentry/zenny/ui/figure && git commit -m "feat(figure): port the hairline engine to Kotlin, checked against the JS"`

---

### Task 2: The figure model and pegs

**Files:**
- Create: `ui/figure/FigureModel.kt`, `ui/figure/PegsFigure.kt`
- Test: `commonTest/.../ui/figure/FiguresTest.kt` (and `assertShapesMatch` in `FixtureShapes.kt` if not done in Task 1)

**Interfaces:**
- Consumes: everything in Task 1.
- Produces (`FigureModel.kt`):
  - `sealed interface FigureShape { val cls: String }` with `data class Lines(val outline: Outline, override val cls: String)`, `data class Dot(val center: Pt, val r: Double, override val cls: String)`, `data class FlatDot(val center: Pt, val rx: Double, val ry: Double, override val cls: String)`, `data class Reflection(val outline: Outline, val y0: Double, val y1: Double) : FigureShape { override val cls = "ghost" }`. `cls` is the JS class string exactly as the element would carry it (e.g. `"sil hi"`, `"nf lo"`, `"dot off"`).
  - `abstract class FigureModel { var reduced: Boolean; abstract fun move(at: Pt, now: Double); open fun down(at: Pt, now: Double) = move(at, now); abstract fun leave(now: Double); abstract fun tick(dt: Double, now: Double): Boolean; abstract fun shapes(): List<FigureShape> }` — `shapes()` in svg document order, which is paint order. Protected helpers `tval/tdone/stepS` that pass `reduced`.
  - `enum class FigureKind(val tour: List<Pt>) { Blocks, Feed, Gates, Loupe, Pegs, Scanner; fun create(): FigureModel }` — tours copied from each JS file's `tour` (without the trailing `null`). Until Tasks 4–8 land, `create()` throws `NotImplementedError` for the others.
- `PegsFigure(value: Double = 16.0) : FigureModel` — literal port of `hairline/pegs.js` (`read` text dropped).

- [ ] **Step 1: Write the failing tests** in `FiguresTest.kt`, with a helper `fun pose(kind: FigureKind, name: String): List<FigureShape>` that repeats the fixture protocol from Task 1 Step 2 in Kotlin (`now = 10000.0`, settle = 180 × `now += 1000.0 / 60; tick(1.0 / 60, now)`, `move(kind.tour[i], now)`, `leave(now)`):
  - `pegs matches the JS at rest`, `pegs matches the JS at its first stop`, `pegs matches the JS at its second stop`, `pegs matches the JS after the pointer leaves` — `assertShapesMatch(parseFixture(FigureFixtures.poses["pegs:<pose>"]!!), pose(FigureKind.Pegs, "<pose>"))`.
  - `a point off the board is rest` — the `off` pose matches `pegs:off`, and its shapes equal the `rest` pose's within 0.011.
  - `pegs stops asking for frames once settled` — after a settle, `tick` returns false.
  - `assertShapesMatch` compares count, order, class string, kind, and every number (path points flattened per subpath, closed flag) within the tolerance, with a message naming the index and class on failure.

- [ ] **Step 2: Run to see them fail.** `./gradlew :shared:testAndroidHostTest --tests "com.faceentry.zenny.ui.figure.FiguresTest"`. Expected: compilation failure.

- [ ] **Step 3: Implement `FigureModel.kt` and `PegsFigure.kt`.** Element creation order in `mount` becomes the order of `shapes()`; DOM mutation (`setAttribute("d")`, `classList.toggle`) becomes mutable fields read by `shapes()`. `put(solid)` is two shapes: `Lines(sil, "sil" + extra classes)` then `Lines(crease, "nf lo")`. `reflect` is a `Reflection`. Empty `crease` stays as a `Lines` with an empty outline so order and counts match.

- [ ] **Step 4: Run the tests.** Same command. Expected: PASS.

- [ ] **Step 5: Commit.** `git commit -am "feat(figure): the figure model, and pegs ported from the JS"` (add new files first).

---

### Task 3: Drawing a figure, and pegs in Recurring's empty state

**Files:**
- Create: `ui/figure/HairlineFigure.kt`
- Modify: `ui/figure/FigureModel.kt` (add `FigureRunner`), `ui/recurring/RecurringScreen.kt:93-115`
- Test: `commonTest/.../ui/figure/FigureRunnerTest.kt`

**Interfaces:**
- Consumes: `FigureModel`, `FigureKind`, `FigureShape` (Task 2).
- Produces:
  - `class FigureRunner(val model: FigureModel, val leaveDelay: Double = 1400.0) { fun down(at: Pt, now: Double); fun move(at: Pt, now: Double); fun up(now: Double); fun step(dt: Double, now: Double): Boolean }` — `up` schedules `model.leave` at `now + leaveDelay`; `down`/`move` cancel a scheduled leave; `step` fires a due leave then calls `model.tick`, and returns true while the model moves or a leave is pending.
  - `sealed interface FigureDrive { data object Touch : FigureDrive; class Unseen(val point: () -> Pt?) : FigureDrive }` — `Unseen` is read every frame; a change from a point to `null` calls `up`, any point calls `move`.
  - `@Composable fun HairlineFigure(kind: FigureKind, modifier: Modifier = Modifier, drive: FigureDrive = FigureDrive.Touch)` — aspect 400:320 (`Modifier.aspectRatio(1.25f)`), scale = width / 400.
  - `@Immutable data class FigurePalette(val plate: Color, val hi: Color, val edge: Color, val mid: Color, val lo: Color)` and `fun GraphiteColors.figurePalette() = FigurePalette(plate = paper, hi = ink, edge = rest, mid = lerp(rest, line, 0.5f), lo = line)` (the builder tunes this on a phone; it must stay derived from graphite tokens).

- [ ] **Step 1: Write the failing tests** in `FigureRunnerTest.kt` (pegs as the model):
  - `lifting schedules a leave after 1400 ms` — after `move(tour[1], 0.0)`, settle, `up(t)`: at `t + 1399` the shapes still equal the answered pose; after stepping past `t + 1400` and settling, they equal the rest pose.
  - `touching again within the pause keeps the answer` — `up(t)`, then `move(tour[1], t + 700)`, step to `t + 3000`: still the answered pose.
  - `step keeps asking for frames while a leave is pending` — returns true at `t + 1000` even though the model has settled.

- [ ] **Step 2: Run to see them fail.** `./gradlew :shared:testAndroidHostTest --tests "com.faceentry.zenny.ui.figure.FigureRunnerTest"`. Expected: compilation failure.

- [ ] **Step 3: Implement `FigureRunner`.** Run the tests. Expected: PASS.

- [ ] **Step 4: Implement `HairlineFigure`.** `remember(kind) { FigureRunner(kind.create()) }`; set `model.reduced = ZennyTheme.reducedMotion`; a frame counter `mutableIntStateOf` bumped from a `LaunchedEffect` loop of `withFrameNanos` that calls `runner.step(dt, nowMs)` (dt clamped to 0.05 s like the kernel's `frame()`), running while `step` returns true and restarting on a touch or an `Unseen` change; drawing in `Modifier.drawBehind` that reads the counter. Per shape, by class: fill `plate` unless `nf`; stroke `mid` by default, `edge` for `sil`, `hi` for `hi`, `lo` for `lo` (later class wins in the CSS order sil → hi → lo), none for `fo`; `dash` = `PathEffect.dashPathEffect(floatArrayOf(1.dp, 3.dp))`; stroke width 0.9 dp, unscaled, round caps and joins; `dot` fills `hi`, `dot m` `edge`, `dot off` `lo`, no stroke; `Reflection` strokes `mid` through a vertical gradient from alpha 0.7 at `y0` to 0 at `y1`. Class changes snap (the browser's 260 ms colour fade is not ported). Touch: `pointerInput` reading down/move/up in viewBox units **without consuming**, so a list around it still scrolls. No semantics.

- [ ] **Step 5: Put pegs in Recurring's empty state.** In `RecurringScreen`'s `EditPage` content, first: when `state.isEmpty && !state.loading && state.error == null`, `HairlineFigure(FigureKind.Pegs, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).width(200.dp))`. The `bills_empty` hint stays.

- [ ] **Step 6: Check it on a phone.** `./gradlew :androidApp:installPreview`, sign in (any password but `wrongpass`), Settings → Bills, delete every bill (sample data comes back on the next launch). Expected: the pegboard sits above the hint, a finger dragged over it lifts a rail and slides the pin, it relaxes 1.4 s after lifting, and it reads like `hairline/hairline-pegs-look.png` in light and in dark (system dark mode). Tune `figurePalette()` and the stroke width here if it does not; then run `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64` (compiles for iOS). Report what you saw.

- [ ] **Step 7: Commit.** `git commit -m "feat(figure): draw figures in Compose; pegs in the empty bills page"`

---

### Tasks 4–8: The other five figures

One task per figure, each the same shape as Task 2. Each task: create `ui/figure/<Name>Figure.kt` as a literal port of `hairline/<name>.js` with `value` defaulting to the middle of its `range`, wire it into `FigureKind.create()`, and add four tests to `FiguresTest.kt` — `<name> matches the JS at rest`, `… at its first stop`, `… at its second stop`, `… after the pointer leaves` — against `FigureFixtures.poses["<name>:rest|at0|at1|left"]`. Run `./gradlew :shared:testAndroidHostTest --tests "com.faceentry.zenny.ui.figure.FiguresTest"` (FAIL first, then PASS), and commit `feat(figure): <name> ported from the JS`.

| Task | Figure | Default value | Notes from the JS |
|---|---|---|---|
| 4 | Feed (`feed.js`) | 42 | springs `spLen`, `spArch`, `spBtn`; the paper curve is a function of two springs |
| 5 | Loupe (`loupe.js`) | 36 | springs `spX/spY/spZ`; the scan ring and drop are `dash` |
| 6 | Scanner (`scanner.js`) | 20 | one spring per row plus `spY`; rows rise near the bar |
| 7 | Blocks (`blocks.js`) | 18 | tweens with a stagger by distance; `flatDot` → `FlatDot(rx = r·S, ry = r·S·k)` |
| 8 | Gates (`gates.js`) | 14 | tweens; troughs split into `far`/`near` paths painted before/after the gates |

After Task 8, `FigureKind.create()` no longer throws for any kind; add `every figure settles` to `FiguresTest` (for each kind, after `move(tour[0])` and 600 frames, `tick` returns false).

---

### Task 9: Figures on the tabs

**Files:**
- Modify: `ui/stage/BlockModel.kt:62-80`, `ui/stage/StageDrawing.kt` (`drawLabels`), `ui/stage/BlockStage.kt:119-193`, `ui/main/SceneKit.kt`, `ui/main/MonthLedger.kt:40-104`, `ui/main/HomeScene.kt`, `ui/main/ActivityScene.kt:136-145`, `ui/main/StatsScene.kt:39-42`
- Test: `commonTest/.../ui/main/ScenesTest.kt`, `commonTest/.../ui/main/MonthLedgerTest.kt`, `commonTest/.../ui/stage/StageEngineTest.kt`

**Interfaces:**
- Consumes: `FigureKind`, `HairlineFigure` (Tasks 2–8).
- Produces:
  - `LabelStyle.Figure`; `LabelSpec.figure: FigureKind? = null` (set only with that style).
  - `internal const val FIGURE_W = 200f`, `internal const val FIGURE_H = 160f`; `fun SceneKit.figure(kind: FigureKind, y: Float): Float` — adds `LabelSpec("figure:${kind.name}", (width - FIGURE_W) / 2, y, FIGURE_W, style = LabelStyle.Figure, figure = kind)` and returns `FIGURE_H`.
  - `MonthLedger.isEmpty: Boolean` — a new last constructor parameter, set in `monthLedger` to `inMonth.isEmpty() && upcoming.isEmpty()`.

- [ ] **Step 1: Write the failing tests.**
  - `MonthLedgerTest`: `a month with only salary is not empty`, `a month with only an unpaid bill is not empty` (current month, one rule due later this month), `a month with nothing is empty`.
  - `ScenesTest`: extend `an empty month lays out without blocks` so each of home, activity and every stats mode has a label with `figure == FigureKind.Feed` above the `Nothing in December` label (`figure.y + FIGURE_H <= nothing.y`), and home still has only the `set:home` block. New: `a month with only salary has the line and no figure` (home, stats Category); `a narrowed empty activity shows the loupe` (`activityScene(emptyList(), emptyList(), Today, words, width, narrowed = true)` → `FigureKind.Loupe`, and `No match`); `home with every section hidden still shows the figure on an empty month`.
  - `StageEngineTest`: `a figure label swaps in place like words` — show a layout with the feed figure label, then one with the loupe figure label at the same y in the same scene: the feed one is in `departing`, the loupe one in `arriving`, neither gets a block or a move.

- [ ] **Step 2: Run to see them fail.** `./gradlew :shared:testAndroidHostTest --tests "com.faceentry.zenny.ui.main.*" --tests "com.faceentry.zenny.ui.stage.*"`. Expected: compilation failure.

- [ ] **Step 3: Implement the model and scenes.**
  - `homeScene`: when `ledger.isEmpty`, before the sections loop, `y = 8f`, `y += kit.figure(FigureKind.Feed, y) + 8f`, the `nothing` label at `y`, `y += HEADING`, and skip every section; the edit-home row follows as now.
  - `activityScene`: in the `days.isEmpty() && upcoming.isEmpty()` branch, the figure (`Loupe` if `narrowed`, else `Feed`) at 20 and the label under it; `y` ends below the label.
  - `statsScene.nothing(ledger)`: the figure first only when `ledger.isEmpty`; the returned height grows to match.

- [ ] **Step 4: Implement the drawing.** `drawLabels` skips `LabelStyle.Figure`. In `BlockStage`, inside the content box after the two `FadingWords`, a `StageFigures` composable composes a `HairlineFigure(kind, Modifier.absoluteOffset(x.dp, (y + shift).dp).width(w.dp))` for each `Figure` label in `engine.staying` (shift 0, alpha 1), `engine.arriving` and `engine.departing` (that group's `shift`, and a `graphicsLayer` with its `alpha(clock)` / `blur(clock)` exactly as `FadingWords` does), keyed by `group + id`. It recomposes only on `generation`, never per frame. Touches on the figure are not consumed, so the stage still scrolls and taps on blocks still work.

- [ ] **Step 5: Run the tests.** Same command. Expected: PASS. Then `./gradlew :shared:compileTestKotlinIosSimulatorArm64`. Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Check on a phone.** `installPreview`; Activity → search `zzzz` (loupe), clear it on a month with nothing (feed; find one by stepping back months), switch tabs with the empty month showing. Expected: figures fade in place with the words, nothing jumps, the list still scrolls when the drag starts on a figure.

- [ ] **Step 7: Commit.** `git commit -m "feat(stage): an empty month shows the feed figure, an empty search the loupe"`

---

### Task 10: Scanner on Scan's sorry page

**Files:** Modify `ui/scan/ScanScreen.kt:216-231` (`Sorry`).

- [ ] **Step 1: Implement.** In `Sorry`'s centred `Box`, put a `Column(horizontalAlignment = CenterHorizontally)` holding `HairlineFigure(FigureKind.Scanner, Modifier.width(200.dp))`, 16 dp, then the existing text. Both `NothingRead` and `Unavailable` show it.
- [ ] **Step 2: Verify.** `./gradlew :shared:testAndroidHostTest` (whole suite) passes; on a phone, scan a blank page with the Add sheet's scan: the scanner figure sits above "Couldn't read this receipt".
- [ ] **Step 3: Commit.** `git commit -am "feat(scan): the scanner figure when a receipt can't be read"`

---

### Task 11: The welcome flag

**Files:**
- Modify: `data/repository/SettingsRepository.kt`, `ui/main/AppPhase.kt` (`AppViewModel`), `ui/main/AppFrame.kt:96-102` (constructor call)
- Test: `commonTest/.../data/repository/SettingsRepositoryTest.kt`, `commonTest/.../ui/main/AppPhaseTest.kt`

**Interfaces:**
- Produces:
  - `SettingsRepository.welcomed: StateFlow<Boolean>`, `fun setWelcomed()`; key `const val KEY_WELCOMED = "welcomed"`, stored as `ON`.
  - `AppViewModel(auth, transactions, categories, payments, recurring, settings: SettingsRepository)`; `val showWelcome: StateFlow<Boolean>` = phase is `AppPhase.SignedOut` and not welcomed; `fun finishWelcome()` calls `settings.setWelcomed()`; reaching `AppPhase.Ready` also calls it.

- [ ] **Step 1: Write the failing tests.**
  - `SettingsRepositoryTest`: `welcomed survives a restart` — `setWelcomed()`, then a new `SettingsRepository` on the same `InMemoryPreferencesStore` has `welcomed.value == true`; `a fresh install is not welcomed`.
  - `AppPhaseTest` (extend `MainDispatcherTest`, `awaitState`): `a first start without a session shows the welcome`; `finishing the welcome hides it and remembers`; `signing out after the app was ready never shows the welcome` (start with a session → Ready → `signOut()` → `SignedOut`, `showWelcome` false); `a start with a session never shows the welcome`; `leaving halfway through the welcome shows it again` (no `finishWelcome`, new view model on the same store → `showWelcome` true).

- [ ] **Step 2: Run to see them fail.** `./gradlew :shared:testAndroidHostTest --tests "*SettingsRepositoryTest" --tests "*AppPhaseTest"`. Expected: compilation failure.

- [ ] **Step 3: Implement**, updating the `AppViewModel` construction in `AppFrame` and in `AppPhaseTest`'s factory to pass `container.settingsRepository` / a repository over the test store. `showWelcome` via `combine(phase, settings.welcomed)` and `stateIn(viewModelScope, SharingStarted.Eagerly, false)`.

- [ ] **Step 4: Run the tests.** Same command. Expected: PASS.

- [ ] **Step 5: Commit.** `git commit -am "feat(welcome): remember whether the welcome was finished"`

---

### Task 12: The welcome pages

**Files:**
- Create: `ui/welcome/WelcomePointer.kt`, `ui/welcome/WelcomePages.kt`
- Modify: `ui/main/AppFrame.kt`, `composeResources/values/strings.xml`, `composeResources/values-ja/strings.xml`
- Test: `commonTest/.../ui/welcome/WelcomePointerTest.kt`

**Interfaces:**
- Consumes: `HairlineFigure`, `FigureDrive.Unseen`, `FigureKind.tour`, `EASE_LIFT`, `Pt`; `AppViewModel.showWelcome`, `finishWelcome()` (Task 11).
- Produces:
  - `internal fun entry(stop: Pt): Pt` — port of the kernel's `entry()` (the point where the line from the centre (200, 160) through `stop` leaves the 400 × 320 box; `(200, 320)` for the centre itself).
  - `internal fun welcomePointer(tour: List<Pt>, arriving: Float, reduced: Boolean): Pt?` — `null` when `reduced`, or `arriving <= 0f`, or `arriving >= 1f`; otherwise the point `EASE_LIFT(arriving)` of the way from `entry(tour[0])` to `tour[0]`.
  - `@Composable fun WelcomePages(onDone: () -> Unit, modifier: Modifier = Modifier)`.

- [ ] **Step 1: Write the failing tests** in `WelcomePointerTest.kt`:
  - `entry leaves the box on the line from the centre` — `entry(Pt(231.0, 150.0)) == Pt(400.0, 95.48…)` (compute `160 - 10 * 200 / 31`), `entry(Pt(200.0, 160.0)) == Pt(200.0, 320.0)`.
  - `a settled page lets go` — `welcomePointer(tour, 1f, false) == null`; `an unseen page lets go` — at `0f`, null.
  - `halfway in the pointer is between the edge and the first stop` — at `0.5f`, equals `lerp(entry, tour[0], EASE_LIFT(0.5))` within 1e-9.
  - `reduced motion drives nothing` — at `0.5f` with `reduced = true`, null.

- [ ] **Step 2: Run to see them fail.** `./gradlew :shared:testAndroidHostTest --tests "com.faceentry.zenny.ui.welcome.*"`. Expected: compilation failure.

- [ ] **Step 3: Implement `WelcomePointer.kt`.** Run the tests. Expected: PASS.

- [ ] **Step 4: Add the strings.** English (`values/strings.xml`) and Japanese (`values-ja/strings.xml`, unreviewed):

  | name | English | Japanese |
  |---|---|---|
  | `welcome_blocks_title` | Every yen is a block | 使ったお金はブロックに |
  | `welcome_blocks_body` | The more you spend, the bigger it gets, and the same blocks move with you between tabs. | 使うほど大きくなり、タブを移っても同じブロックがついてきます。 |
  | `welcome_scan_title` | Scan a receipt | レシートを読み取る |
  | `welcome_scan_body` | The total, date, shop and items fill themselves in. You check them before adding. | 合計、日付、お店、品目が自動で入ります。追加する前に確認できます。 |
  | `welcome_bills_title` | Bills wait their turn | 支払いは順番に |
  | `welcome_bills_body` | Rent, subscriptions and salary sit under Still to come until you mark them paid. | 家賃やサブスク、給料は、支払い済みにするまで「支払い予定」に並びます。 |
  | `welcome_left_title` | See what’s left | 残りがわかる |
  | `welcome_left_body` | Home shows what you can still spend before payday. | ホームに、給料日までに使える残りが出ます。 |
  | `welcome_page` | Page %1$d of %2$d | %2$dページ中%1$dページ目 |

  The skip action reuses `login_action_btn` ("Sign in" / "サインイン").

- [ ] **Step 5: Implement `WelcomePages`.** Pages in order: Blocks, Scanner, Pegs, Gates with the strings above. A `HorizontalPager` (4 pages, `rememberPagerState` so a rotation keeps the page). Each page, centred in a column capped at 480 dp like the sign-in column, with the same safe-drawing insets: `HairlineFigure(kind, Modifier.fillMaxWidth().widthIn(max = 360.dp), FigureDrive.Unseen { welcomePointer(kind.tour, arriving(page), reduced) })` where `arriving(page) = 1 - |currentPage + currentPageOffsetFraction - page|` clamped to 0..1, read inside the lambda (draw phase, not composition); then the title (`titleLarge`, `ink`) and body (`bodyLarge`, `soft`, `withJapaneseLineBreaks()`). Below the pager: dots (`ink` for the current page, `rest` for the others; the row's semantics is `welcome_page` for the current page), a `TextAction(stringResource(Res.string.login_action_btn), onDone)` on pages 1–3, and `MainButton(stringResource(Res.string.login_action_btn), onDone)` on page 4. The column scrolls when the text is large.

- [ ] **Step 6: Wire it into `AppFrame`.** Collect `app.showWelcome`. While it is true, show `WelcomePages(onDone = app::finishWelcome)` in place of the logo-and-form column, and don't let `front` bring the form in yet. When it turns false, the form comes in with the same animation as a normal signed-out start (`front.follow(phase)` for the current phase). A start with a session, `Loading`, `Failed` and `Leaving` are unchanged.

- [ ] **Step 7: Verify.** `./gradlew :shared:testAndroidHostTest` (whole suite) and `./gradlew :shared:compileTestKotlinIosSimulatorArm64` pass. On a phone: `adb shell pm clear com.faceentry.zenny.preview` (or uninstall), `installPreview`, open. Expected: page 1's figure at rest; swiping brings each figure in under the finger; "Sign in" on any page and the last page's button both bring the sign-in form in with the logo; after signing in and signing out, no welcome. With `adb shell settings put global animator_duration_scale 0`, pages change and no figure moves (set it back to `1`). In Japanese (Settings → language) no line starts with ー or 、。.

- [ ] **Step 8: Commit.** `git commit -m "feat(welcome): four pages before the first sign-in"`

---

### Task 13: Baseline Profile and docs

**Files:** Modify `baselineprofile/src/main/kotlin/com/faceentry/zenny/baselineprofile/BaselineProfileGenerator.kt`, `CLAUDE.md`.

- [ ] **Step 1: Teach the journey the welcome.** In `signInIfAsked`, also wait for `By.text("Every yen is a block")`; when it shows, click `By.text("Sign in")` and then wait for the form (`By.desc("Email")`) before typing. Update the KDoc's list of English strings it relies on.
- [ ] **Step 2: `CLAUDE.md`.** Under Source sets add `ui/figure/` (the Hairline port: engine, six figures, `HairlineFigure`; fixtures from `node hairline/fixtures.mjs`; MIT notice in `Iso.kt` and `hairline/LICENSE`) and `ui/welcome/`. Under Moving around, one line: the welcome shows while signed out until finished or the app has been Ready (`SettingsRepository.welcomed`). Under Tests, the figure fixture tests and that the JS stays the source.
- [ ] **Step 3: Regenerate the profile.** With an English emulator or phone connected: `./gradlew :androidApp:generateReleaseBaselineProfile`. Expected: BUILD SUCCESSFUL and changes under `androidApp/src/release/generated/`. If no device is available, say so and leave this step for the owner.
- [ ] **Step 4: Commit.** `git add -A baselineprofile CLAUDE.md androidApp/src/release/generated && git commit -m "perf: the baseline journey passes the welcome; regenerate the profile"`

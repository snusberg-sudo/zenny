# Figures: empty states and a welcome page

2026-12-10. Builds on `2026-12-08-zenny-redesign-design.md`; its Look and Motion sections still hold. Choices marked
**(call)** were made by Claude, not by the owner, and are open to change.

## Why

The owner may put Zenny on the App Store and Play Store. That changes who opens it: a stranger, the first time, with
nothing in it yet. Today every empty place is one grey line ("Nothing in December"), and a new person meets a sign-in
form with no idea what the app is.

Six isometric line figures were drawn for Zenny with the Hairline engine (`hairline/*.js`, on
`.agents/skills/hairline-create/kernel.js`): blocks, feed, gates, loupe, pegs, scanner. They are white solids in one fine
stroke that answer the pointer. The owner wants them in the app, alive, as the empty states and as a short welcome that
explains how Zenny works.

## Goals

1. Port the Hairline engine to Kotlin and draw the six figures in Compose, moving and answering a finger as they do in the
   browser.
2. The app's empty places show a figure above their line.
3. A welcome page, shown before the first sign-in: four pages, one idea each, a figure and a line, then sign-in.

## Non-goals

- Store readiness: sign-up, deleting an account inside the app (Apple requires it once accounts can be created), a
  privacy policy, the store data forms, a production backend. It is its own project.
- New figures, or changing the JS figures. The six in `hairline/` are the source.
- Figures anywhere else: Home's "Add your salary to see what's left" line, the add sheet's "No categories yet", the
  category and payment lists in Settings.
- A way to see the welcome again.

## Anti-goals

- A figure that costs frames on the tabs, or makes the stage recompose every frame. Like the stage, figures read their
  moving numbers while drawing, never while composing.
- A returning user having to get past the welcome. It shows before the first sign-in and never again.
- A screen that only makes sense after the welcome. The redesign spec lists "a screen that has to be explained" as a
  failure; the welcome introduces the idea, it does not explain screens. Every screen must still read without it.
- Colour, or pure black. Figures use the graphite tokens only.
- A figure that looks like a rough copy of the browser one. Matching the look PNGs in `hairline/` is the bar.

## Constraints

- Shared Compose UI in `commonMain`, Android 7+ and iOS; all of `CLAUDE.md` holds.
- The engine is MIT (`github.com/lucasmarkes/hairline`, checked 2026-12-10). The Kotlin port must keep its copyright and
  permission notice.
- Motion goes through `inkTween` / the reduced-motion and Animations switches: with either, springs land at once and
  nothing moves on its own.
- English and Japanese for every new string; wrapping copy goes through `withJapaneseLineBreaks()`. The Japanese has not
  had a native speaker's review.
- The Baseline Profile journey signs in from a fresh install, so it will meet the welcome page.

## Approaches

Considered three ways to get the figures in:

- **A. Still pictures as vector drawables.** About a day. But the figures are paper-filled solids outlined in ink, and a
  vector drawable bakes its colours in, so dark mode needs a second set. Nothing moves, in an app where everything
  does.
- **B. Rest-pose line paths exported to Kotlin**, each tagged bright / medium / dim and drawn with theme colours. Dark
  mode for free, can draw itself in, but cannot answer a finger, which is what the figures were designed for.
- **C. Port the engine to Kotlin.** The camera, rounded solids painted back to front, the stroke classes and the springs,
  then each figure's geometry. Biggest, and the risk is matching the browser's look.

**The owner picked C.** Smooth motion is what the redesign cares about most, and the welcome page is a stranger's first
impression. If the port proves harder than it looks, B is the fallback and reuses the drawing side.

## Design

### The engine (`ui/figure/`)

A Kotlin port of the kernel's index (the comment at the top of `kernel.js`): `Cam`, `fit`, `proj`, `unproj`, `facing`,
`rrect`, `circ`, `rings`, `prism`, `ringAt`, `run`, `hull`, `extremes`, `fillet`, `poly`/`open`/`seg` as
`androidx.compose.ui.graphics.Path`, the spring (`spring`, `stepS`) and the tween (`tween`, `tset`, `tval`, `tdone`,
700 ms on cubic-bezier(.32, .72, 0, 1)). Pure Kotlin with no Compose state, like `StageEngine`, so it is tested directly.

Not ported: the bench (`css`, `inject`, `tour`, `LAP`), `mk` / `solid` / `put` as DOM helpers (a figure produces a list
of shapes instead), the slider, and the read-out.

A figure is a Kotlin class with the JS figure's geometry and gesture: given its moving numbers it produces, back to
front, a list of shapes, each a path plus a class (`plain`, `sil`, `hi`, `lo`, `nf`, `fo`, `dash`, dot classes). Its input
is a point in its 400 × 320 viewBox (from a finger) or none (rest), exactly as the JS `pointer` handlers receive.
`reflect` and `fade` (the mirror under a solid) are ported too: several figures rely on them.

**Colours (call):** ground fill `paper`; `hi` `ink`; the other strokes from the lighter tokens (`rest`, `line`). `soft` is
far darker than the PNGs' grey, so it is likely too heavy. Hairline stroke at 1 dp. The builder settles this mapping
until a figure on a phone, light and dark, reads like its `-look.png`.

Each figure's slider value is fixed at the middle of its `range` (the bench's default). The JS figures' pause before
relaxing after the pointer leaves is kept.

A `Figure(kind, modifier, drive)` composable sizes the viewBox to its width (aspect 400:320), owns the springs, steps them
on frames only while something moves (like `register` / `tick` returning false), and draws in a `Canvas` /
`drawBehind`, reading spring values there. `drive` is either a finger (the default: touch down and drag become the JS
pointer's `down` / `move`, lifting becomes `leave`) or an unseen pointer moved by someone else (the welcome page's
swipe). Either way the input is only ever a viewBox point or none, as in the JS: the figures' own springs and tweens
follow it. There is no separate "pose at t" (call).

The figure is decorative: no semantics, no `contentDescription`. The line beside it carries the meaning.

### Which figure goes where

| Place | Today | Figure |
|---|---|---|
| Home, a month with nothing | "Nothing in %1$s" | feed |
| Activity, a month with nothing | same | feed |
| Stats, a month with nothing | same | feed |
| Activity, a search or filter that matches nothing | "Nothing matches that" | loupe |
| Recurring, no bills yet | `bills_empty` | pegs |
| Scan, couldn't read the receipt / no scanner (call: both) | `scan_nothing` / `scan_unavailable` | scanner |
| Welcome page 1 | — | blocks |
| Welcome page 2 | — | scanner |
| Welcome page 3 | — | pegs |
| Welcome page 4 | — | gates |

### Empty states

The existing line stays, under the figure. The figure is about 200 dp wide (call), centred.

**Feed means the month is truly empty (call):** no entries of either type and nothing still to come. A month with only
salary or only bills keeps today's plain "Nothing in …" line in its section, with no figure, so a figure never sits in
the middle of a Home that has content. On Home the feed figure takes the place of the sections and is shown whatever
sections Edit Home has hidden; on Activity and Stats it replaces their empty message. This is a new check in the
scenes, separate from the line's.

On the tabs the "nothing" label is part of a scene (`HomeScene`, `ActivityScene`, `StatsScene` via `SceneKit.label`), and
scenes are pure functions to a `StageLayout`. The figure has to be part of the scene too, so it appears and leaves when
the label does and scene tests can see it. How it is carried (a figure entry in `StageLayout`, drawn by the stage, or a
composable placed at the scene's position) is the builder's call. Either way:

- A figure never travels between scenes. It comes and goes like words: fading and focusing in place (`Swap` / `focusIn`).
- Switching from loupe to feed (a search cleared on an empty month) is a swap in place, not a morph.
- When it appears its springs start at rest; it does not play on its own (call).
- A finger on it plays its gesture; nothing else happens, and the tab still scrolls and switches.

Recurring's empty state lives in `RecurringScreen` (the `EditPage` hint); Scan's in `ScanScreen.Sorry`. Both are ordinary
composables and place the figure above their text.

### The welcome page

**When.** Signed out, and the welcome has never been finished on this phone. Finished means the person reached the
sign-in form from it, or the app reached `AppPhase.Ready` (so an owner who was already signed in when this ships never
sees it after a later sign-out). A flag in `PreferencesStore` (through `SettingsRepository`, call) records it. Signing
out later, a 401, or a restart never brings it back.

**Where.** In `AppFrame`, in front of the sign-in form while `AppPhase.SignedOut` and the flag is unset. When it is
finished, the form appears the way it does today, the logo printing above it (call). It must never throw away state the
sign-in form or the starting-up logo relies on.

**What.** Four pages, swiped sideways, each a figure and two lines of copy.

**How the swipe drives a figure (call).** As a page comes in, the swipe walks an unseen pointer along that figure's own
`tour` (the stops written in each JS file), from where it enters to the first answering stop, so the scanner bar and
feed's paper move under your finger and the pegs, gates and blocks pick their stop and lift on their own tween, a
little behind. When the page settles, the unseen pointer leaves and the figure relaxes to rest after its usual pause.
On a settled page a finger plays the figure as in an empty state. Page 1 starts at rest. With reduced motion or
Animations off, pages still change but figures sit at rest.

```
 ┌──────────────────┐
 │                  │
 │   [ figure ]     │
 │                  │
 │ Every yen is a   │
 │ block            │
 │ The more you     │
 │ spend, the bigger│
 │      ● ○ ○ ○     │
 │          Sign in │
 └──────────────────┘
```

Every page has a quiet **Sign in** that skips to the form (call). The last page's main button is **Sign in** too. Dots
show the page; for screen readers each page is announced as "Page 1 of 4".

Copy (call, both languages; Japanese unreviewed):

1. blocks. **Every yen is a block.** The more you spend, the bigger it gets, and the same blocks move with you between
   tabs.
2. scanner. **Scan a receipt.** The total, date, shop and items fill themselves in. You check them before adding.
3. pegs. **Bills wait their turn.** Rent, subscriptions and salary sit under Still to come until you mark them paid.
4. gates. **See what's left.** Home shows what you can still spend before payday.

The copy must match what the app actually says (for example the exact words of "Still to come" in each language).

## Tests

- The engine against the JS: for fixed inputs, each ported function returns what `kernel.js` returns (node can run it).
  Each figure's shapes at rest, and at one or two pointer points, match the JS figure's paths within 0.01 viewBox units.
  The expected values are generated once by a small node script (with a minimal fake DOM for `mk`), kept in the repo,
  and the numbers checked in as fixtures.
- Springs and tweens: land where they should, land at once with reduced motion.
- Scene tests: a truly empty month has a feed figure on each tab; a month with only bills or only salary has the line
  and no figure; a narrowed empty Activity has a loupe.
- The welcome flag: shown when signed out with no flag; set on reaching the form or `Ready`; not shown after sign-out.
- Test names legal on Kotlin/Native.

## Also

- Baseline Profile: the journey taps **Sign in** on the welcome when it shows, then signs in as now. Regenerate the profile
  after this lands.
- `CLAUDE.md`: add the figures (`ui/figure/`, the source in `hairline/`, the MIT notice) and the welcome flag.
- MIT notice (call): in the header of the ported engine file and as `hairline/LICENSE`, its text taken from the
  repo's `LICENSE` on GitHub. An in-app licences page goes on the store-readiness list.

## Left to the builder

- How a figure is carried in a scene (stage entry or placed composable).
- Exact sizes, spacing, stroke width, and the class-to-colour mapping, judged against the look PNGs on a phone.
- How the welcome hands over to the form and the logo.
- File layout inside `ui/figure/`.

## Build order

1. The engine port, with tests against the JS.
2. One figure end to end: pegs, in Recurring's empty state. Check it on a phone, light and dark, before going on.
3. The other five figures.
4. The tabs' empty states (feed, loupe), then Scan.
5. The welcome page and its flag.
6. Baseline Profile journey and regeneration; `CLAUDE.md`.

# Motion polish, moving chips, and a switch for animations

2026-12-10. Builds on `2026-12-08-zenny-redesign-design.md` (its Motion section still holds).

## Why

The owner wants the app's motion to feel finished. The travelling pieces (blocks between tabs, a purchase growing out of
its row, the add sheet) play through without dropping frames, but some of them start or land wrongly, and that reads as
"not smooth". The category and payment chips in the add sheet only fade, while everything around them moves. And some
people find animation tiring, so it should be possible to turn it off.

## Goals

1. Fix the five defects found by recording Zenny Preview frame by frame (below), at their source.
2. The chips in `ChipRow` get a travelling ink fill that stretches (option B of the mockups).
3. Settings gets an **Animations** switch.

## Non-goals

- New timings or new curves for things that already look right. The spec's numbers stay (blocks 0.5 s / 0.86, opening
  0.44 s / 0.94, closing 0.40 s / 0.95, words out 0.18 s and in about 0.4 s).
- Rebuilding the block stage or the overlays on a different mechanism.
- Performance work. Frames were steady in every recording; nothing here is about dropped frames.

## Anti-goals

- A tap must still work at once, also mid-animation (spec). Nothing added here may make you wait.
- Words still never fly; they blur and fade in place.
- With animations off, nothing moves or blurs, and nothing is skipped: every screen still ends up exactly where it would.
- The stage keeps reading positions while drawing, never while composing.

## What was found

Recorded on the emulator, Zenny Preview, dark theme, and stepped through at 30 fps (the recording and the frame sheets
were made with `screenrecord` and a small AVFoundation script; not kept in the repo).

1. **A purchase lands on a blank tile.** Closing a purchase shrinks the page onto the row's icon tile, which arrives as
   an empty grey square; the icon comes back about 100 ms later. Opening shows the same empty square for a frame before
   the page grows. Cause, as far as read: the row's block is hidden while its overlay exists (`StageState.hidden`), and
   the overlay only goes (`onGone`) once the closing spring counts as finished, which is after it has visually arrived;
   the growing window itself is drawn as a plain tile with no icon.
2. **A travelling block's label cuts out.** Switching Home → Activity, the label inside a block that starts to travel
   ("Shopping ¥14,290") disappears in one frame, while every other word blurs out.
3. **The colour changes after the landing.** A light block flying into a dark icon tile keeps its light fill the whole
   way and only darkens once it has arrived (`Actor.change`, `LOOK_TIME`, against the spring's time).
4. **A blank moment between tabs.** For about 100 ms mid-switch the screen is nearly empty: the old words are gone and
   the new ones are still too faint and blurred to see (`LabelGroup`: `LEAVE` 0.18 s linear, `WAIT` 0.06 s, then
   `ARRIVE` 0.36 s starting at 6 dp blur).
5. **The add sheet snaps, then drifts.** `InkMotion.SheetIn` (`cubic(.2, 1, .3, 1)` over 520 ms) covers most of the
   distance in the first two frames and then creeps for about 400 ms.

The sign-in burst and Stats → Home looked right.

## Approaches

**Polish.** (a) Fix each defect where it starts (chosen). (b) Re-tune the timings across the app: rejected, the timings
match the spec and the owner is happy with everything else. (c) Move the overlays to Compose's shared-element
transitions: rejected, the stage is a canvas engine with its own springs and this would be a rewrite for five fixes.

**Chips.** Three were shown as live mockups next to today's fade: A, one ink fill that slides and resizes to the new
chip; B, the same fill whose front edge leads and back edge catches up; C, nothing travels, the chip dips and its fill
grows from inside. **The owner picked B.**

**Switch.** (a) Feed the existing reduced-motion flag (`ZennyTheme.reducedMotion`), which nearly every animation already
obeys (chosen). (b) A separate "no animation" mode: rejected, it would mean a second set of rules for the same thing.

## Design

### Polish

1. **Landing.** The page hands back to the real row as it arrives: the row is shown again (and the overlay drawn with
   the row's icon, or faded out over it) from the moment the shrink is visually there, not when the spring's tail ends.
   Opening never shows an empty tile: the row stays drawn until the growing page covers it.
2. **Labels.** A travelling block's own words leave like all other words (blur and fade over 0.18 s), never cut.
3. **Colour.** A block's fill moves from old to new over its travel, finishing no later than it lands. Tiles change
   size faster than they travel (spec); colour follows the same rule.
4. **Between tabs.** The arriving words start while the departing ones are still visible, so there is no empty moment.
   Total time stays as in the spec (out 0.18 s, in about 0.4 s).
5. **Sheet.** A curve that moves the whole way and settles without a long creep; same duration (about 0.5 s in,
   0.34 s out).

### Chips (`ChipRow`, so everywhere it is used)

- One ink fill per row, drawn behind the chips. On a new pick it travels from where it is now (an interrupted move
  carries on from its current place) to the new chip: the edge on the side it moves toward leads, the other edge
  follows, so it stretches, reaches, then lets go. As in the mockup: about 0.48 s, the front edge reaching most of the
  way in the first 40 %.
- The chips' word colour keeps today's 0.2 s change.
- Positions are read while drawing (as `ChipRow` already does for its colour), so the move doesn't recompose.
- Bringing a picked chip into view keeps working; that scroll also jumps when animations are off.
- **Builder's call, check with the owner if unsure:** this is in `ChipRow`, so the Activity filters, the payment-type
  picker and the recurring form get it too. That keeps one behaviour for one control.

### Animations switch

- Settings, a row after Edit Home: **Animations**, with On / Off on the right; a tap flips it. On by default. 日本語: アニメーション.
  The head above the tabs has no room for a third control without moving the stage.
- Kept on the phone in `SettingsRepository` / `PreferencesStore`, like the theme.
- Off sets the same flag as the phone asking for less motion: `ZennyTheme.reducedMotion` becomes
  `phone asks for less || switch is off`. Everything jumps to its place, with no blur.
- If the phone asks for less motion, that wins whatever the switch says. The switch still shows its own saved value.
- Flipping it takes effect at once, in place: the open tab stays where it is.
- Every animation obeys the flag. Known gaps to close: `ChipRow`'s `animateScrollTo`, the receipt lines fading in
  (`ReceiptDrawing`, `tween(250, order * 45)`), and anything else found by searching for `tween(`, `spring(`,
  `animateTo`, `animateScrollTo` and `infiniteRepeatable` outside `inkTween` / the `still` checks.
- The redesign spec's Motion section gets a line about the switch.

## Constraints

- Shared code in `commonMain`; strings in both `values/` and `values-ja/`.
- Tests in `commonTest`, no mocks of our own classes. The stage engine and pure motion maths are tested directly
  (fixes 2–4 and the chip edges can be). The landing and the sheet are composable UI, which the suite doesn't cover:
  they are checked by recording again.
- Judge smoothness on Zenny Preview, not a debug build.

## How it's checked

- Unit tests for what can be tested (engine label alpha, colour over travel, word overlap, the chip edges' maths,
  the setting saved and read back, `MainViewModel` toggling it).
- The same recording journey on Zenny Preview before and after, comparing frames for each of the five defects, plus the
  chips in the add sheet and Activity's filters.
- Looked at by eye with the switch off, with the phone's animator scale at 0, and in Japanese.

## Left to the builder

- Exactly how the landing hands over (un-hide on a threshold, crossfade, or drawing the icon in the window).
- The colour-blend curve, the word overlap amount, and the new sheet curve, within the numbers above.
- How the ink's two edges are animated (two springs or one keyframed timeline), as long as an interrupted move carries
  on from where it is.

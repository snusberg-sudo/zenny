# Zenny redesign

Date: 2026-12-08. Status: approved 2026-12-08. Three details corrected the same day while planning; see the end.

The mockup is the visual source of truth: `../zenny-mock/ink-calm/index.html`. It replaces `Zenny.dc.html`. Where this document and the mockup differ, this document wins. Choices marked **(call)** were made by Claude, not by the owner, and are open to change.

## Why

Zenny has one user, its owner. They want the whole app redesigned: minimal, black and white, with very smooth animation, in the spirit of the Mac app Purge but not a copy of it. It should not look like every other expense tracker. A first, bolder mockup was too unusual, and pure black was too dark. The calmer version is the one they like.

## Goals

- Every screen in soft graphite and white, light and dark.
- One idea that belongs to Zenny: money is a block sized by its yen, and the same blocks rearrange as you move between tabs.
- Familiar layouts around that idea. A purchase takes a few taps.
- Home is about spending, shows what is left until payday, and can be rearranged.
- English and Japanese, switchable inside the app.

## Not included

- Accounts for other people, sharing, or a public release. "Create an account" and "Forgot password" go away; neither does anything today.
- Offline use, notifications, keeping receipt photos, budgets per category, other currencies.
- Changes to the backend.

## What would make it a failure

- Animation that stutters, makes you wait, or blocks a tap.
- A screen that has to be explained.
- Color creeping back in, or pure black surfaces.
- Losing an entry, or showing a wrong total because of an animation or an undo.

## Constraints

- Kotlin Multiplatform with shared Compose UI, Android 7 (API 24) and up, and iOS. The rules in `CLAUDE.md` still hold, except where this document changes them.
- The repositories, mappers, receipt parser and their tests stay. This is mostly a UI rewrite.
- **The backend cannot store purchases yet.** Checked 2026-12-08 at its latest commit (`15d6dfd`, 2026-10-01): it has login, categories and payment methods only. Expenses, income and recurring items have no routes. The redesign can be built and tried with sample data, but daily use waits for those routes.
- The phone's own scanner screen cannot be restyled.
- Blur needs Android 12. Older Android phones get a plain fade.

## Approaches

1. **One block stage (chosen).** A single layer under the tabs owns every block. Each tab only says where blocks go, and springs move them. This is how the mockup works. It costs the most, and long lists need care.
2. **Compose shared elements between separate screens.** Less code, but it pairs one element with one element. It cannot split one category into its purchases or gather them back.
3. **New look, ordinary fades.** Cheapest and safest, but loses the one thing that makes Zenny different.

Claude picked 1, because the moving blocks are what the owner liked. It is also the biggest risk, so it is built first, alone, and tried on a real phone before any screen is rewritten. If it is not smooth there, stop and come back to the owner with option 2.

## Look

| Token | Light | Dark | Used for |
|---|---|---|---|
| paper | `#FFFFFF` | `#161618` | background |
| ink | `#36373A` | `#E9E9EB` | text, main buttons, biggest block |
| old | `#707277` | `#8E9095` | smallest block; the rest step between ink and old |
| soft | `#696B70` | `#9B9DA2` | secondary text |
| tile | `#EFF0F1` | `#28292C` | icon tiles, fields, quiet buttons |
| rest | `#B9BBBF` | `#55575C` | unselected bars, outlines of unpaid bills |
| line | `#E2E3E5` | `#333437` | dividers |

- No accent and no error red. Errors are said in words, in ink, next to the field.
- Category colors are no longer shown or editable. Stored colors stay untouched on the server, and new categories send the current default **(call)**.
- Manrope, with the phone's Japanese font. Weights 500, 600, 650 and 700. Big totals 46sp at weight 700, body 15sp, small text 13sp. Digits are tabular.
- Spacing: 20dp screen edge, 60dp rows, 44dp minimum touch target.
- Corners: 12dp tiles and fields, 16dp buttons, 28dp sheet, up to 14dp Home blocks.
- The app icon changes from green to graphite **(call)**. Same receipt mark.

## Motion

- Blocks move on springs, and keep their speed when interrupted: response 0.5s, damping 0.86. Opening a row into a screen: 0.44s, 0.94. Closing: 0.40s, 0.95. Icon tiles change size faster than they travel.
- Words never fly. They blur and fade in place: out 0.18s, in about 0.4s.
- Totals roll digit by digit.
- A tap always works at once, even mid-animation.
- Bottom bar icons move once when chosen: the house hops and its door appears, lines write in, bars grow, sliders swap. The + turns into a × while its sheet is open.
- If the phone asks for less motion (Android animator scale 0, iOS Reduce Motion), or Settings' Animations is off, everything jumps to its place with no movement or blur.

### The block stage

- Purchases are the small blocks. A category, a day, a payment method or the bills group is one block in front of its purchases. Tapping through splits it or gathers it.
- Only blocks that start or end on screen move. Off-screen rows do not exist until scrolled to. At most about 60 blocks animate at once **(call)**; the rest fade.
- Target: no visible dropped frames switching tabs with a 150-purchase month on the owner's phone, in a release build.
- Block areas on Home are exact: twice the yen is twice the area. Blocks too small for their name show the icon.
- Every block and row is reachable by screen reader with its name and amount. Hidden stacked blocks are not.

## Screens

Four tabs, Home, Activity, Stats and Settings, plus a separate + button. The header shows the month with arrows, shared by the first three tabs. Arrows stop at the first month with an entry and at the current month.

**Words used here.** A *bill* is an expense logged from a recurring item (it has a `recurringId`). *Everyday spending* is every other expense. The month is the calendar month.

### Home

```
December                    <  >
¥114,720
¥1,240 less than this time last month
¥32,480 left until payday, 25 Dec

Everyday spending        ¥36,720
[ blocks by category           ]
Rent and bills           ¥78,000
Latest
...
Edit Home
```

(Amounts are only examples.)

- The total is everything spent this month, bills included.
- The comparison uses the same days last month. For a past month it uses the whole month before. With nothing to compare, the line is hidden.
- Sections: Everyday spending, Rent and bills, Latest (4 rows), Spending by day. Edit Home turns each on or off and reorders them by dragging; screen readers get Move up and Move down. The "left" line has its own switch. By default Spending by day is off and the rest are on. The choice is saved on the phone.
- Tapping a category opens Activity filtered to it. Tapping a day opens that day in Stats. Tapping Rent and bills opens Activity filtered to bills.

### What's left until payday

Payday is the date of the owner's repeating salary, so there is no separate payday setting **(call)**.

- **Salary** is the active repeating income. If there are several, the largest per month.
- **The period** starts on the date the last salary was logged and ends the day before the next one is due.
- **Left** = that salary + other income in the period − expenses in the period − unpaid bills due before the next payday, overdue ones included.
- Money from earlier periods is not counted. This is not a bank balance.
- Tapping the line opens the sum, part by part. Below zero it reads "¥4,200 short until payday, 25 Dec".
- No repeating salary: "Add your salary to see what's left", which opens that form.
- Salary due today or earlier and not logged: "Did your salary arrive?", which opens it to mark as received. The estimate returns after that.
- A repeating salary that has never been logged and is not due yet: "Starts on payday, 25 Dec".
- Payday on a weekend: the line shows the date as set. If the money lands early, mark it as received that day and the new period starts then **(call)**.
- A past month shows "¥12,300 not spent", or "¥12,300 more than you earned": that month's income minus its spending.

### Activity

- Search, then one row of filters: All, each category, Rent and bills, Income. A payment method chosen in Stats appears there as a filter too.
- Unpaid bills first under "Still to come", with outlined tiles. Then purchases and income by day, newest first. Day totals count spending only.
- With no search text the list shows the chosen month. Searching looks through every month **(call)**.
- The old filter sheet (several categories at once, custom dates, amount range) goes away **(call)**.

### Stats

- Category, Day and Paid with. Everyday spending only, with the bills total below Category and Paid with.
- Category and Paid with are bars; tapping one opens those purchases in Activity. Day is one bar per day; tapping one lists that day.
- The six-month chart stays, below the Category bars, drawn like the day bars; tapping a month goes to it **(call; not in the mockup)**. It counts all spending. The donut goes away.

### A purchase

A row's tile grows into the screen and shrinks back when closed. It shows the icon, name, amount, category, payment method, date, shop, note and items. Buttons: Edit and Delete. Income looks the same, without items.

### Adding and editing

- The + opens a sheet: Purchase or Income, Scan, the amount, category, payment method, keypad, Add. A coffee is +, amount, category, Add.
- **Add details** is one line above the keypad. It swaps the keypad for shop (or who paid you), date, note and items. Tapping the amount brings the keypad back. Closed, the line shows what was filled in.
- Editing uses the same sheet, filled in, with details open. Purchase and Income cannot be switched on a saved entry.
- The button says "Adding…" until the server confirms. Then it becomes the new row. If saving fails, the sheet stays with everything typed and says why.
- Current rules stay: amount above zero, category and payment method required, items may not exceed the total, and any remainder shows as "Not itemised".

### Undo

A message with Undo shows for 5 seconds after these:

| Action | What happens | Undo |
|---|---|---|
| Add | Saved at once | Deletes it on the server |
| Delete | Row goes at once. The server is told when the message goes away or the app leaves the screen | Row returns, nothing was sent |
| Mark as paid or received | Logged at once | Deletes the entry and restores the due date |

There is no "Are you sure?" for these. If a delayed delete fails, the row returns with a message. If the app is killed first, the entry simply still exists. Totals always match the rows on screen.

### Receipt scan

1. Scan opens the phone's own scanner.
2. While the text is read, a drawn receipt shows with a line sweeping down it. The photo is not kept.
3. The lines that were actually read appear on the drawn receipt, then lift off into their fields.
4. The review screen has shop, total, date, category, payment method and items, all editable. Adding shrinks it into its row.

When it does not go well **(call; not in the mockup)**:

- Cancelled: back to the add sheet, nothing changed.
- No total found: review opens with what was read and the keypad up for the total.
- Nothing readable: "Couldn't read this receipt", with Scan again and Type it in.
- Scanner cannot run: "The scanner isn't available on this phone", with Type it in.

### Sign-in and starting up

- Email, password with Show and Hide, Sign in. Same checks as today: a valid email, at least 8 characters. Errors sit under the field; a wrong password or no connection shows above the button.
- The logo prints like a receipt while signing in and loading, then breaks into the Home blocks.
- Opening the app already signed in: the same logo waits in the middle only if loading takes longer than 0.3s, then breaks into blocks **(call)**.
- Loading fails: the logo stays, with what went wrong and Try again.
- Signing out gathers every block into the logo, which moves to the form. If the server ends the session, the form fades in with "Please sign in again".
- Nothing recorded yet: Home shows ¥0 and "Add your first purchase".

### Settings

- **Language**: English or 日本語. Follows the phone until one is chosen. It changes in place, without a restart and without leaving Settings. Category names and purchase names stay as typed.
- **Theme**: Auto, Light, Dark.
- **Categories** and **Payment methods**: tap a name to change it. Tapping the icon opens the rest: icon for a category; type, note and default for a payment method. Categories has a Purchase and Income switch. Neither can be deleted, as today. A name saves when you leave the field; if that fails, the old name returns with a message.
- **Bills and salary** (today's Recurring): two lists, bills and income. Amounts change in place. Tapping a name opens the full form: name, amount, category, payment method, how often, next date, pause, delete. New amounts apply from the next unpaid one. The reminder switch goes away, since nothing sends reminders **(call)**.
- **Edit Home**.
- **Export to CSV**: the row does nothing today; this makes it work. It opens the phone's share sheet with every entry: date, type, amount, category, payment method, shop, note, items. UTF-8 with a byte order mark, so Excel shows Japanese correctly.
- **Sign out**, with the email under it. The email is saved on the phone at sign-in and cleared at sign-out.
- Currency and month start go away. Neither can be changed today.

### Marking a bill as paid

- Open a bill under "Still to come" and tap Mark as paid. Salary works the same way, as Mark as received, from the "left" line or Bills and salary.
- "Still to come" lists this month's unpaid bills and anything overdue. It shows only when viewing the current month.
- On or after the due date it is logged on the due date. Before it, on today's date.
- Only the oldest unpaid one can be marked, and only once the one before it has passed its date.
- Double logging: today's check looks for an entry on the due date itself, which misses bills paid early. So the phone also remembers a logged bill until the server has moved its due date on.

## Left to the builder

- How blocks are drawn inside the stage, and how tabs hand over their positions.
- Whether tabs stay as navigation entries or become plain state. Back from any tab goes to Home, then leaves the app.
- How the in-app language override works on each platform. Compose Resources needs a small platform-specific piece, and switching must not reset navigation.
- File layout, as long as screens stay stateless and ViewModels never import `data.remote` DTOs.

## Build order

Work on a new branch from `feat/app-logo`, which holds eight commits that `main` does not.

1. Sample data: an in-memory stand-in for the server behind the existing HTTP client. On in debug builds and in a separate "Zenny Preview" build that runs at release speed, never in the real release. Then the block stage, alone, with the Home, Activity and Stats layouts. **Try it on the phone before going on.**
2. Colors, type, bottom bar, shared pieces.
3. Home, Activity, Stats, and the "left" line.
4. A purchase, adding, editing, undo.
5. Receipt scan.
6. Sign-in, sign-out, starting up.
7. Settings, language, Edit Home, CSV, app icon. Then delete the old screens and unused strings, and update `CLAUDE.md`.

## How we know it works

- Existing data and receipt tests pass on Android and the iOS simulator. ViewModel tests are updated where behavior changed.
- New tests: block packing (areas exact, no overlaps), the "left" sum (early salary, overdue bills, negative, no salary, year end), undo for all three actions, early bill payment and double logging, Home order saved and restored, CSV with commas, quotes and Japanese.
- Looked at by eye: light and dark, English and Japanese, a 360dp-wide phone, large text, reduced motion, screen reader, Android below 12.

## Corrected while planning

- A brand new salary used to ask "Did your salary arrive?" weeks early. Answering yes would have recorded it on the wrong day.
- The first idea for catching double logging could have dropped a real bill after its date was changed.
- Sample data in debug builds only would have made the smoothness test meaningless, since debug builds are slow.

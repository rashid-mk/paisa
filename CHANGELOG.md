# Change log

## 0.5.10 — New entry popup

21 December 2026

- Tap + to add a transaction in a popup without losing your place.
- Save and Save & next stay in reach while you scroll through the form.
- On Accounts, + still adds an account.

## 0.5.9 — Simpler Accounts screen

21 December 2026

- Removed the eye button from Accounts. If you have hidden accounts, you can show them below the account list.

## 0.5.8 — Easier entry and category cleanup

21 December 2026

- Enter amounts with your phone’s keyboard. The shorter form keeps Save and Save & next within reach.
- Swiping on Activity no longer changes the month. Use the arrows to switch months.
- New installations include 26 categories. Paisa also catches duplicate names that differ only by case or emoji.
- Preview category changes from a Paisa CSV before applying them to existing entries.

For existing records, make a backup first. Open **More → Backups & transfers → Organize categories** to review an edited Paisa CSV. Updating the app alone leaves your categories unchanged.

## 0.5.4 — A clearer look at spending

19 December 2026

- Insights now opens with an animated pie chart, category totals and a six-month trend.
- Tap a slice or category to see just its transactions and trend. Tap **Clear category** to see the full chart again.
- Budgets are still available under **Activity → Total**.

## 0.5.2 — Fresh pastel look

Release date: 19 December 2026.

- **New pastel colors**: Soft green, blue, pink, mint, and yellow cards across the app, paired with a crisp light background or pure black dark mode.
- **Easier navigation**: A new floating bottom bar and round **+** button make it simpler to switch tabs and add entries.
- **New app icon and widget**: A fresh wallet icon that adapts to your phone's home screen style, plus a new Pastel quick-add widget.
- **Clearer screens**: Updated balance cards that resize nicely, color-coded icons for categories and accounts, a cleaner number pad tinted by entry type, and friendlier layouts across More, App lock, PC Manager, and Support.
- **Updated computer view**: Opening Paisa on your computer over Wi-Fi now matches the new pastel and pure black look, with three clear summary cards.
- **Color checks**: Double-checked that text stays easy to read on every color theme in both light and dark modes.

## 0.4.0 — Community release (version code 8)

- Added Support Paisa in More, with optional Ko-fi donations, a public issue tracker, source code and privacy information.
- Build the browser editor from pinned sources and include F-Droid listing metadata.

## 0.3.2

- Use true black backgrounds in dark mode and remove the balance card from Insights.

## 0.3.1

- Filter the six-month trend by category, match pie colours and clear the selection beside the chart.

## 0.3.0 — Android redesign

Version code 5. Release date: 17 December 2026.

### New look and navigation

- New Material 3 theme with light and dark colours, rounded cards, new type styles and edge-to-edge layout.
- Four main tabs: **Activity**, **Insights**, **Accounts** and **More**.
- New **Iris** accent colour. Teal, Blue, Plum and Android 12+ Dynamic colour are still available.
- New More screen with search, short descriptions, a section list and quick cards for App lock and Backups.
- Refreshed entry editor. **Save** and **Save & next** stay at the bottom. The number pad and amount card are easier to use. Frequent account and category pairs appear as quick choices.
- Refreshed Accounts, account detail, Stats, calendar, filter, backup and import screens.

### Security and App lock

- New App lock screen. It clearly shows when the lock is on or off.
- Fingerprint and face unlock. You can use biometrics alone, without a Paisa PIN.
- Phone screen-lock fallback when biometrics are unavailable. A Paisa PIN is the fallback when both methods are on.
- Set a 6 to 24 digit PIN in two steps. Change the PIN or turn off App lock after you verify your current method.
- Separate confirmation before turning off App lock.
- Rate limit on wrong PIN entries.
- Release builds still block screen capture. Debug QA builds can take screenshots for synthetic test data.

### PC Manager and PC editor

- PC Manager now keeps the phone screen on while a session is active.
- The session no longer stops when you switch apps or the phone sleeps during the 15 minute window.
- New on-screen steps explain how to open the full HTTPS address, pass the browser certificate warning and enter the pairing code.
- Certificate fingerprint and single-use pairing code remain.
- PC editor has a new "Connected workspace" layout and clearer pairing text.
- Faster PC editor filtering and totals. Reports update with deferred search input and memoized calculations.
- Refreshed responsive light and dark styles for the PC editor.

### Performance

- Money formatting no longer creates an object for each call.
- Edit validation uses a delta check, so only changed rows are checked.
- Faster balance updates on save.
- Faster no-op work when scheduled entries do not change.
- One-pass monthly totals using period keys instead of full date parsing.
- New journal timeline index. Period totals use binary search on a marked snapshot.
- Memorized UI calculations in Activity, Insights, Accounts and entry screens.

### Fixes

- Chip rows now wrap to the next line on small screens.
- Calendar day cells are taller, so daily totals are no longer cut off.
- Account trend labels use compact amounts, and bars show relative values.
- PC Manager no longer closes its server when Android suspends the app.
- Removed a periodic Wi-Fi check that ended the PC session when the phone slept.
- Editing an entry now shows the correct "Edit entry" title.

### Developer and tests

- Debug builds install as `dev.paisa.qa` and can run next to the release app.
- Added `TimelineTest` with a 100,000-entry comparison of indexed monthly totals and a full scan.
- Unit tests now cover 12 cases: archive, Excel, ledger and timeline.
- PC editor DOM test checks pairing rejection, pairing, rendering, editing and bulk delete.

## 0.2.0 — Beta preview

Version code 3. Release date: 16 December 2026.

- First Material 3 redesign of the app.
- Faster money formatting, ledger validation, balances, scheduled entries and monthly totals.
- Calendar, filter, account trend and chip layout fixes found on a phone.
- Signed beta APK `Paisa-0.2.0.apk` published as a GitHub pre-release.

## 0.1.0 — Personal preview

Version code 1. Release date: 16 December 2026.

- First Paisa expense tracker for Android 10 and later.
- Room database for entries, settings and import markers.
- Accounts, credit cards, transfers, fees, budgets, templates, schedules, day notes and exchange rates.
- Daily, calendar, weekly, monthly and total views. Search and filters.
- Encrypted `.paisa` backup and restore, scheduled backups, Excel and CSV export, and Money Manager import preview.
- Fingerprint/PIN app lock, widget, daily reminder and phone-hosted PC editor over HTTPS.

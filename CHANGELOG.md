# Change log

## 0.5.2 — Pastel redesign (version code 11)

Release date: 19 December 2026.

### New Pastel design system and navigation

- Added a **Pastel** theme system (`Pastels.kt`) with paired `Tone` palettes (**Lime**, **Sky**, **Rose**, **Mint**, **Sun**) for light mode and pure-black AMOLED dark mode.
- Made **Pastel** the default accent colour and widget style, while keeping **Iris**, **Teal**, **Blue**, **Plum** and Android 12+ **Dynamic** colour.
- Replaced the bottom navigation bar and FAB with a floating pill **TabDock** and circular **+** button using Material Outlined icons.
- Added `TintCard` with subtle gradient washes, `OrbitBackground` rings on the main balance card, and the `PaisaMark` wallet brand mark.
- Switched light mode to a crisp `#f4f5f7` canvas with white `26.dp` rounded cards, pill-shaped `Choices` chips, borderless tonal `Pick` menus, and consistent `48.dp` circular header buttons.

### Adaptive launcher icon and widget

- Replaced the old `logo.xml` with an adaptive launcher icon (`wallet_front.xml` on `launcher_lime` `#D4F492`) and an Android 13+ monochrome icon (`wallet_mono.xml`).
- Updated the daily reminder notification to use `wallet_mono` and regenerated the F-Droid store icon with `tools/export_icon.py`.
- Added the **Pastel** quick-add home screen widget style: dark charcoal pill (`#202229`) with bold pastel labels for Expense, Income and Transfer.

### Screen updates

- **Activity & Insights**: Redesigned the summary area into a hero balance card with side-by-side Sky/Rose tonal cards and auto-sizing amounts. Updated transaction rows with `Tone`-colored rounded-square icon badges, refreshed chart colours, capsule-shaped trend bars (zero height for zero values), Sky-tinted Calendar and six-month trend panels, and `PaisaMark` empty states.
- **Accounts**: Added group-coloured rounded-square icon badges (`Cash`, `Bank`, `Credit card`/`Loan`, `Investment`/`Savings`), Sky-tinted account balance card with matching trend bars, and `48.dp` circular toolbar buttons. Dynamic colour is now hidden on Android versions below 12.
- **Entry editor**: Tinted the amount card by entry type (Rose for Expense, Lime for Income/Refund, Sky for others) and switched the number pad to circular keys with Sky operators and Rose backspace.
- **More, App lock, PC Manager & Support**: Added `Tone`-coded icon badges to More rows, `PaisaMark` headers on More and Unlock screens, Rose/Lime status cards on App lock, a Sky-tinted intro card in PC Manager, and a Lime-tinted Support Paisa card.

### PC editor

- Updated `style.css` to match the Pastel light palette and pure-black AMOLED dark palette.
- Replaced the purple hero banner with three tonal pastel summary cards (Sky, Rose, Lime) with dark-mode equivalents and `overflow-wrap: anywhere`.

### Tests

- Added `accentChangesActionsAndCardsInLightAndAmoled()` to verify distinct accent palettes, AMOLED pure-black backgrounds, `>= 4.5:1` contrast for primary and container pairs, and Dynamic fallback behaviour.
- Added `pastelCardsHaveReadableTextInBothThemes()` to verify `>= 4.5:1` text contrast across all `Tone` palettes in both light and dark modes.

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

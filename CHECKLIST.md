# Paisa 0.1 implementation and verification

This tracks capabilities against the public [Android guide](https://help.realbyteapps.com/hc/en-us/categories/360003093993-Android-User-Guide) and [Play listing](https://play.google.com/store/apps/details?id=com.realbyteapps.moneymanagerfree). No access to the original app's source, installed screens, or a personal backup was assumed. Entries in the verification column describe automated coverage. All phone workflows still require physical-device acceptance.

| Requested behavior | Implementation | Verification and open work |
|---|---|---|
| Fast transaction entry | Keypad, calculator, recent account and category combinations, autocomplete, dates, time, tags, notes, repeat, templates, save and add next | Arithmetic and rates tested. Time a template on phone to verify the five-second goal. |
| Journal | Swipe month, five views, search, date/account/category/type filters, edit, copy and bulk copy/delete | Check swipe, keyboard, small displays and selection state. No general bulk field edit. |
| Accounting | Derived opposing postings, fees, refunds, signed opening amounts and adjustments | Synthetic ledger, edits, refunds, deletion and 100,000 rows tested on JVM. No 100,000-row phone UI benchmark. |
| Accounts | Preset/custom account groups, hidden and excluded accounts, histories, manual adjustments and six closing balances | Debit, loan, investment and insurance are ledger groups. No securities valuation or linked debit card automation. Names are fixed once created. |
| Categories and tags | Add categories with emoji, parent, reorder, hide and search tags | Check on-device display and search. No automatic legacy category tree reconstruction. |
| Statistics | Interactive category donut, six-month bars, income and spending, date ranges | Check category filters, negative refund totals, and financial month boundaries. Trend bars use the full ledger. |
| Budget | Default category amount and month override, remaining allowance and progress | Verify account exclusions, subcategory rollups and overspending. No dedicated budget history chart. |
| Schedules and installments | Daily, weekly, monthly and yearly rules, end-of-month anchoring, exact INR installment split and cancellation | Leap day, remainder, completion and replay covered. Edit a schedule by cancelling and recreating. No early first-of-month display option. |
| Cards | Payment account, closing and payment days, automatic ledger transfer and deduction for recorded repayments | Tested partial payment. Verify closing-day boundaries against actual card statements. No independent statement reconciliation screen. |
| Currency | INR ledger, user-entered rates and original amounts, paise display switch | Conversion tests. No external rate feed or non-INR base ledger. |
| Productivity | Three quick-add actions on one configurable widget, receipts, reminders, coloured memo markers, themes, start view, carry-over and period settings | Check launcher updates, PIN, alarms and receipt permissions. No time-specific reminder preference. |
| Realbyte migration | Read-only copy, common SQLite and zipped SQLite aliases, Excel and CSV preview, duplicate markers, individual skipped rows, matching photo filenames | Synthetic mappings and CSV tested. Check storage units, currency IDs, paired transfers and source totals on an actual export. No validated support for proprietary containers or source schedules. |
| Excel | First worksheet import and single sheet export including fees and historical rates | Round-trip test in ArchiveTest. No legacy binary XLS or arbitrary workbook layout detection. |
| Backup | Private files, encrypted versioned ZIP with receipts, Android document picker and periodic writes | ArchiveTest covers encryption, tamper detection, truncation and wrong password. Check a clean-device restore, provider access and remote file availability. |
| Lock | PIN with salted PBKDF2, biometrics, background lock and screenshot protection | Verify PIN recovery expectations, wrong PIN, cancellation and activity switching. No independent security audit. |
| PC editor | Local TLS, fingerprint, single-use code, expiry, React table, editing, filtering, sorting, bulk deletion, Excel, category bars and account history | Strict TypeScript and simulated pairing, edit and delete tests. Test actual TLS, expiry, wrong credentials, network loss and session stop on phone. |

## Data model

The on-device Room database is `ledger.db`. The versioned schema in `app/schemas` is authoritative.

- **Tx** holds one financial event per ID with local ISO date/time, type, accounts, category, integer paise, fee, note, tags, photo reference and currency details. Postings are derived from the event so a transfer cannot persist just one leg. A fee produces its own balanced pair. Income, expense and equity are virtual counterparties. An account balance is opening paise plus its signed non-system postings.
- **Config** holds one JSON settings snapshot including accounts, categories, budgets, recurring rules, templates, memo text, display preferences and saved rates. The import and settlement ID set is kept out of the JSON column to avoid oversized SQLite rows.
- **Processed** holds source IDs and settlement markers for replay protection. All affected rows are committed within one Room transaction. The UI observes an immutable Book snapshot via StateFlow.
- **Files** hold private receipt copies by generated ID. Removal from an entry unlinks a photo. Unlinked copies, including discarded restore previews, can remain in app-private storage. Only linked files are included in backups.
- **Device settings** include PIN verification data, biometric opt-in, backup destination and a Keystore-wrapped backup secret. These are outside the portable backup.

The Kotlin application uses direct dependency construction, application-scoped state, SharedPreferences and an embedded NanoHTTPD HTTPS server. There is no separate Hilt graph, DataStore, Ktor service or per-screen ViewModel layer. The same ledger validation applies to phone and browser writes.

## Additional verification

Run `python3 tools/check_schema.py` to apply the exported Room schema to a disposable SQLite database. It interrupts a synthetic import with a duplicate primary key and checks rollback across all three tables. This checks the SQLite transaction boundary separately from the Android file-picker flow.

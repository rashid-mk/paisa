# Paisa

[![Release](https://img.shields.io/github/v/release/rashid-mk/paisa?include_prereleases&label=version)](https://github.com/rashid-mk/paisa/releases)
[![Platform](https://img.shields.io/badge/platform-Android%2010%2B-brightgreen)](https://github.com/rashid-mk/paisa/releases)
[![Build](https://img.shields.io/badge/build-Gradle%209.1-blue)](https://github.com/rashid-mk/paisa)
[![CI](https://github.com/rashid-mk/paisa/actions/workflows/ci.yml/badge.svg)](https://github.com/rashid-mk/paisa/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-MIT-green)](LICENSE)

A private, offline Android expense tracker with a local Wi-Fi PC editor. No login, no ads, no bank connections, no permanent server. Your data stays on your device.

## Support Paisa

The default Android build is free and open source. All features are available without payment. [Donate on Ko-fi](https://ko-fi.com/rashid_m) or open **More → Support Paisa → Donate on Ko-fi**. You can also [help without donating](SUPPORT.md). External links open outside the app. See the [privacy policy](PRIVACY.md).

The [F-Droid submission files](packaging/fdroid/) are in preparation. The project is not yet listed. If switching between differently signed builds, export and verify an encrypted backup first. Android blocks in-place updates signed by another key. Uninstalling erases local data.

## Highlights

- Four tabs: Activity, Insights, Accounts, More
- App lock with fingerprint/face, phone screen lock, or a 6-24 digit PIN
- Encrypted `.paisa` backups and scheduled backups to a document provider
- Import from Money Manager (SQLite, ZIP, Excel, CSV)
- Phone-hosted PC editor over HTTPS on your local network
- Home-screen widget, reminders, recurring entries, budgets, templates
- Material 3 with light/dark themes and multiple accent colours

## Download

1. Grab the signed APK from the [latest release](https://github.com/rashid-mk/paisa/releases/latest).
2. Install it on Android 10 or later.

Debug/QA builds install side-by-side as `dev.paisa.qa`. The app starts empty with Cash and Bank in INR.

## Features

### Ledger

- Entries: income, expense, transfer, fee, adjustment, refund
- Accounts, credit cards, transfers, budgets, templates, schedules, day notes, exchange rates
- Daily, weekly, monthly, calendar and total views
- Search across notes, tags, categories, accounts and amounts
- Bookmark frequent entries; copy, edit, delete, attach images
- Multi-select on long press

### Security

- App lock is independent of the backup password
- Biometrics (fingerprint/face) alone, phone screen lock fallback, or PIN fallback
- Rate limiting on wrong PINs
- Screenshot protection in release builds (QA debug builds allow screenshots)

### Backup and recovery

- Encrypted `.paisa` archive (ledger, settings, templates, schedules, images)
- Passphrase with at least 10 characters, stored only on device
- Scheduled backups via WorkManager (about every 6 hours, at most once a day)
- Restore preview before replacing data

### PC Manager

- Phone hosts an HTTPS editor on your private Wi-Fi
- Self-signed certificate with SHA-256 fingerprint verification
- Single-use pairing code, 5 attempts, 15-minute sessions
- Screen stays on while active; survives app switching

### Import from Money Manager

- SQLite, ZIP, Excel (.xlsx) and CSV/TSV
- Preview before commit; one Room transaction
- Duplicate prevention via source UID/hash

## Try it

1. In Accounts, add a credit card with a zero opening balance. Tap an account to review or adjust it. Enter amounts owed as negative opening balances.
2. From Activity tap +. Record 50,000 income in Bank, 250 for lunch from Bank, and a 5,000 transfer from Bank to Cash with a 10 fee.
3. Record a 2,000 expense on the credit card. Record a transfer from Bank to the card for 2,000. Expect Bank 42,740, Cash 5,000, card 0, spending 2,260 and net worth 47,740.
4. Bookmark a frequent expense while saving. Tap + and choose the starred entry to reuse it. Add the Paisa widget using the launcher. Set its colour under More, App preferences.
5. Tap an entry to edit, copy, delete or attach an image. Hold a row to select multiple entries. Search matches notes, tags, categories, accounts and amounts in the chosen period. Use Custom to cover more than one month.
6. Card settlement and recurring entries create records only. They never contact a bank. Automatic settlement starts on or after configuration and uses recorded payments to reduce the amount due. Check these manually before relying on them.

## Move from Money Manager

1. Keep a separate original backup, spreadsheet export and photo directory. Realbyte describes [device backups](https://help.realbyteapps.com/hc/en-us/articles/360042747934-How-to-backup-and-restore-data) and [photo export](https://help.realbyteapps.com/hc/en-us/articles/47441540474137-How-to-Backup-Restore-Money-Manager-Photos).
2. Choose More, Backups and transfers, Preview import. Select a file through the Android picker. SQLite is read from a temporary private copy in read-only mode. Recognized inputs: plain SQLite, ZIP containing a .sqlite or .db file, Excel .xlsx with the first worksheet named internally sheet1.xml, and UTF-8 comma/tab-separated text. Convert legacy .xls to .xlsx locally. Encrypted or undocumented containers may need the spreadsheet fallback.
3. The SQLite adapter uses common Android INOUTCOME, ASSETS and CATEGORY aliases informed by the [public parser](https://github.com/shubham1172/moneymanager-parser). Assumptions: Unix timestamps, major currency units, 0 for income, 1 for expense, 2-4 as transfer candidates with a destination. Soft-deleted rows are skipped. Some exports store paired transfers or amounts differently. Currency defaults to INR when no code is available. Unknown versions, opening balances and linked records need verification.
4. For spreadsheets, use Date (YYYY-MM-DD), Type (Expense, Income, Transfer, Adjustment, Refund), Account, Category, Amount in INR, To for transfers, optional Fee, Note, Tags, Time (HH:mm), Subcategory, PhotoName, Currency, Rate and Original. Use positive amounts except signed adjustments. Use a single row for each transfer. For other currencies include the original amount and historical INR conversion rate. Export an example from Paisa to see the layout.
5. Check each skipped row, every account and each month's income and expenses. New accounts start at zero. A balance correction can be entered as an adjustment, but first confirm the difference is entirely due to the missing opening balance. Check transfers and fees manually. The preview shows computed totals, not an independent assertion that the source matches. Discard it if unsure. Changes commit in one Room transaction only after confirmation.
6. Import the same source only once. A source UID or a hash plus occurrence counter prevents exact replays. Mixing formats or modified files can duplicate entries. Reusing an ID with changes can skip those edits. Use Match receipt files by name for matching filenames in transaction metadata. Separate photo tables, schedules, budgets and custom configuration are not automatically mapped.
7. Compare against Money Manager over a full financial month before switching. Do not remove your original records.

## Backup and recovery

Use More, Backups and transfers. Pick a unique passphrase with at least ten characters. Record it separately. Save a .paisa file to a different device or a trusted document provider. The encrypted archive includes the ledger, settings, templates, schedules, import markers and linked images. The app PIN, biometric preference, scheduled document grant and signing credentials are device-specific. CSV and Excel files are unencrypted. Treat them as sensitive.

For optional scheduled backups select a new document through the Android file picker. Google Drive requires an installed and signed-in provider supporting persistent write access and replacement. WorkManager checks about every six hours and writes at most once a day. Delivery time depends on Android. Verify the last successful date and the remote copy. Only one file is overwritten, so keep additional dated snapshots. Scheduled passphrases are protected by an Android Keystore key. Local Room data and photos use private app storage, without additional database encryption. The app lock controls the interface.

To restore on a clean phone, install Paisa, enter the original passphrase, choose Preview restore, verify balances and confirm replacement. First back up any newer ledger. Check receipts and schedules afterward and configure PIN and backups again. An incorrect password or damaged archive should fail before ledger replacement. There is no passphrase reset for encrypted files.

## PC Manager

Use a trusted private IPv4 Wi-Fi network. Open More, Connect a computer and start a session. Visit the displayed HTTPS URL on your computer. If the browser shows a privacy warning for the self-signed certificate, open Advanced and choose Proceed after you verify the SHA-256 fingerprint against the phone. Stop if it differs or you cannot verify it. Enter the single-use code. There are five pairing attempts. Keep the PC Manager screen open. Paisa keeps the phone screen on while a session is active, and the session stays open when you switch apps. Sessions end after 15 minutes, when you leave PC Manager, or when you stop manually. Reloading the browser requires a new session. Reload inside the editor to refresh records. After stopping, close the browser tab to clear the displayed data.

## Build and tests

Use OpenJDK 17, Android SDK Platform 37, Node.js 18+ and npm 9+. Set JAVA_HOME and ANDROID_HOME or configure sdk.dir in local.properties. The wrapper uses Gradle 9.1.0. AGP 9.0.1 warns that its tested compile SDK range ends at 36.1.

```sh
(cd pc && npm ci && npm test)
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

Gradle builds the PC editor from TypeScript. For an Android-only build, install the locked dependencies with `npm --prefix pc ci --omit=dev --ignore-scripts` before running Gradle. The release configuration reads a local PKCS12 keystore at `.signing/paisa.p12`, alias paisa, and the password from `.signing/pass`. Both files are ignored by Git. Back up this directory privately and separately from the source before moving the workspace. Losing it prevents in-place updates. With no key the release build is unsigned. Never publish the key or password.

See the [change log](CHANGELOG.md), [implementation notes and acceptance checks](CHECKLIST.md) and the [Room schema](app/schemas/dev.paisa.Vault/1.json).

## Project structure

```
app/        Android app (Kotlin + Compose)
pc/         PC editor (TypeScript + React)
```

## Documentation

- [Change log](CHANGELOG.md) - version history
- [Implementation notes and acceptance checks](CHECKLIST.md)
- [Room schema](app/schemas/dev.paisa.Vault/1.json)

## License

This project is licensed under the [MIT License](LICENSE).

## Contributing

This is a personal project. Issues and suggestions are welcome via GitHub issues.

## Notes

- App lock is independent of the backup password.
- Debug builds install as `dev.paisa.qa` and allow screenshots for synthetic data testing.
- Release builds block screen capture.

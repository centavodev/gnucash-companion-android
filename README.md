# GnuCash Companion for Android

A native Android app to view and edit your [GnuCash](https://www.gnucash.org/)
book from your phone — accounts, transactions, receipt OCR, and
month-by-month reports — while the book itself stays in the cloud.

No local book file, no import/export dance: the app opens the same
`.gnucash` file your desktop GnuCash uses, and every save is backed up
first.

> [!WARNING]
> **Keep desktop GnuCash closed while editing from the app.**
> GnuCash books are single files with no multi-writer locking. If desktop
> GnuCash has the book open and saves while (or after) the app edits it,
> one of the two versions will overwrite the other. The app checks the
> cloud revision before every save and refuses to overwrite a version it
> hasn't backed up — you'll be asked to reload or force-save — but the
> safe habit is simple: **close the book on the desktop before editing on
> the phone, and close/leave the app before reopening it on the desktop.**

## Opening your book

### Easiest: pick the file from your cloud app (no setup)

1. Make sure your book (e.g. `My Finances.gnucash`) is in Google Drive,
   Dropbox, OneDrive, or another cloud app installed on the phone.
   - Tip: if the book lives in Drive's **Computers** backup area
     (Drive for Desktop's "My Laptop" folder), move/copy it into
     **My Drive** first — Android's file picker can't see the Computers
     area.
2. In the app, tap **"Open book from Drive — no setup"** (Cloud tab).
3. Search for your book's name in the picker and select the plain
   `.gnucash` file — not a timestamped copy or a `.backup-…` file. The
   app warns you if the file you picked looks like a backup.
4. That's it. The cloud app handles login and sync, the app remembers
   the book and reopens it automatically on launch, and writes go back
   to the same cloud file. To switch books later, use the Cloud tab.

Backups on this route are timestamped copies kept on the phone in
`Android/data/io.github.centavodev.gnucashcompanion/files/backups` (visible in the Files
app), created before every save.

### Direct cloud connectors (optional)

For backups stored next to the book in the cloud, the app also has
direct API connectors. These need a one-time developer registration
because Google/Microsoft/Dropbox require every app to identify itself —
that's the registration the app's developer normally does once and ships
inside the app.

- **Google Drive API** — Google Cloud Console → enable Drive API →
  OAuth consent (External, yourself as test user) → create an **Android**
  OAuth client for package `io.github.centavodev.gnucashcompanion` with your signing key's
  SHA-1 → sign in from the app's Cloud tab. Full Drive scope is
  requested because the book pre-exists in Drive (`drive.file` only
  covers files the app itself created).
- **Dropbox** — dropbox.com/developers → create a Full Dropbox app with
  `files.metadata.read`, `files.content.read`, `files.content.write`,
  redirect URI `gnucashcompanion://oauth` → paste the App key in the app.
- **OneDrive** — entra.microsoft.com → app registration (personal
  accounts), redirect URI `gnucashcompanion://oauth`, permission
  `Files.ReadWrite` → paste the client ID in the app.
- **WebDAV** — Nextcloud/ownCloud/etc.: server URL, username, app
  password. No registration needed.
- **Folder picker** — any DocumentsProvider that offers folders
  (Nextcloud, local storage, …): pick the folder containing the book;
  backups are written into the same folder.

## Backups (constant, by design)

Every save — manual or autosave (~4 seconds after each edit, toggleable):

1. Checks the cloud revision. If the book changed since you opened it,
   saving stops and you're asked: reload the newest, or force-save yours.
2. Downloads the current cloud version and stores it as a timestamped
   backup (`BookName.backup-YYYYMMDD-HHMMSS.gnucash`) **before**
   overwriting anything.
3. Only then writes your edited book.
4. Prunes old backups beyond the keep-limit (default 50, configurable).

Rollback: rename a backup over the book in the cloud, or open the backup
in desktop GnuCash.

## Features

- **Accounts** — expandable/collapsible tree, search, hide zero-balance
  accounts, show/hide hidden accounts, long-press to hide an account or
  whole branch in the app only (the book is untouched). Parent balances
  are converted into the parent's currency using the book's own price
  database, and securities are valued at their latest stored price —
  the same numbers desktop GnuCash shows. Returning from an account
  restores your exact scroll position.
- **Transactions** — search, add/edit/delete simple two-split entries.
  Description autofill from book history: typing shows past
  descriptions, and picking one fills in its last category accounts and
  currency. Multi-split/trading transactions keep their splits read-only
  (description/date editable) so nothing gets mangled.
- **Photo receipts** — camera or gallery image → on-device ML Kit OCR
  reads the merchant, total (TOTAL DUE line preferred) and date,
  prefills the entry, and applies the merchant's last category from the
  book. Nothing leaves the phone.
- **Reports** — configurable, savable month-by-month reports: Income vs
  Expenses, Expenses/Income by category (top N + Other), custom account
  sets with optional cumulative view, and account balance over time.
  Choice of currency and 3–36 month period, bar chart, monthly table,
  CSV export/share.
- **Navigation** — the Android back gesture steps back one page at a
  time (transaction → account → account tree) and only exits from the
  main page. The last book reopens automatically on launch.

## Build

Requirements: JDK 17, Android SDK 34. Gradle 8.7, AGP 8.5.2,
Kotlin 2.0.20, Jetpack Compose Material 3, minSdk 26.

```sh
gradle assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

The APK is ~58 MB, mostly the on-device ML Kit OCR model.

## Notes & limitations

- Simple two-split transactions are fully editable; complex splits are
  protected (see above).
- An existing account's currency can't be changed in the app — use
  desktop GnuCash for that.
- Connector tokens are stored in the app's private storage.
- This is an unofficial companion, not affiliated with the GnuCash
  project. Your book is your money — the backup-before-every-save design
  exists so a bad edit is always recoverable, but keep your own backups
  too.

## Changelog

- **1.3.4** — Accounts page now scrolls as one: the cash-available
  card, search and filter chips scroll up and hide with the account
  list instead of staying fixed.
- **1.3.3** — Monthly-report table now fits the screen: the month
  column is fixed and each series shares the remaining width,
  right-aligned, instead of fixed wide columns scrolling sideways
  with the right column cut off.
- **1.3.2** — Wider monthly-report table columns with slightly
  smaller type, so amounts no longer cut off at the cents.
- **1.3.1** — Cumulative reports (net worth, balance trend, cumulative
  custom) now summarise with the latest month in the legend, table
  footer and CSV export instead of summing across months; flow
  reports keep their period total. Wider monthly-table columns so
  amounts no longer truncate.
- **1.3.0** — Transaction filters (type, period, min/max amount,
  combining with search), a Net worth report (assets, liabilities
  and net, cumulative, in the selected currency — accounts in other
  currencies are not converted), backup history in Settings with
  restore (the backup is validated and the current version backed
  up before anything is overwritten), and a new Ledger Mint launcher
  icon with a monochrome themed-icon variant.
- **1.2.0** — Hide balances (eye toggle in the header, or
  Settings → Privacy) masks every amount in the app. Long-press a
  transaction to duplicate it (prefilled, dated today) or save it as
  a template; templates are app-local favourites shown as chips in
  the entry sheet and managed in Settings — they are never written
  to the book.
- **1.1.4** — Reports chart legend now wraps to a second line instead
  of cutting off the last amount (Expenses) at the card edge. No data
  or sync behaviour changes.
- **1.1.3** — Chip rows now wrap to a second line instead of cutting
  off at the right edge: Accounts filter chips, Reports chips and
  saved-report name chips all fit fully on screen. No data or sync
  behaviour changes.
- **1.1.2** — Device-screenshot fixes: bottom-nav labels stay on one
  line ("Transactions" no longer wraps), account names get two lines
  and more width before truncating, the duplicate "Saved" pill is gone
  (manual Save appears only with unsaved changes), and lists scroll
  clear of the Transaction button. No data or sync behaviour changes.
- **1.1.1** — Ledger Mint layout now matches the design mockups: card
  lists with tinted avatars, cash summary hero card, pill search and
  filter chips, custom header with sync pill, redesigned account
  detail, transactions, entry sheet, reports, Book, Settings, About
  and conflict dialog, and every Material colour role pinned to the
  palette (no stock lavender surfaces). Refresh moved to the Book tab
  and still asks before discarding unsaved changes. No data or sync
  behaviour changes.
- **1.1.0** — Ledger Mint reskin: system light/dark theme (warm paper /
  green ink, switchable in Settings), rounded cards, tabular money
  figures, Settings gear screen with Appearance and About, Cloud tab
  renamed Book, labelled "＋ Transaction" button, Accounts cash summary
  and filter chips, month-grouped entries, and a full-height
  amount-first transaction sheet with From → To swap and sticky Add.
  No data or sync behaviour changes.
- **1.0.3** — Fixed Refresh sometimes not refreshing or crashing the
  app (after which it refreshed on reopen): the old book is now
  released before the refreshed one is parsed, parsing streams instead
  of holding the decompressed XML next to the DOM, out-of-memory is
  caught and reported instead of crashing, the cloud provider is asked
  to refresh its cached copy before reading, and a refresh that
  downloads the identical version says "already up to date" (with a
  Drive-sync hint) instead of silently re-parsing.
- **1.0.2** — Fixed the orange "Unsaved changes" banner sometimes
  getting stuck: an autosave that hit a newer cloud version or a
  transient failure now surfaces (reload/force dialog, honest banner
  text, bounded retry) instead of silently giving up; a save requested
  while another save/open is in flight is queued instead of dropped;
  and edits made while a save is uploading stay marked unsaved until
  they are actually saved.
- **1.0.1** — Description suggestions in the new-transaction editor are
  now filtered to previous transactions on the selected source (From)
  account; no suggestion is offered for a description never used on that
  account. Top bar: labelled manual **Save** button (highlighted when
  there are unsaved changes) and refresh/reload now asks before
  discarding unsaved changes.
- **1.0** — First public release.

## License

MIT — see [LICENSE](LICENSE).

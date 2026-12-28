# Cyzer Calendar FOSS

An offline-first Android calendar and agenda built with Kotlin and Jetpack Compose — part of the **Cyzer** suite alongside Cyzer Pass, Cyzer Gen and Cyzer Notes.

Cyzer Calendar keeps events, calendars and reminders in a local encrypted database. There is no account, no sync, no cloud and no telemetry. Every recurrence and holiday is computed on-device.

Current version: **1.3.0** (versionCode 4) · Android 7.0+ (`minSdk 24`) · `targetSdk 37`.

## Screenshots

| Month grid with holidays and colour-coded events, behind a Master PIN or fingerprint | Searchable agenda with filters and batch actions, plus multiple colour-coded calendars |
| --- | --- |
| ![Cyzer Calendar month grid with event chips and holiday markers, next to the Master PIN and fingerprint unlock screen](assets/screenshots/cyzer-calendar-month-unlock.png) | ![Cyzer Calendar agenda list with state filters, sorting and batch selection, next to the calendars drawer with Brazilian holidays](assets/screenshots/cyzer-calendar-agenda-calendars.png) |

## Key Security Properties

* **No network access:** `android.permission.INTERNET` is never declared. The app itself declares
  only notification, boot, biometric (including the legacy fingerprint permission) and
  exact-alarm permissions. WorkManager adds `WAKE_LOCK`, `FOREGROUND_SERVICE` and
  `ACCESS_NETWORK_STATE` to the merged release manifest; none of them grants network access.
* **Encryption at rest:** events, calendars and holidays live in a SQLCipher database. The database
  passphrase is a random 32-byte value generated with `SecureRandom`.
* **Key wrapping:** the database passphrase is stored in `EncryptedSharedPreferences`
  (AES256-SIV keys, AES256-GCM values) under an Android Keystore AES256-GCM master key.
  On API 28+ the app requests a **StrongBox**-backed key and falls back to the TEE-backed
  Keystore when the device does not provide one.
* **Optional app lock:** a Master PIN is stored as a BCrypt hash (cost 12), never in plaintext.
  Fingerprint/face unlock is a convenience gate over the PIN and is only offered once a PIN exists.
* **Brute-force resistance:** five failed PIN attempts trigger a persisted 60-second lockout that
  survives process death. A successful unlock resets the counter.
* **Auto-relock:** optionally locks again as soon as the app leaves the foreground.
* **Lock fallback:** if `EncryptedSharedPreferences` cannot be opened, the lock uses a private
  local preferences file instead; the PIN remains a BCrypt hash, never plaintext.
* **Screen capture:** release builds set `FLAG_SECURE`, which hides content from screenshots,
  screen recordings and the recents thumbnail. Debug builds leave it off for development.
* **Backup exclusion:** Android auto-backup is disabled (`allowBackup=false`). The only backups
  are explicit, passphrase-encrypted archives created by the user.
* **Recoverable startup:** if the encrypted database or its Keystore key cannot be opened, the app
  shows a recovery screen instead of crashing. Retry is non-destructive; resetting local storage is
  a separate, explicitly confirmed destructive action.

## Backups

Backups are created from **Settings → Data management** as a `.ccb` file:

* PBKDF2-HMAC-SHA256 with a fresh 16-byte salt and 120,000 iterations derives the AES-256 key.
* The payload is JSON encrypted with AES-256-GCM using a fresh 12-byte IV and a 128-bit tag.
* The file is Base64 and starts with the `CCBK` magic and a version byte.
* Export requires a passphrase of at least 8 characters.
* Import restores calendars and events and merges them by event UUID, so re-importing a backup
  updates existing entries instead of duplicating them.
* A wrong passphrase is reported inline while the import dialog stays open; the already-picked file
  can be retried without selecting it again.

The backup is not signed or keyed. GCM authentication detects a wrong passphrase or a corrupted
archive, and malformed files are rejected before any local data is touched.

## Features

* **Four views:** month grid, week timeline, day timeline and a searchable agenda/list view.
* **Month grid** with a mini-month/overview tab, holiday markers and compact event chips.
* **Fluid period navigation:** swipe horizontally on the month, overview, week and day views. The
  content follows your finger, then either slides out and the next period eases in with a soft
  spring, or springs back. A drag past about 28% of the width or a quick fling commits. The prev/next
  buttons use the same slide, and animations follow the system animation-scale setting.
* **Multi-day events** rendered as continuous span bars across weeks and months.
* **Direct manipulation:** drag events to another time or day and resize them from the edge in the
  week and day timelines. Tap an empty time slot to create an event at that moment.
* **Recurrence:** daily, weekly, monthly and yearly, with an "every N" interval and
  never / after-count / until-date endings. A single occurrence can be excluded, and editing a
  recurring event asks whether to change only that event or the whole series.
* **Multiple calendars:** create, rename, recolour from the suite palette, toggle visibility, and
  delete a calendar while moving its events to the default one. Each calendar carries its own
  default reminder lead time.
* **Local reminders:** per-event reminder override, inheritance from the calendar default, or
  reminders disabled. Notifications offer **Snooze** and **Done**, and alarms are re-registered
  after reboot, app update, clock changes and timezone changes. Exact alarms are used where the OS
  allows them and fall back to inexact scheduling otherwise.
* **Brazilian holidays, fully offline:** fixed national dates plus Carnaval, Good Friday and Corpus
  Christi derived from Easter Sunday (Meeus/Jones/Butcher). Official holidays and optional
  *pontos facultativos* are distinguished, including Dia da Consciência Negra from 2024 onward.
  Holidays can be shown or hidden.
* **Search, filter and sort:** search event titles, filter by state (Active / Draft / Archived) with
  horizontally scrollable chips, and sort by creation, next occurrence or recurrence frequency via
  a compact dropdown pill.
* **Batch actions:** tick events with the row checkbox, then archive or delete several at once with
  an undo snackbar. The compose button hides while a selection is active.
* **Settings:** Master PIN, fingerprint unlock, auto-relock, week-start day, encrypted backup
  export/import and a runtime English / Brazilian Portuguese switch in the navigation drawer.
* **Localized UI:** every string, notification and error is available in English and pt-BR.
* Shared Cyzer design language: dark obsidian surfaces, neon-green accent `#2EFC54`, rounded
  shapes, motion, bundled Inter and JetBrains Mono typography (SIL OFL 1.1) and a monospace wordmark.

## Project structure

```
app/src/main/java/com/cyzer/cyzercalendar/
  CyzerCalendarApp.kt              Application startup, SQLCipher load, storage + reminders
  MainActivity.kt                  Compose host, lock gate, storage recovery, navigation transitions
  data/
    holiday/BrazilianHolidayEngine.kt   Offline Brazilian holiday computation
    io/EncryptedBackup.kt               .ccb export/import (PBKDF2 + AES-GCM)
    local/db/                           Room database, migrations, storage state
    local/entity/                       Event, calendar and holiday entities
    local/dao/CalendarDao.kt            Queries for events, calendars and holidays
    recurrence/RecurrenceEngine.kt      Occurrence expansion and multi-day spans
    security/                           Keystore passphrase, PIN lock, lock settings
  notifications/                   AlarmManager scheduling, WorkManager roll-forward, receivers
  ui/
    components/                    Wordmark, header, checkbox
    screens/calendar/              Month / week / day / list views, editor, drawer, view model,
                                   PeriodSwipe.kt (finger-following period navigation)
    screens/lock/                  PIN and biometric unlock
    screens/settings/              Security, regional, backup and PIN dialogs
    theme/                         Cyzer palette, shapes and bundled typography
app/src/test/java/com/cyzer/cyzercalendar/
  RecurrenceEngineTest.kt          Daily/weekly intervals, count and until endings
  EasterTest.kt                    Easter, Carnaval, Corpus Christi, facultativo rules
  OccurrenceIndexTest.kt           Multi-day spans across week boundaries
  CalendarVisibilityTest.kt        Calendar visibility and default fallback
  SettingsViewModelTest.kt         Lock state and safe degradation on a corrupt store
  EncryptedBackupRoundTripTest.kt  .ccb encrypt/decrypt round trip and tamper detection
  PeriodNavigationTest.kt          Month/week/day period stepping and month-end clamping
```

## Requirements

* JDK 17 or newer (verified with JDK 21)
* Android SDK with `compileSdk 37` and platform 37 installed
* `minSdk 24` · `targetSdk 37`
* The bundled Gradle wrapper (Gradle 9.4.1)

## Building

```bash
cd CyzerCalendar
./gradlew assembleDebug      # debug build
./gradlew assembleRelease    # release build
```

Release builds are signed with the Cyzer suite key. See
[`RELEASE.md`](RELEASE.md) for the maintainer procedure.
Release builds are minified and resource-shrunk with R8 (`proguard-rules.pro` keeps the backup DTOs and serializers).

## Testing

```bash
./gradlew test
```

The 34 host-side tests cover recurrence expansion (intervals, count/until endings, unbounded
series), multi-day span indexing, the Brazilian holiday engine (Easter-derived dates, facultativo
classification, the 2024 Consciência Negra change), calendar visibility and default-calendar
fallback, lock/settings state persistence and graceful degradation when the preference store
throws, `.ccb` backup header validation (magic, minimum length and version) and encrypt/decrypt round
trips, and period navigation stepping.
`ExampleUnitTest` is a basic arithmetic smoke test. Six instrumentation tests under
`app/src/androidTest` cover the app package context, `LockManager` and `CalendarViewModel`
view-model helpers, and require a connected device or emulator.

## Icons

The **Cyzer Suite Icons** source SVGs for this app live in
[`assets/cyzer-suite-icons/`](assets/cyzer-suite-icons/):

* `cyzer-calendar-dark.svg` — dark variant used by the launcher icons
* `cyzer-calendar-transparent.svg` — transparent-background variant

## Download

The latest signed APK is published on GitHub Releases in the Cyzer
organization:

* [CyzerCorp/CyzerCalendar-FOSS · latest release](https://github.com/CyzerCorp/CyzerCalendar-FOSS/releases/latest)
* Asset: `CyzerCalendar-v1.3.0.apk`

[`CyzerCorp/CyzerCalendar-FOSS`](https://github.com/CyzerCorp/CyzerCalendar-FOSS) is a
read-only download mirror of
[`jorgeh-nemesis/CyzerCalendar-FOSS`](https://github.com/jorgeh-nemesis/CyzerCalendar-FOSS).
Branches, tags and releases are synced automatically by
[`mirror.yml`](.github/workflows/mirror.yml); issues and pull requests are
handled in the canonical repository. See [`docs/MIRROR.md`](docs/MIRROR.md).

Cyzer Calendar requires Android 7.0 or newer (`minSdk 24`). If you previously
installed a debug build, uninstall it before installing the release APK;
debug and release builds use different signing keys.

## Verifying the APK

Each release includes `SHA256SUMS.txt` and is signed with the Cyzer suite
release key. Its certificate fingerprint is:

`57:AD:4C:6E:22:75:2E:D4:99:CF:37:D5:AD:FF:8F:06:6F:90:08:68:AE:EE:FF:94:3B:A2:34:87:5F:B2:0A:5C`

Verify a download:

```bash
sha256sum -c SHA256SUMS.txt
apksigner verify --print-certs CyzerCalendar-v1.3.0.apk
```

The certificate digest printed by `apksigner` must match the fingerprint above.

## Maintainer

Developed and maintained by **Cyzer**.

* Website: [cyzer.com.br](https://cyzer.com.br)
* Source / Issues / Pull requests: [jorgeh-nemesis/CyzerCalendar-FOSS](https://github.com/jorgeh-nemesis/CyzerCalendar-FOSS)
* Downloads: [CyzerCorp/CyzerCalendar-FOSS](https://github.com/CyzerCorp/CyzerCalendar-FOSS) (read-only mirror)
* Mirror runbook: [`docs/MIRROR.md`](docs/MIRROR.md)

## License

Mozilla Public License 2.0 (MPL-2.0), see `LICENSE` for details.

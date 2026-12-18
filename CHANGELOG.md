# Changelog

All notable changes to Cyzer Calendar are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed

- `.ccb` import now validates the format version byte and runs the calendar/event merge in a
  single Room transaction.
- README now documents `FLAG_SECURE` as a v1.0.0 limitation planned for a future release, and test
  documentation now matches the 27 host-side tests plus 6 instrumentation tests.
- Removed unreferenced sample backup XML files.

## [1.0.0] - 2026-12-15

### Added

- First signed FOSS release of Cyzer Calendar.
- Month, week, day and agenda views with drag-to-reschedule and edge-resize.
- Daily, weekly, monthly and yearly recurrence with interval and ending rules,
  single-occurrence exclusions and whole-series editing.
- Multiple calendars, per-calendar reminder defaults, snooze/done
  notifications, and reboot/update/timezone alarm recovery.
- Offline Brazilian holiday engine, including Easter-derived dates and
  *pontos facultativos*.
- SQLCipher-encrypted local database and passphrase-encrypted `.ccb` backup
  export/import with UUID-based merge.
- Optional Master PIN, biometric unlock and auto-relock.
- English and Brazilian Portuguese interfaces.
- Cyzer Suite Icons dark launcher icon plus dark and transparent source SVGs
  under `assets/cyzer-suite-icons/`.
- Signed release APK published with `SHA256SUMS.txt`.

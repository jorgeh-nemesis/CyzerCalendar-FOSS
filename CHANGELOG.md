# Changelog

All notable changes to Cyzer Calendar are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.1.0] - 2026-12-23

### Added

- Animated period navigation: month, overview, week and day content now follows the finger on
  horizontal swipes, commits on a 28% drag or a fling with a slide-out / spring slide-in, and
  springs back otherwise. The prev/next buttons share the same slide and the month label slides in
  the swipe direction. Animations honour the system animation scale.
- Bundled Inter and JetBrains Mono typography (SIL OFL 1.1) per Cyzer identity v3.0.
- `FLAG_SECURE` in release builds: content is hidden from screenshots, screen recordings and the
  recents thumbnail.
- Round-trip and period-navigation unit tests (34 host-side tests in total).

### Changed

- Release builds are now minified and resource-shrunk with R8.
- The navigation drawer opens only from the menu button, so horizontal swipes are reserved for
  period navigation; tapping beside the open drawer closes it.
- Week and day event move/resize use vertical-only drag detection so horizontal swipes pass through.
- `.ccb` encryption is split into byte-level helpers; the file format is unchanged.

### Fixed

- `.ccb` import now validates the format version byte and runs the calendar/event merge in a
  single Room transaction.
- Test documentation now matches the host-side and instrumentation test suites.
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

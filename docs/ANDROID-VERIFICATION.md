# Android verification

## Original 0.5.0 release (29 October 2026)

The original signed release completed 19 JVM tests and 13 Android 15 emulator instrumentation tests. Coverage included fresh shuffle orders, preserving current duplicate occurrence and position, state restore, shuffled queue dragging, folder-cover backup interoperability, membership toggles and document deletion. Android lint reported zero errors (33 warnings).

Installing the signed 0.5.0 APK over 0.4.0 preserved the synthetic test library and local device index. APK signature checks confirmed the same certificate as earlier Android versions. Existing release archives retained their original checksums.

Earlier emulator/manual checks covered background playback after Recents dismissal, playback controls and queue gestures, fixed player bounds, artwork crop/zoom, manual scans and backup import/export. These are historical release checks; publishing to GitHub does not rebuild or retest those APKs on physical hardware.

## Repository migration (30 October 2026)

The Android project was isolated from the Windows workspace. Production Java/resources are copied unchanged. Synthetic backup fixtures are now included under test/fixtures; JVM round-trip outputs go to temporary directories instead of alongside fixtures. No real library or signing secrets are included.

All six original APKs are checked for application ID, versionName/versionCode, minimum API, SHA-256 and the same signing certificate before upload. Repository build checks and upload verification are recorded below when completed.

## Scope

The user has confirmed core background playback, scanning and backups on their phone. Device-specific Bluetooth/call interruptions and Samsung battery policies are not exhaustively tested. The build targets API 36 with minimum API 26. The original release regression environment was an Android 15/API 35 emulator.

Force stop and Android's explicit media-service Stop action stop playback. That differs from swiping the activity out of Recents, which leaves active playback running.

## Standalone checkout result

On 30 October 2026, the independent repository passed all **19 JVM tests** (zero failures, zero skips), Android lint (zero errors; 31 warnings), and debug APK assembly using the installed JDK 17/Gradle 8.13/SDK 36 toolchain and existing dependency cache. Production Java and resources were compared byte-for-byte with the original 0.5.0 working tree and matched. Emulator tests were not rerun for this documentation/test-fixture migration; the original 0.5.0 instrumentation results above remain the release evidence.

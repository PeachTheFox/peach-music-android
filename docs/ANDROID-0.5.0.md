# Peach Music for Android 0.5.0

## Changes

- Turning shuffle off and back on generates a fresh playback order every time.
- With at least two queue occurrences, the new order differs from the immediately previous shuffle order.
- Reshuffling preserves the current occurrence, position and playing/paused state, including duplicate tracks.
- The change applies to both player sizes and media-controller commands. Reopening alone restores the saved order without reshuffling.
- Retains shuffled-queue dragging and all earlier features; backup format remains version 1.

## Install

Download **Peach-Music-0.5.0-Android.apk** from this release's Assets and open it on Android 8.0 or newer. Install over an existing Peach Music installation to retain its library and folder access. The application ID and signing certificate are unchanged across all six archived versions.

Backups contain library metadata and artwork; copy your music separately. Uninstalling removes private library data and local safety backups.

## Archive and source

This is the original signed 0.5.0 APK released on 29 October 2026. The v0.5.0 tag contains the Android source snapshot, with repository-local test fixtures and build documentation. Production Java/resources are unchanged from the original working source. Signing keys are not included; the attached original APK was not rebuilt for this GitHub upload.

Version code: **6**. APK size: **1,155,178 bytes**. APK signature and version metadata were verified during migration to GitHub.

SHA-256:

```text
e84da54f10ddaf314d9170afda1d022819d60468a426a4d283c6176ba6a2db61
```

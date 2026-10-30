# Peach Music for Android 0.3.0

## Changes

- Equalizer-style playing indicators on track and queue covers, with static indicators while paused.
- Add/remove playlists checklist with membership checkmarks on covers and immediate add/remove toggles; Favorites stays synchronized.
- Short slide/fade transitions for tab and player-track changes, respecting disabled system animations.
- Delete from device and library now removes the actual linked audio after confirmation, then removes library/playlist/queue references.
- Deletion checks file identity and provider permissions, handles known duplicate copies, and retains library entries if deletion fails.
- Backup format remains version 1; backups contain metadata and artwork, never audio.

## Install

Download **Peach-Music-0.3.0-Android.apk** from this release's Assets and open it on Android 8.0 or newer. Install over an existing Peach Music installation to retain its library and folder access. The application ID and signing certificate are unchanged across all six archived versions.

Backups contain library metadata and artwork; copy your music separately. Uninstalling removes private library data and local safety backups.

## Archive and source

This is an original archived APK. Its historical source snapshot was not retained. The matching Git tag contains release documentation and checksum records only; GitHub’s automatically generated Source code archives for this tag are not buildable app source. The current Android source starts at v0.5.0.

Version code: **4**. APK size: **1,153,578 bytes**. APK signature and version metadata were verified during migration to GitHub.

SHA-256:

```text
31171c74048070101953093b1ed1ef54318f7daf758aa210a56e44480d6136db
```

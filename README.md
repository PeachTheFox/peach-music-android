# Peach Music for Android

A small, offline music player for local audio, with a dark peach/pink interface and portable library backups shared with [Peach Music for Windows](https://github.com/PeachTheFox/peach-music-windows). Android 8.0 (API 26) or newer. No account, network connection or Internet permission is required by the app.

**[Download Android 0.7.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.7.0)** · [All releases](https://github.com/PeachTheFox/peach-music-android/releases) · [User guide](docs/ANDROID.md) · [Build from source](android/README.md)

## New in 0.7.0

When restoring a backup, choose **Show as missing** to keep entries or **Ignore missing files** to omit unmatched tracks from the library and playlists.

## Features

- Read music directly from one or more selected folders, with manual scanning and no duplicate music storage. MP3 is the primary format; WAV, FLAC, M4A and other supported formats also work.
- Tracks, Playlists and Folders tabs; search and sorting; Favorites with synchronized heart buttons.
- Editable titles, artists and albums stored in the library. Custom track, playlist and folder covers with cropping and zoom.
- Manual drag ordering for playlist tracks, playlists and folders, enabled with a reorder button.
- Compact and full players with seek, previous/next, shuffle, repeat and playlist membership controls. Playing indicators and short UI transitions.
- A draggable queue that shows the actual shuffled order and supports duplicate track occurrences. Each off/on shuffle toggle creates a fresh order without interrupting the current track.
- Background playback, media notifications and headset controls. Active playback continues after swiping the app out of Recents. Reopening reconnects to playback; after the service stops, saved playback state restores paused.
- Add/remove playlists through a cover checklist. Confirmed Delete from device and library removes the audio itself as well as its library entries.
- Cross-platform `.peachbackup` archives for library metadata, Favorites, playlist/folder order, sort preferences and covers. Restore offers both missing-file options and a local safety backup.

## Install and start

1. Open the latest release, download its `.apk` asset and open it on your phone. Allow installation from your file manager if Android asks.
2. Install over an existing version to retain its data; do not uninstall first.
3. Put your music in a phone folder. In Peach, use **Folders → Choose music folder**, grant access, then tap **Scan now**. Repeat for more locations.
4. To transfer organization from Windows, copy the exact same audio files and restore a `.peachbackup` through **Settings → Restore backup**. Paths and filenames may differ; tracks are matched by file-content SHA-256.

The 0.5.0 APK is **1,155,178 bytes (about 1.16 MB)**. Allow roughly **5–15 MB** initially when installed; artwork, library metadata and local backups add to this. Your music remains in its selected folders.

## Backups and local data

Audio is never embedded in a backup. Metadata edits do not rewrite audio tags. The Android playback queue, resume position and folder permissions are local device state, separate from portable library backups. Use Windows 0.3.0 or newer to preserve folder covers; Windows 0.4.0 supports all current shared library features.

Restore replaces library organization after validation and offers a local safety copy first. Tracks kept with **Show as missing** can reconnect on a later scan. Export important backups outside the app before uninstalling. Library backups cannot recover audio deleted with **Delete from device and library**.

## Versions

| Version | Main change |
| --- | --- |
| [0.7.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.7.0) | Choose how to handle missing files on restore |
| [0.6.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.6.0) | Playlist context and RGB accent colors |
| [0.5.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.5.0) | Fresh shuffle on every off/on toggle |
| [0.4.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.4.0) | Queue reflects and edits the actual shuffle order |
| [0.3.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.3.0) | Playing indicators, playlist membership toggles, animations, file deletion |
| [0.2.1](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.2.1) | Playlist covers in the playlist chooser |
| [0.2.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.2.0) | Stable player layout, draggable queue/collections, folder covers |
| [0.1.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.1.0) | Initial Android release |

Each release contains its original signed APK, SHA-256 checksum, version record and release notes. Older APKs were not rebuilt. Historical tags v0.1.0 through v0.4.0 contain release records only because their source snapshots were not retained. **Buildable Android source history starts at v0.5.0.** Future changes will use new commits, tags and minor versions; existing releases are preserved.

## Development

The native Java/Gradle app is in [`android/`](android/). See [build and architecture instructions](android/README.md), [verification](docs/ANDROID-VERIFICATION.md) and [release policy](docs/RELEASES.md). The Windows app is maintained separately.

Signing keys, signing passwords, personal libraries, music files and local SDK configuration are excluded. The two checked-in backup fixtures contain synthetic test metadata and test artwork only.

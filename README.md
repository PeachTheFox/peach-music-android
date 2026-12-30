<p align="center">
  <img src="android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="">
</p>

<h1 align="center">Peach Music for Android</h1>

<p align="center">Play music straight from the folders you choose. No account or internet permission required.</p>

<p align="center">
  <strong><a href="https://github.com/PeachTheFox/peach-music-android/releases/download/v0.8.0/Peach-Music-0.8.0-Android.apk">Download 0.8.0 · APK · 1.16 MB</a></strong><br>
  Android 8.0+ (API 26)
</p>

<p align="center">
  <a href="docs/ANDROID.md">User guide</a> ·
  <a href="https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.8.0">Release notes and checksums</a> ·
  <a href="android/README.md">Build from source</a> ·
  <a href="https://github.com/PeachTheFox/peach-music-windows">Get Peach for Windows</a>
</p>

## Start listening

1. Open the downloaded APK. Allow installation from your file manager if Android asks. To update, install over your existing copy to keep your data.
2. Open **Folders → Choose music folder** and grant access. Tap **Scan now**. Repeat for each folder you want to include.
3. Pick a track. Playback continues in the background with notification and headset controls.

Peach reads files in place. **Delete from device and library** deletes the original audio after confirmation. Export a backup outside the app before uninstalling.

## Make the library yours

| | What you can do |
| --- | --- |
| Library | Search tracks, mark Favorites and drag playlists and folders into order. |
| Artwork | Crop covers for tracks, playlists and folders. Edit titles, artists and albums without changing audio tags. |
| Playback | Switch between compact and full players, shuffle or repeat, and rearrange the queue in playback order. |

Start with MP3, WAV, FLAC or M4A. Other formats depend on your device.

## Move between Android and Windows

Export a `.peachbackup` and copy your audio files separately. Scan or import the files on the other device, then restore the backup. Peach matches identical audio by file contents, even if names and paths change.

Backups include metadata, artwork, Favorites, playlists, folder order and sorting preferences. **They contain no audio** and cannot recover deleted files. Keep them private. The queue and resume position stay on each device.

Restore replaces your library organization. Save a safety copy first, then choose how to handle missing audio.

- **Show as missing** keeps entries and playlist memberships so you can reconnect files later.
- **Ignore missing files** leaves unmatched tracks out of the restored library and playlists.

Use Windows 0.3.0 or later to preserve folder covers.

## Versions

| Version | Main change |
| --- | --- |
| [0.8.0](https://github.com/PeachTheFox/peach-music-android/releases/tag/v0.8.0) | Start the full playlist from a search result |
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

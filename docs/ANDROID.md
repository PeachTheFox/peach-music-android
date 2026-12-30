# Peach Music for Android

## Install and start

1. Copy the latest `Peach-Music-0.8.0-Android.apk` to your phone and open it. Allow installation from your file manager if Android asks. Install over your existing version to keep its library and folder permissions.
2. Copy your music into one or more folders on the phone. Peach reads these files directly and does not duplicate them.
3. In Peach, open **Folders → Choose music folder**, select a folder and grant access. Repeat for other folders if needed.
4. Tap **Scan now**. Choosing a folder and opening the app never initiate a scan automatically.
5. To bring over your PC organization, export a `.peachbackup` from Windows, copy it to the phone, then choose **Settings → Restore backup**. Choose **Show as missing** to keep entries for later reconnection, or **Ignore missing files** to restore only tracks with matching audio in your selected music folders.

Android 8.0 or later is required. The same APK supports ARM and x86 devices; it does not bundle native audio codecs. MP3, WAV, FLAC, M4A and other Media3/platform-supported audio formats are accepted.

The 0.8.0 APK is **1.16 MB** (1,157,194 bytes). For comparison, Android 15's storage screen measured **3.06 MB for the installed 0.1.0 app**, or **3.54 MB including its small test library and cache**. Allow roughly **5–15 MB initially** on your phone; artwork, library metadata and local safety backups increase this over time. Music stays in your selected folders and is not duplicated. Installed size varies with the device and Android version.

## Library and playback

- Tracks, Playlists and Folders tabs, pinned search, and a persistent compact player.
- Tap a track's cover or title to play the displayed list from that track. Tap the compact player's background to expand it; swipe the large player downward or use its top arrow to minimize.
- The compact player contains shuffle, previous, play/pause, next, repeat and queue, with a heart beside the track details. The large player has Like, Queue and Add/remove playlists above its seek bar and transport controls. Phone volume uses Android's volume controls.
- The large player reserves three title lines and one each for artist and album. Long text is truncated; the controls stay in the same position as tracks change.
- **Delete from device and library** permanently deletes the linked audio file and removes the track from playlists and the queue, after confirmation. If several known copies exist, the confirmation lists them. The file’s content and delete access are checked before deletion; a failed permission check keeps the library entry. Existing folders may need to be selected again once to grant write access.
- Titles, artists, albums and custom covers are editable through the track menu. Cover editing supports cropping, dragging and pinch zoom. Edits stay in Peach and its backups; original audio bytes are never changed.
- Favorites behaves like a playlist. New additions are prepended. Playlists have manual/date/title/artist/album/duration views; sorting a view keeps the saved manual order.
- **Add/remove playlists** shows covers, track counts and folder names. A checkmark on the cover means the track is already included. Tap a row to add or remove membership immediately; the chooser stays open until Done. Favorites uses the same checklist and stays synchronized with the heart.
- The current track has equalizer bars over its cover in track lists and the queue. Bars animate during playback and remain still while paused. Only the current occurrence is highlighted if a track appears repeatedly in the queue.
- Tab and player-track changes use a quick, small slide and fade. These transitions and the equalizer respect Android’s disabled-animation setting.
- Enable the six-dot reorder button inside a playlist before dragging its tracks. Reordering is disabled when opening a playlist and while filtering it.
- Enable the top reorder button in Playlists or Folders to drag cards by their six-dot handles; tap the checkmark to finish. Folder covers support cropping and zooming. The Folders tab also lists selected music locations.
- The queue shows the actual playback order, including shuffle. Tap a row to play that occurrence; use × to remove it, or drag its handle to change playback order. Shuffled drags preserve the current track and its position. Play next inserts directly after the current track in either mode; Add to queue appends to the displayed order. Queue changes do not modify saved playlists.
- The exact shuffle order is saved on the device, including manual queue changes. Reopening after the playback service stops restores that order and position paused. Repeat-track/queue does not duplicate rows in the queue.
- Turning shuffle off and back on generates a new order, without restarting or seeking the current track. With two or more queue occurrences, it cannot repeat the immediately previous shuffle order. This works from either player and media-controller shuffle commands; reopening alone preserves the saved order.
- Active playback continues with the screen off and after swiping Peach out of Recents. Media notifications and headset controls use Android's media session. Audio focus and headphone-disconnect behavior use Media3's standard handling.
- Reopening reconnects to ongoing playback. After the app process has stopped, its saved queue/position returns paused. Position is checkpointed every five seconds and on playback events.

## Backups

Use **Settings → Export backup** to choose an external destination. The format is the same as Windows: metadata, Favorites, playlist folders, order, sort preferences and artwork, with no music files or device paths.

Android 0.2.0 and later export folder covers. Windows 0.3.0 preserves them in both directions, including artwork used only by a folder. Use Windows 0.3.0 or later for these transfers; old Windows 0.2.0 discards folder covers on restore.

Restore validates the entire archive and verifies known local audio by SHA-256 before offering replacement. **Show as missing** retains unmatched tracks for later reconnection. **Ignore missing files** checks your selected music folders and omits tracks without matching audio from the library and playlists. **Save a local backup first** is enabled by default. Restore stops if it cannot create the requested safety backup.

Safety copies can be restored or saved externally through **Settings → Local safety backups**. They live in private app storage, so export any copies you want to keep before uninstalling. Uninstalling Peach does not delete music in your selected folders. The explicit **Delete from device and library** action does. Library backups cannot recover deleted audio.

## Build and validation

Build instructions and architecture are in `android/README.md`. Preserve `android/peach-release.jks` and the private `android/signing.properties` for future updates; neither belongs in a published package or source repository.

Android 15 emulator testing covers the shipped release's playback and document-picker workflows; see [verification results](ANDROID-VERIFICATION.md). Samsung S25 Ultra / Android 17 / One UI 9 hardware-specific behavior has not been tested on a physical device. Android Force stop and the system's explicit media-service Stop action stop playback; Recents dismissal is handled separately.

## Android 0.6.0

The full player shows the source playlist below NOW PLAYING. Settings → Accent color provides RGB sliders, preview, Apply, Cancel and Reset. Accent preferences stay on this device.

## Playlist search

When you search inside a playlist and play a matching track, playback starts there and continues through the full playlist. The search still filters what you see. Search in Tracks still queues the matching tracks.

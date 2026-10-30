# Build Peach Music for Android

Use JDK 17, Gradle 8.13 (the included wrapper), Android SDK platform 36 and Build Tools 35.0.0. The Android Gradle Plugin is pinned to 8.13.2. Android Studio can open this directory directly.

Set JAVA_HOME to your JDK and ANDROID_HOME to your SDK, or provide sdk.dir in an untracked local.properties file here. The first build downloads dependencies and requires Internet access; the app itself has no Internet permission.

From this directory on Windows:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

On Linux/macOS:

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The debug APK is in app/build/outputs/apk/debug/. Its application ID is app.peach.music.debug, so it can coexist with the signed release. JVM tests include the synthetic Windows backup fixtures from ../test/fixtures/ and require no Windows app or Node.js setup.

With an isolated emulator running:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

Instrumentation tests reset the debug app's library. The system-document-picker test expects an English Android 15/API 35 emulator; use a disposable test device. See [verification](../docs/ANDROID-VERIFICATION.md) for the previously completed release checks and repository migration checks.

## Signing and releases

For a signed release, copy signing.example.properties to signing.properties and fill it locally using the existing private signing key. Neither the real properties nor the key may be committed. APK updates must keep the same key and application ID as the installed app. A newly generated key cannot update an existing signed installation.

```powershell
.\gradlew.bat :app:assembleRelease
```

The original key is intentionally absent from this repository. Debug builds do not require it. After bumping to the next minor version and incrementing versionCode, verify the new build and run the packaging script from the repository root. Read [release policy](../docs/RELEASES.md) first.

## Architecture


- `Store` owns portable library metadata and a separate local mapping of SHA-256 IDs to persisted Storage Access Framework URIs. Only explicit Scan actions traverse folders. Music is neither copied nor rewritten. Explicit confirmed deletion uses DocumentsContract to delete known audio copies before removing their library entries. Folder access includes persisted read/write grants when available.
- `BackupCodec` reads/writes the desktop's version-1 `.peachbackup` format. ZIP entries are bounded, paths are constrained, hashes verified and metadata validated before replacement. Backups contain metadata and artwork, never music or Android URIs.
- `PlaybackService` owns ExoPlayer and the media session. The Activity only connects a controller. `stopWithTask=false` and `onTaskRemoved` leave active playback running. Calls/audio focus and becoming-noisy events use Media3's platform handling. Force stop and Android's explicit service Stop action remain authoritative.
- Playback queue, current occurrence, position, exact shuffle permutation and repeat are saved on events and every five seconds. The queue traverses Media3's timeline in playback order, mapping visible rows back to player indices. Shuffled drags update the service's shuffle permutation without restarting audio. Each off-to-on shuffle toggle generates a new permutation, differing from the previous permutation whenever at least two occurrences exist. Restore happens before registering that listener so reopening keeps the saved order. A stopped process reopens paused; an existing service keeps playing.
- The UI uses native Views, RecyclerView/ItemTouchHelper, asynchronous artwork decoding, explicit reorder modes for tracks/playlists/folders, system document pickers, and a local crop view. The Add/remove playlists checklist includes artwork, membership checkmarks, track counts and folder names. Cover equalizers follow actual playback state; short view transitions respect disabled system animations.
- Safety backups live in private app storage and can be restored or saved externally from Settings. Uninstalling removes private app data, so export any backups you want to keep first.

The target API is 36; newer Android versions run the app using Android's compatibility behavior. Android 17 / One UI 9 device-specific behavior still requires testing on the actual phone.

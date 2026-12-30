# Android 0.8.0 verification

All 19 JVM tests passed and lint reported zero errors. An Android 15 emulator test confirmed that selecting the only visible search result starts the full playlist at the selected track. The signed 0.8.0 APK installed over 0.7.0 using the same signing certificate.
# Android 0.7.0 verification

All 19 JVM tests passed and lint reported zero errors. The signed APK installed over 0.6.0 on the Android 15 emulator using the existing signing certificate. Restore checks through the system file picker confirmed both missing-file options in playlists and Favorites. Ignore matched audio copied into a selected folder before a manual scan, omitted a missing track and kept the order of the remaining tracks.

# Android 0.6.0 verification

All 19 JVM tests passed; lint reported zero errors. Signed release assembly passed. The release retains the existing signing certificate. The signed APK installed over 0.5.0 on the Android 15 emulator with the test library retained. Emulator checks verified RGB Apply persistence across activity recreation, Reset, and the source playlist label after browsing to Tracks. Physical-phone checks have not been performed for this version.

# Android project

This repository contains Peach Music for Android. The independent Windows source is maintained separately.

Read `docs/RELEASES.md` before packaging. Every delivered update uses the next minor version (after 0.5.0 comes 0.6.0) and a strictly higher Android versionCode. Preserve application ID `app.peach.music` and the original signing identity.

Never replace a published APK, release directory, tag or release asset. Keep signing keys, signing.properties, local SDK paths, music and personal libraries out of Git. Historical tags before v0.5.0 contain release records only; do not invent old source snapshots.

Use the Gradle build in `android/`. Run relevant JVM tests and lint for source changes, and the playback instrumentation tests on an isolated emulator for playback/service changes. Debug uses application ID `app.peach.music.debug`; instrumentation tests reset its library.

Keep repository descriptions and download instructions independent of repository visibility. Do not change visibility unless the user requests it. Documentation-only corrections can be committed without rebuilding the app or moving an existing release tag.

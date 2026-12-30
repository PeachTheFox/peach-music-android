# Android release policy

Every delivered update uses a new minor version and a higher Android versionCode. After 0.5.0/code 6, the next release is 0.6.0/code 7. The historical 0.2.1 release is preserved as originally delivered.

Never replace or delete a published APK, tag, checksum, release asset or release directory. Keep application ID app.peach.music and the original signing identity so updates retain the installed library. Signing material stays outside Git.

## Prepare a new version

1. Change versionName/versionCode in android/app/build.gradle; keep About/build documentation consistent.
2. Add docs/ANDROID-<version>.md and update README.md, docs/ANDROID.md and docs/ANDROID-VERIFICATION.md.
3. Run the relevant unit tests, lint and emulator regression checks. Build and verify the signed release APK, then test an update installation with synthetic data.
4. From the repository root, run `python scripts/publish-android-release.py --check`, then `python scripts/publish-android-release.py`. The script checks the next minor version, increasing versionCode and built APK metadata, and refuses an existing release directory.
5. Commit the Android source, documentation, version record and checksum. APKs are ignored by Git and belong in release assets. Tag the exact verified source commit as v<version> and push it.
6. Create a new GitHub Release for that tag. Attach the signed APK, SHA256.txt, release.json and release notes. Verify the uploaded asset's checksum before marking it latest.

Existing release/android/<version>/ metadata records establish the immutable version history even in a fresh clone. Original APKs can be downloaded from their GitHub Releases. Do not force-move an old tag or replace its APK to fix a release; deliver the next version.

## Imported history

The repository was created after Android 0.5.0. Original APKs for 0.1.0, 0.2.0, 0.2.1, 0.3.0, 0.4.0 and 0.5.0 were preserved and uploaded unchanged. Each was checked for app ID, version code/name, minimum API, signing certificate and SHA-256.

Tags before v0.5.0 contain archive records, not historical application source. Their GitHub-generated Source code ZIP/tar archives are documentation-only. Buildable source history begins at v0.5.0; production Java and resources match the existing 0.5.0 working source, with test-fixture paths adapted for this independent repository.

# Synthetic backup fixtures

- desktop.peachbackup was exported by the Windows interop test with three generated WAV track identities, edited Unicode metadata, a test folder, Favorites and the test icon.
- desktop-030-roundtrip.peachbackup extends this with generated emulator audio identities, a Mobile mix playlist, an Evening folder and test artwork. It exercises Windows/Android folder-cover round trips.

Both archives contain only manifest.json and artwork. They contain no music, real user library, filesystem paths, credentials or Android document URIs. JVM tests read these files and write their round-trip outputs into temporary directories.

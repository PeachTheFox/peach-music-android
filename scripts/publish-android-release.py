"""Publish a new Android release without ever replacing an existing release folder."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def publish(check_only=False):
    config = (ROOT / "android/app/build.gradle").read_text(encoding="utf-8")
    version = re.search(r"versionName\s+'([^']+)'", config).group(1)
    code = int(re.search(r"versionCode\s+(\d+)", config).group(1))
    if not re.fullmatch(r"\d+\.\d+\.0", version):
        raise ValueError("Delivered updates must use a new minor release, such as 0.4.0, 0.5.0.")
    releases = ROOT / "release/android"
    target = releases / version
    if target.exists():
        raise FileExistsError(f"Release {version} already exists. Bump versionName and versionCode; previous releases are immutable.")
    previous = [tuple(map(int, p.name.split('.'))) for p in releases.iterdir() if p.is_dir() and re.fullmatch(r"\d+\.\d+\.\d+", p.name)]
    current = tuple(map(int, version.split('.')))
    if previous and current != (max(previous)[0], max(previous)[1] + 1, 0):
        raise ValueError("Use the next minor version after the latest Android release.")
    for p in releases.glob("*/release.json"):
        if code <= json.loads(p.read_text(encoding="utf-8"))["versionCode"]:
            raise ValueError("Android versionCode must increase with every release.")
    build = ROOT / "android/app/build/outputs/apk/release"
    metadata = json.loads((build / "output-metadata.json").read_text(encoding="utf-8"))
    element = metadata["elements"][0]
    if metadata["applicationId"] != "app.peach.music" or element["versionName"] != version or element["versionCode"] != code:
        raise ValueError("The built APK does not match the new release version. Rebuild first.")
    apk = build / element["outputFile"]
    docs = [ROOT / "docs" / name for name in ("ANDROID.md", "ANDROID-VERIFICATION.md", "RELEASES.md", f"ANDROID-{version}.md")]
    for doc in docs:
        if not doc.is_file():
            raise FileNotFoundError(doc)
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    record = {"version": version, "versionCode": code, "applicationId": metadata["applicationId"], "bytes": apk.stat().st_size, "sha256": digest}
    if check_only:
        print(json.dumps(record, indent=2))
        return
    staging = Path(tempfile.mkdtemp(prefix=".staging-", dir=releases))
    name = f"Peach-Music-{version}-Android.apk"
    shutil.copy2(apk, staging / name)
    for doc in docs:
        shutil.copy2(doc, staging / doc.name)
    (staging / "SHA256.txt").write_text(f"{digest}  {name}\n", encoding="utf-8")
    (staging / "release.json").write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8")
    # On Windows rename fails if the destination appeared concurrently; no overwrite flags.
    if target.exists():
        raise FileExistsError(f"Release appeared while packaging: {target}. Prepared files remain at {staging}.")
    staging.rename(target)
    print(target / name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Validate without publishing.")
    args = parser.parse_args()
    publish(args.check)

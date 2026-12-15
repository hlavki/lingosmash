#!/usr/bin/env python3
"""
update.json of a release: what the app's update check reads (src/main/kotlin/eu/hlavki/lingosmash/Updates.kt;
../../docs/design/auto-update.md). For each archive in FOLDER: its size and SHA-256, where it is (--url-base, else
beside update.json), and the command that installs it: the new version's own window program, started from where
the old version unpacked it, which then replaces the old one (Installer.kt). Used by app-release.yml and by
update-smoke.sh, so that both say the same.

    update-json.py --version 1.2.0 [--url-base URL] [--require-all] FOLDER
"""
import argparse
import datetime
import hashlib
import json
import os
import sys

# per platform key: the archive, and its window program inside it
BUILDS = {
    "linux-x86_64": ("lingosmash-linux-x86_64.tar.gz", "lingosmash-linux-x86_64/bin/lingosmash-ui"),
    "windows-x64": ("lingosmash-windows-x64.zip", "lingosmash-windows-x64/lingosmash-ui.exe"),
    "macos-arm64": ("lingosmash-macos-arm64.tar.gz", "lingosmash-macos-arm64/LingoSmash.app/Contents/MacOS/lingosmash-ui"),
}
# what the old version fills in: the unpacked folder, its own window program, its process
INSTALL = ["--install-update", "{staged}", "--old-app", "{app}", "--wait-for-pid", "{pid}"]


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("folder")
    parser.add_argument("--version", required=True)
    parser.add_argument("--url-base", help="where the archives are; else beside update.json")
    parser.add_argument("--notes", help="the release's page")
    parser.add_argument("--require-all", action="store_true", help="fail unless every platform's archive is there")
    args = parser.parse_args()
    assets = {}
    for key, (name, program) in BUILDS.items():
        path = os.path.join(args.folder, name)
        if not os.path.isfile(path):
            if args.require_all:
                sys.exit(f"update-json.py: {path} is missing")
            continue
        asset = {"file": name, "size": os.path.getsize(path), "sha256": sha256(path), "install": [program] + INSTALL}
        if args.url_base:
            asset["url"] = args.url_base.rstrip("/") + "/" + name
        assets[key] = asset
    if not assets:
        sys.exit(f"update-json.py: no archive in {args.folder}")
    manifest = {
        "version": args.version,
        "released": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "notes": args.notes or f"https://github.com/hlavki/lingosmash/releases/tag/app/v{args.version}",
        "assets": assets,
    }
    with open(os.path.join(args.folder, "update.json"), "w", newline="\n") as f:
        json.dump(manifest, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    main()

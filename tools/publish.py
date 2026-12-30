#!/usr/bin/env python3
"""Puts the release that was just built where people and their apps look for it: supersant.apk, latest.json and the README.

usage: python3 tools/publish.py "What is new, in a line"     then commit and push
       python3 tools/publish.py --check                      only checks that the files belong together

Phones and TVs compare latest.json with the version they have, show the line, and fetch supersant.apk.
"""
import hashlib
import json
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APK, LATEST, README = ROOT / "supersant.apk", ROOT / "latest.json", ROOT / "README.md"
# Android refuses an update signed with any other key, so every release must carry this certificate.
CERTIFICATE = "d1086c92"


def signed(apk):
    local = ROOT / "local.properties"
    sdk = os.environ.get("ANDROID_HOME") or re.search(r"sdk\.dir=(.*)", local.read_text())[1].strip()
    tool = sorted(Path(sdk, "build-tools").glob("*/apksigner"), key=lambda p: [int(n) for n in re.findall(r"\d+", p.parent.name)])[-1]
    out = subprocess.run([tool, "verify", "--print-certs", apk], capture_output=True, text=True, check=True).stdout
    return re.search(r"SHA-256 digest: (\w+)", out)[1]


def check():
    about, data = json.loads(LATEST.read_text()), APK.read_bytes()
    assert (about["size"], about["sha256"]) == (len(data), hashlib.sha256(data).hexdigest()), "latest.json is about another file"
    assert signed(APK).startswith(CERTIFICATE), "signed with the wrong key: nobody could install it over the app they have"
    print(f"{about['versionName']} ({about['versionCode']}), {len(data) / 1e6:.1f} MB: {about['news']}")


if sys.argv[1] != "--check":
    news = sys.argv[1]
    assert len(news) <= 110, "keep it to a line: it has to fit in the pop-up"
    built = ROOT / "app/build/outputs/apk/release"
    about = json.loads((built / "output-metadata.json").read_text())["elements"][0]
    code, name = about["versionCode"], about["versionName"]
    assert f"versionCode = {code}\n" in (ROOT / "app/build.gradle.kts").read_text(), "build the release again first"
    if LATEST.exists():
        old = json.loads(LATEST.read_text())
        assert old["versionCode"] < code or "--again" in sys.argv, "raise versionCode first, or nobody's app will notice"
    data = (built / about["outputFile"]).read_bytes()
    APK.write_bytes(data)
    LATEST.write_text(json.dumps({
        "versionCode": code, "versionName": name, "news": news, "apk": APK.name, "size": len(data), "sha256": hashlib.sha256(data).hexdigest(),
    }, indent=2) + "\n")
    README.write_text(re.sub(r"(supersant\.apk\)\*\*: version )[\d.]+", rf"\g<1>{name}", README.read_text()))
check()

#!/usr/bin/env python3
"""Builds PyIDE-patch-<from>-to-<to>.patch for a GitHub release.

The script reads the release tag from RELEASE_TAG (or GITHUB_REF_NAME), waits
for the PyIDE-release.apk asset in that release, downloads PyIDE-release.apk
from the previous PyIDE release, makes the patch with PatchTool and uploads
the patch asset to the new release.

Set DRY_RUN=1 to build the patch without changing the release.
"""
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

REPO = os.environ.get("GITHUB_REPOSITORY", "bogdangotj/PyIDE")
API = "https://api.github.com/repos/" + REPO
UPLOADS = "https://uploads.github.com/repos/" + REPO
TOKEN = os.environ.get("GITHUB_TOKEN", "")
APK_NAME = "PyIDE-release.apk"
VERSION_TAG = re.compile(r"^[vV]?(\d+(?:\.\d+)*)$")
WAIT_SECONDS = int(os.environ.get("WAIT_SECONDS", "900"))
POLL_SECONDS = 15
DRY_RUN = os.environ.get("DRY_RUN", "") not in ("", "0")


def request(url, method="GET", data=None, content_type="application/json"):
    headers = {
        "Accept": "application/vnd.github+json",
        "User-Agent": "PyIDE-release-patch",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    if TOKEN:
        headers["Authorization"] = "Bearer " + TOKEN
    if data is not None:
        headers["Content-Type"] = content_type
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req) as resp:
        return resp.read()


def get_json(url):
    return json.loads(request(url).decode("utf-8"))


def find_release(tag):
    try:
        return get_json(API + "/releases/tags/" + urllib.parse.quote(tag))
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return None
        raise


def download(url, dest):
    # No token here: the repository is public and the asset URL is a signed link.
    req = urllib.request.Request(url, headers={"User-Agent": "PyIDE-release-patch"})
    with urllib.request.urlopen(req) as resp, open(dest, "wb") as out:
        shutil.copyfileobj(resp, out)


def find_apk(release):
    if release is None:
        return None
    for asset in release.get("assets", []):
        if (asset.get("name") == APK_NAME and asset.get("state") == "uploaded"
                and asset.get("size", 0) > 0):
            return asset
    return None


def wait_for_apk(tag):
    deadline = time.time() + WAIT_SECONDS
    announced = False
    while True:
        release = find_release(tag)
        apk = find_apk(release)
        if apk is not None:
            return release, apk
        if time.time() >= deadline:
            return release, None
        if not announced:
            print("Waiting for " + APK_NAME + " in release " + tag + " ...", flush=True)
            announced = True
        time.sleep(POLL_SECONDS)


def version_tuple(version):
    return tuple(int(p) for p in version.split("."))


def previous_release(to_version):
    best = None
    best_version = None
    for release in get_json(API + "/releases?per_page=100"):
        if release.get("draft") or release.get("prerelease"):
            continue
        m = VERSION_TAG.match((release.get("tag_name") or "").strip())
        if not m:
            continue
        version = m.group(1)
        if version_tuple(version) >= version_tuple(to_version):
            continue
        if find_apk(release) is None:
            continue
        if best is None or version_tuple(version) > version_tuple(best_version):
            best = release
            best_version = version
    return best, best_version


def main():
    tag = (os.environ.get("RELEASE_TAG") or os.environ.get("GITHUB_REF_NAME") or "").strip()
    if not tag:
        sys.exit("RELEASE_TAG is empty")
    m = VERSION_TAG.match(tag)
    if not m:
        print("Skip " + tag + ": not a PyIDE version release")
        return 0
    to_version = m.group(1)

    release, new_apk = wait_for_apk(tag)
    if release is None:
        sys.exit("Release " + tag + " not found")
    if new_apk is None:
        sys.exit(APK_NAME + " not found in release " + tag)

    old_release, from_version = previous_release(to_version)
    if old_release is None:
        print("No earlier PyIDE release with " + APK_NAME + "; nothing to build")
        return 0
    old_apk_asset = find_apk(old_release)
    patch_name = "PyIDE-patch-" + from_version + "-to-" + to_version + ".patch"
    print("Building " + patch_name + " (" + old_release["tag_name"] + " -> " + tag + ")")

    tmp = tempfile.mkdtemp(prefix="pyide-patch-")
    try:
        old_apk = os.path.join(tmp, "old.apk")
        new_apk_file = os.path.join(tmp, "new.apk")
        print("Downloading " + APK_NAME + " " + old_release["tag_name"])
        download(old_apk_asset["browser_download_url"], old_apk)
        print("Downloading " + APK_NAME + " " + tag)
        download(new_apk["browser_download_url"], new_apk_file)

        classes = os.path.join(tmp, "classes")
        os.makedirs(classes)
        root = os.environ.get("PATCHTOOL_DIR", ".")
        patch_java = os.path.join(root, "android-ide/app/src/main/java/ru/pyide/Patch.java")
        tool_java = os.path.join(root, "android-ide/tools/PatchTool.java")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", classes, patch_java, tool_java],
                       check=True)
        patch_path = os.path.join(tmp, patch_name)
        subprocess.run(["java", "-cp", classes, "ru.pyide.PatchTool", "diff",
                        old_apk, new_apk_file, patch_path], check=True)
        size = os.path.getsize(patch_path)
        print("Patch " + patch_name + ": " + str(size) + " bytes")

        if DRY_RUN:
            print("DRY_RUN=1: upload skipped")
            return 0

        for asset in release.get("assets", []):
            if asset.get("name") == patch_name:
                print("Removing old asset " + patch_name)
                request(API + "/releases/assets/" + str(asset["id"]), method="DELETE")
        with open(patch_path, "rb") as f:
            data = f.read()
        upload_url = (UPLOADS + "/releases/" + str(release["id"]) + "/assets?name="
                      + urllib.parse.quote(patch_name))
        request(upload_url, method="POST", data=data, content_type="application/octet-stream")

        check = find_release(tag)
        uploaded = None
        for asset in (check or {}).get("assets", []):
            if asset.get("name") == patch_name:
                uploaded = asset
        if uploaded is None or uploaded.get("state") != "uploaded" \
                or uploaded.get("size") != size:
            sys.exit("Upload check failed for " + patch_name)
        print("Uploaded " + patch_name + " to release " + tag)
        return 0
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())

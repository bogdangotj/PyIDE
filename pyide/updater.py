"""Update PyIDE Desktop from GitHub releases (tags like desktop-v1.1.0)."""
import html
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.request
import xml.etree.ElementTree as ET

from . import __version__

RELEASES_API = (
    "https://api.github.com/repos/bogdangotj/PyIDE/releases?per_page=30")
TAG_RE = re.compile(r"^desktop-v(\d+(?:\.\d+)*)$")
PAGE_URL = "https://github.com/bogdangotj/PyIDE/releases"
ATOM_URL = "https://github.com/bogdangotj/PyIDE/releases.atom"
DOWNLOAD_URL = "https://github.com/bogdangotj/PyIDE/releases/download/"
ATOM_ASSETS = ("PyIDE-Desktop-Windows.exe", "PyIDE-Desktop-Linux")
ATOM_NS = "{http://www.w3.org/2005/Atom}"


class UpdateInfo:
    def __init__(self):
        self.error = None
        self.version = ""
        self.notes = ""
        self.page_url = ""
        self.asset_url = ""
        self.asset_name = ""


def parse_version(text):
    if not text:
        return []
    parts = re.findall(r"\d+", text)
    return [int(p) for p in parts]


def compare_versions(a, b):
    pa, pb = parse_version(a), parse_version(b)
    for i in range(max(len(pa), len(pb))):
        x = pa[i] if i < len(pa) else 0
        y = pb[i] if i < len(pb) else 0
        if x != y:
            return -1 if x < y else 1
    return 0


def _pick_asset(assets):
    windows = os.name == "nt"
    candidates = []
    for name, url in assets:
        low = name.lower()
        if windows:
            if not low.endswith(".exe"):
                continue
            score = 0 if "windows" in low else 1
        else:
            if low.endswith((".exe", ".apk", ".deb", ".zip")):
                continue
            score = 0 if "linux" in low else 1
        candidates.append((score, name, url))
    if not candidates:
        return "", ""
    candidates.sort()
    _score, name, url = candidates[0]
    return name, url


def fetch_releases(timeout=10):
    """Fetch releases from the GitHub API (limited to 60 requests/hour)."""
    req = urllib.request.Request(
        RELEASES_API, headers={
            "Accept": "application/vnd.github+json",
            "User-Agent": "PyIDE-Desktop/" + __version__,
        })
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def fetch_atom(timeout=10):
    """Fetch the releases Atom feed (no API limit, no 403)."""
    req = urllib.request.Request(
        ATOM_URL, headers={"User-Agent": "PyIDE-Desktop/" + __version__})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read().decode("utf-8", "replace")


def _html_to_text(text):
    text = re.sub(r"(?i)<br\s*/?>", "\n", text)
    text = re.sub(r"(?i)<li[^>]*>", "- ", text)
    text = re.sub(r"(?i)</(p|li|ul|ol|div|h\d)>", "\n", text)
    text = re.sub(r"<[^>]+>", "", text)
    text = html.unescape(text)
    lines = [ln.rstrip() for ln in text.splitlines()]
    return "\n".join(ln for ln in lines if ln.strip()).strip()


def parse_atom(xml_text):
    """Turn the releases Atom feed into release dicts (like the API)."""
    root = ET.fromstring(xml_text)
    releases = []
    for entry in root.findall(ATOM_NS + "entry"):
        link = entry.find(ATOM_NS + "link")
        href = link.get("href") if link is not None else ""
        tag = href.rstrip("/").rsplit("/", 1)[-1] if href else ""
        if not tag:
            continue
        content = entry.find(ATOM_NS + "content")
        body = _html_to_text(content.text or "") if content is not None \
            else ""
        assets = []
        if TAG_RE.match(tag):
            base = DOWNLOAD_URL + tag + "/"
            for name in ATOM_ASSETS:
                assets.append({
                    "name": name,
                    "browser_download_url": base + name,
                })
        releases.append({
            "tag_name": tag,
            "body": body,
            "html_url": href,
            "assets": assets,
        })
    return releases


def check(current_version=__version__):
    """Find the newest desktop release. Returns UpdateInfo."""
    info = UpdateInfo()
    try:
        releases = fetch_releases()
    except Exception as exc:
        try:
            releases = parse_atom(fetch_atom())
        except Exception:
            info.error = str(exc) or exc.__class__.__name__
            return info
    best = None
    for rel in releases:
        if not isinstance(rel, dict):
            continue
        if rel.get("draft") or rel.get("prerelease"):
            continue
        tag = (rel.get("tag_name") or "").strip()
        m = TAG_RE.match(tag)
        if not m:
            continue
        version = m.group(1)
        if best is None or compare_versions(version, best[0]) > 0:
            best = (version, rel)
    if best is None:
        info.version = ""
        return info
    version, rel = best
    info.version = version
    info.notes = (rel.get("body") or "").strip()
    info.page_url = rel.get("html_url") or PAGE_URL
    assets = []
    for asset in rel.get("assets") or []:
        name = asset.get("name") or ""
        url = asset.get("browser_download_url") or ""
        if name and url:
            assets.append((name, url))
    info.asset_name, info.asset_url = _pick_asset(assets)
    return info


def download(url, dest, timeout=30):
    req = urllib.request.Request(
        url, headers={"User-Agent": "PyIDE-Desktop/" + __version__})
    with urllib.request.urlopen(req, timeout=timeout) as resp, \
            open(dest, "wb") as f:
        while True:
            chunk = resp.read(65536)
            if not chunk:
                break
            f.write(chunk)


def apply_update(downloaded_path):
    """Replace the running PyIDE with the downloaded file.

    Returns a short status: "restart" (the app must exit now), "manual"
    (the file was saved but cannot replace the app automatically) or
    "error".
    """
    if not getattr(sys, "frozen", False):
        return "manual"
    target = os.path.abspath(sys.executable)
    new_path = os.path.abspath(downloaded_path)
    if os.name == "nt":
        script = os.path.join(tempfile.gettempdir(), "pyide_update.cmd")
        old_copy = target + ".old"
        with open(script, "w", encoding="utf-8", newline="\r\n") as f:
            f.write(
                "@echo off\r\n"
                "ping -n 3 127.0.0.1 >nul\r\n"
                "for /L %%i in (1,1,30) do (\r\n"
                "  move /y \"%s\" \"%s\" >nul 2>&1\r\n"
                "  if exist \"%s\" goto start\r\n"
                "  ping -n 2 127.0.0.1 >nul\r\n"
                ")\r\n"
                "exit /b 1\r\n"
                ":start\r\n"
                "move /y \"%s\" \"%s\" >nul 2>&1\r\n"
                "if errorlevel 1 goto start_app\r\n"
                "start \"\" \"%s\"\r\n"
                "del \"%s\" >nul 2>&1\r\n"
                ":start_app\r\n"
                "del \"%%~f0\" >nul 2>&1\r\n"
                % (target, old_copy, target, new_path, target, target,
                   script))
        flags = 0
        if hasattr(subprocess, "DETACHED_PROCESS"):
            flags = (subprocess.DETACHED_PROCESS
                     | subprocess.CREATE_NEW_PROCESS_GROUP)
        try:
            subprocess.Popen(["cmd", "/c", script], creationflags=flags,
                             close_fds=True)
            return "restart"
        except OSError:
            return "manual"
    try:
        with open(new_path, "rb") as f:
            data = f.read()
        with open(target, "wb") as f:
            f.write(data)
        os.chmod(target, 0o755)
    except OSError:
        return "manual"
    try:
        subprocess.Popen([target], start_new_session=True,
                         stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    except OSError:
        return "manual"
    return "restart"

"""Custom Python version archive for PyIDE Desktop.

The user picks a .tar.gz / .zip archive with Python sources or a portable
Python. It is unpacked into the PyIDE config folder. If the archive has a
Python executable (for example the Windows embeddable zip or a portable
build), scripts, the Python console, pip and the terminal use it. If the
archive has only sources with Lib, that Lib is added to PYTHONPATH ahead of
the standard library of the system Python.
"""
import json
import os
import re
import shutil
import tarfile
import zipfile

from .config import config_dir

DIR_NAME = "pyarchive"
META_NAME = "pyarchive.json"

ARCHIVE_EXTENSIONS = (
    ".zip", ".tar.gz", ".tgz", ".tar.xz", ".txz", ".tar.bz2", ".tbz2", ".tar",
)

_VERSION_RE = re.compile(r"(?i)python[-_ ]?(\d+\.\d+(?:\.\d+)?)")
_SHORT_RE = re.compile(r"(?i)python(\d)(\d+)[._-]")
_PATCHLEVEL_RE = re.compile(r'#define\s+PY_VERSION\s+"(\d+\.\d+(?:\.\d+)?)"')
_EXE_NAMES_NT = ("python.exe",)
_EXE_NAMES_POSIX = ("python3", "python")
_SKIP_DIRS = {
    "Lib", "lib", "Doc", "doc", "PC", "PCbuild", "Tools", "test", "tests",
    "idlelib", "__pycache__", ".git", "Programs", "Mac", "Android",
}


def storage_dir():
    return os.path.join(config_dir(), DIR_NAME)


def meta_path():
    return os.path.join(config_dir(), META_NAME)


def _safe_target(base, name):
    target = os.path.realpath(os.path.join(base, name))
    if target != base and not target.startswith(base + os.sep):
        return None
    return target


def _extract_zip(path, dest, base):
    count = 0
    with zipfile.ZipFile(path) as zf:
        for info in zf.infolist():
            target = _safe_target(base, info.filename)
            if target is None:
                continue
            if info.is_dir():
                os.makedirs(target, exist_ok=True)
            else:
                parent = os.path.dirname(target)
                if parent:
                    os.makedirs(parent, exist_ok=True)
                with zf.open(info) as src, open(target, "wb") as out:
                    shutil.copyfileobj(src, out, 65536)
                count += 1
    return count


def _extract_tar(path, dest, base):
    with tarfile.open(path, mode="r:*") as tf:
        members = []
        for member in tf.getmembers():
            if _safe_target(base, member.name) is None:
                continue
            members.append(member)
        try:
            tf.extractall(dest, members=members, filter="data")
        except TypeError:
            tf.extractall(dest, members=members)
        return sum(1 for member in members if member.isfile())


def extract(path, dest):
    """Unpack a Python archive into dest. Returns the number of files."""
    low = (path or "").lower()
    if not low.endswith(ARCHIVE_EXTENSIONS):
        raise ValueError("unsupported archive")
    if os.path.isdir(dest):
        shutil.rmtree(dest, ignore_errors=True)
    os.makedirs(dest, exist_ok=True)
    base = os.path.realpath(dest)
    if low.endswith(".zip"):
        return _extract_zip(path, dest, base)
    return _extract_tar(path, dest, base)


def find_executable(root):
    """Relative path of a Python executable inside the unpacked archive."""
    if not root or not os.path.isdir(root):
        return None
    names = _EXE_NAMES_NT if os.name == "nt" else _EXE_NAMES_POSIX
    found = []
    for current, dirs, files in os.walk(root):
        depth = current[len(root):].count(os.sep)
        if depth >= 4:
            dirs[:] = []
            continue
        dirs[:] = [d for d in dirs if d not in _SKIP_DIRS]
        for name in names:
            if name in files:
                path = os.path.join(current, name)
                if os.path.isfile(path):
                    found.append(os.path.relpath(path, root))
    if not found:
        return None
    found.sort(key=lambda rel: (rel.count(os.sep), rel))
    return found[0]


def executable_path(meta):
    """Absolute path of the archive Python, or None."""
    if not meta or not meta.get("python"):
        return None
    path = os.path.abspath(os.path.join(storage_dir(), meta["python"]))
    base = os.path.realpath(storage_dir())
    real = os.path.realpath(path)
    if real != base and not real.startswith(base + os.sep):
        return None
    if not os.path.isfile(path):
        return None
    return path


def library_paths(root):
    """Lib folders of a source archive, to add to PYTHONPATH."""
    libs = []
    if not root or not os.path.isdir(root):
        return libs
    for current, dirs, _files in os.walk(root):
        depth = current[len(root):].count(os.sep)
        if depth >= 3:
            dirs[:] = []
            continue
        dirs[:] = [d for d in dirs
                   if d not in ("__pycache__", "test", "tests", "idlelib",
                                "tkinter")]
        if os.path.basename(current) == "Lib":
            libs.append(current)
            dirs[:] = []
    return libs


def version_from_name(name):
    if not name:
        return ""
    match = _VERSION_RE.search(name)
    if match:
        return match.group(1)
    match = _SHORT_RE.search(name)
    if match:
        return match.group(1) + "." + match.group(2)
    return ""


def detect_version(root):
    """Version parsed from folder and file names in the archive, or ''."""
    if not root or not os.path.isdir(root):
        return ""
    for current, dirs, files in os.walk(root):
        depth = current[len(root):].count(os.sep)
        if depth >= 3:
            dirs[:] = []
            continue
        dirs[:] = [d for d in dirs if d not in _SKIP_DIRS]
        for name in dirs + files:
            found = version_from_name(name)
            if found:
                return found
    patchlevel = os.path.join(root, "include", "patchlevel.h")
    if not os.path.isfile(patchlevel):
        for current, dirs, files in os.walk(root):
            depth = current[len(root):].count(os.sep)
            if depth >= 3:
                dirs[:] = []
                continue
            if "patchlevel.h" in files and os.path.basename(current) == "include":
                patchlevel = os.path.join(current, "patchlevel.h")
                break
    if os.path.isfile(patchlevel):
        try:
            with open(patchlevel, "r", encoding="utf-8", errors="replace") as f:
                match = _PATCHLEVEL_RE.search(f.read())
            if match:
                return match.group(1)
        except OSError:
            pass
    return ""


def apply(archive_path):
    """Unpack and activate an archive. Returns metadata of the archive."""
    name = os.path.basename(archive_path)
    dest = storage_dir()
    count = extract(archive_path, dest)
    if count <= 0:
        raise ValueError("empty archive")
    exe_rel = find_executable(dest)
    if exe_rel and os.name != "nt":
        try:
            os.chmod(os.path.join(dest, exe_rel), 0o755)
        except OSError:
            pass
    version = detect_version(dest) or version_from_name(name)
    libs = [] if exe_rel else library_paths(dest)
    meta = {
        "name": name,
        "version": version,
        "python": exe_rel or "",
        "libs": libs,
        "files": count,
    }
    try:
        os.makedirs(os.path.dirname(meta_path()), exist_ok=True)
        with open(meta_path(), "w", encoding="utf-8") as f:
            json.dump(meta, f, ensure_ascii=False, indent=2)
    except OSError:
        pass
    return meta


def load():
    """Metadata of the active archive, or None."""
    try:
        with open(meta_path(), "r", encoding="utf-8") as f:
            raw = json.load(f)
    except (OSError, ValueError):
        return None
    if not isinstance(raw, dict):
        return None
    name = raw.get("name")
    if not isinstance(name, str) or not name:
        return None
    version = raw.get("version") if isinstance(raw.get("version"), str) else ""
    python = raw.get("python") if isinstance(raw.get("python"), str) else ""
    libs_raw = raw.get("libs") if isinstance(raw.get("libs"), list) else []
    libs = [p for p in libs_raw if isinstance(p, str) and os.path.isdir(p)]
    if not python and not libs:
        return None
    return {"name": name, "version": version, "python": python, "libs": libs}


def active_libs():
    meta = load()
    if not meta:
        return []
    if executable_path(meta):
        return []
    return list(meta.get("libs") or [])


def remove():
    shutil.rmtree(storage_dir(), ignore_errors=True)
    try:
        os.remove(meta_path())
    except OSError:
        pass

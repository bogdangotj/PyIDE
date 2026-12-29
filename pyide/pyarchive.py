"""Custom Python version archive for PyIDE Desktop.

The user picks a .zip / .tar.gz archive with a portable Python (for example
the Windows embeddable package from python.org). It is unpacked into the
PyIDE config folder. The Python executable from the archive is searched,
started to check that it works and to read its real version. Scripts, the
Python console, pip and the terminal then use this executable. A source
archive has no Python executable, so it is rejected with NoPythonError.
"""
import json
import os
import re
import shutil
import subprocess
import tarfile
import zipfile

from .config import config_dir

DIR_NAME = "pyarchive"
META_NAME = "pyarchive.json"

ARCHIVE_EXTENSIONS = (
    ".zip", ".tar.gz", ".tgz", ".tar.xz", ".txz", ".tar.bz2", ".tbz2", ".tar",
)

_WIN_EXE_RE = re.compile(r"(?i)^python\d*(?:\.\d+)?\.exe$")
_POSIX_EXE_RE = re.compile(r"^python\d*(?:\.\d+)?$")
_PTH_SITE_RE = re.compile(r"(?m)^[ \t]*#[ \t]*import[ \t]+site[ \t]*\r?$")
_VERSION_RE = re.compile(r"^(\d+\.\d+(?:\.\d+)?)")
_PROBE = "import sys; print(sys.version.split()[0])"
_SKIP_DIRS = {
    "Lib", "lib", "Doc", "doc", "PC", "PCbuild", "Tools", "test", "tests",
    "idlelib", "__pycache__", ".git", "Programs", "Mac", "Android",
}


class NoPythonError(ValueError):
    """The archive has no working Python executable."""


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
    pattern = _WIN_EXE_RE if os.name == "nt" else _POSIX_EXE_RE
    found = []
    for current, dirs, files in os.walk(root):
        depth = current[len(root):].count(os.sep)
        if depth >= 5:
            dirs[:] = []
            continue
        dirs[:] = [d for d in dirs if d not in _SKIP_DIRS]
        for name in files:
            if name.lower().startswith("pythonw"):
                continue
            if pattern.match(name):
                path = os.path.join(current, name)
                if os.path.isfile(path):
                    found.append(os.path.relpath(path, root))
    if not found:
        return None
    found.sort(key=lambda rel: (rel.count(os.sep), len(rel), rel.lower()))
    return found[0]


def probe_executable(path):
    """Start the archive Python and return its real version.

    Raises NoPythonError when the file does not start or prints no version.
    """
    env = os.environ.copy()
    for key in ("PYTHONHOME", "PYTHONPATH", "PYTHONSTARTUP", "PYTHONUSERBASE"):
        env.pop(key, None)
    try:
        proc = subprocess.run(
            [path, "-I", "-c", _PROBE],
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            text=True, encoding="utf-8", errors="replace",
            timeout=30, env=env,
            creationflags=subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0,
        )
    except (OSError, subprocess.SubprocessError) as exc:
        raise NoPythonError("python does not start: " + str(exc))
    lines = [ln.strip() for ln in (proc.stdout or "").splitlines() if ln.strip()]
    if proc.returncode != 0 or not lines:
        raise NoPythonError("python does not start")
    match = _VERSION_RE.match(lines[0])
    if not match:
        raise NoPythonError("python printed no version")
    return match.group(1)


def _enable_site(root, exe_rel):
    """Let an embeddable Python import packages from Lib/site-packages."""
    folder = os.path.join(root, os.path.dirname(exe_rel))
    try:
        names = os.listdir(folder)
    except OSError:
        return
    for name in names:
        if not name.endswith("._pth"):
            continue
        path = os.path.join(folder, name)
        try:
            with open(path, "r", encoding="utf-8") as f:
                text = f.read()
        except OSError:
            continue
        new = _PTH_SITE_RE.sub("import site", text)
        if new != text:
            try:
                with open(path, "w", encoding="utf-8", newline="") as f:
                    f.write(new)
            except OSError:
                pass


def _has_lib(directory):
    if os.path.isfile(os.path.join(directory, "Lib", "os.py")):
        return True
    lib = os.path.join(directory, "lib")
    try:
        names = os.listdir(lib)
    except OSError:
        return False
    for name in names:
        if name.startswith("python") and os.path.isfile(
                os.path.join(lib, name, "os.py")):
            return True
    return False


def home_for(root, exe_path):
    """Python home folder of the archive, or None for embeddable builds."""
    folder = os.path.dirname(exe_path)
    if _has_lib(folder):
        return folder
    parent = os.path.dirname(folder)
    if parent and parent != folder and _has_lib(parent):
        return parent
    return None


def _inside_storage(rel):
    base = os.path.realpath(storage_dir())
    path = os.path.realpath(os.path.abspath(os.path.join(base, rel)))
    if path != base and not path.startswith(base + os.sep):
        return None
    return path


def executable_path(meta):
    """Absolute path of the archive Python, or None."""
    if not meta or not meta.get("python"):
        return None
    path = _inside_storage(meta["python"])
    if not path or not os.path.isfile(path):
        return None
    return path


def home_path(meta):
    """Absolute Python home folder of the archive, or None."""
    if not meta or not meta.get("home"):
        return None
    path = _inside_storage(meta["home"])
    if not path or not os.path.isdir(path):
        return None
    return path


def apply(archive_path):
    """Unpack, check and activate an archive. Returns metadata of the archive."""
    name = os.path.basename(archive_path)
    dest = storage_dir()
    try:
        count = extract(archive_path, dest)
        if count <= 0:
            raise NoPythonError("empty archive")
        exe_rel = find_executable(dest)
        if not exe_rel:
            raise NoPythonError("no python executable")
        exe_abs = os.path.join(dest, exe_rel)
        if os.name != "nt":
            try:
                os.chmod(exe_abs, 0o755)
            except OSError:
                pass
        version = probe_executable(exe_abs)
        _enable_site(dest, exe_rel)
        home = home_for(dest, exe_abs)
        meta = {
            "name": name,
            "version": version,
            "python": exe_rel,
            "home": os.path.relpath(home, dest) if home else "",
            "files": count,
        }
        os.makedirs(os.path.dirname(meta_path()), exist_ok=True)
        with open(meta_path(), "w", encoding="utf-8") as f:
            json.dump(meta, f, ensure_ascii=False, indent=2)
        return meta
    except Exception:
        remove()
        raise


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
    home = raw.get("home") if isinstance(raw.get("home"), str) else ""
    meta = {"name": name, "version": version, "python": python, "home": home}
    if not executable_path(meta):
        return None
    return meta


def remove():
    shutil.rmtree(storage_dir(), ignore_errors=True)
    try:
        os.remove(meta_path())
    except OSError:
        pass

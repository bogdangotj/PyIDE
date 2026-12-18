"""PyPIP helper client for PyIDE.

PyPIP is an optional companion app (package ru.pypip). It finds prebuilt
Android wheels (native C/C++/Rust extensions built for Android) on package
indexes such as PyPI, downloads them and returns a local .whl file.
This module asks PyPIP through the Java bridge and installs those wheels
into PyIDE's pylib directory.
"""
import json
import os
import platform
import re
import shutil
import subprocess
import sys
import tarfile
import tempfile
import time
import zipfile

_DEFAULT_API = 30
MIN_PROTOCOL = 2
RECOMMENDED_VERSION = "3.0"


def normalize(name):
    return re.sub(r"[-_.]+", "-", name).strip().lower()


def device_abi():
    try:
        machine = platform.machine().lower()
    except BaseException:
        machine = ""
    if machine in ("aarch64", "arm64", "arm64-v8a", "armv8l"):
        return "arm64-v8a"
    if machine in ("x86_64", "amd64"):
        return "x86_64"
    if machine in ("i386", "i686", "x86"):
        return "x86"
    if machine.startswith("armv7"):
        return "armeabi-v7a"
    return machine or "arm64-v8a"


_helper_sdk = [0]
_helper_protocol = [0]
_helper_version = [""]
_helper_caps = [set()]


def device_api():
    api = _DEFAULT_API
    try:
        fn = getattr(sys, "getandroidapilevel", None)
        if fn is not None:
            api = int(fn())
    except BaseException:
        pass
    if _helper_sdk[0] > api:
        api = _helper_sdk[0]
    return api


def python_tag():
    return "%d%d" % (sys.version_info[0], sys.version_info[1])


def _request(bridge, payload):
    try:
        raw = bridge.pypip(json.dumps(payload))
    except BaseException:
        return None
    if not raw:
        return None
    try:
        data = json.loads(str(raw))
    except BaseException:
        return None
    return data if isinstance(data, dict) else None


def hello(bridge):
    info = _request(bridge, {"op": "ping"})
    if info and info.get("ok"):
        try:
            sdk = int(info.get("sdk") or 0)
            if sdk > _helper_sdk[0]:
                _helper_sdk[0] = sdk
        except BaseException:
            pass
        try:
            _helper_protocol[0] = int(info.get("protocol") or 0)
        except BaseException:
            _helper_protocol[0] = 0
        _helper_version[0] = str(info.get("version") or "")
        caps = info.get("capabilities")
        _helper_caps[0] = set(caps) if isinstance(caps, list) else set()
    return info


def helper_cap(name):
    return name in _helper_caps[0]


def helper_update_hint(info=None):
    """Return a warning when the helper is older than the supported version."""
    data = info if isinstance(info, dict) else {}
    version = str(data.get("version") or _helper_version[0] or "")
    try:
        protocol = int(data.get("protocol", _helper_protocol[0]) or 0)
    except BaseException:
        protocol = 0
    if not version and not protocol:
        return ""
    if protocol >= MIN_PROTOCOL:
        return ""
    return ("[PyPIP] Helper %s is older than %s. Update PyPIP "
            "(Settings > Run > Check PyPIP updates) for cached wheels, "
            "version search, integrity checks and faster installs.\n"
            % (version or "?", RECOMMENDED_VERSION))


def resolve(bridge, name, version="", abi=None):
    if not _helper_sdk[0]:
        hello(bridge)
    return _request(bridge, {
        "op": "resolve",
        "name": name,
        "version": version or "",
        "abi": abi or device_abi(),
        "api": device_api(),
        "python": python_tag(),
    })


def clear_cache(bridge):
    return _request(bridge, {"op": "clear"})


def stats(bridge):
    if not _helper_protocol[0]:
        hello(bridge)
    return _request(bridge, {"op": "stats"})


def versions(bridge, name, abi=None):
    """List Android-compatible versions of a package (PyPIP 3.0+)."""
    if not _helper_protocol[0]:
        hello(bridge)
    res = _request(bridge, {
        "op": "search",
        "name": name,
        "abi": abi or device_abi(),
        "api": device_api(),
        "python": python_tag(),
    })
    if res is None:
        return None
    if not res.get("ok") and "Unknown op" in str(res.get("error", "")):
        return {"ok": False,
                "error": "PyPIP 3.0 is required for version search. Update PyPIP."}
    return res


# ---- C toolchain (clang + Python headers) from the PyPIP helper ----

_TOOLCHAINS = {}

_TOOLCHAIN_REV = 2

_TRIPLE = {
    "x86_64": "x86_64-linux-android",
    "arm64-v8a": "aarch64-linux-android",
}

_ARCH = {
    "x86_64": "x86_64",
    "arm64-v8a": "aarch64",
}


def _write_text(path, text):
    with open(path, "w", encoding="utf-8") as handle:
        handle.write(text)
    try:
        os.chmod(path, 0o755)
    except OSError:
        pass


def ensure_toolchain(bridge, abi=None):
    """Ask PyPIP for its C compiler data and unpack it into the cache.

    Returns a dict with paths for the compiler wrapper and environment,
    or None when the helper cannot provide a compiler for this ABI.
    """
    abi = abi or device_abi()
    if abi in _TOOLCHAINS:
        return _TOOLCHAINS[abi]
    if abi not in _TRIPLE:
        return None
    res = _request(bridge, {"op": "toolchain", "abi": abi, "api": device_api(),
                            "python": python_tag()})
    if not res or not res.get("ok"):
        return None
    zip_path = res.get("file", "")
    cc_bin = res.get("cc", "")
    ld_bin = res.get("ld", "")
    if not zip_path or not os.path.isfile(zip_path) or not cc_bin or not ld_bin:
        return None
    base = os.path.dirname(zip_path)
    root = os.path.join(base, "tc", abi)
    marker = os.path.join(root, ".ready")
    signature = "%s|%s|%s|%s|%s|%s|%s" % (
        res.get("version", ""), res.get("zip_size", ""), abi, cc_bin, ld_bin,
        python_tag(), _TOOLCHAIN_REV)
    ready = False
    try:
        with open(marker, "r", encoding="utf-8") as handle:
            ready = handle.read().strip() == signature
    except OSError:
        ready = False
    if not ready:
        tmp = root + ".new"
        if os.path.isdir(tmp):
            shutil.rmtree(tmp, ignore_errors=True)
        os.makedirs(tmp, exist_ok=True)
        with zipfile.ZipFile(zip_path) as zf:
            for info in zf.infolist():
                name = info.filename
                if not name or name.endswith("/"):
                    continue
                parts = name.split("/")
                if not parts or parts[0] in ("", ".", "..") or ".." in parts:
                    continue
                dest = os.path.join(tmp, *parts)
                parent = os.path.dirname(dest)
                if parent and not os.path.isdir(parent):
                    os.makedirs(parent, exist_ok=True)
                with zf.open(info) as src, open(dest, "wb") as dst:
                    shutil.copyfileobj(src, dst, 65536)
                if parts[0] == "lib" and name.endswith(".so"):
                    try:
                        os.chmod(dest, 0o755)
                    except OSError:
                        pass
        if os.path.isdir(root):
            shutil.rmtree(root, ignore_errors=True)
        os.rename(tmp, root)
        bindir = os.path.join(root, "bin")
        os.makedirs(bindir, exist_ok=True)
        triple = _TRIPLE[abi]
        arch = _ARCH[abi]
        builtins = ("lib/clang/21/lib/linux/libclang_rt.builtins-%s-android.a"
                    % arch)
        cc_script = (
            "#!/system/bin/sh\n"
            "TC=\"%s\"\n"
            "CLANG=\"%s\"\n"
            "LLD=\"%s\"\n"
            "LOG=\"$TC/build.log\"\n"
            "link=0\n"
            "for a in \"$@\"; do\n"
            "  case \"$a\" in -shared) link=1 ;; esac\n"
            "done\n"
            "if [ \"$link\" = \"1\" ]; then\n"
            "  set -A kept --\n"
            "  skip=0\n"
            "  for a in \"$@\"; do\n"
            "    if [ \"$skip\" = \"1\" ]; then\n"
            "      set -A kept -- \"${kept[@]}\" \"$a\"\n"
            "      skip=0\n"
            "      continue\n"
            "    fi\n"
            "    case \"$a\" in\n"
            "      -shared|-f*|-O*|-D*|-U*|-I*|-g*|-W*|-std=*|-m*|--target=*)"
            " ;;\n"
            "      -isystem|-include|-nostdlib|-pthread|-MMD|-Wall)"
            " ;;\n"
            "      -o|-z|-rpath|-soname)\n"
            "        set -A kept -- \"${kept[@]}\" \"$a\"\n"
            "        skip=1 ;;\n"
            "      *) set -A kept -- \"${kept[@]}\" \"$a\" ;;\n"
            "    esac\n"
            "  done\n"
            "  exec \"$LLD\" -flavor gnu -shared --allow-shlib-undefined"
            " -z max-page-size=16384 --build-id=sha1"
            " -L\"$TC/lib/stubs\" \"$TC/lib/crtbegin_so.o\""
            " \"$TC/lib/crtend_so.o\" \"$TC/%s\""
            " \"${kept[@]}\" >>\"$LOG\" 2>&1\n"
            "fi\n"
            "exec \"$CLANG\" --target=%s24 -resource-dir \"$TC/lib/clang/21\""
            " -isystem \"$TC/include/%s\" -isystem \"$TC/include\""
            " -isystem \"$TC/pyinclude\" \"$@\" >>\"$LOG\" 2>&1\n"
            % (root, cc_bin, ld_bin, builtins, triple, triple)
        )
        _write_text(os.path.join(bindir, "cc"), cc_script)
        cxx_script = cc_script.replace(
            "exec \"$CLANG\" --target=", "exec \"$CLANG\" --driver-mode=g++ --target=")
        _write_text(os.path.join(bindir, "cxx"), cxx_script)
        _write_text(marker, signature + "\n")
        _write_text(os.path.join(root, "build.log"), "")
    tool = {
        "abi": abi,
        "root": root,
        "cc": os.path.join(root, "bin", "cc"),
        "cxx": os.path.join(root, "bin", "cxx"),
        "log": os.path.join(root, "build.log"),
    }
    _TOOLCHAINS[abi] = tool
    return tool


def toolchain_env(tool, pylib):
    root = tool["root"]
    triple = _TRIPLE[tool["abi"]]
    sh = "/system/bin/sh"
    cc = sh + " " + tool["cc"]
    cxx = sh + " " + tool["cxx"]
    env = os.environ.copy()
    env["CC"] = cc
    env["CXX"] = cxx
    env["LDSHARED"] = cc + " -shared"
    env["LDCXXSHARED"] = cxx + " -shared"
    env["CFLAGS"] = ("-fPIC -O2 -DNDEBUG -fno-strict-overflow -Wno-unused-result"
                     " -D__BIONIC_NO_PAGE_SIZE_MACRO")
    env["CPPFLAGS"] = ("-I%s -I%s -I%s"
                       % (os.path.join(root, "pyinclude"),
                          os.path.join(root, "include", triple),
                          os.path.join(root, "include")))
    env["LDFLAGS"] = ""
    env["PATH"] = os.path.join(root, "bin") + os.pathsep + env.get("PATH", "")
    old_pp = env.get("PYTHONPATH", "")
    env["PYTHONPATH"] = pylib + (os.pathsep + old_pp if old_pp else "")
    return env


def _log_tail(path, limit=2000):
    try:
        with open(path, "rb") as handle:
            data = handle.read()
        text = data.decode("utf-8", "replace").strip()
        if len(text) > limit:
            text = text[-limit:]
        return text
    except OSError:
        return ""


def _source_archive(bridge, name, version, out):
    res = _request(bridge, {"op": "source", "name": name, "version": version or ""})
    if not res or not res.get("ok"):
        return None, (res or {}).get("error", "no source archive from PyPIP")
    path = res.get("file", "")
    if not path or not os.path.isfile(path):
        return None, "source archive was not transferred"
    out.write("[PyPIP] Source %s\n" % res.get("filename", os.path.basename(path)))
    return res, ""


def _extract_sdist(archive, work):
    lower = archive.lower()
    if lower.endswith(".zip"):
        with zipfile.ZipFile(archive) as zf:
            zf.extractall(work)
    else:
        with tarfile.open(archive, "r:*") as tf:
            try:
                tf.extractall(work, filter="data")
            except TypeError:
                tf.extractall(work)
    entries = [e for e in os.listdir(work)
               if os.path.isdir(os.path.join(work, e))]
    if len(entries) == 1:
        return os.path.join(work, entries[0])
    return work


def build_source_wheel(installer, name, version, out):
    """Build a wheel for one package from its source archive using clang."""
    bridge = installer.bridge
    src_res, err = _source_archive(bridge, name, version, out)
    if src_res is None:
        return None, err
    sdist = src_res.get("file", "")
    base = os.path.dirname(sdist)
    tool = ensure_toolchain(bridge)
    if tool is None:
        return None, "PyPIP C compiler is not available for %s" % device_abi()
    out.write("[PyPIP] Building %s %s from source with clang...\n"
              % (name, src_res.get("version", version or "")))
    # setuptools is needed to run the build backend in this Python process.
    if not installer.install_req(installer.parse("setuptools")):
        return None, "cannot install setuptools for building from source"
    work = tempfile.mkdtemp(prefix="build-", dir=base)
    wheel_file = ""
    try:
        srcroot = _extract_sdist(sdist, work)
        wheel_dir = os.path.join(work, "wheelhouse")
        os.makedirs(wheel_dir, exist_ok=True)
        env = toolchain_env(tool, installer.pylib)
        saved = {}
        for key, value in env.items():
            if key in ("CC", "CXX", "LDSHARED", "LDCXXSHARED", "CFLAGS",
                       "CPPFLAGS", "LDFLAGS", "PATH", "PYTHONPATH"):
                saved[key] = os.environ.get(key)
                os.environ[key] = value
        old_cwd = os.getcwd()
        _write_text(tool["log"], "")
        try:
            if installer.pylib not in sys.path:
                sys.path.insert(0, installer.pylib)
            os.chdir(srcroot)
            import importlib
            importlib.invalidate_caches()
            import setuptools.build_meta as build_meta
            wheel_name = build_meta.build_wheel(wheel_dir)
            wheel_file = os.path.join(wheel_dir, wheel_name)
        except BaseException as exc:
            log = _log_tail(tool["log"])
            if log:
                out.write("[PyPIP] Compiler output:\n%s\n" % log)
            return None, "build failed: %s" % exc
        finally:
            try:
                os.chdir(old_cwd)
            except OSError:
                pass
            for key, value in saved.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value
        if not os.path.isfile(wheel_file):
            return None, "build produced no wheel"
        target = os.path.join(base, os.path.basename(wheel_file))
        shutil.copyfile(wheel_file, target)
        try:
            store = wheel_store(installer.pylib)
            shutil.copyfile(wheel_file, os.path.join(store, os.path.basename(wheel_file)))
        except BaseException:
            pass
        return {
            "ok": True,
            "file": target,
            "filename": os.path.basename(wheel_file),
            "version": src_res.get("version", version or ""),
            "built": True,
        }, ""
    finally:
        shutil.rmtree(work, ignore_errors=True)


def _wheel_entries(wheel_path):
    """Yield (ZipInfo, path parts) for files that go into pylib."""
    with zipfile.ZipFile(wheel_path) as zf:
        for info in zf.infolist():
            name = info.filename
            if not name or name.endswith("/"):
                continue
            parts = name.split("/")
            if len(parts) > 2 and parts[0].endswith(".data"):
                if parts[1] not in ("purelib", "platlib"):
                    continue
                parts = parts[2:]
            if not parts or parts[0] in ("", ".", "..") or ".." in parts:
                continue
            yield info, parts


def verify_wheel(wheel_path):
    """Check wheel files against the hashes and sizes in RECORD."""
    import base64
    import hashlib
    entries = []
    with zipfile.ZipFile(wheel_path) as zf:
        record_name = None
        for name in zf.namelist():
            parts = name.split("/")
            if (len(parts) == 2 and parts[0].endswith(".dist-info")
                    and parts[1] == "RECORD"):
                record_name = name
                break
        if record_name is None:
            return True
        text = zf.read(record_name).decode("utf-8", "replace")
        for line in text.splitlines():
            if not line.strip():
                continue
            cols = line.rsplit(",", 2)
            if len(cols) == 3:
                entries.append((cols[0], cols[1].strip(), cols[2].strip()))
        names = set(zf.namelist())
        for rel, digest, size in entries:
            if not digest.startswith("sha256="):
                continue
            if rel not in names:
                raise IOError("wheel is missing file: %s" % rel)
            data = zf.read(rel)
            actual = "sha256=" + base64.urlsafe_b64encode(
                hashlib.sha256(data).digest()).rstrip(b"=").decode("ascii")
            if actual != digest:
                raise IOError("wheel file hash mismatch: %s" % rel)
            if size.isdigit() and int(size) != len(data):
                raise IOError("wheel file size mismatch: %s" % rel)
    return True


def install_wheel(wheel_path, pylib, out=None):
    """Unpack a .whl into pylib atomically.

    The wheel is verified against RECORD and staged in a temp folder first. If
    any file cannot be written, already replaced files are restored.
    """
    if not os.path.isfile(wheel_path):
        raise IOError("wheel file not found: %s" % wheel_path)
    try:
        verify_wheel(wheel_path)
    except IOError as exc:
        if out is not None:
            out.write("[PyPIP] Integrity check failed: %s\n" % exc)
        raise
    if not os.path.isdir(pylib):
        os.makedirs(pylib, exist_ok=True)
    parent = os.path.dirname(os.path.abspath(pylib)) or "."
    stage = tempfile.mkdtemp(prefix=".pypip-stage-", dir=parent)
    backup = tempfile.mkdtemp(prefix=".pypip-backup-", dir=parent)
    installed = []
    backups = []
    try:
        with zipfile.ZipFile(wheel_path) as zf:
            for info, parts in _wheel_entries(wheel_path):
                dest = os.path.join(stage, *parts)
                folder = os.path.dirname(dest)
                if folder and not os.path.isdir(folder):
                    os.makedirs(folder, exist_ok=True)
                with zf.open(info) as src, open(dest, "wb") as dst:
                    shutil.copyfileobj(src, dst, 65536)
                if info.filename.endswith(".so"):
                    try:
                        os.chmod(dest, 0o755)
                    except OSError:
                        pass
        for root, _dirs, files in os.walk(stage):
            for fn in files:
                src = os.path.join(root, fn)
                rel = os.path.relpath(src, stage)
                dest = os.path.join(pylib, rel)
                folder = os.path.dirname(dest)
                if folder and not os.path.isdir(folder):
                    os.makedirs(folder, exist_ok=True)
                if os.path.exists(dest):
                    bak = os.path.join(backup, rel)
                    bfolder = os.path.dirname(bak)
                    if bfolder and not os.path.isdir(bfolder):
                        os.makedirs(bfolder, exist_ok=True)
                    shutil.copy2(dest, bak)
                    backups.append((dest, bak))
                tmp = dest + ".pypip-new"
                shutil.copy2(src, tmp)
                os.replace(tmp, dest)
                installed.append(dest)
    except BaseException:
        for dest, bak in reversed(backups):
            try:
                shutil.copy2(bak, dest)
            except BaseException:
                pass
        keep = set(dest for dest, _bak in backups)
        for dest in installed:
            if dest not in keep:
                try:
                    os.remove(dest)
                except BaseException:
                    pass
        raise
    finally:
        shutil.rmtree(stage, ignore_errors=True)
        shutil.rmtree(backup, ignore_errors=True)
    if pylib not in sys.path:
        sys.path.insert(0, pylib)
    try:
        import importlib
        importlib.invalidate_caches()
    except BaseException:
        pass


def _sibling_dir(pylib, name):
    base = os.path.dirname(os.path.abspath(pylib))
    folder = os.path.join(base, name)
    if not os.path.isdir(folder):
        os.makedirs(folder, exist_ok=True)
    return folder


def wheel_store(pylib):
    """Folder with wheels installed or built by PyIDE (survives updates)."""
    return _sibling_dir(pylib, "wheel_cache")


def _history_path(pylib):
    return os.path.join(wheel_store(pylib), "history.json")


def _load_history(pylib):
    try:
        with open(_history_path(pylib), "r", encoding="utf-8") as handle:
            data = json.load(handle)
        return data if isinstance(data, list) else []
    except BaseException:
        return []


def _save_history(pylib, data):
    try:
        with open(_history_path(pylib), "w", encoding="utf-8") as handle:
            json.dump(data[-200:], handle, ensure_ascii=False, indent=1)
    except BaseException:
        pass


def _record_install(pylib, name, version, wheel_file):
    try:
        if wheel_file and os.path.isfile(wheel_file):
            store = wheel_store(pylib)
            dest = os.path.join(store, os.path.basename(wheel_file))
            if os.path.abspath(wheel_file) != os.path.abspath(dest):
                shutil.copyfile(wheel_file, dest)
    except BaseException:
        pass
    history = _load_history(pylib)
    history.append({
        "name": normalize(name),
        "version": str(version or ""),
        "wheel": os.path.basename(wheel_file or ""),
        "time": time.time(),
    })
    _save_history(pylib, history)


def _wheel_tags(filename):
    if not filename.endswith(".whl"):
        return None
    parts = filename[:-4].split("-")
    if len(parts) < 5:
        return None
    return parts[0], parts[1], parts[-3], parts[-2], parts[-1]


def _wheel_compatible(filename, abi, py):
    tags = _wheel_tags(filename)
    if not tags:
        return False
    _dist, _ver, pytag, abitag, platform_tag = tags
    py_ok = False
    for p in pytag.split("."):
        if p == "cp" + py and abitag == "cp" + py:
            py_ok = True
        if p in ("py3", "py" + py) and abitag == "none":
            py_ok = True
        if p in ("cp3", "cp" + py) and abitag == "abi3":
            py_ok = True
    if not py_ok:
        return False
    abi_u = (abi or "").replace("-", "_")
    api = device_api()
    for p in platform_tag.split("."):
        if p == "any":
            return True
        m = re.match(r"^android_(\d+)_(.+)$", p)
        if m and m.group(2).replace("-", "_") == abi_u and int(m.group(1)) <= api:
            return True
    return False


def find_cached_wheel(pylib, name, version, abi=None):
    """Find a compatible wheel in PyIDE's local wheel cache."""
    abi = abi or device_abi()
    store = wheel_store(pylib)
    want = normalize(name)
    best = None
    best_ver = None
    try:
        entries = os.listdir(store)
    except OSError:
        return None
    for fn in entries:
        tags = _wheel_tags(fn)
        if not tags:
            continue
        if normalize(tags[0]) != want:
            continue
        if version and tags[1] != version:
            continue
        if not _wheel_compatible(fn, abi, python_tag()):
            continue
        if best is None or _VersionKey(tags[1]) > _VersionKey(best_ver):
            best = os.path.join(store, fn)
            best_ver = tags[1]
    return best


def rollback(package, pylib, out=None):
    """Reinstall the previous version of a package from the local wheel cache.

    Returns (ok, version_or_error).
    """
    want = normalize(package)
    history = _load_history(pylib)
    entries = [e for e in history
               if normalize(str(e.get("name", ""))) == want]
    ordered = []
    for entry in reversed(entries):
        ver = str(entry.get("version", ""))
        if ver not in ordered:
            ordered.append(ver)
    if len(ordered) < 2:
        return False, "No previous version of %s to roll back to" % package
    current_ver = ordered[0]
    target_ver = ordered[1]
    store = wheel_store(pylib)
    wheel = None
    for entry in reversed(entries):
        if str(entry.get("version", "")) != target_ver:
            continue
        cand = os.path.join(store, os.path.basename(str(entry.get("wheel", ""))))
        if os.path.isfile(cand):
            wheel = cand
            break
    if wheel is None:
        try:
            for fn in os.listdir(store):
                tags = _wheel_tags(fn)
                if (tags and normalize(tags[0]) == want and tags[1] == target_ver
                        and _wheel_compatible(fn, device_abi(), python_tag())):
                    wheel = os.path.join(store, fn)
                    break
        except OSError:
            pass
    if wheel is None:
        return False, "Wheel for %s %s is not in the local cache" % (package, target_ver)
    if out is not None:
        out.write("[PyPIP] Rolling back %s: %s -> %s\n"
                  % (package, current_ver, target_ver))
    install_wheel(wheel, pylib, out)
    history.append({"name": want, "version": target_ver,
                    "wheel": os.path.basename(wheel), "time": time.time()})
    _save_history(pylib, history)
    return True, target_ver


def wheel_requires(wheel_path):
    """Read Requires-Dist entries from a wheel's METADATA."""
    requires = []
    try:
        with zipfile.ZipFile(wheel_path) as zf:
            meta = None
            for name in zf.namelist():
                parts = name.split("/")
                if (len(parts) == 2 and parts[0].endswith(".dist-info")
                        and parts[1] == "METADATA"):
                    meta = name
                    break
            if meta is None:
                return requires
            text = zf.read(meta).decode("utf-8", "replace")
    except BaseException:
        return requires
    last = None
    for line in text.splitlines():
        if line[:1] in (" ", "\t"):
            if last == "Requires-Dist" and line.strip():
                requires.append(line.strip())
            continue
        if not line.strip():
            last = None
            continue
        if line.lower().startswith("requires-dist:"):
            requires.append(line.split(":", 1)[1].strip())
            last = "Requires-Dist"
        else:
            last = line.split(":", 1)[0]
    return requires


def _packaging():
    try:
        from pip._vendor.packaging.requirements import Requirement
        from pip._vendor.packaging.version import Version
        return Requirement, Version
    except BaseException:
        pass
    try:
        from packaging.requirements import Requirement
        from packaging.version import Version
        return Requirement, Version
    except BaseException:
        return None


class _Parser:
    """Small fallback parser used when packaging is not importable."""

    class Req:
        def __init__(self, text):
            self.text = text
            m = re.match(r"^\s*([A-Za-z0-9][A-Za-z0-9_.-]*)", text)
            if not m:
                raise ValueError("bad requirement: %s" % text)
            self.name = m.group(1)
            rest = text[m.end():].strip()
            self.marker = None
            self.specifier = ""
            if ";" in rest:
                rest, marker_text = rest.split(";", 1)
                self.marker = _SimpleMarker(marker_text.strip())
                rest = rest.strip()
            rest = re.sub(r"\[[^\]]*\]", "", rest).strip()
            if rest.startswith("(") and rest.endswith(")"):
                rest = rest[1:-1].strip()
            self.specifier = rest

        def __str__(self):
            return self.text

    class Version:
        def __init__(self, text):
            self.text = str(text).strip()

        def __str__(self):
            return self.text

        @staticmethod
        def _key(text):
            parts = re.split(r"[._-]", str(text))
            out = []
            for p in parts:
                out.append((0, int(p), "") if p.isdigit() else (1, 0, p))
            return out

        def __eq__(self, other):
            return self._key(self.text) == self._key(str(other))

        def __lt__(self, other):
            return self._key(self.text) < self._key(str(other))

        def __gt__(self, other):
            return self._key(self.text) > self._key(str(other))

        def __le__(self, other):
            return self == other or self < other

        def __ge__(self, other):
            return self == other or self > other


class _SimpleMarker:
    def __init__(self, text):
        self.text = text

    def evaluate(self, env=None):
        # Only "extra" markers are common in Requires-Dist. Skip them.
        if "extra" in self.text:
            return False
        return True


def _fits(version, specifier):
    if not specifier:
        return True
    spec = str(specifier).strip()
    if not spec:
        return True
    try:
        # Common cases: ==X, ==X.*, >=X, !=X, multiple comma separated.
        for part in spec.split(","):
            part = part.strip()
            m = re.match(r"^(==|!=|>=|<=|>|<)\s*([^\s]+)$", part)
            if not m:
                return True
            op, want = m.group(1), m.group(2)
            if want.endswith(".*"):
                prefix = want[:-2]
                same = str(version) == prefix or str(version).startswith(prefix + ".")
                if op == "==" and not same:
                    return False
                if op == "!=" and same:
                    return False
                continue
            a = _VersionKey(str(version))
            b = _VersionKey(want)
            if op == "==" and a != b:
                return False
            if op == "!=" and a == b:
                return False
            if op == ">=" and a < b:
                return False
            if op == "<=" and a > b:
                return False
            if op == ">" and a <= b:
                return False
            if op == "<" and a >= b:
                return False
        return True
    except BaseException:
        return True


def _VersionKey(text):
    parts = re.split(r"[._-]", str(text))
    out = []
    for p in parts:
        out.append((0, int(p), "") if p.isdigit() else (1, 0, p))
    return out


def _exact_version(specifier):
    text = str(specifier).strip()
    m = re.match(r"^==\s*([0-9][0-9A-Za-z.+!_-]*)$", text)
    if m:
        return m.group(1)
    return ""


def _installed_version(name):
    try:
        import importlib.metadata as md
        return md.version(name)
    except BaseException:
        return None


class _Installer:
    def __init__(self, bridge, pylib, out):
        self.bridge = bridge
        self.pylib = pylib
        self.out = out
        self.abi = device_abi()
        self.api = device_api()
        self.py = python_tag()
        self.done = set()
        self.stack = set()
        self.errors = []
        self.ok_count = 0
        pkg = _packaging()
        if pkg is not None:
            self.Requirement, self.Version = pkg
        else:
            self.Requirement, self.Version = _Parser.Req, _Parser.Version

    def log(self, text):
        if self.out is not None:
            self.out.write(text)

    def parse(self, text):
        return self.Requirement(text)

    def fits(self, version, specifier):
        if not specifier:
            return True
        try:
            spec = str(specifier).strip()
            if not spec:
                return True
            return _fits(version, spec)
        except BaseException:
            return True

    def run(self, specs):
        if not os.path.isdir(self.pylib):
            os.makedirs(self.pylib, exist_ok=True)
        if self.pylib not in sys.path:
            sys.path.insert(0, self.pylib)
        for text in specs:
            try:
                req = self.parse(text)
            except BaseException as exc:
                self.errors.append("bad requirement %r: %s" % (text, exc))
                continue
            self.install_req(req)
        return self.ok_count, self.errors

    def install_req(self, req):
        name = req.name
        key = normalize(name)
        if key in self.done:
            return True
        if key in self.stack:
            return True
        spec = getattr(req, "specifier", "")
        current = _installed_version(name)
        if current is not None and self.fits(current, spec):
            self.log("[PyPIP] %s %s is already installed\n" % (name, current))
            self.done.add(key)
            return True
        version = _exact_version(spec)
        res = None
        cached = find_cached_wheel(self.pylib, name, version, abi=self.abi)
        if cached:
            fn = os.path.basename(cached)
            tags = _wheel_tags(fn)
            res = {
                "ok": True,
                "file": cached,
                "filename": fn,
                "version": tags[1] if tags else (version or ""),
                "cached": True,
            }
            self.log("[PyPIP] Using cached wheel %s\n" % fn)
        if res is None:
            res = resolve(self.bridge, name, version, abi=self.abi)
        if not res or not res.get("ok"):
            wheel_err = (res or {}).get("error", "no reply from PyPIP")
            self.log("[PyPIP] %s: %s. Trying a source build...\n" % (name, wheel_err))
            built, build_err = build_source_wheel(self, name, version, self.out)
            if built is None:
                self.errors.append("%s: %s; %s" % (name, wheel_err, build_err))
                return False
            res = built
        elif not res.get("cached"):
            self.log("[PyPIP] Resolved %s %s from %s (%s wheel, %s)\n"
                     % (name, res.get("version", "?"), res.get("index", "?"),
                        res.get("kind", "?"),
                        os.path.basename(str(res.get("file", "")))))
        filename = res.get("filename", "")
        ver = res.get("version", "")
        wheel_file = res.get("file", "")
        if not self.fits(ver, spec):
            self.errors.append("%s: PyPIP has only version %s, required %s"
                               % (name, ver, str(spec)))
            return False
        meta_version = self._metadata_version(wheel_file)
        for dep_text in wheel_requires(wheel_file):
            try:
                dep = self.parse(dep_text)
            except BaseException:
                continue
            marker = getattr(dep, "marker", None)
            if marker is not None:
                try:
                    if not marker.evaluate({"extra": ""}):
                        continue
                except BaseException:
                    continue
            self.stack.add(key)
            try:
                self.install_req(dep)
            finally:
                self.stack.discard(key)
        if res.get("built"):
            self.log("[PyPIP] Built wheel %s\n" % filename)
        self.log("[PyPIP] Installing %s %s (%s)\n"
                 % (name, meta_version or ver, filename))
        try:
            install_wheel(wheel_file, self.pylib)
        except BaseException as exc:
            self.errors.append("%s: cannot install wheel: %s" % (name, exc))
            return False
        _record_install(self.pylib, name, meta_version or ver, wheel_file)
        self.done.add(key)
        self.ok_count += 1
        return True

    @staticmethod
    def _metadata_version(wheel_path):
        try:
            with zipfile.ZipFile(wheel_path) as zf:
                for name in zf.namelist():
                    parts = name.split("/")
                    if (len(parts) == 2 and parts[0].endswith(".dist-info")
                            and parts[1] == "METADATA"):
                        text = zf.read(name).decode("utf-8", "replace")
                        for line in text.splitlines():
                            if line.lower().startswith("version:"):
                                return line.split(":", 1)[1].strip()
                            if not line.strip():
                                break
        except BaseException:
            pass
        return ""


def install_requirements(bridge, specs, pylib, out, hello_res=None):
    """Install packages with dependencies using the PyPIP helper.

    Returns (installed_count, errors). If PyPIP is absent, returns
    (None, ["PyPIP helper is not installed ..."]).
    """
    info = hello_res if hello_res is not None else hello(bridge)
    if not info or not info.get("ok"):
        return None, ["PyPIP helper is not installed or does not answer"]
    warn = helper_update_hint(info)
    if warn and out is not None:
        out.write(warn)
    inst = _Installer(bridge, pylib, out)
    count, errors = inst.run(specs)
    return count, errors


_PIP_VALUE_OPTS = {
    "--target", "-t", "--platform", "--python-version", "--implementation",
    "--abi", "--only-binary", "--no-binary", "--prefix", "--root", "--src",
    "--upgrade-strategy", "--progress-bar", "--log", "--cache-dir",
    "--index-url", "-i", "--extra-index-url", "--find-links", "-f",
    "--trusted-host", "--config-settings", "-C", "--global-option",
    "--install-option", "--timeout", "--retries",
}

_PIP_SKIP_OPTS = {"-r", "--requirement", "-c", "--constraint", "-e", "--editable"}


def pip_specs(pip_args):
    """Extract package specifiers from 'pip install ...' arguments."""
    args = list(pip_args)
    if args and args[0] in ("pip", "pip3"):
        args = args[1:]
    if not args or args[0] != "install":
        return []
    specs = []
    i = 1
    while i < len(args):
        tok = args[i]
        if tok.startswith("-"):
            if tok in _PIP_SKIP_OPTS:
                return []
            if tok in _PIP_VALUE_OPTS:
                i += 2
                continue
            i += 1
            continue
        if "://" in tok or tok.endswith(".whl") or tok.endswith(".tar.gz") \
                or tok.endswith(".zip") or tok.startswith(".") or os.sep in tok:
            i += 1
            continue
        if tok.startswith("git+") or tok.startswith("http"):
            i += 1
            continue
        specs.append(tok)
        i += 1
    return specs


def pip_fallback(bridge, pip_args, pylib, out, exit_code):
    """Run after pip failed: install the same specs through PyPIP."""
    specs = pip_specs(pip_args)
    if not specs:
        return exit_code
    info = hello(bridge)
    if not info or not info.get("ok"):
        out.write("PyPIP helper is not installed. Install the PyPIP app to get "
                  "packages with native Android wheels.\n")
        return exit_code
    out.write("pip could not install from PyPI. Trying PyPIP helper %s...\n"
              % info.get("version", ""))
    warn = helper_update_hint(info)
    if warn:
        out.write(warn)
    count, errors = install_requirements(bridge, specs, pylib, out, hello_res=info)
    if count is None:
        return exit_code
    for err in errors:
        out.write("[PyPIP] %s\n" % err)
    if errors:
        return exit_code if exit_code else 1
    out.write("[PyPIP] Done. Installed %d package(s).\n" % count)
    return 0

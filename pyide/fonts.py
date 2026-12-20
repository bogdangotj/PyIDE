"""Bundled fonts for PyIDE Desktop (the same fonts as the Android version)."""
import os
import shutil
import subprocess
import sys

from . import i18n

FONT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "fonts")

# key: (file name, label key, family name candidates)
FONTS = [
    ("system", None, "fontSystem", []),
    ("jetbrains", "jetbrains_mono.ttf", "fontJetBrains",
     ["JetBrains Mono"]),
    ("sourcecode", "source_code_pro.ttf", "fontSourceCode",
     ["Source Code Pro"]),
    ("jetbrains_nerd", "jetbrains_nerd.ttf", "fontJetBrainsNerd",
     ["JetBrainsMono NFM", "JetBrainsMono NF", "JetBrainsMono Nerd Font",
      "JetBrains Mono Nerd Font"]),
    ("hasklig_nerd", "hasklig_nerd.otf", "fontHaskligNerd",
     ["Hasklug Nerd Font Mono", "Hasklig Nerd Font", "Hasklug Nerd Font"]),
    ("cascadia", "cascadia_code.ttf", "fontCascadia",
     ["Cascadia Code", "Cascadia Mono"]),
    ("fira", "fira_code.ttf", "fontFira", ["Fira Code"]),
    ("plex", "ibm_plex_mono.ttf", "fontIbmPlex", ["IBM Plex Mono"]),
    ("ubuntu", "ubuntu_mono.ttf", "fontUbuntuMono", ["Ubuntu Mono"]),
    ("robotomono", "roboto_mono.ttf", "fontRobotoMono", ["Roboto Mono"]),
    ("monocraft", "monocraft.ttf", "fontMonocraft", ["Monocraft"]),
    ("custom", None, "fontCustom", []),
]

FONT_KEYS = [entry[0] for entry in FONTS]

SYSTEM_CANDIDATES = [
    "Consolas", "JetBrains Mono", "Cascadia Code", "Fira Code",
    "DejaVu Sans Mono", "Liberation Mono", "Ubuntu Mono", "Courier New",
    "Menlo", "Monaco",
]

_private_faces = []
_fc_done = False
_custom_cache = {}


def font_path(key):
    for name, filename, _label, _cands in FONTS:
        if name == key and filename:
            return os.path.join(FONT_DIR, filename)
    return None


def label(key, t=None):
    for name, _filename, label_key, _cands in FONTS:
        if name == key:
            return (t or i18n.t)(label_key)
    return (t or i18n.t)("fontSystem")


def _load_windows(path):
    try:
        import ctypes
        gdi32 = ctypes.windll.gdi32
        if gdi32.AddFontResourceExW(ctypes.c_wchar_p(path), 0x10, 0):
            _private_faces.append(path)
            return True
    except Exception:
        pass
    return False


def _load_linux(path):
    """Copy the font to the user fonts folder and refresh the font cache."""
    data_home = os.environ.get("XDG_DATA_HOME") or os.path.join(
        os.path.expanduser("~"), ".local", "share")
    target_dir = os.path.join(data_home, "fonts", "PyIDE")
    target = os.path.join(target_dir, os.path.basename(path))
    try:
        os.makedirs(target_dir, exist_ok=True)
        if (not os.path.exists(target)
                or os.path.getsize(target) != os.path.getsize(path)):
            shutil.copyfile(path, target)
            fc_cache = shutil.which("fc-cache")
            if fc_cache:
                subprocess.run([fc_cache, "-f", target_dir],
                               stdout=subprocess.DEVNULL,
                               stderr=subprocess.DEVNULL, timeout=30)
        return True
    except Exception:
        return False


def load_font_file(path):
    """Make one TTF/OTF file available to this app. Returns True on success."""
    if not path or not os.path.isfile(path):
        return False
    if os.name == "nt":
        return _load_windows(path)
    return _load_linux(path)


def load_bundled():
    """Load all bundled fonts into the process (Windows) or user fonts (Linux)."""
    global _fc_done
    if os.name == "nt":
        for key in FONT_KEYS:
            path = font_path(key)
            if path and os.path.isfile(path) and path not in _private_faces:
                _load_windows(path)
        return
    if _fc_done:
        return
    _fc_done = True
    changed = False
    for key in FONT_KEYS:
        path = font_path(key)
        if path and os.path.isfile(path):
            changed = _load_linux(path) or changed
    _ = changed


def _find_family(candidates, families):
    lowered = {family.lower(): family for family in families}
    for candidate in candidates:
        found = lowered.get(candidate.lower())
        if found:
            return found
    for candidate in candidates:
        needle = candidate.lower()
        for low, family in lowered.items():
            if low.startswith(needle):
                return family
    return None


def resolve(families, custom_path=None):
    """Map every font key to a Tk font family name.

    Returns (mapping, labels) where mapping[key] is the family and keys with
    no available family are missing from mapping.
    """
    available = set(families)
    mapping = {}
    for key, _filename, _label_key, cands in FONTS:
        if key == "system":
            mapping[key] = _find_family(SYSTEM_CANDIDATES, available)
            continue
        if key == "custom":
            if custom_path:
                custom = load_custom_family(custom_path)
                if custom:
                    mapping[key] = custom
            continue
        family = _find_family(cands, available)
        if family:
            mapping[key] = family
    return mapping


def _tk_families():
    try:
        import tkinter.font as tkfont
        return set(tkfont.families())
    except Exception:
        return set()


def load_custom_family(path):
    """Load a custom TTF/OTF file and return its family name, or None."""
    if not path or not os.path.isfile(path):
        return None
    key = os.path.abspath(path)
    if key in _custom_cache:
        return _custom_cache[key]
    before = _tk_families()
    if not load_font_file(path):
        return None
    after = _tk_families()
    new = sorted(after - before)
    family = new[0] if new else custom_family_from_path(path)
    _custom_cache[key] = family
    return family


def custom_family_from_path(path):
    """Best-effort family name from a font file name (for the picker label)."""
    base = os.path.splitext(os.path.basename(path))[0]
    return base or "custom"


def entries(app):
    """List of (key, label, family) for the font picker."""
    result = []
    for key, _filename, _label_key, _cands in FONTS:
        if key == "custom" and app.font_map.get("custom") is None:
            continue
        family = app.font_map.get(key)
        if family is None:
            continue
        result.append((key, label(key, app.t), family))
    return result

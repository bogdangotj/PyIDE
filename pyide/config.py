"""Settings for PyIDE Desktop, stored as JSON."""
import json
import os

APP_DIR_NAME = "PyIDE"

DEFAULTS = {
    "theme": "dark",
    "language": "auto",
    "font": "system",
    "custom_font": None,
    "font_size": 11,
    "line_numbers": True,
    "line_num_pos": "left",
    "autocomplete": True,
    "auto_pairs": True,
    "lint_auto": True,
    "encoding": "utf-8",
    "show_invisible": False,
    "autosave": True,
    "animations": True,
}

ENCODINGS = ["utf-8", "gbk", "gb2312"]
FONT_KEYS = (
    "system", "jetbrains", "sourcecode", "jetbrains_nerd", "hasklig_nerd",
    "cascadia", "fira", "plex", "ubuntu", "robotomono", "monocraft",
    "custom",
)
LINE_POSITIONS = ["left", "right"]


def config_dir():
    override = os.environ.get("PYIDE_CONFIG_DIR")
    if override:
        return override
    if os.name == "nt":
        base = os.environ.get("APPDATA") or os.path.expanduser("~")
        return os.path.join(base, APP_DIR_NAME)
    base = os.environ.get("XDG_CONFIG_HOME") or os.path.join(
        os.path.expanduser("~"), ".config")
    return os.path.join(base, APP_DIR_NAME)


def settings_path():
    return os.path.join(config_dir(), "settings.json")


class Config:
    def __init__(self, path=None):
        self.path = path or settings_path()
        self.data = dict(DEFAULTS)
        self.load()

    def load(self):
        try:
            with open(self.path, "r", encoding="utf-8") as f:
                raw = json.load(f)
        except (OSError, ValueError):
            return
        if not isinstance(raw, dict):
            return
        for key, default in DEFAULTS.items():
            if key not in raw:
                continue
            value = raw[key]
            if default is not None and value is not None:
                if isinstance(default, bool) and not isinstance(value, bool):
                    continue
                if isinstance(default, int) and not isinstance(default, int):
                    continue
                if isinstance(default, str) and not isinstance(value, str):
                    continue
            self.data[key] = value
        if self.data.get("theme") not in (
                "dark", "light", "monokai", "dracula", "amoled",
                "mono_industrial", "merbivore", "merbivore_soft",
                "idle_fingers", "gruvbox_dark_hard", "github_dark"):
            self.data["theme"] = DEFAULTS["theme"]
        if self.data.get("encoding") not in ENCODINGS:
            self.data["encoding"] = DEFAULTS["encoding"]
        if self.data.get("font") not in FONT_KEYS:
            self.data["font"] = DEFAULTS["font"]
        if self.data.get("custom_font") is not None and not isinstance(
                self.data.get("custom_font"), str):
            self.data["custom_font"] = None
        if self.data.get("line_num_pos") not in LINE_POSITIONS:
            self.data["line_num_pos"] = DEFAULTS["line_num_pos"]
        size = self.data.get("font_size")
        if not isinstance(size, int) or not 8 <= size <= 36:
            self.data["font_size"] = DEFAULTS["font_size"]

    def get(self, key):
        return self.data.get(key, DEFAULTS.get(key))

    def set(self, key, value):
        self.data[key] = value
        self.save()

    def save(self):
        try:
            os.makedirs(os.path.dirname(self.path), exist_ok=True)
            tmp = self.path + ".tmp"
            with open(tmp, "w", encoding="utf-8") as f:
                json.dump(self.data, f, ensure_ascii=False, indent=2)
            os.replace(tmp, self.path)
        except OSError:
            pass

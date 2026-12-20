"""Color palettes for PyIDE Desktop (same themes as the Android app)."""


class Theme:
    def __init__(self, key, bg, toolbar, panel, text, hint, keyword, string,
                 comment, accent, output_bg, output_text, button_bg,
                 button_text, title_text, selection, label_text, builtin,
                 number):
        self.key = key
        self.bg = bg
        self.toolbar = toolbar
        self.panel = panel
        self.text = text
        self.hint = hint
        self.keyword = keyword
        self.string = string
        self.comment = comment
        self.accent = accent
        self.output_bg = output_bg
        self.output_text = output_text
        self.button_bg = button_bg
        self.button_text = button_text
        self.title_text = title_text
        self.selection = selection
        self.label_text = label_text
        self.builtin = builtin
        self.number = number

    @property
    def def_color(self):
        return self.builtin

    @property
    def class_color(self):
        return self.accent


ORDER = [
    "dark", "light", "monokai", "dracula", "amoled", "mono_industrial",
    "merbivore", "merbivore_soft", "idle_fingers", "gruvbox_dark_hard",
    "github_dark",
]

NAME_KEYS = {
    "dark": "themeDark",
    "light": "themeLight",
    "monokai": "themeMonokai",
    "dracula": "themeDracula",
    "amoled": "themeAmoled",
    "mono_industrial": "themeMonoIndustrial",
    "merbivore": "themeMerbivore",
    "merbivore_soft": "themeMerbivoreSoft",
    "idle_fingers": "themeIdleFingers",
    "gruvbox_dark_hard": "themeGruvboxHard",
    "github_dark": "themeGithubDark",
}

THEMES = {
    "dark": Theme(
        "dark", "#1E1E1E", "#2D2D2D", "#252526", "#D4D4D4", "#666666",
        "#569CD6", "#CE9178", "#6A9955", "#9CDCFE",
        "#181818", "#CCCCCC", "#3C3C3C", "#DDDDDD",
        "#9CDCFE", "#264F78", "#888888",
        "#DCDCAA", "#B5CEA8"),
    "light": Theme(
        "light", "#FDFDFD", "#E8E8E8", "#F0F0F0", "#1F1F1F", "#999999",
        "#0000CC", "#A31515", "#008000", "#005A9E",
        "#F5F5F5", "#1F1F1F", "#DADADA", "#222222",
        "#005A9E", "#ADD6FF", "#666666",
        "#795E26", "#098658"),
    "monokai": Theme(
        "monokai", "#272822", "#3E3D32", "#2F3029", "#F8F8F2", "#75715E",
        "#F92672", "#E6DB74", "#75715E", "#A6E22E",
        "#1E1F1C", "#F8F8F2", "#49483E", "#F8F8F2",
        "#A6E22E", "#49483E", "#9E9D8C",
        "#66D9EF", "#AE81FF"),
    "dracula": Theme(
        "dracula", "#282A36", "#343746", "#2E303E", "#F8F8F2", "#6272A4",
        "#FF79C6", "#F1FA8C", "#6272A4", "#8BE9FD",
        "#21222C", "#F8F8F2", "#44475A", "#F8F8F2",
        "#8BE9FD", "#44475A", "#9AA0C0",
        "#50FA7B", "#BD93F9"),
    "amoled": Theme(
        "amoled", "#000000", "#000000", "#080808", "#E6E6E6", "#555555",
        "#6CB6FF", "#E5A97A", "#5F8F4E", "#4FC3F7",
        "#000000", "#D8D8D8", "#141414", "#EEEEEE",
        "#6CB6FF", "#1F3A5F", "#808080",
        "#FFD580", "#B5CEA8"),
    "mono_industrial": Theme(
        "mono_industrial", "#222222", "#2B2B2B", "#2B2B2B", "#DDDDDD",
        "#666666", "#FF9D00", "#FFEE80", "#666666", "#FF9D00",
        "#1A1A1A", "#DDDDDD", "#333333", "#EEEEEE",
        "#FF9D00", "#444444", "#888888",
        "#FFB454", "#A5C261"),
    "merbivore": Theme(
        "merbivore", "#161616", "#202020", "#1F1F1F", "#E6E1DC", "#555555",
        "#FC6F20", "#A5C261", "#555555", "#FC6F20",
        "#101010", "#E6E1DC", "#2A2A2A", "#E6E1DC",
        "#FC6F20", "#404040", "#888888",
        "#FFE600", "#FC6F20"),
    "merbivore_soft": Theme(
        "merbivore_soft", "#1C1C1C", "#262626", "#242424", "#E6E1DC",
        "#666666", "#E8853A", "#9DBF6A", "#666666", "#E8853A",
        "#151515", "#E6E1DC", "#323232", "#E6E1DC",
        "#E8853A", "#454545", "#929292",
        "#E5C07B", "#E8853A"),
    "idle_fingers": Theme(
        "idle_fingers", "#323232", "#3A3A3A", "#3A3A3A", "#FFFFFF", "#7E7E7E",
        "#FFF700", "#A5C261", "#7E7E7E", "#FFF700",
        "#2A2A2A", "#E8E8E8", "#454545", "#FFFFFF",
        "#FFF700", "#4A4A4A", "#9A9A9A",
        "#FFE792", "#FF9800"),
    "gruvbox_dark_hard": Theme(
        "gruvbox_dark_hard", "#1D2021", "#282828", "#282828", "#EBDBB2",
        "#7C6F64", "#FB4934", "#B8BB26", "#928374", "#FABD2F",
        "#171918", "#EBDBB2", "#3C3836", "#EBDBB2",
        "#FABD2F", "#504945", "#A89984",
        "#8EC07C", "#D3869B"),
    "github_dark": Theme(
        "github_dark", "#0D1117", "#161B22", "#161B22", "#C9D1D9", "#6E7681",
        "#FF7B72", "#A5D6FF", "#8B949E", "#58A6FF",
        "#010409", "#C9D1D9", "#21262D", "#C9D1D9",
        "#58A6FF", "#264F78", "#8B949E",
        "#D2A8FF", "#79C0FF"),
}


def by_key(key):
    return THEMES.get(key, THEMES["dark"])

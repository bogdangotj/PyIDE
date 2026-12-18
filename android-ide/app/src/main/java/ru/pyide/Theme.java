package ru.pyide;

/** Color palettes for the editor. */
public class Theme {
    public final String key;
    public final int bg;
    public final int toolbar;
    public final int panel;
    public final int text;
    public final int hint;
    public final int keyword;
    public final int string;
    public final int comment;
    public final int accent;
    public final int outputBg;
    public final int outputText;
    public final int buttonBg;
    public final int buttonText;
    public final int titleText;
    public final int selection;
    public final int labelText;
    public final int builtin;
    public final int number;

    private Theme(String key, int bg, int toolbar, int panel, int text, int hint,
                  int keyword, int string, int comment, int accent,
                  int outputBg, int outputText, int buttonBg, int buttonText,
                  int titleText, int selection, int labelText,
                  int builtin, int number) {
        this.key = key;
        this.bg = bg;
        this.toolbar = toolbar;
        this.panel = panel;
        this.text = text;
        this.hint = hint;
        this.keyword = keyword;
        this.string = string;
        this.comment = comment;
        this.accent = accent;
        this.outputBg = outputBg;
        this.outputText = outputText;
        this.buttonBg = buttonBg;
        this.buttonText = buttonText;
        this.titleText = titleText;
        this.selection = selection;
        this.labelText = labelText;
        this.builtin = builtin;
        this.number = number;
    }

    public static final Theme DARK = new Theme(
            "dark", 0xFF1E1E1E, 0xFF2D2D2D, 0xFF252526, 0xFFD4D4D4, 0xFF666666,
            0xFF569CD6, 0xFFCE9178, 0xFF6A9955, 0xFF9CDCFE,
            0xFF181818, 0xFFCCCCCC, 0xFF3C3C3C, 0xFFDDDDDD,
            0xFF9CDCFE, 0xFF264F78, 0xFF888888,
            0xFFDCDCAA, 0xFFB5CEA8);

    public static final Theme LIGHT = new Theme(
            "light", 0xFFFDFDFD, 0xFFE8E8E8, 0xFFF0F0F0, 0xFF1F1F1F, 0xFF999999,
            0xFF0000CC, 0xFFA31515, 0xFF008000, 0xFF005A9E,
            0xFFF5F5F5, 0xFF1F1F1F, 0xFFDADADA, 0xFF222222,
            0xFF005A9E, 0xFFADD6FF, 0xFF666666,
            0xFF795E26, 0xFF098658);

    public static final Theme MONOKAI = new Theme(
            "monokai", 0xFF272822, 0xFF3E3D32, 0xFF2F3029, 0xFFF8F8F2, 0xFF75715E,
            0xFFF92672, 0xFFE6DB74, 0xFF75715E, 0xFFA6E22E,
            0xFF1E1F1C, 0xFFF8F8F2, 0xFF49483E, 0xFFF8F8F2,
            0xFFA6E22E, 0xFF49483E, 0xFF9E9D8C,
            0xFF66D9EF, 0xFFAE81FF);

    public static final Theme DRACULA = new Theme(
            "dracula", 0xFF282A36, 0xFF343746, 0xFF2E303E, 0xFFF8F8F2, 0xFF6272A4,
            0xFFFF79C6, 0xFFF1FA8C, 0xFF6272A4, 0xFF8BE9FD,
            0xFF21222C, 0xFFF8F8F2, 0xFF44475A, 0xFFF8F8F2,
            0xFF8BE9FD, 0xFF44475A, 0xFF9AA0C0,
            0xFF50FA7B, 0xFFBD93F9);

    public static final Theme AMOLED = new Theme(
            "amoled", 0xFF000000, 0xFF000000, 0xFF080808, 0xFFE6E6E6, 0xFF555555,
            0xFF6CB6FF, 0xFFE5A97A, 0xFF5F8F4E, 0xFF4FC3F7,
            0xFF000000, 0xFFD8D8D8, 0xFF141414, 0xFFEEEEEE,
            0xFF6CB6FF, 0xFF1F3A5F, 0xFF808080,
            0xFFFFD580, 0xFFB5CEA8);

    public static Theme byKey(String key) {
        if ("light".equals(key)) {
            return LIGHT;
        }
        if ("amoled".equals(key)) {
            return AMOLED;
        }
        if ("monokai".equals(key)) {
            return MONOKAI;
        }
        if ("dracula".equals(key)) {
            return DRACULA;
        }
        return DARK;
    }
}

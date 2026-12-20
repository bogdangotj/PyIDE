"""Python syntax highlighting for a tkinter Text widget."""
import re

KEYWORDS = {
    "False", "None", "True", "and", "as", "assert", "async", "await",
    "break", "class", "continue", "def", "del", "elif", "else", "except",
    "finally", "for", "from", "global", "if", "import", "in", "is",
    "lambda", "nonlocal", "not", "or", "pass", "raise", "return", "try",
    "while", "with", "yield", "match", "case",
}

BUILTINS = {
    "abs", "aiter", "all", "anext", "any", "ascii", "bin", "bool",
    "breakpoint", "bytearray", "bytes", "callable", "chr", "classmethod",
    "compile", "complex", "delattr", "dict", "dir", "divmod", "enumerate",
    "eval", "exec", "filter", "float", "format", "frozenset", "getattr",
    "globals", "hasattr", "hash", "help", "hex", "id", "input", "int",
    "isinstance", "issubclass", "iter", "len", "list", "locals", "map",
    "max", "memoryview", "min", "next", "object", "oct", "open", "ord",
    "pow", "print", "property", "range", "repr", "reversed", "round",
    "set", "setattr", "slice", "sorted", "staticmethod", "str", "sum",
    "super", "tuple", "type", "vars", "zip", "__init__", "__name__",
    "__main__", "self",
}

# One left-to-right pass. Alternation order matters: a string that starts
# earlier wins over a '#' that appears inside it.
_TOKEN_RE = re.compile(
    r"(?P<comment>#[^\n]*)"
    r"|(?P<string>[rRbBuUfF]{0,2}(?:'''[\s\S]*?'''|\"\"\"[\s\S]*?\"\"\""
    r"|'(?:\\.|[^'\\\n])*'|\"(?:\\.|[^\"\\\n])*\"))"
    r"|(?P<number>(?<![\w.])(?:0[xX][0-9a-fA-F_]+|0[bB][01_]+|0[oO][0-7_]+"
    r"|(?:\d[\d_]*\.?[\d_]*|\.\d[\d_]*)(?:[eE][+-]?\d+)?))"
    r"|(?P<decorator>@[A-Za-z_][\w.]*)"
    r"|(?P<word>[A-Za-z_]\w*)"
)

_DEF_RE = re.compile(r"(?m)^[ \t]*(?:async[ \t]+)?def[ \t]+([A-Za-z_]\w*)")
_CLASS_RE = re.compile(r"(?m)^[ \t]*class[ \t]+([A-Za-z_]\w*)")
_INVISIBLE_RE = re.compile(r"(?m)^[ \t]+|[ ]{2,}|[ \t]+$")

TAGS = ("comment", "string", "number", "decorator", "keyword",
        "builtin", "def", "class")


def tokenize(source):
    """Return a sorted list of (start, end, tag) for the given source."""
    out = []
    for m in _TOKEN_RE.finditer(source):
        kind = m.lastgroup
        if kind in ("comment", "string", "number", "decorator"):
            out.append((m.start(), m.end(), kind))
        elif kind == "word":
            w = m.group()
            if w in KEYWORDS:
                out.append((m.start(), m.end(), "keyword"))
            elif w in BUILTINS:
                out.append((m.start(), m.end(), "builtin"))
    for m in _DEF_RE.finditer(source):
        out.append((m.start(1), m.end(1), "def"))
    for m in _CLASS_RE.finditer(source):
        out.append((m.start(1), m.end(1), "class"))
    out.sort(key=lambda t: t[0])
    return out


def configure_tags(widget, theme, family="Consolas", size=11):
    bold = (family, size, "bold")
    widget.tag_configure("comment", foreground=theme.comment)
    widget.tag_configure("string", foreground=theme.string)
    widget.tag_configure("number", foreground=theme.number)
    widget.tag_configure("decorator", foreground=theme.def_color)
    widget.tag_configure("keyword", foreground=theme.keyword, font=bold)
    widget.tag_configure("builtin", foreground=theme.builtin)
    widget.tag_configure("def", foreground=theme.def_color, font=bold)
    widget.tag_configure("class", foreground=theme.class_color, font=bold)
    widget.tag_configure("invisible", background=theme.toolbar,
                         foreground=theme.hint)
    widget.tag_raise("sel")


def highlight_widget(widget, theme=None, family="Consolas", size=11,
                     show_invisible=False, plain=False):
    """Re-apply syntax tags to the whole Text widget."""
    for tag in TAGS + ("invisible",):
        widget.tag_remove(tag, "1.0", "end")
    if plain:
        return
    src = widget.get("1.0", "end-1c")
    for start, end, tag in tokenize(src):
        widget.tag_add(tag, f"1.0+{start}c", f"1.0+{end}c")
    if show_invisible:
        for m in _INVISIBLE_RE.finditer(src):
            widget.tag_add("invisible", f"1.0+{m.start()}c", f"1.0+{m.end()}c")


def identifiers(source):
    """All identifier names in source, for autocomplete."""
    return set(m.group() for m in _TOKEN_RE.finditer(source)
               if m.lastgroup == "word" and len(m.group()) >= 2)

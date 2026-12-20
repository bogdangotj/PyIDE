"""Built-in help sections for PyIDE Desktop."""

KEYS = [
    "helpSecBasics", "helpSecFiles", "helpSecEditor", "helpSecKeys",
    "helpSecTerminal", "helpSecPip", "helpSecSettings", "helpSecDesktop",
]

TEXT_KEYS = [
    "helpBasics", "helpFiles", "helpEditor", "helpKeys",
    "helpTerminal", "helpPip", "helpSettings", "helpDesktop",
]


def sections(t):
    """Return a list of (title, text) help sections for translator t."""
    return [(t(k), t(tk)) for k, tk in zip(KEYS, TEXT_KEYS)]

"""Simple Python code formatter: indentation, tabs and trailing spaces."""
import io
import tokenize


def format_code(source):
    """Return source with 4-space indents and no trailing whitespace.

    Statement lines get 4 spaces per block level. Lines inside brackets keep
    their relative indentation. The text is returned unchanged (apart from
    tabs and trailing spaces) when it cannot be tokenized.
    """
    text = source.replace("\r\n", "\n").replace("\r", "\n")
    lines = [line.expandtabs(4).rstrip() for line in text.split("\n")]
    while lines and not lines[-1]:
        lines.pop()
    if not lines:
        return ""
    text = "\n".join(lines)
    try:
        tokens = list(tokenize.generate_tokens(io.StringIO(text + "\n").readline))
    except (tokenize.TokenError, IndentationError, SyntaxError):
        return text + "\n"

    depth = 0
    bracket = 0
    info = {}
    for tok in tokens:
        t = tok.type
        if t == tokenize.INDENT:
            depth += 1
        elif t == tokenize.DEDENT:
            depth = max(0, depth - 1)
        elif t in (tokenize.NL, tokenize.NEWLINE, tokenize.ENDMARKER,
                   tokenize.ENCODING):
            continue
        else:
            line = tok.start[0]
            if line not in info:
                info[line] = (depth, bracket)
            if t == tokenize.OP and tok.string in "([{":
                bracket += 1
            elif t == tokenize.OP and tok.string in ")]}":
                bracket = max(0, bracket - 1)

    result = []
    for number, raw in enumerate(lines, start=1):
        if not raw:
            result.append("")
            continue
        if number in info:
            level, brackets = info[number]
            if brackets == 0:
                result.append(" " * (4 * level) + raw.lstrip())
                continue
        result.append(raw)
    return "\n".join(result) + "\n"

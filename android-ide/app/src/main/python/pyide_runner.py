"""Python runner used by the PyIDE Android app.

Captures stdout/stderr, turns stdin into blocking interactive reads, and
supports stopping a running script through a line trace hook.
"""
import marshal
import os
import sys
import traceback


class _Writer:
    def __init__(self, bridge):
        self._bridge = bridge

    def write(self, text):
        if text:
            self._bridge.write(text)
        return len(text)

    def writelines(self, lines):
        for line in lines:
            self.write(line)

    def flush(self):
        pass

    def isatty(self):
        return False


class _Reader:
    def __init__(self, bridge):
        self._bridge = bridge

    def readline(self, size=-1):
        line = self._bridge.readline()
        if line is None:
            if self._bridge.stopped():
                raise KeyboardInterrupt("Stopped by user")
            raise EOFError("end of input")
        return line + "\n"

    def read(self, size=-1):
        return self.readline(size)

    def __iter__(self):
        return self

    def __next__(self):
        line = self.readline()
        if not line:
            raise StopIteration
        return line

    def isatty(self):
        return False


def _pyver_paths(pyver):
    extras = []
    lib_dirs = []
    for root, dirs, files in os.walk(pyver):
        depth = root[len(pyver):].count(os.sep)
        if depth >= 3:
            dirs[:] = []
            continue
        dirs[:] = [d for d in dirs
                   if d not in ("__pycache__", "test", "tests", "idlelib", "tkinter")]
        if os.path.basename(root) == "Lib":
            lib_dirs.append(root)
            dirs[:] = []
    for lib in lib_dirs:
        parent = os.path.dirname(lib)
        if parent and parent not in extras:
            extras.append(parent)
        if lib not in extras:
            extras.append(lib)
    try:
        for root, dirs, files in os.walk(pyver):
            depth = root[len(pyver):].count(os.sep)
            if depth >= 2:
                dirs[:] = []
                continue
            for name in files:
                low = name.lower()
                if low.startswith("python") and low.endswith(".zip"):
                    zpath = os.path.join(root, name)
                    if zpath not in extras:
                        extras.append(zpath)
    except OSError:
        pass
    if pyver not in extras:
        extras.append(pyver)
    return extras


def _extract_zip_fileobj(fileobj, dest, base):
    import zipfile
    count = 0
    with zipfile.ZipFile(fileobj) as zf:
        for info in zf.infolist():
            target = os.path.realpath(os.path.join(dest, info.filename))
            if target != base and not target.startswith(base + os.sep):
                continue
            if info.is_dir():
                os.makedirs(target, exist_ok=True)
            else:
                parent = os.path.dirname(target)
                if parent:
                    os.makedirs(parent, exist_ok=True)
                with zf.open(info) as src, open(target, "wb") as out:
                    while True:
                        chunk = src.read(65536)
                        if not chunk:
                            break
                        out.write(chunk)
                count += 1
    return count


def _extract_tar_fileobj(fileobj, dest, base):
    import tarfile
    if isinstance(fileobj, str):
        opener = tarfile.open(fileobj, mode="r:*")
    else:
        opener = tarfile.open(fileobj=fileobj, mode="r:*")
    with opener as tf:
        members = []
        for member in tf.getmembers():
            target = os.path.realpath(os.path.join(dest, member.name))
            if target != base and not target.startswith(base + os.sep):
                continue
            members.append(member)
        try:
            tf.extractall(dest, members=members, filter="data")
        except TypeError:
            tf.extractall(dest, members=members)
        return sum(1 for member in members if member.isfile())


def extract_archive(data, dest):
    """Unpack a Python .tar.gz (or .zip) archive from bytes into dest."""
    import io
    raw = bytes(data)
    os.makedirs(dest, exist_ok=True)
    base = os.path.realpath(dest)
    if raw[:2] == b"PK":
        return _extract_zip_fileobj(io.BytesIO(raw), dest, base)
    return _extract_tar_fileobj(io.BytesIO(raw), dest, base)


def extract_archive_file(path, dest):
    """Unpack a Python .tar.gz (or .zip) archive file into dest."""
    os.makedirs(dest, exist_ok=True)
    base = os.path.realpath(dest)
    low = str(path).lower()
    if low.endswith(".zip"):
        return _extract_zip_fileobj(path, dest, base)
    return _extract_tar_fileobj(path, dest, base)


def archive_version(pyver):
    """Return X.Y[.Z] parsed from the unpacked archive folder or files, or ''."""
    import re
    if not pyver or not os.path.isdir(pyver):
        return ""
    try:
        entries = os.listdir(pyver)
    except OSError:
        return ""
    for name in entries:
        match = re.match(r"[Pp]ython[-_ ]?(\d+\.\d+(?:\.\d+)?)", name)
        if match:
            return match.group(1)
    for root, dirs, files in os.walk(pyver):
        depth = root[len(pyver):].count(os.sep)
        if depth >= 2:
            dirs[:] = []
            continue
        for name in dirs + files:
            match = re.match(r"[Pp]ython[-_ ]?(\d+\.\d+(?:\.\d+)?)", name)
            if match:
                return match.group(1)
        for name in files:
            low = name.lower()
            if low.startswith("python") and low.endswith((".zip", ".dll")):
                m2 = re.match(r"python(\d)(\d+)\.", low)
                if m2:
                    return m2.group(1) + "." + m2.group(2)
    return ""


def _add_pylib(workdir):
    if not workdir:
        return
    base = os.path.dirname(workdir)
    pylib = os.path.join(base, "pylib")
    if os.path.isdir(pylib) and pylib not in sys.path:
        sys.path.insert(0, pylib)
    pyver = os.path.join(base, "pyver")
    if os.path.isdir(pyver):
        extras = [extra for extra in _pyver_paths(pyver) if os.path.isdir(extra)]
        for extra in reversed(extras):
            if extra in sys.path:
                sys.path.remove(extra)
            sys.path.insert(0, extra)


def make_tracer(bridge, interval=1):
    """Build a trace hook that raises KeyboardInterrupt after Stop is pressed."""
    state = [0]

    def tracer(frame, event, arg):
        if event == "line":
            state[0] += 1
            if state[0] >= interval:
                state[0] = 0
                if bridge.stopped():
                    raise KeyboardInterrupt("Stopped by user")
        return tracer

    return tracer


def _exec_code(program, filename, workdir, bridge, out):
    old_stdout, old_stderr, old_stdin = sys.stdout, sys.stderr, sys.stdin
    old_cwd = None
    code = 0
    try:
        if workdir:
            try:
                old_cwd = os.getcwd()
                os.chdir(workdir)
            except OSError:
                old_cwd = None
        _add_pylib(workdir)
        sys.stdout = out
        sys.stderr = out
        sys.stdin = _Reader(bridge)

        sys.settrace(make_tracer(bridge))
        try:
            namespace = {
                "__name__": "__main__",
                "__file__": filename,
            }
            exec(program, namespace)
        finally:
            sys.settrace(None)
    except SystemExit as exc:
        if exc.code is None:
            code = 0
        elif isinstance(exc.code, int):
            code = exc.code
        else:
            out.write(str(exc.code) + "\n")
            code = 1
    except KeyboardInterrupt:
        out.write("\nStopped.\n")
        code = 130
    except BaseException:
        out.write(traceback.format_exc())
        code = 1
    finally:
        sys.stdout, sys.stderr, sys.stdin = old_stdout, old_stderr, old_stdin
        if old_cwd is not None:
            try:
                os.chdir(old_cwd)
            except OSError:
                pass
    return code


def compile_to_pyc(source, filename, scripts_dir):
    """Compile Python source to a .pyc file in scripts_dir.

    Returns the path to the compiled file. Raises on syntax errors.
    """
    import os
    import py_compile
    base = os.path.basename(filename or "untitled.py")
    if base.endswith(".pyc"):
        base = base[:-4] + ".py"
    if not base.endswith(".py"):
        base += ".py"
    stem = base[:-3]
    py_path = os.path.join(scripts_dir, base)
    pyc_path = os.path.join(scripts_dir, stem + ".pyc")
    os.makedirs(scripts_dir, exist_ok=True)
    with open(py_path, "w", encoding="utf-8") as handle:
        handle.write(source)
    py_compile.compile(py_path, cfile=pyc_path, dfile=base, doraise=True)
    return pyc_path


def lint_code(source, filename):
    """Check Python source with pyflakes. Returns text; empty text means OK."""
    import io
    try:
        from pyflakes import api as flake_api
        from pyflakes import reporter as flake_reporter
    except BaseException as exc:
        return "pyflakes is not available: %s" % exc
    messages = []

    class _Collector(flake_reporter.Reporter):
        def __init__(self):
            flake_reporter.Reporter.__init__(self, io.StringIO(), io.StringIO())

        def unexpectedError(self, name, msg):
            messages.append("%s: %s" % (name, msg))

        def syntaxError(self, name, msg, lineno, offset, text):
            line = (text or "").rstrip("\n").strip()
            out = "%s:%s: %s" % (name, lineno or 0, msg)
            if line:
                out += "\n    " + line
            messages.append(out)

        def flake(self, message):
            messages.append(str(message))

    try:
        flake_api.check(source, filename or "<string>", _Collector())
    except BaseException as exc:
        return "lint error: %s" % exc
    return "\n".join(messages)


def _format_tokens(tokens):
    """Join tokens of one physical line with simple PEP8-like spacing."""
    import keyword
    import tokenize

    binary_ops = {
        "=", "==", "!=", "<", ">", "<=", ">=", "+", "-", "*", "/", "//",
        "%", "**", "@", "&", "|", "^", "<<", ">>", ":=", "->", "+=", "-=",
        "*=", "/=", "//=", "%=", "**=", "@=", "&=", "|=", "^=", ">>=", "<<=",
    }
    unary_keywords = {
        "return", "yield", "if", "elif", "while", "and", "or", "not", "in",
        "is", "lambda", "for", "del", "assert", "else", "from", "import",
        "as", "case", "match", "with", "raise",
    }
    out = ""
    prev = None
    prev_unary = False
    for tok in tokens:
        text = tok.string
        if tok.type == tokenize.ERRORTOKEN and text.strip() == "":
            continue
        unary = False
        if tok.type == tokenize.OP and text in ("+", "-", "~", "*", "**"):
            if prev is None:
                unary = True
            elif prev.type == tokenize.OP and prev.string not in (")", "]", "}"):
                unary = True
            elif prev.type == tokenize.NAME and prev.string in unary_keywords:
                unary = True
        if prev is not None:
            p = prev.string
            ps = prev.type
            space = " "
            if tok.type == tokenize.COMMENT:
                space = "  " if out.strip() else ""
            elif prev_unary:
                space = ""
            elif p == "." or text == ".":
                space = ""
            elif text in (",", ";", ":"):
                space = ""
            elif text in (")", "]", "}"):
                space = ""
            elif p in ("(", "[", "{"):
                space = ""
            elif p in (",", ";", ":"):
                space = " "
            elif text in ("(", "["):
                if ps == tokenize.NAME and not keyword.iskeyword(p):
                    space = ""
                elif p in (")", "]", "}"):
                    space = ""
                else:
                    space = " "
            if text in (",", ";", ":") and p in ("(", "[", "{"):
                space = ""
            out += space + text
        else:
            out += text
        prev_unary = unary
        prev = tok
    return out.rstrip()


def format_code(source):
    """Re-indent Python source with 4 spaces and fix simple spacing."""
    import io
    import tokenize

    lines = source.splitlines()
    if not any(line.strip() for line in lines):
        return source
    try:
        tokens = list(tokenize.generate_tokens(io.StringIO(source).readline))
    except BaseException:
        raise

    skip_types = {tokenize.ENCODING, tokenize.INDENT, tokenize.DEDENT,
                  tokenize.ENDMARKER, tokenize.NL}
    statements = []
    current = []
    comment_rows = {}
    for tok in tokens:
        if tok.type == tokenize.NEWLINE:
            if current:
                statements.append(current)
            current = []
            continue
        if tok.type in skip_types:
            continue
        if tok.type == tokenize.COMMENT:
            if not current:
                comment_rows[tok.start[0]] = tok.string
                continue
        if tok.type == tokenize.ERRORTOKEN and not tok.string.strip():
            continue
        current.append(tok)
    if current:
        statements.append(current)

    stmt_by_row = {}
    infos = []
    for stmt in statements:
        first_row = min(t.start[0] for t in stmt if t.type != tokenize.COMMENT or t is stmt[0])
        last_row = max(t.end[0] for t in stmt)
        infos.append((stmt, first_row, last_row))
        for r in range(first_row, last_row + 1):
            stmt_by_row[r] = len(infos) - 1

    out = []
    stack = [0]
    blank_pending = False
    row = 1
    total = len(lines)
    while row <= total:
        idx = stmt_by_row.get(row)
        if idx is not None:
            stmt, first_row, last_row = infos[idx]
            if row != first_row:
                row += 1
                continue
            if blank_pending and out:
                out.append("")
            blank_pending = False
            raw = lines[first_row - 1].expandtabs(4)
            orig = len(raw) - len(raw.lstrip(" "))
            while len(stack) > 1 and orig < stack[-1]:
                stack.pop()
            if orig > stack[-1]:
                stack.append(orig)
            indent = (len(stack) - 1) * 4
            multiline = any(t.start[0] != t.end[0] for t in stmt)
            if multiline:
                out.append(" " * indent + lines[first_row - 1].strip())
                for r in range(first_row + 1, last_row + 1):
                    out.append(lines[r - 1].rstrip())
            else:
                by_row = {}
                for t in stmt:
                    by_row.setdefault(t.start[0], []).append(t)
                for r in range(first_row, last_row + 1):
                    r_tokens = by_row.get(r, [])
                    if not r_tokens:
                        continue
                    if r == first_row:
                        r_indent = indent
                    else:
                        first_str = r_tokens[0].string
                        if first_str in (")", "]", "}"):
                            r_indent = indent
                        else:
                            r_indent = indent + 4
                    out.append(" " * r_indent + _format_tokens(r_tokens))
            row = last_row + 1
            continue
        if row in comment_rows:
            if blank_pending and out:
                out.append("")
            blank_pending = False
            craw = lines[row - 1].expandtabs(4)
            corig = len(craw) - len(craw.lstrip(" "))
            clevel = max(0, sum(1 for v in stack if v <= corig) - 1)
            out.append(" " * (clevel * 4) + comment_rows[row].strip())
            row += 1
            continue
        if not lines[row - 1].strip():
            blank_pending = True
            row += 1
            continue
        if blank_pending and out:
            out.append("")
        blank_pending = False
        out.append(lines[row - 1].rstrip())
        row += 1

    # Collapse more than one blank line.
    cleaned = []
    for line in out:
        if line == "" and cleaned and cleaned[-1] == "":
            continue
        cleaned.append(line)
    return "\n".join(cleaned).strip("\n") + "\n"


def run(source, filename, workdir, bridge):
    out = _Writer(bridge)
    try:
        program = compile(source, filename, "exec")
    except BaseException:
        out.write(traceback.format_exc())
        bridge.done(1)
        return
    code = _exec_code(program, filename, workdir, bridge, out)
    bridge.done(code)


def run_pyc(data, filename, workdir, bridge):
    out = _Writer(bridge)
    try:
        raw = bytes(data)
        if raw[:4] != b"\x55\x0d\x0d\x0a" and len(raw) >= 16:
            raw = raw[16:]
        program = marshal.loads(raw)
    except BaseException:
        out.write(traceback.format_exc())
        bridge.done(1)
        return
    code = _exec_code(program, filename, workdir, bridge, out)
    bridge.done(code)

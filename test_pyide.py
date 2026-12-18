import os
import sys
import tempfile
import time
import tkinter as tk

sys.path.insert(0, os.path.dirname(__file__))

from pyide.app import IDE
from pyide.highlighter import tokenize
from pyide.runner import PythonRunner


def test_tokenize():
    src = (
        'def foo():\n'
        '    # comment\n'
        '    s = "a # not comment"\n'
        '    return 42\n'
    )
    toks = tokenize(src)
    found = {(tag, src[s:e]) for s, e, tag in toks}
    assert ("keyword", "def") in found, found
    assert ("def", "foo") in found, found
    assert ("comment", "# comment") in found, found
    assert ("string", '"a # not comment"') in found, found
    assert ("number", "42") in found, found
    assert ("keyword", "return") in found, found
    # '#' inside the string must not open a comment token
    assert not any(tag == "comment" and "not comment" in src[s:e]
                   for s, e, tag in toks), found


def test_runner():
    tmp = tempfile.mkdtemp()
    script = os.path.join(tmp, "t.py")
    with open(script, "w", encoding="utf-8") as f:
        f.write('name = input()\nprint("hello", name)\n')
    runner = PythonRunner()
    assert runner.start(script, cwd=tmp)
    runner.send_input("world")
    out = []
    done = None
    deadline = time.time() + 10
    while time.time() < deadline and done is None:
        try:
            kind, payload = runner.queue.get(timeout=0.2)
        except Exception:
            continue
        if kind == "out":
            out.append(payload)
        else:
            done = payload
    assert done == 0, (done, out)
    assert "hello world" in "\n".join(out), out


def test_gui_builds():
    root = tk.Tk()
    root.withdraw()
    ide = IDE(root)
    ide.code.insert("1.0", "def foo():\n    return 1\n")
    root.update_idletasks()
    ide.highlight()
    ide.dirty = False
    ide.close()


if __name__ == "__main__":
    test_tokenize()
    print("tokenize: ok")
    test_runner()
    print("runner: ok")
    test_gui_builds()
    print("gui build: ok")
    print("ALL TESTS PASSED")

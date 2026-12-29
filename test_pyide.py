import io
import json
import os
import re
import sys
import tarfile
import tempfile
import time
import tkinter as tk
import zipfile

sys.path.insert(0, os.path.dirname(__file__))
TMP_CONFIG = tempfile.mkdtemp(prefix="pyide_test_config_")
os.environ["PYIDE_CONFIG_DIR"] = TMP_CONFIG

from pyide import __version__, animations, fonts, i18n, linter, pyarchive, updater
from pyide.app import IDE
from pyide import runner as runner_mod
from pyide.config import Config, DEFAULTS
from pyide.formatter import format_code
from pyide.highlighter import tokenize
from pyide.runner import PythonRepl, PythonRunner
from pyide.terminal import TerminalSession
from pyide.themes import NAME_KEYS, ORDER, THEMES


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
    assert not any(tag == "comment" and "not comment" in src[s:e]
                   for s, e, tag in toks), found


def test_themes():
    assert len(THEMES) == 11 and len(ORDER) == 11
    assert set(ORDER) == set(THEMES)
    assert set(ORDER) == set(NAME_KEYS)
    for key, theme in THEMES.items():
        assert theme.key == key
        for attr in ("bg", "toolbar", "panel", "text", "hint", "keyword",
                     "string", "comment", "accent", "output_bg",
                     "output_text", "selection", "builtin"):
            value = getattr(theme, attr)
            assert re.match(r"^#[0-9A-Fa-f]{6}$", value), (key, attr, value)
    for key in ORDER:
        assert NAME_KEYS[key] in i18n.EN
        assert NAME_KEYS[key] in i18n.RU


def test_fonts():
    assert "system" in fonts.FONT_KEYS and "custom" in fonts.FONT_KEYS
    for key, filename, label_key, _cands in fonts.FONTS:
        assert label_key in i18n.EN and label_key in i18n.RU, label_key
        if filename:
            path = os.path.join(fonts.FONT_DIR, filename)
            assert os.path.isfile(path), path
    # the bundled fonts match the Android assets
    assets = os.path.join(os.path.dirname(__file__), "android-ide", "app",
                          "src", "main", "assets", "fonts")
    if os.path.isdir(assets):
        bundled = sorted(os.listdir(fonts.FONT_DIR))
        assert bundled == sorted(os.listdir(assets)), bundled


def test_updater():
    assert updater.compare_versions("1.1.0", "1.2.0") == -1
    assert updater.compare_versions("1.10.0", "1.9.0") == 1
    assert updater.compare_versions("1.1.0", "1.1") == 0
    assert updater.TAG_RE.match("desktop-v1.1.0")
    assert not updater.TAG_RE.match("v1.9.0")
    original = updater.fetch_releases

    def fake(timeout=10):
        return [
            {"tag_name": "v1.9.0", "body": "android",
             "assets": [{"name": "PyIDE-release.apk", "browser_download_url": "u0"}]},
            {"tag_name": "desktop-v1.0.0", "body": "old",
             "assets": [{"name": "PyIDE-Desktop-Windows.exe", "browser_download_url": "u1"}]},
            {"tag_name": "desktop-v1.2.0", "body": "new notes",
             "html_url": "page",
             "assets": [
                 {"name": "PyIDE-Desktop-Linux", "browser_download_url": "lin"},
                 {"name": "PyIDE-Desktop-Windows.exe", "browser_download_url": "win"}]},
        ]

    updater.fetch_releases = fake
    try:
        info = updater.check("1.1.0")
        assert info.error is None
        assert info.version == "1.2.0", info.version
        assert info.notes == "new notes"
        assert info.page_url == "page"
        assert info.asset_url == ("win" if os.name == "nt" else "lin"), info.asset_url
        assert updater.compare_versions("1.1.0", info.version) < 0
    finally:
        updater.fetch_releases = original

    # GitHub API rate limit (403): fall back to the releases Atom feed
    atom = (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<feed xmlns="http://www.w3.org/2005/Atom">'
        '<entry><link rel="alternate" href="https://github.com/'
        'bogdangotj/PyIDE/releases/tag/v2.0.0"/>'
        '<title>PyIDE 2.0.0</title><content type="html">android</content>'
        '</entry>'
        '<entry><link rel="alternate" href="https://github.com/'
        'bogdangotj/PyIDE/releases/tag/desktop-v2.1.0"/>'
        '<title>PyIDE Desktop desktop-v2.1.0</title>'
        '<content type="html">&lt;p&gt;&lt;strong&gt;2.1.0&lt;/strong&gt;&lt;/p&gt;'
        '&lt;ul&gt;&lt;li&gt;New archive Python&lt;/li&gt;&lt;/ul&gt;</content>'
        '</entry></feed>')
    parsed = updater.parse_atom(atom)
    assert [r["tag_name"] for r in parsed] == ["v2.0.0", "desktop-v2.1.0"]
    assert parsed[1]["body"] == "2.1.0\n- New archive Python", \
        parsed[1]["body"]
    assert len(parsed[1]["assets"]) == 2
    assert parsed[0]["assets"] == []

    def fail(timeout=10):
        raise OSError("HTTP Error 403: Forbidden")

    def fake_atom(timeout=10):
        return atom

    orig_atom = updater.fetch_atom
    updater.fetch_releases = fail
    updater.fetch_atom = fake_atom
    try:
        info = updater.check("2.0.0")
        assert info.error is None, info.error
        assert info.version == "2.1.0", info.version
        assert info.asset_url.endswith(
            "/desktop-v2.1.0/" + ("PyIDE-Desktop-Windows.exe"
                                   if os.name == "nt" else "PyIDE-Desktop-Linux")), \
            info.asset_url
        assert updater.compare_versions("2.0.0", info.version) < 0

        def fail_atom(timeout=10):
            raise OSError("offline")

        updater.fetch_atom = fail_atom
        info = updater.check("2.0.0")
        assert info.error and "403" in info.error, info.error
        assert info.version == ""
    finally:
        updater.fetch_releases = original
        updater.fetch_atom = orig_atom


def test_i18n():
    assert set(i18n.EN) == set(i18n.RU)
    en = i18n.Translator("en")
    ru = i18n.Translator("ru")
    assert en.t("run") == "Run"
    assert ru.t("run") == "Запуск"
    assert en.t("saved", name="x.py") == "Saved x.py"
    assert "x.py" in ru.t("saved", name="x.py")
    # every literal t("key") call in the package must exist in both tables
    pkg = os.path.join(os.path.dirname(__file__), "pyide")
    used = set()
    for name in os.listdir(pkg):
        if not name.endswith(".py"):
            continue
        with open(os.path.join(pkg, name), encoding="utf-8") as f:
            src = f.read()
        used.update(re.findall(r'\.t\("([A-Za-z0-9_]+)"', src))
        used.update(re.findall(r'\bt\("([A-Za-z0-9_]+)"', src))
    missing = used - set(i18n.EN)
    assert not missing, missing
    # placeholder names must match between EN and RU
    for key in i18n.EN:
        pe = set(re.findall(r"\{(\w+)\}", i18n.EN[key]))
        pr = set(re.findall(r"\{(\w+)\}", i18n.RU[key]))
        assert pe == pr, (key, pe, pr)


def test_animations():
    assert animations.blend("#000000", "#FFFFFF", 0.0) == "#000000"
    assert animations.blend("#000000", "#FFFFFF", 1.0) == "#FFFFFF"
    assert animations.blend("#123456", "#123456", 0.5) == "#123456"
    assert animations.blend("bad", "#FFFFFF", 0.5) == "bad"
    assert animations.contrast_text("#FFFFFF") == "#101010"
    assert animations.contrast_text("#000000") == "#FFFFFF"
    assert animations.SPINNER_FRAMES
    for frame in animations.SPINNER_FRAMES:
        assert frame and frame.isascii()


def test_pyarchive():
    pyarchive.remove()
    assert pyarchive.load() is None
    work = tempfile.mkdtemp()
    top = "Python-3.12.1"
    exe_name = "python.exe" if os.name == "nt" else "bin/python3"
    zip_path = os.path.join(work, "python-3.12.1-portable.zip")
    exe_dir = os.path.dirname(exe_name)
    pth_rel = os.path.join(exe_dir, "python312._pth")
    with zipfile.ZipFile(zip_path, "w") as zf:
        zf.writestr(top + "/" + exe_name, "dummy")
        zf.writestr(top + "/" + pth_rel,
                    "python312.zip\n.\n\n#import site\n")
        zf.writestr(top + "/Lib/os.py", "# stdlib\n")
        zf.writestr("../evil.txt", "blocked")
    # A file that is not a working Python is rejected and cleaned up.
    try:
        pyarchive.apply(zip_path)
        raise AssertionError("broken python accepted")
    except pyarchive.NoPythonError:
        pass
    assert pyarchive.load() is None
    assert not os.path.isdir(pyarchive.storage_dir())
    assert not os.path.exists(os.path.join(os.path.dirname(pyarchive.storage_dir()),
                                           "evil.txt"))
    assert runner_mod.python_cmd() == runner_mod.system_python_cmd()

    # With a working Python the archive is used for user code.
    real_probe = pyarchive.probe_executable
    probed = []

    def fake_probe(path):
        probed.append(path)
        return "3.12.1"

    pyarchive.probe_executable = fake_probe
    try:
        meta = pyarchive.apply(zip_path)
    finally:
        pyarchive.probe_executable = real_probe
    assert meta["name"] == "python-3.12.1-portable.zip"
    assert meta["version"] == "3.12.1", meta
    assert probed and probed[0].endswith(os.path.join(
        pyarchive.storage_dir(), top, *exe_name.split("/"))), probed
    assert os.path.normpath(meta["python"]) == os.path.normpath(
        top + "/" + exe_name), meta
    loaded = pyarchive.load()
    assert loaded is not None and loaded["name"] == meta["name"]
    assert loaded["version"] == "3.12.1"
    exe = pyarchive.executable_path(loaded)
    assert exe and os.path.isfile(exe)
    assert runner_mod.python_cmd() == [exe]
    home = pyarchive.home_path(loaded)
    assert os.path.normcase(os.path.realpath(home)) == os.path.normcase(
        os.path.realpath(os.path.join(pyarchive.storage_dir(), top))), home
    assert runner_mod.python_env()["PYTHONHOME"] == home
    pth = os.path.join(pyarchive.storage_dir(), top, pth_rel)
    with open(pth, encoding="utf-8") as f:
        assert "\nimport site\n" in f.read()

    # A source-only archive has no Python to run.
    tar_path = os.path.join(work, "Python-3.11.9.tgz")
    with tarfile.open(tar_path, "w:gz") as tf:
        data = b"# stdlib\n"
        info = tarfile.TarInfo("Python-3.11.9/Lib/json.py")
        info.size = len(data)
        tf.addfile(info, io.BytesIO(data))
    try:
        pyarchive.apply(tar_path)
        raise AssertionError("source archive accepted")
    except pyarchive.NoPythonError:
        pass
    assert pyarchive.load() is None
    assert runner_mod.python_cmd() == runner_mod.system_python_cmd()

    # Old metadata with Lib only is ignored.
    with open(pyarchive.meta_path(), "w", encoding="utf-8") as f:
        json.dump({"name": "old.tar.gz", "version": "3.11",
                   "python": "", "libs": []}, f)
    assert pyarchive.load() is None

    bad = os.path.join(work, "notes.txt")
    with open(bad, "w", encoding="utf-8") as f:
        f.write("x")
    try:
        pyarchive.apply(bad)
        raise AssertionError("bad archive accepted")
    except ValueError:
        pass
    pyarchive.remove()
    assert pyarchive.load() is None
    assert not os.path.isdir(pyarchive.storage_dir())


def test_config():
    path = os.path.join(tempfile.mkdtemp(), "settings.json")
    cfg = Config(path)
    assert cfg.get("theme") == DEFAULTS["theme"]
    assert cfg.get("animations") is True
    cfg.set("theme", "dracula")
    cfg.set("font_size", 16)
    cfg.set("line_numbers", False)
    cfg2 = Config(path)
    assert cfg2.get("theme") == "dracula"
    assert cfg2.get("font_size") == 16
    assert cfg2.get("line_numbers") is False
    with open(path, "w", encoding="utf-8") as f:
        f.write('{"theme": "nope", "font_size": 999, "encoding": "latin-1", '
                '"line_numbers": "yes"}')
    cfg3 = Config(path)
    assert cfg3.get("theme") == "dark"
    assert cfg3.get("font_size") == 11
    assert cfg3.get("encoding") == "utf-8"
    assert cfg3.get("line_numbers") is True


def test_formatter():
    src = "def f():\n  x = 1\n   \n  if x:\n      return x\n  return 0\n"
    expected = ("def f():\n    x = 1\n\n    if x:\n        return x\n"
                "    return 0\n")
    assert format_code(src) == expected, repr(format_code(src))
    assert format_code("") == ""
    assert format_code("x = (1 +\n     2)\n") == "x = (1 +\n     2)\n"
    assert format_code("a = 1  \n\n\n") == "a = 1\n"
    # broken code does not raise
    assert format_code("def (:\n  pass") is not None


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


def test_repl():
    repl = PythonRepl()
    assert repl.start()
    repl.send("x = 5")
    repl.send("x * 2")
    out = []
    deadline = time.time() + 10
    dones = 0
    while time.time() < deadline and dones < 2:
        try:
            kind, payload = repl.queue.get(timeout=0.2)
        except Exception:
            continue
        if kind == "out":
            out.append(payload)
        else:
            dones += 1
    repl.stop()
    assert dones == 2, (dones, out)
    assert "10" in out, out


def test_terminal():
    root_dir = tempfile.mkdtemp()
    s = TerminalSession(cwd=root_dir)
    clear, out = s.execute("echo hello world")
    assert not clear and out == "hello world", out
    s.execute("mkdir sub")
    assert os.path.isdir(os.path.join(root_dir, "sub"))
    s.execute("touch a.txt")
    assert os.path.isfile(os.path.join(root_dir, "a.txt"))
    with open(os.path.join(root_dir, "a.txt"), "w", encoding="utf-8") as f:
        f.write("привет\n")
    _, out = s.execute("cat a.txt")
    assert out == "привет", out
    _, out = s.execute("ls")
    assert "a.txt" in out and "sub/" in out, out
    s.execute("cd sub")
    assert os.path.samefile(s.cwd, os.path.join(root_dir, "sub"))
    s.execute("cd ..")
    _, out = s.execute("cat missing.txt")
    assert out  # error text
    _, out = s.execute("rm sub")
    assert out  # needs -r
    s.execute("rm -r sub")
    assert not os.path.exists(os.path.join(root_dir, "sub"))
    s.execute("rm a.txt")
    assert not os.path.exists(os.path.join(root_dir, "a.txt"))
    if os.name == "nt":
        _, out = s.execute("Write-Output ps-hello")
        assert "ps-hello" in out, out
    _, out = s.execute("pypip status")
    assert "pip" in out.lower()
    _, out = s.execute("python --version")
    assert "python" in out.lower(), out
    clear, out = s.execute("clear")
    assert clear and out == ""


def test_linter():
    installed, lines = linter.run_pyflakes("x = 1\n")
    if not installed:
        assert lines == []
        print("  (pyflakes is not installed: linter checks skipped)")
        return
    assert installed is True
    assert lines == [], lines
    installed, lines = linter.run_pyflakes("print(missing_name)\n")
    assert installed is True
    assert lines, lines
    assert "missing_name" in lines[0], lines
    assert "pyide_lint_" not in lines[0], lines


def wait_for(predicate, timeout=8, root=None):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if root is not None:
            root.update()
        if predicate():
            return True
        time.sleep(0.05)
    if root is not None:
        root.update()
    return predicate()


def test_gui():
    cfg = Config(os.path.join(tempfile.mkdtemp(), "gui_settings.json"))
    root = tk.Tk()
    root.withdraw()
    ide = IDE(root, cfg)
    root.update()

    # toolbar, spinner label, animations switch
    assert ide.toolbar is not None
    assert "run" in ide.toolbar_buttons and "stop" in ide.toolbar_buttons
    assert ide.lbl_spin is not None
    ide.set_option("animations", False)
    assert cfg.get("animations") is False
    ide.set_option("animations", True)

    tab = ide.current
    assert tab is not None and tab in ide.tabs
    tab.code.insert("1.0", "def foo():\n    return 1\n")
    root.update()
    assert tab.dirty
    tab.highlight()
    assert "keyword" in tab.code.tag_names("1.0")
    ide.on_cursor(tab)
    assert "1" in ide.lbl_pos.cget("text")

    # autocomplete
    ide.new_file()
    tab2 = ide.current
    tab2.code.insert("1.0", "pri")
    tab2.code.mark_set("insert", "1.3")
    tab2._update_autocomplete()
    assert "print" in tab2._ac_candidates, tab2._ac_candidates
    assert tab2._ac_candidates[0] == "print"
    tab2._ac_accept()
    assert tab2.get_text() == "print", repr(tab2.get_text())

    # auto-pairs
    ide.new_file()
    tab3 = ide.current

    class Ev:
        char = "("
        keysym = "parenleft"

    tab3._on_key_press(Ev)
    assert tab3.get_text() == "()", repr(tab3.get_text())
    assert tab3.code.index("insert") == "1.1"

    # files: open, save, find, replace, format
    work = tempfile.mkdtemp()
    src_path = os.path.join(work, "sample.py")
    with open(src_path, "w", encoding="utf-8") as f:
        f.write("a = 1\nb = a + 1\n")
    opened = ide.open_path(src_path)
    assert opened is not None and opened.get_text() == "a = 1\nb = a + 1\n"
    opened.code.mark_set("insert", "1.0")
    assert opened.find("a", case_sensitive=True, forward=True)
    n = opened.replace_all("a", "value")
    assert n == 2, n
    assert opened.get_text() == "value = 1\nb = value + 1\n"
    out_path = os.path.join(work, "out.py")
    assert ide.save_tab(opened, out_path)
    assert opened.path == out_path and not opened.dirty
    with open(out_path, encoding="utf-8") as f:
        assert f.read() == "value = 1\nb = value + 1\n"
    opened.set_text("def f():\n  return 2\n")
    ide.format_current()
    assert opened.get_text() == "def f():\n    return 2\n"

    # themes, fonts, options
    ide.set_theme("light")
    assert ide.theme.key == "light"
    assert tab.code.cget("background") == "#FDFDFD"
    ide.set_theme("dracula")
    ide.set_font_size(14)
    assert ide.font_size == 14
    ide.set_option("line_numbers", False)
    ide.set_option("line_num_pos", "right")
    ide.set_option("line_numbers", True)
    ide.set_option("show_invisible", True)
    ide.set_option("show_invisible", False)
    root.update()

    # panels
    for name in ("terminal", "python", "pip", "output"):
        ide.show_panel(name)
        assert ide.active_panel == name
    root.update()

    # terminal panel works end to end
    term = ide.panels["terminal"]
    ide.show_panel("terminal")
    term.entry.insert(0, "echo panel-test")
    term._submit()
    assert wait_for(lambda: "panel-test" in term.text.get("1.0", "end"),
                    root=root), term.text.get("1.0", "end")
    ide.show_panel("output")

    # run a script from the editor
    run_path = os.path.join(work, "run.py")
    with open(run_path, "w", encoding="utf-8") as f:
        f.write('print("from-editor")\n')
    ide.open_path(run_path)
    ide.run_script()
    output = ide.panels["output"]
    def finished():
        text = output.get_text()
        return "exit code 0" in text or "код выхода 0" in text

    assert wait_for(finished, root=root), output.get_text()
    assert "from-editor" in output.get_text()

    # dialogs
    ide.show_find()
    assert ide.find_dialog is not None
    ide.find_dialog.find_entry.insert(0, "from")
    ide.find_dialog.find_next()
    ide.find_dialog.destroy()
    ide.show_goto()
    ide.goto_dialog.line_entry.insert(0, "1")
    ide.goto_dialog.col_entry.insert(0, "2")
    ide.goto_dialog._go()
    ide.show_settings()
    settings = ide.settings_dialog
    assert settings is not None
    settings.search.insert(0, "тема")
    settings._filter()
    settings.search.delete(0, tk.END)
    settings.search.insert(0, "zzzz-nothing")
    settings._filter()
    assert settings.search_icon is not None
    # theme change rebuilds the settings window with the new colors
    ide.set_theme("light")
    ide.reopen_settings()
    root.update()
    assert ide.settings_dialog is not None and ide.settings_dialog is not settings
    assert str(ide.settings_dialog.cget("bg")).lower() == "#f0f0f0"
    ide.settings_dialog.destroy()
    ide.set_theme("dracula")
    # fonts: the picker uses the bundled fonts when they are available
    assert "system" in ide.available_fonts()
    for key in ide.available_fonts():
        if key != "system":
            assert ide.set_font(key)
            break
    ide.set_font("system")
    ide.show_help()
    help_dialog = ide.help_dialog
    assert help_dialog is not None
    help_dialog.search.insert(0, "pip")
    help_dialog._on_search()
    assert help_dialog.results, "help search found nothing for 'pip'"
    first_index = help_dialog.results[0][0]
    help_dialog.listbox.selection_clear(0, tk.END)
    help_dialog.listbox.selection_set(0)
    help_dialog._on_select()
    assert help_dialog._current == first_index
    help_dialog.search.delete(0, tk.END)
    help_dialog._on_search()
    assert not help_dialog.results
    help_dialog.destroy()
    ide.show_about()
    root.update()

    # Python version archive through the app
    pyarchive.remove()
    work_arch = tempfile.mkdtemp()
    arch_top = "Python-3.12.1"
    arch_exe = "python.exe" if os.name == "nt" else "bin/python3"
    arch_zip = os.path.join(work_arch, "python-3.12.1.zip")
    with zipfile.ZipFile(arch_zip, "w") as zf:
        zf.writestr(arch_top + "/" + arch_exe, "dummy")
        zf.writestr(arch_top + "/Lib/os.py", "# stdlib\n")
    real_probe = pyarchive.probe_executable
    pyarchive.probe_executable = lambda path: "3.12.1"
    try:
        ide.start_py_archive(arch_zip)
        assert wait_for(lambda: pyarchive.load() is not None, root=root), \
            "archive was not applied"
    finally:
        pyarchive.probe_executable = real_probe
    assert pyarchive.load()["version"] == "3.12.1"
    assert runner_mod.python_cmd() == [pyarchive.executable_path(pyarchive.load())]
    ide.show_settings()
    root.update()
    assert ide.settings_dialog is not None
    ide.settings_dialog.destroy()
    ide.remove_py_archive()
    assert pyarchive.load() is None
    ide.show_about()
    root.update()

    # lint label and menu action
    ide.select_tab(opened)
    opened.set_text("print(undefined_name)\n")
    ide.lint_current()
    if linter.pyflakes_available():
        assert wait_for(
            lambda: opened.lint_lines == "missing" or bool(
                opened.lint_lines and "undefined_name" in str(opened.lint_lines[0])),
            root=root), opened.lint_lines
        if opened.lint_lines == "missing":
            root.update()
            assert "pyflakes" in ide.lbl_lint.cget("text")
        else:
            assert "undefined_name" in str(opened.lint_lines[0])
            root.update()
            assert "undefined_name" in ide.lbl_lint.cget("text")
    else:
        assert wait_for(lambda: opened.lint_lines == "missing", root=root), \
            opened.lint_lines
        root.update()
        assert "pyflakes" in ide.lbl_lint.cget("text")

    # close without prompts
    for tb in list(ide.tabs):
        tb.dirty = False
    ide.close()


def main():
    tests = [
        test_tokenize, test_themes, test_fonts, test_animations, test_updater,
        test_i18n, test_pyarchive, test_config, test_formatter, test_runner,
        test_repl, test_terminal, test_linter, test_gui,
    ]
    for test in tests:
        test()
        print(test.__name__ + ": ok")
    print("ALL TESTS PASSED (PyIDE Desktop " + __version__ + ")")


if __name__ == "__main__":
    main()

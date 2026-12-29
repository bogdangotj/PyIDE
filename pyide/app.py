"""Main window of PyIDE Desktop."""
import os
import queue
import tempfile
import threading
import tkinter as tk
import tkinter.font as tkfont
from tkinter import filedialog, messagebox

from . import __version__, animations, fonts, i18n, linter, pyarchive, updater
from .config import Config
from .dialogs import (AboutDialog, FindDialog, GotoDialog, HelpDialog,
                     LintDialog, SettingsDialog, UpdateDialog)
from .editor import EditorTab
from .formatter import format_code
from .runner import PythonRunner
from .themes import THEMES, by_key
from .widgets import OutputPanel, PipPanel, PythonPanel, TerminalPanel

FONT_CANDIDATES = [
    "JetBrains Mono", "Cascadia Code", "Fira Code", "Source Code Pro",
    "IBM Plex Mono", "Ubuntu Mono", "Roboto Mono", "Consolas",
    "DejaVu Sans Mono", "Liberation Mono", "Courier New", "Menlo", "Monaco",
]
PANELS = ("output", "terminal", "python", "pip")


class IDE:
    def __init__(self, root, config=None):
        self.root = root
        self.config = config or Config()
        self.lang = i18n.resolve_language(self.config.get("language"))
        self.tr = i18n.set_language(self.lang)
        self.t = self.tr.t
        self.theme = by_key(self.config.get("theme"))
        fonts.load_bundled()
        self._all_fonts = set(tkfont.families(root))
        self.font_map = fonts.resolve(self._all_fonts,
                                      self.config.get("custom_font"))
        font_key = self.config.get("font")
        if font_key not in self.font_map:
            font_key = "system"
        self.font_key = font_key
        self.font_family = self.font_map.get(font_key) or self._pick_font(None)
        self.font_size = int(self.config.get("font_size") or 11)
        self.tabs = []
        self.current = None
        self.tab_widgets = {}
        self.runner = PythonRunner()
        self._work_queue = queue.Queue()
        self.running_tab = None
        self.find_dialog = None
        self.goto_dialog = None
        self.settings_dialog = None
        self.help_dialog = None
        self.update_dialog = None
        self._update_checking = False
        self._flash_job = None
        self._last_dir = None
        self._spinner_job = None
        self._spinner_index = 0
        self._nav_hovers = {}
        self.toolbar_buttons = {}

        root.title("PyIDE Desktop")
        root.geometry("1100x760")
        root.minsize(720, 480)
        self.active_panel = "output"
        self._build_layout()
        self.apply_theme()
        self._bind_keys()
        root.protocol("WM_DELETE_WINDOW", self.close)
        self.new_file()
        self._poll_runner()
        self._poll_work()

    # ---------- fonts ----------
    def _pick_font(self, preferred):
        if preferred and preferred in self._all_fonts:
            return preferred
        for name in FONT_CANDIDATES:
            if name in self._all_fonts:
                return name
        return "TkFixedFont"

    def available_fonts(self):
        return [key for key, _label, _family in fonts.entries(self)]

    # ---------- layout ----------
    def _build_layout(self):
        theme = self.theme
        self.statusbar = tk.Frame(self.root, bg=theme.toolbar)
        self.statusbar.pack(side=tk.BOTTOM, fill=tk.X)
        self.lbl_pos = tk.Label(self.statusbar, text="", anchor="w")
        self.lbl_pos.pack(side=tk.LEFT, padx=8, pady=2)
        self.lbl_msg = tk.Label(self.statusbar, text="", anchor="w")
        self.lbl_msg.pack(side=tk.LEFT, padx=8, pady=2)
        self.lbl_lint = tk.Label(self.statusbar, text="", anchor="e",
                                 cursor="hand2")
        self.lbl_lint.pack(side=tk.RIGHT, padx=8, pady=2)
        self.lbl_lint.bind("<Button-1>", lambda e: self.show_lint_results())
        self.lbl_spin = tk.Label(self.statusbar, text="", anchor="e")
        self.lbl_spin.pack(side=tk.RIGHT, padx=(4, 0), pady=2)

        self.toolbar = tk.Frame(self.root, bg=theme.toolbar)
        self.toolbar.pack(side=tk.TOP, fill=tk.X)
        self._rebuild_toolbar()

        self.paned = tk.PanedWindow(self.root, orient=tk.VERTICAL,
                                    sashwidth=5, bd=0, sashrelief=tk.FLAT)
        self.paned.pack(fill=tk.BOTH, expand=True)

        self.top = tk.Frame(self.paned, bg=theme.bg)
        self.tabbar = tk.Frame(self.top, bg=theme.toolbar)
        self.tabbar.pack(fill=tk.X)
        self.editor_host = tk.Frame(self.top, bg=theme.bg)
        self.editor_host.pack(fill=tk.BOTH, expand=True)
        self.paned.add(self.top, stretch="always", minsize=180)

        self.bottom = tk.Frame(self.paned, bg=theme.panel)
        self.bottom_nav = tk.Frame(self.bottom, bg=theme.toolbar)
        self.bottom_nav.pack(fill=tk.X)
        self.panel_keys = {
            "output": "panelOutput",
            "terminal": "panelTerminal",
            "python": "panelPython",
            "pip": "panelPip",
        }
        self._rebuild_nav()
        self.bottom_host = tk.Frame(self.bottom, bg=theme.panel)
        self.bottom_host.pack(fill=tk.BOTH, expand=True)
        self.panels = {
            "output": OutputPanel(self.bottom_host, self.t),
            "terminal": TerminalPanel(self.bottom_host, self.t),
            "python": PythonPanel(self.bottom_host, self.t),
            "pip": PipPanel(self.bottom_host, self.t),
        }
        self.panels["output"].on_send = self._send_stdin
        self.paned.add(self.bottom, minsize=120)
        self.active_panel = "output"
        self._show_panel_only("output")

    def _show_panel_only(self, name):
        for key, panel in self.panels.items():
            panel.pack_forget()
            if key == name:
                panel.pack(fill=tk.BOTH, expand=True)
        self.active_panel = name
        self._style_nav_buttons()

    def _rebuild_nav(self):
        theme = self.theme
        for child in self.bottom_nav.winfo_children():
            child.destroy()
        self.panel_buttons = {}
        self.panel_indicators = {}
        self._nav_hovers = {}
        for name in PANELS:
            holder = tk.Frame(self.bottom_nav, bg=theme.toolbar)
            holder.pack(side=tk.LEFT)
            button = tk.Button(
                holder, text=self.t(self.panel_keys[name]),
                command=lambda n=name: self.show_panel(n), relief="flat",
                bd=0, padx=12, pady=4, highlightthickness=0, cursor="hand2")
            button.pack(side=tk.TOP, fill=tk.X)
            indicator = tk.Frame(holder, height=2, bg=theme.toolbar)
            indicator.pack(side=tk.BOTTOM, fill=tk.X)
            self.panel_buttons[name] = button
            self.panel_indicators[name] = indicator
        self._style_nav_buttons()

    def _style_nav_buttons(self):
        theme = self.theme
        for name, button in self.panel_buttons.items():
            active = name == self.active_panel
            base_bg = theme.bg if active else theme.toolbar
            fg = theme.accent if active else theme.label_text
            button.configure(
                bg=base_bg, fg=fg, activebackground=theme.bg,
                activeforeground=theme.accent,
                font=(self.font_family, max(8, self.font_size - 1),
                      "bold" if active else "normal"))
            indicator = self.panel_indicators.get(name)
            if indicator is not None:
                indicator.configure(
                    bg=theme.accent if active else theme.toolbar)
            hover = self._nav_hovers.get(name)
            if hover is None:
                hover = animations.HoverColor(
                    button, self, base_bg, theme.button_bg, fg,
                    theme.accent if active else theme.text)
                self._nav_hovers[name] = hover
            hover.normal_bg = base_bg
            hover.hover_bg = theme.button_bg
            hover.normal_fg = fg
            hover.hover_fg = theme.accent if active else theme.text
            hover._bg = base_bg
            hover._fg = fg

    def _rebuild_toolbar(self):
        theme = self.theme
        for child in self.toolbar.winfo_children():
            child.destroy()
        self.toolbar_buttons = {}
        items = [
            ("newFile", self.new_file, False),
            ("open", self.open_file, False),
            ("save", self.save_file, False),
            None,
            ("run", self.run_script, True),
            ("stop", self.stop_script, False),
            None,
            ("toolbarFind", self.show_find, False),
            ("settings", self.show_settings, False),
            ("help", self.show_help, False),
        ]
        for item in items:
            if item is None:
                sep = tk.Frame(self.toolbar, width=1, bg=theme.button_bg)
                sep.pack(side=tk.LEFT, fill=tk.Y, padx=6, pady=7)
                continue
            key, command, primary = item
            if primary:
                normal_bg = theme.accent
                fg = animations.contrast_text(theme.accent)
                hover_bg = animations.blend(theme.accent, fg, 0.18)
            else:
                normal_bg = theme.toolbar
                fg = theme.text
                hover_bg = theme.button_bg
            button = tk.Button(
                self.toolbar, text=self.t(key), command=command,
                bg=normal_bg, fg=fg, activebackground=hover_bg,
                activeforeground=fg, relief="flat", bd=0, padx=9, pady=4,
                highlightthickness=0, cursor="hand2",
                font=(self.font_family, max(8, self.font_size - 1),
                      "bold" if primary else "normal"))
            button.pack(side=tk.LEFT, padx=1, pady=4)
            animations.HoverColor(button, self, normal_bg, hover_bg, fg, fg)
            self.toolbar_buttons[key] = button

    def show_panel(self, name):
        self._show_panel_only(name)

    # ---------- menu ----------
    def _build_menu(self):
        theme = self.theme
        t = self.t
        menubar = tk.Menu(
            self.root, bg=theme.toolbar, fg=theme.text,
            activebackground=theme.selection, activeforeground=theme.text,
            bd=0, tearoff=0)

        def make_menu():
            return tk.Menu(
                menubar, tearoff=0, bg=theme.panel, fg=theme.text,
                activebackground=theme.selection,
                activeforeground=theme.text, bd=0)

        fm = make_menu()
        fm.add_command(label=t("newFile"), accelerator="Ctrl+N",
                       command=self.new_file)
        fm.add_command(label=t("open"), accelerator="Ctrl+O",
                       command=self.open_file)
        fm.add_command(label=t("save"), accelerator="Ctrl+S",
                       command=self.save_file)
        fm.add_command(label=t("saveAs"), accelerator="Ctrl+Shift+S",
                       command=self.save_file_as)
        fm.add_separator()
        fm.add_command(label=t("deleteFile"), command=self.delete_file)
        fm.add_separator()
        fm.add_command(label=t("exit"), command=self.close)
        menubar.add_cascade(label=t("menuFile"), menu=fm)

        em = make_menu()
        em.add_command(label=t("undo"), accelerator="Ctrl+Z",
                       command=lambda: self._editor_call("_undo"))
        em.add_command(label=t("redo"), accelerator="Ctrl+Y",
                       command=lambda: self._editor_call("_redo"))
        em.add_separator()
        em.add_command(label=t("findReplace"), accelerator="Ctrl+F",
                       command=self.show_find)
        em.add_command(label=t("gotoLine"), accelerator="Ctrl+G",
                       command=self.show_goto)
        em.add_separator()
        em.add_command(label=t("formatCode"), command=self.format_current)
        menubar.add_cascade(label=t("menuEdit"), menu=em)

        rm = make_menu()
        rm.add_command(label=t("run"), accelerator="F5",
                       command=self.run_script)
        rm.add_command(label=t("stop"), accelerator="Shift+F5",
                       command=self.stop_script)
        rm.add_separator()
        rm.add_command(label=t("compilePyc"), command=self.compile_current)
        rm.add_command(label=t("lint"), command=self.lint_current)
        menubar.add_cascade(label=t("menuRun"), menu=rm)

        vm = make_menu()
        for name in PANELS:
            vm.add_command(label=t(self.panel_keys[name]),
                           command=lambda n=name: self.show_panel(n))
        vm.add_separator()
        vm.add_command(label=t("settings"), accelerator="Ctrl+,",
                       command=self.show_settings)
        menubar.add_cascade(label=t("menuView"), menu=vm)

        hm = make_menu()
        hm.add_command(label=t("help"), accelerator="F1", command=self.show_help)
        hm.add_command(label=t("checkUpdates"), command=self.check_updates)
        hm.add_command(label=t("about"), command=self.show_about)
        menubar.add_cascade(label=t("menuHelp"), menu=hm)

        self.root.config(menu=menubar)
        self.menubar = menubar

    def _editor_call(self, method):
        if self.current is not None:
            getattr(self.current, method)()
        return "break"

    def _bind_keys(self):
        r = self.root
        r.bind("<Control-n>", lambda e: self.new_file())
        r.bind("<Control-o>", lambda e: self.open_file())
        r.bind("<Control-s>", lambda e: self.save_file() or "break")
        r.bind("<Control-Shift-S>", lambda e: self.save_file_as() or "break")
        r.bind("<Control-Shift-s>", lambda e: self.save_file_as() or "break")
        r.bind("<Control-w>", lambda e: self.close_tab(self.current))
        r.bind("<Control-f>", lambda e: self.show_find())
        r.bind("<Control-g>", lambda e: self.show_goto())
        r.bind("<Control-comma>", lambda e: self.show_settings())
        r.bind("<F5>", lambda e: self.run_script())
        r.bind("<Shift-F5>", lambda e: self.stop_script())
        r.bind("<F1>", lambda e: self.show_help())

    # ---------- theme ----------
    def apply_theme(self):
        theme = self.theme
        family = self.font_family
        size = self.font_size
        self.root.configure(bg=theme.bg)
        self._build_menu()
        for frame in (self.top, self.editor_host):
            frame.configure(bg=theme.bg)
        for frame in (self.toolbar, self.tabbar, self.bottom_nav,
                      self.statusbar):
            frame.configure(bg=theme.toolbar)
        for frame in (self.bottom, self.bottom_host):
            frame.configure(bg=theme.panel)
        self._rebuild_toolbar()
        small = (family, max(8, size - 1))
        for label in (self.lbl_pos, self.lbl_msg, self.lbl_lint,
                      self.lbl_spin):
            label.configure(bg=theme.toolbar, fg=theme.label_text, font=small)
        self.lbl_lint.configure(fg=theme.accent)
        self.lbl_spin.configure(fg=theme.accent)
        self._style_nav_buttons()
        for panel in self.panels.values():
            panel.apply_theme(theme, family, size)
        for tab in self.tabs:
            tab.apply_theme()
        self._rebuild_tabbar()
        self._update_lint_label()

    def _rebuild_tabbar(self):
        theme = self.theme
        for child in self.tabbar.winfo_children():
            child.destroy()
        self.tab_widgets = {}
        for tab in self.tabs:
            active = tab is self.current
            base = theme.bg if active else theme.toolbar
            frame = tk.Frame(self.tabbar, bg=base)
            frame.pack(side=tk.LEFT, padx=(0, 1), pady=(4, 0))
            row = tk.Frame(frame, bg=base)
            row.pack(fill=tk.X)
            label = tk.Label(
                row, text=self._tab_title(tab), padx=10, pady=4,
                bg=base, fg=theme.text if active else theme.label_text,
                font=(self.font_family, max(8, self.font_size - 1),
                      "bold" if active else "normal"))
            label.pack(side=tk.LEFT)
            label.bind("<Button-1>", lambda e, tb=tab: self.select_tab(tb))
            close = tk.Label(
                row, text="\u2715", padx=6, pady=4, bg=base,
                fg=theme.hint, cursor="hand2",
                font=(self.font_family, max(8, self.font_size - 1)))
            close.pack(side=tk.LEFT)
            close.bind("<Button-1>", lambda e, tb=tab: self.close_tab(tb))
            underline = tk.Frame(
                frame, height=2,
                bg=theme.accent if active else theme.toolbar)
            underline.pack(fill=tk.X)
            self.tab_widgets[tab] = (frame, label)
            if not active:
                animations.HoverColor(label, self, theme.toolbar,
                                      theme.button_bg, theme.label_text,
                                      theme.text)
                animations.HoverColor(close, self, theme.toolbar,
                                      theme.button_bg, theme.hint, theme.text)

    def _tab_title(self, tab):
        title = tab.title()
        if tab.dirty:
            title += " *"
        if tab is self.running_tab:
            title += self.t("running")
        return title

    def _update_tab_titles(self):
        for tab, (_, label) in self.tab_widgets.items():
            try:
                label.configure(text=self._tab_title(tab))
            except tk.TclError:
                pass

    # ---------- tabs ----------
    def new_file(self):
        tab = EditorTab(self, text="")
        self.tabs.append(tab)
        self.select_tab(tab)
        self._schedule_highlight_focus(tab)
        return tab

    def _schedule_highlight_focus(self, tab):
        def focus():
            try:
                tab.code.focus_set()
            except tk.TclError:
                pass
        self.root.after_idle(focus)

    def select_tab(self, tab):
        if tab not in self.tabs:
            return
        if self.current is not None and self.current is not tab:
            self.current.pack_forget()
        self.current = tab
        tab.pack(fill=tk.BOTH, expand=True)
        self._rebuild_tabbar()
        self._update_tab_titles()
        self.on_cursor(tab)
        self._update_lint_label()

    def on_editor_changed(self, tab):
        self._update_tab_titles()

    def on_cursor(self, tab):
        if tab is self.current:
            line, col = tab.cursor_position()
            self.lbl_pos.configure(text=self.t("lineCol", line=line, col=col))

    def close_tab(self, tab):
        if tab is None or tab not in self.tabs:
            return
        if tab.dirty:
            answer = messagebox.askyesnocancel(
                self.t("unsavedTitle"),
                self.t("unsavedText", name=tab.title()), parent=self.root)
            if answer is None:
                return
            if answer and not self.save_tab(tab):
                return
        job = getattr(tab, "_lint_job", None)
        if job is not None:
            try:
                self.root.after_cancel(job)
            except tk.TclError:
                pass
        index = self.tabs.index(tab)
        tab._close_ac()
        tab.pack_forget()
        tab.destroy()
        self.tabs.remove(tab)
        self.tab_widgets.pop(tab, None)
        if self.running_tab is tab:
            self.running_tab = None
        if self.current is tab:
            self.current = None
            if self.tabs:
                self.select_tab(self.tabs[min(index, len(self.tabs) - 1)])
            else:
                self.new_file()
        self._rebuild_tabbar()

    # ---------- status bar ----------
    def flash(self, text):
        self.lbl_msg.configure(text=text)
        if self._flash_job is not None:
            try:
                self.root.after_cancel(self._flash_job)
            except tk.TclError:
                pass
        self._flash_job = self.root.after(4000, self._clear_flash)

    def _clear_flash(self):
        self._flash_job = None
        try:
            self.lbl_msg.configure(text="")
        except tk.TclError:
            pass

    def _update_lint_label(self):
        tab = self.current
        lines = tab.lint_lines if tab is not None else None
        if tab is None or lines is None:
            text = ""
        elif lines == "missing":
            text = self.t("lintMissing")
        elif not lines:
            text = self.t("lintOk")
        else:
            first = lines[0]
            if len(first) > 60:
                first = first[:57] + "..."
            text = self.t("lintFirst", msg=first)
        self.lbl_lint.configure(text=text)

    def show_lint_results(self):
        if self.current is None:
            return
        LintDialog(self, self.current)

    # ---------- lint ----------
    def schedule_lint(self, tab):
        if not self.config.get("lint_auto"):
            return
        if tab.plain:
            tab.lint_lines = None
            if tab is self.current:
                self._update_lint_label()
            return
        job = getattr(tab, "_lint_job", None)
        if job is not None:
            try:
                self.root.after_cancel(job)
            except tk.TclError:
                pass
        tab._lint_job = self.root.after(
            700, lambda tb=tab: self._run_lint_async(tb, False))

    def _run_lint_async(self, tab, show_dialog):
        tab._lint_job = None
        if tab not in self.tabs or tab.plain:
            return
        source = tab.get_text()

        def worker():
            try:
                installed, lines = linter.run_pyflakes(source)
            except Exception:
                installed, lines = False, []
            self._work_queue.put(("lint", tab, installed, lines, show_dialog))

        threading.Thread(target=worker, daemon=True).start()

    def lint_current(self):
        tab = self.current
        if tab is None or tab.plain:
            return
        job = getattr(tab, "_lint_job", None)
        if job is not None:
            try:
                self.root.after_cancel(job)
            except tk.TclError:
                pass
        self._run_lint_async(tab, True)

    def _poll_work(self):
        try:
            while True:
                item = self._work_queue.get_nowait()
                if item and item[0] == "lint":
                    _, tab, installed, lines, show_dialog = item
                    if tab not in self.tabs:
                        continue
                    tab.lint_lines = lines if installed else "missing"
                    if tab is self.current:
                        self._update_lint_label()
                    if show_dialog:
                        LintDialog(self, tab)
                elif item and item[0] == "update_check":
                    _, info, manual = item
                    self._on_update_checked(info, manual)
                elif item and item[0] == "update_downloaded":
                    _, info, path, result = item
                    self._on_update_downloaded(info, path, result)
                elif item and item[0] == "py_archive":
                    _, meta, error = item
                    self._on_py_archive(meta, error)
        except queue.Empty:
            pass
        except tk.TclError:
            return
        try:
            self.root.after(100, self._poll_work)
        except tk.TclError:
            pass

    # ---------- files ----------
    def _file_types(self):
        return [(self.t("pyFiles"), "*.py"), ("Text", "*.txt"),
                (self.t("allFiles"), "*.*")]

    def open_file(self):
        path = filedialog.askopenfilename(
            parent=self.root, title=self.t("openTitle"),
            initialdir=self._last_dir or os.getcwd(),
            filetypes=self._file_types())
        if not path:
            return
        self._last_dir = os.path.dirname(path)
        self.open_path(path)

    def open_path(self, path):
        absolute = os.path.abspath(path)
        for tab in self.tabs:
            if tab.path and os.path.abspath(tab.path) == absolute:
                self.select_tab(tab)
                return tab
        if absolute.lower().endswith(".pyc"):
            messagebox.showinfo(self.t("appName"), self.t("pycNotEditable"),
                                parent=self.root)
            return None
        tab = EditorTab(self, text="")
        try:
            tab.load_file(absolute, self.config.get("encoding"))
        except OSError as exc:
            tab.destroy()
            messagebox.showerror(self.t("appName"),
                                 self.t("openFailed", err=exc),
                                 parent=self.root)
            return None
        self.tabs.append(tab)
        self.select_tab(tab)
        return tab

    def _write(self, tab, path, silent=False):
        try:
            tab.save_file(path)
        except OSError as exc:
            if not silent:
                messagebox.showerror(self.t("appName"),
                                     self.t("saveFailed", err=exc),
                                     parent=self.root)
            return False
        self._update_tab_titles()
        if not silent:
            self.flash(self.t("saved", name=os.path.basename(path)))
        return True

    def save_file(self):
        tab = self.current
        if tab is None:
            return False
        if tab.path is None:
            return self.save_file_as()
        return self._write(tab, tab.path)

    def save_file_as(self):
        tab = self.current
        if tab is None:
            return False
        initial = self._last_dir or os.getcwd()
        path = filedialog.asksaveasfilename(
            parent=self.root, title=self.t("saveAsTitle"), initialdir=initial,
            defaultextension=".py", filetypes=self._file_types())
        if not path:
            return False
        self._last_dir = os.path.dirname(path)
        return self.save_tab(tab, path)

    def save_tab(self, tab, path=None):
        if path is None:
            path = tab.path
        if path is None:
            path = filedialog.asksaveasfilename(
                parent=self.root, title=self.t("saveAsTitle"),
                initialdir=self._last_dir or os.getcwd(),
                defaultextension=".py", filetypes=self._file_types())
            if not path:
                return False
            self._last_dir = os.path.dirname(path)
        return self._write(tab, path, silent=True)

    def delete_file(self):
        tab = self.current
        if tab is None:
            return
        path = tab.path
        if not path:
            self.flash(self.t("noFileToDelete"))
            return
        if not messagebox.askyesno(
                self.t("deleteFileTitle"),
                self.t("deleteFileText", path=path), parent=self.root):
            return
        try:
            os.remove(path)
        except OSError as exc:
            messagebox.showerror(self.t("appName"),
                                 self.t("deleteFailed", err=exc),
                                 parent=self.root)
            return
        tab.dirty = False
        self.close_tab(tab)
        self.flash(self.t("deleted", path=path))

    # ---------- run ----------
    def run_script(self):
        tab = self.current
        if tab is None:
            return
        if tab.plain:
            messagebox.showinfo(self.t("appName"), self.t("cantRunText"),
                                parent=self.root)
            return
        if self.runner.running:
            messagebox.showinfo(self.t("appName"), self.t("alreadyRunning"),
                                parent=self.root)
            return
        try:
            if tab.path:
                if self.config.get("autosave") and not self._write(tab, tab.path, silent=True):
                    return
                run_path = tab.path
            else:
                run_path = os.path.join(tempfile.gettempdir(), "untitled.py")
                with open(run_path, "w", encoding="utf-8", newline="\n") as f:
                    f.write(tab.get_text())
        except OSError as exc:
            messagebox.showerror(self.t("appName"),
                                 self.t("saveFailed", err=exc),
                                 parent=self.root)
            return
        self.show_panel("output")
        self.panels["output"].clear()
        self.panels["output"].append(
            self.t("runningLine", name=os.path.basename(run_path)))
        self.running_tab = tab
        self._update_tab_titles()
        self.runner.start(run_path, cwd=os.path.dirname(run_path) or None)
        self._start_spinner()

    def stop_script(self):
        if self.runner.running:
            self.flash(self.t("stopping"))
            self.runner.stop()

    def _send_stdin(self, text):
        if self.runner.running:
            self.runner.send_input(text)

    def _poll_runner(self):
        try:
            while True:
                kind, payload = self.runner.queue.get_nowait()
                if kind == "out":
                    self.panels["output"].append(payload)
                elif kind == "done":
                    self.panels["output"].append(
                        self.t("finished", code=payload))
                    self.running_tab = None
                    self._stop_spinner()
                    self._update_tab_titles()
        except queue.Empty:
            pass
        except tk.TclError:
            return
        try:
            self.root.after(50, self._poll_runner)
        except tk.TclError:
            pass

    def compile_current(self):
        import py_compile
        tab = self.current
        if tab is None:
            return
        try:
            if tab.path:
                source = tab.path
                out = os.path.splitext(tab.path)[0] + ".pyc"
                dfile = os.path.basename(tab.path)
            else:
                source = os.path.join(tempfile.gettempdir(), "untitled.py")
                with open(source, "w", encoding="utf-8", newline="\n") as f:
                    f.write(tab.get_text())
                out = os.path.join(tempfile.gettempdir(), "untitled.pyc")
                dfile = "untitled.py"
            py_compile.compile(source, cfile=out, dfile=dfile, doraise=True)
        except py_compile.PyCompileError as exc:
            messagebox.showerror(self.t("appName"),
                                 self.t("compileFailed", err=str(exc)),
                                 parent=self.root)
            return
        except OSError as exc:
            messagebox.showerror(self.t("appName"),
                                 self.t("compileFailed", err=str(exc)),
                                 parent=self.root)
            return
        self.flash(self.t("compiledPyc", path=out))

    # ---------- edit helpers ----------
    def format_current(self):
        tab = self.current
        if tab is None:
            return
        old = tab.get_text()
        new = format_code(old)
        if new != old:
            tab.set_text(new)
            self.flash(self.t("formatted"))

    def goto_line(self, line, col=None):
        tab = self.current
        if tab is None:
            return
        last_line = int(tab.code.index("end-1c").split(".")[0])
        line = max(1, min(int(line), last_line))
        line_text = tab.code.get(f"{line}.0", f"{line}.end")
        if col is None:
            col = 1
        col = max(1, min(int(col), len(line_text) + 1))
        tab.code.mark_set("insert", f"{line}.{col - 1}")
        tab.code.see(f"{line}.0")
        tab.code.focus_set()
        self.on_cursor(tab)

    # ---------- settings callbacks ----------
    def set_theme(self, key):
        if key not in THEMES:
            return
        self.theme = THEMES[key]
        self.config.set("theme", key)
        self.apply_theme()

    def set_font(self, key):
        if key not in self.font_map:
            return False
        self.font_key = key
        self.font_family = self.font_map[key]
        self.config.set("font", key)
        self.apply_theme()
        return True

    def set_custom_font(self, path):
        family = fonts.load_custom_family(path)
        if not family:
            return False
        self._all_fonts = set(tkfont.families(self.root)) | {family}
        self.font_map["custom"] = family
        self.font_key = "custom"
        self.font_family = family
        self.config.set("custom_font", path)
        self.config.set("font", "custom")
        self.apply_theme()
        return True

    def set_font_size(self, size):
        try:
            size = int(size)
        except (TypeError, ValueError):
            return
        size = max(8, min(36, size))
        if size == self.font_size:
            return
        self.font_size = size
        self.config.set("font_size", size)
        self.apply_theme()

    def set_option(self, key, value):
        self.config.set(key, value)
        if key in ("line_numbers", "line_num_pos"):
            for tab in self.tabs:
                tab._pack_widgets()
        elif key == "show_invisible":
            for tab in self.tabs:
                tab.highlight()
        elif key == "lint_auto" and value:
            for tab in self.tabs:
                self.schedule_lint(tab)

    # ---------- dialogs ----------
    @staticmethod
    def _alive(dialog):
        try:
            return dialog is not None and dialog.winfo_exists()
        except tk.TclError:
            return False

    def show_find(self):
        if self._alive(self.find_dialog):
            self.find_dialog.deiconify()
            self.find_dialog.lift()
            self.find_dialog.find_entry.focus_set()
            return
        self.find_dialog = FindDialog(self)

    def show_goto(self):
        if self._alive(self.goto_dialog):
            self.goto_dialog.lift()
            return
        self.goto_dialog = GotoDialog(self)

    def show_settings(self):
        if self._alive(self.settings_dialog):
            self.settings_dialog.lift()
            return
        self.settings_dialog = SettingsDialog(self)

    def reopen_settings(self):
        """Rebuild the settings window with the new theme."""
        self.root.after_idle(self._reopen_settings)

    def _reopen_settings(self):
        try:
            if self._alive(self.settings_dialog):
                dialog = self.settings_dialog
                self.settings_dialog = None
                dialog.destroy()
            self.settings_dialog = SettingsDialog(self)
        except tk.TclError:
            pass

    def show_help(self):
        if self._alive(self.help_dialog):
            self.help_dialog.lift()
            return
        self.help_dialog = HelpDialog(self)

    def show_about(self):
        AboutDialog(self)

    # ---------- updates ----------
    def check_updates(self):
        if self._update_checking:
            self.flash(self.t("updateChecking"))
            return
        self._update_checking = True
        self.flash(self.t("updateChecking"))

        def worker():
            info = updater.check(__version__)
            self._work_queue.put(("update_check", info, True))

        threading.Thread(target=worker, daemon=True).start()

    def _on_update_checked(self, info, manual=True):
        self._update_checking = False
        if info.error is not None:
            messagebox.showerror(
                self.t("appName"),
                self.t("updateCheckFailed", err=info.error), parent=self.root)
            return
        if not info.version:
            messagebox.showinfo(self.t("appName"), self.t("updateNoRelease"),
                                parent=self.root)
            return
        cmp = updater.compare_versions(__version__, info.version)
        if cmp < 0:
            self._close_update_dialog()
            self.update_dialog = UpdateDialog(self, info)
        elif cmp > 0:
            messagebox.showinfo(
                self.t("appName"),
                self.t("updateLocalNewer", local=__version__,
                       remote=info.version), parent=self.root)
        else:
            messagebox.showinfo(
                self.t("appName"),
                self.t("updateUpToDate", version=__version__), parent=self.root)

    def _close_update_dialog(self):
        try:
            if self._alive(self.update_dialog):
                dialog = self.update_dialog
                self.update_dialog = None
                dialog.destroy()
        except tk.TclError:
            pass

    def start_update_download(self, info):
        def worker():
            ext = ".exe" if os.name == "nt" else ""
            path = os.path.join(tempfile.gettempdir(),
                                "PyIDE-Desktop-" + info.version + ext)
            try:
                updater.download(info.asset_url, path)
                result = updater.apply_update(path)
            except Exception as exc:
                result = "error:" + (str(exc) or exc.__class__.__name__)
            self._work_queue.put(("update_downloaded", info, path, result))

        threading.Thread(target=worker, daemon=True).start()

    def _on_update_downloaded(self, info, path, result):
        self._close_update_dialog()
        if result == "restart":
            messagebox.showinfo(self.t("appName"),
                                self.t("updateInstalled"), parent=self.root)
            self.close()
        elif result == "manual":
            messagebox.showinfo(self.t("appName"),
                                self.t("updateManual", path=path),
                                parent=self.root)
        else:
            err = result.split(":", 1)[1] if ":" in result else result
            messagebox.showerror(self.t("appName"),
                                 self.t("updateDownloadFailed", err=err),
                                 parent=self.root)

    # ---------- spinner ----------
    def _start_spinner(self):
        self._stop_spinner()
        self._spinner_index = 0
        self._spin_tick()

    def _spin_tick(self):
        self._spinner_job = None
        if not self.runner.running:
            try:
                self.lbl_spin.configure(text="")
            except tk.TclError:
                pass
            return
        try:
            if animations.enabled(self):
                frames = animations.SPINNER_FRAMES
                self.lbl_spin.configure(
                    text=frames[self._spinner_index % len(frames)])
                self._spinner_index += 1
                self._spinner_job = self.root.after(90, self._spin_tick)
            else:
                self.lbl_spin.configure(text=self.t("running"))
                self._spinner_job = self.root.after(200, self._spin_tick)
        except tk.TclError:
            self._spinner_job = None

    def _stop_spinner(self):
        if self._spinner_job is not None:
            try:
                self.root.after_cancel(self._spinner_job)
            except tk.TclError:
                pass
            self._spinner_job = None
        try:
            self.lbl_spin.configure(text="")
        except tk.TclError:
            pass

    # ---------- Python version archive ----------
    def start_py_archive(self, path):
        self.flash(self.t("pyArchiveUnpacking"))

        def worker():
            try:
                meta = pyarchive.apply(path)
                error = None
            except Exception as exc:
                meta = None
                if isinstance(exc, pyarchive.NoPythonError):
                    error = exc
                else:
                    error = str(exc) or exc.__class__.__name__
            self._work_queue.put(("py_archive", meta, error))

        threading.Thread(target=worker, daemon=True).start()

    def _on_py_archive(self, meta, error):
        if error is not None:
            self.flash(self.t("pyArchiveBad"))
            if isinstance(error, pyarchive.NoPythonError):
                text = self.t("pyArchiveNoPython")
            else:
                text = self.t("pyArchiveBad") + ": " + error
            messagebox.showerror(self.t("appName"), text, parent=self.root)
            return
        self.flash(self.t("pyArchiveApplied"))
        if self._alive(self.settings_dialog):
            self.reopen_settings()

    def remove_py_archive(self):
        pyarchive.remove()
        self.flash(self.t("pyArchiveRemoved"))
        if self._alive(self.settings_dialog):
            self.reopen_settings()

    # ---------- close ----------
    def close(self):
        self._stop_spinner()
        for tab in list(self.tabs):
            if tab.dirty:
                answer = messagebox.askyesnocancel(
                    self.t("unsavedTitle"),
                    self.t("unsavedText", name=tab.title()), parent=self.root)
                if answer is None:
                    return
                if answer and not self.save_tab(tab):
                    return
        self.runner.stop()
        self.panels["python"].stop()
        self.panels["pip"].stop()
        self.config.save()
        self.root.destroy()

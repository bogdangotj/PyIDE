"""Dialogs for PyIDE Desktop."""
import platform
import tkinter as tk
from tkinter import filedialog, messagebox

from . import __version__, animations, fonts, help_text, pyarchive
from .config import ENCODINGS
from .themes import NAME_KEYS, ORDER


class _SearchIcon(tk.Canvas):
    """Small magnifier icon drawn in the theme color."""

    def __init__(self, parent, theme, size=18):
        super().__init__(parent, width=size, height=size, bg=theme.panel,
                         highlightthickness=0, bd=0)
        color = theme.label_text
        self.create_oval(3, 3, size - 7, size - 7, outline=color, width=2)
        self.create_line(size - 7, size - 7, size - 3, size - 3,
                         fill=color, width=2)


class FontPicker(tk.Frame):
    """Font selector: every font name in the list is shown in its font."""

    def __init__(self, parent, app, entries, current_key, on_select, small):
        theme = app.theme
        super().__init__(parent, bg=theme.panel)
        self.app = app
        self.entries = entries
        self.on_select = on_select
        self.small = small
        self.theme = theme
        self.popup = None
        current = entries[0]
        for entry in entries:
            if entry[0] == current_key:
                current = entry
                break
        self.button = tk.Button(
            self, text=current[1], command=self.open, bg=theme.button_bg,
            fg=theme.button_text, activebackground=theme.toolbar,
            activeforeground=theme.button_text, relief="flat", bd=0,
            padx=10, pady=4, highlightthickness=0, cursor="hand2",
            font=(current[2], small))
        self.button.pack()

    def open(self):
        if self.popup is not None:
            self.close()
            return
        theme = self.theme
        pop = tk.Toplevel(self)
        pop.overrideredirect(True)
        pop.configure(bg=theme.panel)
        self.popup = pop
        for key, label, family in self.entries:
            item = tk.Label(pop, text=label, font=(family, self.small + 2),
                            bg=theme.panel, fg=theme.text, anchor="w",
                            padx=12, pady=6, cursor="hand2")
            item.pack(fill=tk.X)
            item.bind("<Button-1>", lambda e, k=key: self._choose(k))
            item.bind("<Enter>",
                      lambda e, w=item: w.configure(bg=theme.selection))
            item.bind("<Leave>",
                      lambda e, w=item: w.configure(bg=theme.panel))
        pop.update_idletasks()
        x = self.button.winfo_rootx()
        y = self.button.winfo_rooty() + self.button.winfo_height()
        pop.geometry("+%d+%d" % (x, y))
        pop.bind("<Escape>", lambda e: self.close())
        pop.bind("<FocusOut>", lambda e: self.close())
        pop.focus_force()

    def _choose(self, key):
        self.close()
        self.on_select(key)

    def close(self):
        if self.popup is not None:
            try:
                self.popup.destroy()
            except tk.TclError:
                pass
            self.popup = None


class _Dialog(tk.Toplevel):
    def __init__(self, app, title, resizable=False):
        super().__init__(app.root)
        self.app = app
        self.t = app.t
        self.theme = app.theme
        self.title(title)
        self.configure(bg=self.theme.panel)
        self.transient(app.root)
        self.resizable(resizable, resizable)
        self.protocol("WM_DELETE_WINDOW", self.destroy)
        self.bind("<Escape>", lambda e: self.destroy())
        self._small = max(8, app.font_size - 1)
        animations.fade_window(self, app, slide=10)

    def make_label(self, parent, text, hint=False):
        theme = self.theme
        return tk.Label(
            parent, text=text, bg=theme.panel,
            fg=theme.hint if hint else theme.label_text,
            font=(self.app.font_family, self._small))

    def make_entry(self, parent):
        theme = self.theme
        return tk.Entry(
            parent, bg=theme.output_bg, fg=theme.output_text,
            insertbackground=theme.output_text, relief="flat",
            highlightthickness=1, highlightbackground=theme.toolbar,
            highlightcolor=theme.accent,
            font=(self.app.font_family, self._small))

    def make_button(self, parent, text, command):
        theme = self.theme
        button = tk.Button(
            parent, text=text, command=command, bg=theme.button_bg,
            fg=theme.button_text, activebackground=theme.toolbar,
            activeforeground=theme.button_text, relief="flat", bd=0,
            padx=10, pady=4, highlightthickness=0, cursor="hand2",
            font=(self.app.font_family, self._small))
        animations.HoverColor(button, self.app, theme.button_bg,
                              theme.toolbar, theme.button_text,
                              theme.button_text)
        return button

    def make_check(self, parent, text, var, command=None):
        theme = self.theme
        return tk.Checkbutton(
            parent, text=text, variable=var, command=command,
            bg=theme.panel, fg=theme.text, activebackground=theme.panel,
            activeforeground=theme.text, selectcolor=theme.output_bg,
            highlightthickness=0, bd=0, anchor="w")

    def make_option(self, parent, var, values, command):
        theme = self.theme
        menu_widget = tk.OptionMenu(parent, var, *values, command=command)
        menu_widget.configure(
            bg=theme.button_bg, fg=theme.button_text,
            activebackground=theme.toolbar, activeforeground=theme.button_text,
            relief="flat", bd=0, highlightthickness=0, padx=8, cursor="hand2")
        menu = menu_widget["menu"]
        menu.configure(bg=theme.panel, fg=theme.text,
                       activebackground=theme.selection,
                       activeforeground=theme.text, bd=0)
        return menu_widget


class FindDialog(_Dialog):
    def __init__(self, app):
        super().__init__(app, app.t("findReplace"))
        self.case = tk.BooleanVar(value=False)
        t = self.t
        top = tk.Frame(self)
        top.pack(fill=tk.X, padx=12, pady=(12, 4))
        self.make_label(top, t("findPlaceholder")).pack(side=tk.LEFT, padx=(0, 8))
        self.find_icon = _SearchIcon(top, self.theme)
        self.find_icon.pack(side=tk.LEFT, padx=(0, 6))
        self.find_entry = self.make_entry(top)
        self.find_entry.pack(side=tk.LEFT, fill=tk.X, expand=True)
        row = tk.Frame(self)
        row.pack(fill=tk.X, padx=12, pady=4)
        self.make_label(row, t("replacePlaceholder")).pack(side=tk.LEFT, padx=(0, 8))
        self.replace_entry = self.make_entry(row)
        self.replace_entry.pack(side=tk.LEFT, fill=tk.X, expand=True)
        self.top_frame = top
        self.row_frame = row

        check_row = tk.Frame(self)
        check_row.pack(fill=tk.X, padx=12, pady=2)
        self.make_check(check_row, t("caseSensitive"), self.case).pack(
            side=tk.LEFT)
        self.check_row = check_row

        buttons = tk.Frame(self)
        buttons.pack(fill=tk.X, padx=12, pady=(6, 12))
        self.buttons = buttons
        self.make_button(buttons, t("findNext"), self.find_next).pack(
            side=tk.LEFT, padx=(0, 6))
        self.make_button(buttons, t("findPrev"), self.find_prev).pack(
            side=tk.LEFT, padx=(0, 6))
        self.make_button(buttons, t("replace"), self.replace).pack(
            side=tk.LEFT, padx=(0, 6))
        self.make_button(buttons, t("replaceAll"), self.replace_all).pack(
            side=tk.LEFT, padx=(0, 6))
        self.make_button(buttons, t("close"), self.destroy).pack(
            side=tk.RIGHT)

        for entry in (self.find_entry, self.replace_entry):
            entry.bind("<Return>", lambda e: self.find_next())
        self.find_entry.focus_set()
        self.bind("<Destroy>", self._on_destroy)

    def _on_destroy(self, event=None):
        if event is None or str(event.widget) == str(self):
            if self.app.find_dialog is self:
                self.app.find_dialog = None

    def _tab(self):
        return self.app.current

    def find_next(self, event=None):
        tab = self._tab()
        if tab is None:
            return "break"
        pattern = self.find_entry.get()
        if not pattern:
            return "break"
        if not tab.find(pattern, bool(self.case.get()), True):
            self.app.flash(self.t("notFound"))
        return "break"

    def find_prev(self):
        tab = self._tab()
        if tab is None:
            return
        pattern = self.find_entry.get()
        if not pattern:
            return
        if not tab.find(pattern, bool(self.case.get()), False):
            self.app.flash(self.t("notFound"))

    def replace(self):
        tab = self._tab()
        if tab is None:
            return
        pattern = self.find_entry.get()
        if not pattern:
            return
        replacement = self.replace_entry.get()
        tab.replace_current(pattern, replacement, bool(self.case.get()))
        if not tab.find(pattern, bool(self.case.get()), True):
            self.app.flash(self.t("notFound"))

    def replace_all(self):
        tab = self._tab()
        if tab is None:
            return
        pattern = self.find_entry.get()
        if not pattern:
            return
        count = tab.replace_all(pattern, self.replace_entry.get(),
                                bool(self.case.get()))
        self.app.flash(self.t("replacedN", n=count))


class GotoDialog(_Dialog):
    def __init__(self, app):
        super().__init__(app, app.t("gotoLineTitle"))
        t = self.t
        frame = tk.Frame(self)
        frame.pack(fill=tk.X, padx=12, pady=(12, 4))
        self.make_label(frame, t("gotoLineLabel")).pack(side=tk.LEFT, padx=(0, 8))
        self.line_entry = self.make_entry(frame)
        self.line_entry.configure(width=8)
        self.line_entry.pack(side=tk.LEFT)
        frame2 = tk.Frame(self)
        frame2.pack(fill=tk.X, padx=12, pady=4)
        self.make_label(frame2, t("gotoLineColumn")).pack(side=tk.LEFT, padx=(0, 8))
        self.col_entry = self.make_entry(frame2)
        self.col_entry.configure(width=8)
        self.col_entry.pack(side=tk.LEFT)
        self.frames = (frame, frame2)
        buttons = tk.Frame(self)
        buttons.pack(fill=tk.X, padx=12, pady=(8, 12))
        self.buttons = buttons
        self.make_button(buttons, t("go"), self._go).pack(side=tk.LEFT)
        self.make_button(buttons, t("cancel"), self.destroy).pack(side=tk.RIGHT)
        self.line_entry.bind("<Return>", lambda e: self._go())
        self.col_entry.bind("<Return>", lambda e: self._go())
        self.line_entry.focus_set()
        self.bind("<Destroy>", self._on_destroy)

    def _on_destroy(self, event=None):
        if event is None or str(event.widget) == str(self):
            if self.app.goto_dialog is self:
                self.app.goto_dialog = None

    def _go(self):
        def number(entry):
            try:
                return int(entry.get().strip())
            except ValueError:
                return None
        line = number(self.line_entry)
        col = number(self.col_entry)
        if line is not None:
            self.app.goto_line(line, col)
        self.destroy()


class SettingsDialog(_Dialog):
    def __init__(self, app):
        super().__init__(app, app.t("settingsTitle"))
        self.geometry("580x660")
        self.items = []
        self.section_index = -1
        t = self.t
        cfg = app.config

        top = tk.Frame(self)
        top.pack(fill=tk.X, padx=12, pady=10)
        self.search_icon = _SearchIcon(top, self.theme)
        self.search_icon.pack(side=tk.LEFT, padx=(0, 6))
        self.search = self.make_entry(top)
        self.search.pack(side=tk.LEFT, fill=tk.X, expand=True)
        self.search.bind("<KeyRelease>", self._filter)
        self.top_frame = top

        self.note = self.make_label(self, "", hint=True)
        self.note.pack(side=tk.BOTTOM, anchor="w", padx=12, pady=(0, 8))
        self.body = tk.Frame(self)
        self.body.pack(fill=tk.BOTH, expand=True, padx=12, pady=(0, 8))
        self.body.configure(bg=self.theme.panel)

        # General
        self._add_section(t("secGeneral"))
        lang_names = [t("langAuto"), t("langEn"), t("langRu")]
        lang_rev = {t("langAuto"): "auto", t("langEn"): "en", t("langRu"): "ru"}
        current_lang = cfg.get("language") if cfg.get("language") in lang_rev.values() else "auto"
        lang_var = tk.StringVar(value={v: k for k, v in lang_rev.items()}[current_lang])

        def lang_changed(value):
            cfg.set("language", lang_rev.get(value, "auto"))
            self.note.configure(text=t("languageRestart"))

        self._add_row(t("language"), lambda p: self.make_option(
            p, lang_var, lang_names, lang_changed),
            "interface language язык интерфейса")

        # Appearance
        self._add_section(t("secAppearance"))
        theme_names = [t(NAME_KEYS[k]) for k in ORDER]
        theme_rev = {t(NAME_KEYS[k]): k for k in ORDER}
        theme_var = tk.StringVar(value=t(NAME_KEYS[app.theme.key]))

        def theme_changed(value):
            key = theme_rev.get(value)
            if key:
                self.app.set_theme(key)
                self.app.reopen_settings()

        self._add_row(t("theme"), lambda p: self.make_option(
            p, theme_var, theme_names, theme_changed), "appearance colors цвета")

        font_entries = fonts.entries(app)

        def font_changed(key):
            if key == "custom":
                self._pick_custom_font()
                return
            self.app.set_font(key)

        self._add_row(t("font"), lambda p: FontPicker(
            p, app, font_entries, app.font_key, font_changed, self._small),
            "appearance font шрифт")

        size_var = tk.StringVar(value=str(app.font_size))

        def size_changed(*_):
            try:
                value = int(size_var.get())
            except ValueError:
                return
            self.app.set_font_size(value)

        def make_spin(parent):
            spin = tk.Spinbox(
                parent, from_=8, to=36, textvariable=size_var, width=5,
                command=size_changed, bg=self.theme.output_bg,
                fg=self.theme.output_text, insertbackground=self.theme.output_text,
                buttonbackground=self.theme.toolbar, relief="flat",
                highlightthickness=1, highlightbackground=self.theme.toolbar,
                highlightcolor=self.theme.accent,
                font=(self.app.font_family, self._small))
            spin.bind("<FocusOut>", size_changed)
            spin.bind("<Return>", lambda e: size_changed())
            return spin

        self._add_row(t("fontSize"), make_spin, "appearance 8-36")
        self._add_check("animations", "animations",
                        "appearance transitions " + t("animationsHint"))

        # Editor
        self._add_section(t("secEditor"))
        self._add_check("line_numbers", "lineNumbers", "editor")
        pos_names = [t("linePosLeft"), t("linePosRight")]
        pos_rev = {t("linePosLeft"): "left", t("linePosRight"): "right"}
        pos_var = tk.StringVar(
            value=t("linePosLeft") if cfg.get("line_num_pos") == "left" else t("linePosRight"))

        def pos_changed(value):
            self.app.set_option("line_num_pos", pos_rev.get(value, "left"))

        self._add_row(t("lineNumbersPos"), lambda p: self.make_option(
            p, pos_var, pos_names, pos_changed), "editor line numbers")
        self._add_check("autocomplete", "autocomplete", "editor")
        self._add_check("auto_pairs", "autoPairs", "editor")
        self._add_check("lint_auto", "lintAuto", "editor pyflakes linter")
        self._add_check("show_invisible", "showInvisible",
                        "editor " + t("showInvisibleHint"))
        enc_var = tk.StringVar(value=cfg.get("encoding"))

        def enc_changed(value):
            self.app.set_option("encoding", value)

        self._add_row(t("encoding"), lambda p: self.make_option(
            p, enc_var, list(ENCODINGS), enc_changed),
            "editor " + t("encodingHint"))

        # Run
        self._add_section(t("secRun"))
        self._add_check("autosave", "autosave", "run")
        self._add_block(t("pyArchive"), self._make_archive_control,
                        "run python archive версия version запуск")

        # Updates
        self._add_section(t("secUpdates"))
        self._add_row(t("checkUpdates"), lambda p: self.make_button(
            p, t("checkUpdates"), self._check_updates),
            "updates github обновления версия version")

        self._filter()

    def _check_updates(self):
        self.app.check_updates()

    def _make_archive_control(self, parent):
        theme = self.theme
        t = self.t
        box = tk.Frame(parent, bg=theme.panel)
        meta = pyarchive.load()
        if meta:
            status = t("pyArchiveCurrent", name=meta.get("name", ""))
            if meta.get("version"):
                status += " (" + t("pyArchivePython",
                                    ver=meta["version"]) + ")"
        else:
            status = t("pyArchiveNone", ver=platform.python_version())
        info = tk.Label(
            box, text=status, bg=theme.panel, fg=theme.label_text,
            font=(self.app.font_family, self._small), justify=tk.RIGHT,
            anchor="e", wraplength=360)
        info.pack(anchor="e")
        hint = tk.Label(
            box, text=t("pyArchiveHint"), bg=theme.panel, fg=theme.hint,
            font=(self.app.font_family, max(8, self._small - 1)),
            justify=tk.RIGHT, anchor="e", wraplength=360)
        hint.pack(anchor="e", pady=(2, 4))
        buttons = tk.Frame(box, bg=theme.panel)
        buttons.pack(anchor="e")
        pick = self.make_button(buttons, t("pickPyArchive"),
                                self._pick_py_archive)
        pick.pack(side=tk.LEFT)
        if meta:
            remove = self.make_button(buttons, t("remove"),
                                      self._remove_py_archive)
            remove.pack(side=tk.LEFT, padx=(6, 0))
        return box

    def _pick_py_archive(self):
        path = filedialog.askopenfilename(
            parent=self, title=self.t("pyArchiveTitle"),
            filetypes=[
                (self.t("pyArchiveFileTypes"),
                 "*.tar.gz *.tgz *.tar.xz *.txz *.tar.bz2 *.zip"),
                (self.t("allFiles"), "*.*")])
        if not path:
            return
        self.note.configure(text=self.t("pyArchiveUnpacking"))
        self.app.start_py_archive(path)

    def _remove_py_archive(self):
        self.app.remove_py_archive()

    def _pick_custom_font(self):
        path = filedialog.askopenfilename(
            parent=self, title=self.t("fontCustomTitle"),
            filetypes=[("TTF / OTF", "*.ttf *.otf"),
                       (self.t("allFiles"), "*.*")])
        if not path:
            return
        if not self.app.set_custom_font(path):
            messagebox.showerror(self.t("appName"),
                                 self.t("fontCustomFailed"), parent=self)
            return
        self.app.reopen_settings()

    def _add_section(self, title):
        self.section_index += 1
        frame = tk.Frame(self.body, bg=self.theme.panel)
        tk.Label(
            frame, text=title, bg=self.theme.panel, fg=self.theme.accent,
            font=(self.app.font_family, max(9, self.app.font_size)),
            anchor="w").pack(side=tk.LEFT)
        self.items.append(("section", frame, title.lower(),
                           self.section_index))

    def _add_row(self, label_text, factory, extra=""):
        frame = tk.Frame(self.body, bg=self.theme.panel)
        self.make_label(frame, label_text).pack(side=tk.LEFT)
        widget = factory(frame)
        widget.pack(side=tk.RIGHT)
        self.items.append(("row", frame, (label_text + " " + extra).lower(),
                           self.section_index))

    def _add_block(self, label_text, factory, extra=""):
        frame = tk.Frame(self.body, bg=self.theme.panel)
        self.make_label(frame, label_text).pack(anchor="w", pady=(0, 2))
        widget = factory(frame)
        widget.pack(fill=tk.X)
        self.items.append(("row", frame, (label_text + " " + extra).lower(),
                           self.section_index))

    def _add_check(self, key, label_key, extra=""):
        var = tk.BooleanVar(value=bool(self.app.config.get(key)))

        def changed():
            self.app.set_option(key, bool(var.get()))

        self._add_row(self.t(label_key), lambda p: self.make_check(
            p, "", var, changed), extra)

    def _filter(self, event=None):
        query = self.search.get().strip().lower()
        rows_visible = []
        section_has_row = {}
        for kind, frame, text, section in self.items:
            if kind == "row":
                visible = (not query) or (query in text)
                rows_visible.append(visible)
                if visible:
                    section_has_row[section] = True
            else:
                rows_visible.append(None)
        for item, visible in zip(self.items, rows_visible):
            kind, frame, text, section = item
            if kind == "section":
                frame.pack_forget()
                if (not query) or section_has_row.get(section):
                    frame.pack(fill=tk.X, padx=2, pady=(12, 4))
            else:
                frame.pack_forget()
                if visible:
                    frame.pack(fill=tk.X, pady=3)

    def destroy(self):
        if self.app.settings_dialog is self:
            self.app.settings_dialog = None
        super().destroy()


class HelpDialog(_Dialog):
    def __init__(self, app):
        super().__init__(app, app.t("helpTitle"), resizable=True)
        self.geometry("900x620")
        self.minsize(640, 400)
        t = self.t
        self.sections = help_text.sections(t)
        self.results = []
        self.query = ""
        self._current = None

        top = tk.Frame(self)
        top.pack(fill=tk.X, padx=12, pady=10)
        self.top_frame = top
        self.make_label(top, t("helpSearchHint")).pack(side=tk.LEFT, padx=(0, 8))
        self.search_icon = _SearchIcon(top, self.theme)
        self.search_icon.pack(side=tk.LEFT, padx=(0, 6))
        self.search = self.make_entry(top)
        self.search.pack(side=tk.LEFT, fill=tk.X, expand=True)
        self.search.bind("<KeyRelease>", self._on_search)
        self.search.bind("<Return>", self._open_first)

        body = tk.Frame(self)
        body.pack(fill=tk.BOTH, expand=True, padx=12, pady=(0, 12))
        self.body_frame = body
        self.listbox = tk.Listbox(
            body, width=32, exportselection=False, activestyle="none",
            bg=self.theme.output_bg, fg=self.theme.output_text,
            selectbackground=self.theme.selection,
            selectforeground=self.theme.text, highlightthickness=0, bd=0,
            font=(app.font_family, self._small))
        self.listbox.pack(side=tk.LEFT, fill=tk.Y)
        self.listbox.bind("<<ListboxSelect>>", self._on_select)
        self.text = tk.Text(
            body, wrap="word", state=tk.DISABLED, padx=10, pady=8,
            bg=self.theme.output_bg, fg=self.theme.output_text,
            font=(app.font_family, app.font_size), highlightthickness=0, bd=0,
            selectbackground=self.theme.selection,
            selectforeground=self.theme.text)
        scroll = tk.Scrollbar(body, command=self.text.yview)
        self.text.configure(yscrollcommand=scroll.set)
        scroll.pack(side=tk.RIGHT, fill=tk.Y)
        self.text.pack(side=tk.LEFT, fill=tk.BOTH, expand=True, padx=(8, 0))
        self.scroll = scroll
        self.text.tag_configure("hl", background=self.theme.selection,
                                foreground=self.theme.text)

        self._show_sections()
        self.search.focus_set()

    def _show_sections(self):
        self.query = ""
        self.results = []
        self.listbox.delete(0, tk.END)
        for title, _ in self.sections:
            self.listbox.insert(tk.END, title)
        if self.sections:
            self.listbox.selection_set(0)
            self._show_section(0)

    def _on_search(self, event=None):
        query = self.search.get().strip()
        if not query:
            self._show_sections()
            return
        low = query.lower()
        found = []
        for index, (title, body) in enumerate(self.sections):
            hay = title + "\n" + body
            hay_low = hay.lower()
            count = hay_low.count(low)
            if not count:
                continue
            pos = hay_low.find(low)
            start = max(0, pos - 24)
            end = min(len(hay), pos + len(query) + 36)
            snippet = hay[start:end].replace("\n", " ").strip()
            label = f"{title} \u2014 \u2026{snippet}\u2026"
            found.append((count, index, label))
        found.sort(key=lambda item: (-item[0], item[1]))
        self.query = query
        self.results = [(index, query) for _, index, _ in found]
        self.listbox.delete(0, tk.END)
        if not found:
            self.listbox.insert(tk.END, self.t("helpNoResults"))
            self._set_text(self.t("helpNoResults"))
            return
        for _, _, label in found:
            self.listbox.insert(tk.END, label)
        self.listbox.selection_set(0)
        self._show_section(self.results[0][0], self.results[0][1])

    def _open_first(self, event=None):
        if self.results:
            self._show_section(self.results[0][0], self.results[0][1])
        return "break"

    def _on_select(self, event=None):
        selection = self.listbox.curselection()
        if not selection:
            return
        index = selection[0]
        if self.results:
            if index < len(self.results):
                section, query = self.results[index]
                self._show_section(section, query)
        elif index < len(self.sections):
            self._show_section(index)

    def _set_text(self, content):
        self.text.configure(state=tk.NORMAL)
        self.text.delete("1.0", tk.END)
        self.text.insert("1.0", content)
        self.text.configure(state=tk.DISABLED)

    def _show_section(self, index, query=""):
        if index < 0 or index >= len(self.sections):
            return
        title, body = self.sections[index]
        self._current = index
        self._set_text(body if body.startswith(title) else title + "\n\n" + body)
        first = None
        if query:
            self.text.tag_remove("hl", "1.0", "end")
            pos = "1.0"
            while True:
                found = self.text.search(query, pos, stopindex="end",
                                         nocase=True)
                if not found:
                    break
                end = f"{found}+{len(query)}c"
                self.text.tag_add("hl", found, end)
                if first is None:
                    first = found
                pos = end
            if first is not None:
                self.text.see(first)
        else:
            self.text.yview_moveto(0.0)


class LintDialog(_Dialog):
    def __init__(self, app, tab):
        super().__init__(app, app.t("lintTitle"), resizable=True)
        self.geometry("640x360")
        lines = tab.lint_lines
        if lines == "missing":
            content = self.t("lintMissing")
        elif not lines:
            content = self.t("lintNoIssues")
        elif lines is None:
            content = ""
        else:
            content = "\n".join(lines)
        bottom = tk.Frame(self, bg=self.theme.panel)
        bottom.pack(side=tk.BOTTOM, fill=tk.X)
        self.make_button(bottom, self.t("close"), self.destroy).pack(
            side=tk.RIGHT, padx=12, pady=(0, 12))
        body = tk.Frame(self, bg=self.theme.panel)
        body.pack(fill=tk.BOTH, expand=True, padx=12, pady=12)
        text = tk.Text(
            body, wrap="word", state=tk.NORMAL, padx=10, pady=8,
            bg=self.theme.output_bg, fg=self.theme.output_text,
            font=(app.font_family, self._small), highlightthickness=0, bd=0)
        text.insert("1.0", content)
        text.configure(state=tk.DISABLED)
        scroll = tk.Scrollbar(body, command=text.yview)
        text.configure(yscrollcommand=scroll.set)
        text.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        scroll.pack(side=tk.RIGHT, fill=tk.Y)


class AboutDialog(_Dialog):
    def __init__(self, app):
        super().__init__(app, app.t("aboutTitle"))
        t = self.t
        frame = tk.Frame(self, bg=self.theme.panel)
        frame.pack(fill=tk.BOTH, expand=True, padx=16, pady=16)
        self.frame = frame
        title = tk.Label(frame, text="PyIDE Desktop", bg=self.theme.panel,
                         fg=self.theme.title_text,
                         font=(app.font_family, app.font_size + 6, "bold"))
        title.pack(anchor="w", pady=(0, 4))
        self.title_label = title
        desc = self.make_label(frame, t("aboutText"))
        desc.pack(anchor="w", pady=(0, 10))
        rows = [
            (t("aboutVersion"), __version__),
            (t("aboutPython"), platform.python_version()),
        ]
        meta = pyarchive.load()
        if meta:
            desc = meta.get("name", "")
            if meta.get("version"):
                desc += " (" + t("pyArchivePython", ver=meta["version"]) + ")"
            rows.append((t("aboutPyArchive"), desc))
        rows.extend([
            (t("aboutTk"), str(app.root.tk.call("info", "patchlevel"))),
            (t("aboutPlatform"), platform.system() + " " + platform.release()),
        ])
        for name, value in rows:
            row = tk.Frame(frame, bg=self.theme.panel)
            row.pack(fill=tk.X, pady=2)
            self.make_label(row, name).pack(side=tk.LEFT)
            self.make_label(row, value).pack(side=tk.RIGHT)
        studio = self.make_label(frame, t("aboutStudio"), hint=True)
        studio.pack(anchor="w", pady=(12, 8))
        self.make_button(frame, t("checkUpdates"),
                         app.check_updates).pack(side=tk.LEFT)
        self.make_button(frame, t("close"), self.destroy).pack(
            side=tk.RIGHT)


class UpdateDialog(_Dialog):
    def __init__(self, app, info):
        super().__init__(app, app.t("updateAvailableTitle"), resizable=True)
        self.info = info
        self.geometry("560x420")
        self.minsize(420, 300)
        t = self.t
        body = tk.Frame(self, bg=self.theme.panel)
        body.pack(fill=tk.BOTH, expand=True, padx=16, pady=12)
        self.body = body
        self.header = self.make_label(
            body, t("updateVersionLine", local=__version__,
                    remote=info.version))
        self.header.pack(anchor="w", pady=(0, 8))
        self.changelog_label = self.make_label(body, t("updateChangelog"))
        self.changelog_label.pack(anchor="w")
        self.text = tk.Text(
            body, wrap="word", height=10, state=tk.NORMAL, padx=8, pady=6,
            bg=self.theme.output_bg, fg=self.theme.output_text,
            font=(app.font_family, self._small), highlightthickness=0, bd=0)
        self.text.insert("1.0", info.notes or t("updateBodyEmpty"))
        self.text.configure(state=tk.DISABLED)
        self.text.pack(fill=tk.BOTH, expand=True, pady=(4, 8))
        self.status = self.make_label(body, "", hint=True)
        self.status.pack(anchor="w", pady=(0, 6))
        buttons = tk.Frame(body, bg=self.theme.panel)
        buttons.pack(fill=tk.X)
        self.buttons = buttons
        self.later = self.make_button(buttons, t("updateLater"), self.destroy)
        self.later.pack(side=tk.RIGHT)
        self.install = self.make_button(buttons, t("updateInstall"),
                                        self._install)
        self.install.pack(side=tk.RIGHT, padx=(0, 6))
        if not info.asset_url:
            self.install.configure(state=tk.DISABLED)
            self.status.configure(text=t("updateNoRelease"))

    def _install(self):
        self.install.configure(state=tk.DISABLED)
        self.later.configure(state=tk.DISABLED)
        self.status.configure(text=self.t("updateDownloading"))
        self.app.start_update_download(self.info)

    def destroy(self):
        if getattr(self.app, "update_dialog", None) is self:
            self.app.update_dialog = None
        super().destroy()

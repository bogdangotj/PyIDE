"""Editor tab widget for PyIDE Desktop."""
import os
import re
import time
import tkinter as tk

from . import highlighter

PAIRS = {"(": ")", "[": "]", "{": "}", '"': '"', "'": "'"}
CLOSERS = (")", "]", "}", '"', "'")
WORD_CHAR_RE = re.compile(r"[A-Za-z0-9_]")


class EditorTab(tk.Frame):
    def __init__(self, app, path=None, text="", plain=False):
        super().__init__(app.editor_host)
        self.app = app
        self.path = path
        self.dirty = False
        self.plain = plain or bool(path and path.lower().endswith(".txt"))
        self._highlight_job = None
        self._ac_window = None
        self._ac_list = None
        self._ac_candidates = []
        self._ac_prefix_start = None
        self._ac_index = 0
        self._last_key_time = 0.0
        self._last_key_char = ""
        self._loading = False
        self.lint_lines = None   # None = not checked, "missing", [] or list

        self.linenumbers = tk.Text(
            self, width=4, padx=4, pady=4, takefocus=0, borderwidth=0,
            highlightthickness=0, state=tk.DISABLED, wrap=tk.NONE)
        self.code = tk.Text(
            self, undo=True, autoseparators=False, wrap=tk.NONE,
            borderwidth=0, highlightthickness=0, padx=6, pady=4)
        self.scroll = tk.Scrollbar(self, command=self._on_scroll)
        self.code.configure(yscrollcommand=self._on_yscroll)

        self._pack_widgets()
        self._loading = True
        self.code.insert("1.0", text)
        self._loading = False
        self.code.edit_reset()
        self.code.edit_modified(False)
        self._bind()
        self.apply_theme()
        self._schedule_highlight()

    # ---------- layout ----------
    def _pack_widgets(self):
        for widget in (self.linenumbers, self.code, self.scroll):
            widget.pack_forget()
        self.scroll.pack(side=tk.RIGHT, fill=tk.Y)
        show = bool(self.app.config.get("line_numbers"))
        pos = self.app.config.get("line_num_pos") or "left"
        if show:
            self.linenumbers.pack(side=tk.LEFT if pos == "left" else tk.RIGHT,
                                  fill=tk.Y)
        self.code.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        self._update_line_numbers()

    def apply_theme(self):
        theme = self.app.theme
        family = self.app.font_family
        size = self.app.font_size
        font = (family, size)
        self.configure(bg=theme.bg)
        self.linenumbers.configure(
            bg=theme.bg, fg=theme.hint, font=font, insertbackground=theme.bg,
            selectbackground=theme.bg)
        self.code.configure(
            bg=theme.bg, fg=theme.text, font=font,
            insertbackground=theme.text, selectbackground=theme.selection,
            selectforeground=theme.text)
        highlighter.configure_tags(self.code, theme, family, size)
        self._pack_widgets()
        self._close_ac()
        self.highlight()

    def _bind(self):
        c = self.code
        c.bind("<<Modified>>", self._on_modified)
        c.bind("<KeyPress>", self._on_key_press)
        c.bind("<KeyRelease>", self._on_key_release)
        c.bind("<Return>", self._on_return)
        c.bind("<Tab>", self._on_tab)
        c.bind("<Shift-Tab>", self._on_shift_tab)
        c.bind("<ISO_Left_Tab>", self._on_shift_tab)
        c.bind("<BackSpace>", self._on_backspace)
        c.bind("<FocusOut>", lambda e: self._close_ac())
        c.bind("<<Undo>>", lambda e: self._after_undo())
        c.bind("<<Redo>>", lambda e: self._after_undo())
        c.bind("<Control-z>", lambda e: self._undo())
        c.bind("<Control-Z>", lambda e: self._undo())
        c.bind("<Control-Shift-Z>", lambda e: self._redo())
        c.bind("<Control-Shift-z>", lambda e: self._redo())
        c.bind("<Control-y>", lambda e: self._redo())
        c.bind("<Control-Y>", lambda e: self._redo())

    # ---------- scrolling / line numbers ----------
    def _on_scroll(self, *args):
        self.code.yview(*args)

    def _on_yscroll(self, first, last):
        self.scroll.set(first, last)
        self.linenumbers.yview_moveto(first)
        self._update_line_numbers()

    def _update_line_numbers(self):
        try:
            top_line = int(self.code.index("@0,0").split(".")[0])
            height = max(1, self.code.winfo_height())
            bottom_line = int(self.code.index(f"@0,{height}").split(".")[0]) + 1
            last_line = int(self.code.index("end-1c").split(".")[0])
            bottom_line = max(top_line, min(bottom_line, last_line))
            digits = len(str(last_line))
            lines = "\n".join(str(i) for i in range(top_line, bottom_line + 1))
            self.linenumbers.configure(state=tk.NORMAL, width=max(3, digits + 1))
            self.linenumbers.delete("1.0", tk.END)
            self.linenumbers.insert("1.0", lines)
            self.linenumbers.tag_add("right", "1.0", "end")
            self.linenumbers.tag_configure("right", justify="right")
            self.linenumbers.yview_moveto(self.code.yview()[0])
            self.linenumbers.configure(state=tk.DISABLED)
        except tk.TclError:
            pass

    # ---------- editing ----------
    def _undo(self):
        try:
            self.code.edit_undo()
        except tk.TclError:
            pass
        self._after_undo()
        return "break"

    def _redo(self):
        try:
            self.code.edit_redo()
        except tk.TclError:
            pass
        self._after_undo()
        return "break"

    def _after_undo(self):
        self._update_line_numbers()
        self._schedule_highlight()

    def _on_modified(self, event=None):
        if self._loading:
            return
        if self.code.edit_modified():
            self.code.edit_modified(False)
            self.dirty = True
            self.app.on_editor_changed(self)
            self._schedule_highlight()
            self.app.schedule_lint(self)

    def _on_key_press(self, event):
        if self._ac_window is not None:
            if event.keysym == "Down":
                self._ac_move(1)
                return "break"
            if event.keysym == "Up":
                self._ac_move(-1)
                return "break"
            if event.keysym == "Escape":
                self._close_ac()
                return "break"
            if event.keysym in ("Left", "Right"):
                self._close_ac()
                return None
        if self.plain:
            return None
        ch = event.char
        if not ch or ord(ch) < 32:
            return None
        now = time.time()
        word = bool(WORD_CHAR_RE.match(ch))
        prev_word = bool(self._last_key_char) and bool(
            WORD_CHAR_RE.match(self._last_key_char))
        if self._ac_window is not None and word and ch != "_":
            return None
        if word and (not prev_word or now - self._last_key_time > 0.6):
            self.code.edit_separator()
        elif not word and prev_word:
            self.code.edit_separator()
        self._last_key_time = now
        self._last_key_char = ch
        self._close_ac()

        sel = self.code.tag_ranges("sel")
        auto_pairs = bool(self.app.config.get("auto_pairs"))
        if ch in PAIRS:
            close = PAIRS[ch]
            if sel:
                start, end = sel[0], sel[1]
                selected = self.code.get(start, end)
                self.code.delete(start, end)
                self.code.insert(start, ch + selected + close)
                self.code.mark_set("insert", f"{start}+{len(ch + selected)}c")
                return "break"
            if not auto_pairs:
                return None
            if ch in ('"', "'"):
                before = self.code.get("insert -1c", "insert")
                if before and (before.isalnum() or before in ('"', "'", "_")):
                    return None
            self.code.insert("insert", ch + close)
            self.code.mark_set("insert", "insert -1c")
            return "break"
        if ch in CLOSERS and not sel:
            nxt = self.code.get("insert", "insert +1c")
            if nxt == ch:
                self.code.mark_set("insert", "insert +1c")
                return "break"
        return None

    def _on_key_release(self, event=None):
        self.app.on_cursor(self)
        if self.plain or event is None:
            return
        ch = event.char or ""
        if ch and (ch.isalnum() or ch == "_"):
            self._update_autocomplete()
        elif event.keysym == "BackSpace" and self._ac_window is not None:
            self._update_autocomplete()
        elif self._ac_window is not None and event.keysym not in ("Down", "Up"):
            self._close_ac()

    def _on_return(self, event=None):
        if self._ac_window is not None:
            self._ac_accept()
            return "break"
        sel = self.code.tag_ranges("sel")
        if sel:
            self.code.delete(sel[0], sel[1])
        self.code.edit_separator()
        line = self.code.get("insert linestart", "insert")
        indent = line[:len(line) - len(line.lstrip(" \t"))]
        stripped = line.rstrip()
        if not self.plain and stripped.endswith(":"):
            indent += "    "
        self.code.insert("insert", "\n" + indent)
        self.code.see("insert")
        return "break"

    def _on_tab(self, event=None):
        if self._ac_window is not None:
            self._ac_accept()
            return "break"
        if self.plain:
            self.code.insert("insert", "\t")
            return "break"
        self.code.edit_separator()
        sel = self.code.tag_ranges("sel")
        if sel and self.code.get(sel[0], sel[1]).count("\n") > 0 and \
                self.code.compare(sel[0], "!=", f"{sel[0]} lineend"):
            self._indent_lines(sel[0], sel[1], add=True)
        else:
            self.code.insert("insert", "    ")
        return "break"

    def _on_shift_tab(self, event=None):
        self._close_ac()
        sel = self.code.tag_ranges("sel")
        if sel:
            self._indent_lines(sel[0], sel[1], add=False)
        else:
            self._indent_lines("insert linestart", "insert lineend", add=False)
        return "break"

    def _indent_lines(self, start, end, add):
        self.code.edit_separator()
        first = int(self.code.index(start).split(".")[0])
        last = int(self.code.index(end).split(".")[0])
        for line in range(first, last + 1):
            ls = f"{line}.0"
            le = f"{line}.end"
            text = self.code.get(ls, le)
            if add:
                self.code.insert(ls, "    ")
            elif text.startswith("    "):
                self.code.delete(ls, f"{line}.4")
            elif text.startswith("\t"):
                self.code.delete(ls, f"{line}.1")
            elif text.startswith(" "):
                stripped = len(text) - len(text.lstrip(" "))
                self.code.delete(ls, f"{line}.{min(4, stripped)}")

    def _on_backspace(self, event=None):
        self._close_ac()
        if self.plain or not self.app.config.get("auto_pairs"):
            return None
        if self.code.tag_ranges("sel"):
            return None
        before = self.code.get("insert -1c", "insert")
        after = self.code.get("insert", "insert +1c")
        if before in PAIRS and after == PAIRS[before]:
            self.code.edit_separator()
            self.code.delete("insert -1c", "insert +1c")
            return "break"
        return None

    def _schedule_highlight(self):
        if self._highlight_job is not None:
            try:
                self.after_cancel(self._highlight_job)
            except tk.TclError:
                pass
        self._highlight_job = self.after(40, self.highlight)

    def highlight(self):
        self._highlight_job = None
        try:
            highlighter.highlight_widget(
                self.code, self.app.theme, self.app.font_family,
                self.app.font_size,
                show_invisible=bool(self.app.config.get("show_invisible")),
                plain=self.plain)
            self._update_line_numbers()
        except tk.TclError:
            pass

    # ---------- autocomplete ----------
    def _word_prefix(self):
        before = self.code.get("1.0", "insert")
        m = re.search(r"[A-Za-z_]\w*$", before)
        if not m:
            return None, ""
        prefix = m.group()
        start = f"1.0+{len(before) - len(prefix)}c"
        return start, prefix

    def _update_autocomplete(self):
        if self.plain or not self.app.config.get("autocomplete"):
            self._close_ac()
            return
        start, prefix = self._word_prefix()
        if not prefix:
            self._close_ac()
            return
        names = set(w for w in highlighter.identifiers(
            self.code.get("1.0", "end-1c")) if len(w) >= 2 and w != prefix)
        names |= highlighter.KEYWORDS | highlighter.BUILTINS
        low = prefix.lower()
        cands = sorted((n for n in names if n.startswith(prefix)),
                       key=lambda s: (s.lower() != low, len(s), s.lower()))[:30]
        if not cands:
            self._close_ac()
            return
        self._ac_prefix_start = start
        self._ac_candidates = cands
        self._ac_index = 0
        self._show_ac()

    def _show_ac(self):
        theme = self.app.theme
        if self._ac_window is None:
            win = tk.Toplevel(self)
            win.overrideredirect(True)
            win.configure(bg=theme.toolbar)
            lb = tk.Listbox(win, activestyle="none", borderwidth=1,
                            highlightthickness=0, exportselection=False)
            lb.pack(fill=tk.BOTH, expand=True)
            self._ac_window = win
            self._ac_list = lb
        lb = self._ac_list
        lb.configure(bg=theme.panel, fg=theme.text,
                     selectbackground=theme.selection,
                     selectforeground=theme.text,
                     font=(self.app.font_family, max(8, self.app.font_size - 1)))
        lb.delete(0, tk.END)
        for name in self._ac_candidates:
            lb.insert(tk.END, name)
        height = min(8, len(self._ac_candidates))
        lb.configure(height=height, width=min(40, max(
            12, max(len(n) for n in self._ac_candidates) + 2)))
        lb.selection_clear(0, tk.END)
        lb.selection_set(0)
        bbox = self.code.bbox("insert")
        if not bbox:
            # No visible cursor (window hidden): keep the candidates only.
            return
        x = self.code.winfo_rootx() + bbox[0]
        y = self.code.winfo_rooty() + bbox[1] + bbox[3]
        self._ac_window.geometry(f"+{x}+{y}")
        self._ac_window.deiconify()

    def _ac_move(self, step):
        if not self._ac_candidates:
            return
        self._ac_index = (self._ac_index + step) % len(self._ac_candidates)
        self._ac_list.selection_clear(0, tk.END)
        self._ac_list.selection_set(self._ac_index)
        self._ac_list.see(self._ac_index)

    def _ac_accept(self):
        if not self._ac_candidates or self._ac_prefix_start is None:
            self._close_ac()
            return
        word = self._ac_candidates[self._ac_index]
        start = self._ac_prefix_start
        self._close_ac()
        self.code.edit_separator()
        self.code.delete(start, "insert")
        self.code.insert(start, word)
        self.code.mark_set("insert", f"{start}+{len(word)}c")
        self.code.see("insert")

    def _close_ac(self):
        self._ac_prefix_start = None
        self._ac_candidates = []
        if self._ac_window is not None:
            try:
                self._ac_window.destroy()
            except tk.TclError:
                pass
            self._ac_window = None
            self._ac_list = None

    # ---------- text and files ----------
    def get_text(self):
        return self.code.get("1.0", "end-1c")

    def set_text(self, text, reset_undo=False):
        self._loading = True
        self.code.edit_separator()
        self.code.delete("1.0", tk.END)
        self.code.insert("1.0", text)
        if reset_undo:
            self.code.edit_reset()
        self._loading = False
        self.dirty = True
        self.code.edit_modified(False)
        self._schedule_highlight()
        self.app.on_editor_changed(self)
        self.app.schedule_lint(self)

    def load_file(self, path, encoding="utf-8"):
        with open(path, "r", encoding=encoding, errors="replace") as f:
            text = f.read()
        self.plain = path.lower().endswith(".txt")
        self._loading = True
        self.code.delete("1.0", tk.END)
        self.code.insert("1.0", text)
        self.code.edit_reset()
        self._loading = False
        self.code.edit_modified(False)
        self.code.mark_set("insert", "1.0")
        self.path = path
        self.dirty = False
        self._close_ac()
        self.apply_theme()
        self.app.on_editor_changed(self)
        self.app.schedule_lint(self)

    def save_file(self, path=None):
        target = path or self.path
        if not target:
            return False
        data = self.get_text()
        with open(target, "w", encoding="utf-8", newline="\n") as f:
            f.write(data)
        if path and path != self.path:
            self.plain = path.lower().endswith(".txt")
        self.path = target
        self.dirty = False
        self.app.on_editor_changed(self)
        return True

    def title(self):
        return os.path.basename(self.path) if self.path else self.app.t("untitled")

    def cursor_position(self):
        line, col = self.code.index("insert").split(".")
        return int(line), int(col) + 1

    # ---------- find / replace ----------
    def find(self, pattern, case_sensitive=False, forward=True):
        if not pattern:
            return False
        c = self.code
        nocase = not case_sensitive
        pos = ""
        if forward:
            pos = c.search(pattern, "insert", stopindex="end", nocase=nocase)
            if not pos:
                pos = c.search(pattern, "1.0", stopindex="end", nocase=nocase)
        else:
            pos = c.search(pattern, "insert", stopindex="1.0",
                           backwards=True, nocase=nocase)
            if not pos:
                pos = c.search(pattern, "end", stopindex="1.0",
                               backwards=True, nocase=nocase)
        if not pos:
            return False
        end = f"{pos}+{len(pattern)}c"
        c.tag_remove("sel", "1.0", "end")
        c.tag_add("sel", pos, end)
        c.mark_set("insert", end)
        c.see(pos)
        return True

    def replace_current(self, pattern, replacement, case_sensitive=False):
        if not pattern:
            return False
        sel = self.code.tag_ranges("sel")
        if sel:
            selected = self.code.get(sel[0], sel[1])
            match = selected == pattern if case_sensitive else \
                selected.lower() == pattern.lower()
            if match:
                self.code.edit_separator()
                self.code.delete(sel[0], sel[1])
                self.code.insert(sel[0], replacement)
                self.code.mark_set("insert", f"{sel[0]}+{len(replacement)}c")
                return True
        return False

    def replace_all(self, pattern, replacement, case_sensitive=False):
        if not pattern:
            return 0
        source = self.get_text()
        flags = 0 if case_sensitive else re.IGNORECASE
        new, count = re.subn(re.escape(pattern), lambda m: replacement,
                             source, flags=flags)
        if count:
            self.set_text(new)
        return count

    def compile_to_pyc(self, py_compile):
        return py_compile

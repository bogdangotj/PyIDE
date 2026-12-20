"""Bottom panels for PyIDE Desktop: Output, Terminal, Python, Pip."""
import os
import queue
import re
import subprocess
import threading
import tkinter as tk
from tkinter import messagebox

from .runner import PythonRepl, creation_flags, python_cmd, python_env
from .terminal import TerminalSession


def style_text(widget, theme, family, size):
    widget.configure(
        background=theme.output_bg, foreground=theme.output_text,
        insertbackground=theme.text, selectbackground=theme.selection,
        selectforeground=theme.text, font=(family, size),
        borderwidth=0, highlightthickness=0, padx=6, pady=4, wrap="word")


def style_button(widget, theme):
    widget.configure(
        background=theme.button_bg, foreground=theme.button_text,
        activebackground=theme.toolbar, activeforeground=theme.button_text,
        borderwidth=0, highlightthickness=0, relief="flat", padx=8, pady=3,
        cursor="hand2")


def style_entry(widget, theme, family, size):
    widget.configure(
        background=theme.output_bg, foreground=theme.output_text,
        insertbackground=theme.output_text, font=(family, size),
        relief="flat", highlightthickness=1,
        highlightbackground=theme.toolbar, highlightcolor=theme.accent)


def style_label(widget, theme, family, size):
    widget.configure(background=theme.panel, foreground=theme.label_text,
                     font=(family, size))


class _Panel(tk.Frame):
    TITLE = ""

    def __init__(self, master, t):
        super().__init__(master)
        self.t = t
        self._polling = False

    def apply_theme(self, theme, family, size):
        self.theme = theme
        self.configure(bg=theme.panel)


class OutputPanel(_Panel):
    def __init__(self, master, t):
        super().__init__(master, t)
        self.on_send = None
        body = tk.Frame(self)
        body.pack(fill=tk.BOTH, expand=True)
        self.text = tk.Text(body, height=8, state=tk.DISABLED)
        scroll = tk.Scrollbar(body, command=self.text.yview)
        self.text.configure(yscrollcommand=scroll.set)
        scroll.pack(side=tk.RIGHT, fill=tk.Y)
        self.text.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)

        bar = tk.Frame(self)
        bar.pack(fill=tk.X, padx=4, pady=3)
        self.label = tk.Label(bar, text=t("inputLabel"))
        self.label.pack(side=tk.LEFT, padx=(0, 6))
        self.entry = tk.Entry(bar)
        self.entry.pack(side=tk.LEFT, fill=tk.X, expand=True)
        self.entry.bind("<Return>", self._send)
        self.bar = bar

    def _send(self, event=None):
        text = self.entry.get()
        self.entry.delete(0, tk.END)
        if self.on_send is not None:
            self.on_send(text)
        return "break"

    def append(self, line):
        self.text.configure(state=tk.NORMAL)
        self.text.insert(tk.END, line + "\n")
        self.text.see(tk.END)
        self.text.configure(state=tk.DISABLED)

    def clear(self):
        self.text.configure(state=tk.NORMAL)
        self.text.delete("1.0", tk.END)
        self.text.configure(state=tk.DISABLED)

    def get_text(self):
        return self.text.get("1.0", "end-1c")

    def apply_theme(self, theme, family, size):
        super().apply_theme(theme, family, size)
        self.bar.configure(bg=theme.panel)
        style_label(self.label, theme, family, max(8, size - 1))
        style_entry(self.entry, theme, family, max(8, size - 1))
        style_text(self.text, theme, family, max(8, size - 1))


class TerminalPanel(_Panel):
    def __init__(self, master, t, session=None):
        super().__init__(master, t)
        self.session = session or TerminalSession(t=t)
        self.queue = queue.Queue()
        self.history = []
        self.hist_index = 0
        self.busy = False
        body = tk.Frame(self)
        body.pack(fill=tk.BOTH, expand=True)
        self.text = tk.Text(body, height=8, state=tk.DISABLED)
        scroll = tk.Scrollbar(body, command=self.text.yview)
        self.text.configure(yscrollcommand=scroll.set)
        scroll.pack(side=tk.RIGHT, fill=tk.Y)
        self.text.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        self.prompt_label = tk.Label(self, text=">", anchor="w")
        self.prompt_label.pack(side=tk.LEFT, padx=(6, 2))
        self.entry = tk.Entry(self)
        self.entry.pack(side=tk.LEFT, fill=tk.X, expand=True, padx=(0, 6),
                        pady=3)
        self.entry.bind("<Return>", self._submit)
        self.entry.bind("<Up>", self._history_up)
        self.entry.bind("<Down>", self._history_down)
        self._append(t("termWelcome").rstrip("\n"))
        self._update_prompt()
        self._poll()

    def _update_prompt(self):
        name = os.path.basename(self.session.cwd) or self.session.cwd
        self.prompt_label.configure(text=name + ">")

    def _append(self, text):
        if not text:
            return
        self.text.configure(state=tk.NORMAL)
        self.text.insert(tk.END, text + "\n")
        self.text.see(tk.END)
        self.text.configure(state=tk.DISABLED)

    def _clear(self):
        self.text.configure(state=tk.NORMAL)
        self.text.delete("1.0", tk.END)
        self.text.configure(state=tk.DISABLED)

    def _submit(self, event=None):
        line = self.entry.get()
        if self.busy:
            return "break"
        self.entry.delete(0, tk.END)
        stripped = line.strip()
        if not stripped:
            return "break"
        self.history.append(stripped)
        self.hist_index = len(self.history)
        prompt = self.prompt_label.cget("text")
        self._append(prompt + " " + line)
        self.busy = True
        self.entry.configure(state=tk.DISABLED)

        def worker():
            clear, out = self.session.execute(line)
            self.queue.put(("result", clear, out))

        threading.Thread(target=worker, daemon=True).start()
        return "break"

    def _history_up(self, event=None):
        if not self.history:
            return "break"
        self.hist_index = max(0, self.hist_index - 1)
        self.entry.delete(0, tk.END)
        self.entry.insert(0, self.history[self.hist_index])
        return "break"

    def _history_down(self, event=None):
        if not self.history:
            return "break"
        self.hist_index = min(len(self.history), self.hist_index + 1)
        self.entry.delete(0, tk.END)
        if self.hist_index < len(self.history):
            self.entry.insert(0, self.history[self.hist_index])
        return "break"

    def _poll(self):
        try:
            while True:
                kind, clear, out = self.queue.get_nowait()
                if clear:
                    self._clear()
                if out:
                    self._append(out)
                self.busy = False
                self.entry.configure(state=tk.NORMAL)
                self.entry.focus_set()
                self._update_prompt()
        except queue.Empty:
            pass
        try:
            self.after(50, self._poll)
        except tk.TclError:
            pass

    def apply_theme(self, theme, family, size):
        super().apply_theme(theme, family, size)
        style_text(self.text, theme, family, max(8, size - 1))
        style_entry(self.entry, theme, family, max(8, size - 1))
        style_label(self.prompt_label, theme, family, max(8, size - 1))


class PythonPanel(_Panel):
    def __init__(self, master, t):
        super().__init__(master, t)
        self.repl = PythonRepl()
        body = tk.Frame(self)
        body.pack(fill=tk.BOTH, expand=True)
        self.text = tk.Text(body, height=8, state=tk.DISABLED)
        scroll = tk.Scrollbar(body, command=self.text.yview)
        self.text.configure(yscrollcommand=scroll.set)
        scroll.pack(side=tk.RIGHT, fill=tk.Y)
        self.text.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        bar = tk.Frame(self)
        bar.pack(fill=tk.X, padx=4, pady=3)
        self.bar = bar
        self.entry = tk.Entry(bar)
        self.entry.pack(side=tk.LEFT, fill=tk.X, expand=True)
        self.entry.bind("<Return>", self._submit)
        self.button = tk.Button(bar, text=t("send"), command=self._submit)
        self.button.pack(side=tk.LEFT, padx=(6, 0))
        self._append(t("replWelcome").rstrip("\n"))
        self._poll()

    def _append(self, text):
        if not text:
            return
        try:
            self.text.configure(state=tk.NORMAL)
            self.text.insert(tk.END, text + "\n")
            self.text.see(tk.END)
            self.text.configure(state=tk.DISABLED)
        except tk.TclError:
            pass

    def _submit(self, event=None):
        code = self.entry.get()
        if not code.strip():
            return "break"
        self.entry.delete(0, tk.END)
        self._append(">>> " + code)
        self.repl.send(code)
        return "break"

    def _poll(self):
        try:
            while True:
                kind, payload = self.repl.queue.get_nowait()
                if kind == "out":
                    self._append(payload)
        except queue.Empty:
            pass
        try:
            self.after(50, self._poll)
        except tk.TclError:
            pass

    def stop(self):
        self.repl.stop()

    def apply_theme(self, theme, family, size):
        super().apply_theme(theme, family, size)
        style_text(self.text, theme, family, max(8, size - 1))
        style_entry(self.entry, theme, family, max(8, size - 1))
        style_button(self.button, theme)
        self.bar.configure(bg=theme.panel)


class PipPanel(_Panel):
    def __init__(self, master, t):
        super().__init__(master, t)
        self.queue = queue.Queue()
        self.busy = False
        self.proc = None

        top = tk.Frame(self)
        top.pack(fill=tk.X, padx=4, pady=(4, 0))
        self.top = top
        self.hint = tk.Label(top, text=t("pipPackageHint"), anchor="w")
        self.hint.pack(fill=tk.X)
        row = tk.Frame(self)
        row.pack(fill=tk.X, padx=4, pady=3)
        self.row = row
        self.entry = tk.Entry(row)
        self.entry.pack(side=tk.LEFT, fill=tk.X, expand=True)
        self.entry.bind("<Return>", lambda e: self.install())
        self.install_btn = tk.Button(row, text=t("pipInstall"),
                                     command=self.install)
        self.install_btn.pack(side=tk.LEFT, padx=(6, 0))
        self.list_btn = tk.Button(row, text=t("pipList"), command=self.list_packages)
        self.list_btn.pack(side=tk.LEFT, padx=(6, 0))
        self.update_btn = tk.Button(row, text=t("pipCheckUpdates"),
                                    command=self.check_update)
        self.update_btn.pack(side=tk.LEFT, padx=(6, 0))
        self.buttons = (self.install_btn, self.list_btn, self.update_btn)

        body = tk.Frame(self)
        body.pack(fill=tk.BOTH, expand=True)
        self.text = tk.Text(body, height=8, state=tk.DISABLED)
        scroll = tk.Scrollbar(body, command=self.text.yview)
        self.text.configure(yscrollcommand=scroll.set)
        scroll.pack(side=tk.RIGHT, fill=tk.Y)
        self.text.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        self._poll()

    def _append(self, text):
        if not text:
            return
        try:
            self.text.configure(state=tk.NORMAL)
            self.text.insert(tk.END, text + "\n")
            self.text.see(tk.END)
            self.text.configure(state=tk.DISABLED)
        except tk.TclError:
            pass

    def _set_busy(self, busy):
        self.busy = busy
        state = tk.DISABLED if busy else tk.NORMAL
        for button in self.buttons:
            button.configure(state=state)

    def _start(self, args, tag=None):
        py = python_cmd()
        if py is None:
            self._append(self.t("pipUnavailable", err="Python not found"))
            return
        self._set_busy(True)
        cmd = py + ["-m", "pip"] + args

        def worker():
            try:
                proc = subprocess.Popen(
                    cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                    text=True, bufsize=1, encoding="utf-8", errors="replace",
                    creationflags=creation_flags(), env=python_env())
                self.proc = proc
                for line in proc.stdout:
                    self.queue.put(("line", line.rstrip("\r\n")))
                code = proc.wait()
                self.proc = None
                self.queue.put(("done", tag, code))
            except OSError as exc:
                self.queue.put(("line", str(exc)))
                self.queue.put(("done", tag, 1))

        threading.Thread(target=worker, daemon=True).start()

    def install(self):
        if self.busy:
            return
        package = self.entry.get().strip()
        if not package:
            self._append(self.t("pipNoPackage"))
            return
        self.entry.delete(0, tk.END)
        self._append("pip install " + package)
        self._start(["install", package])

    def list_packages(self):
        if self.busy:
            return
        self._append("pip list")
        self._start(["list"])

    def check_update(self):
        if self.busy:
            return
        py = python_cmd()
        if py is None:
            self._append(self.t("pipUnavailable", err="Python not found"))
            return
        self._append(self.t("pipChecking"))
        self._set_busy(True)

        def worker():
            try:
                p1 = subprocess.run(
                    py + ["-m", "pip", "--version"], stdout=subprocess.PIPE,
                    stderr=subprocess.STDOUT, text=True, encoding="utf-8",
                    errors="replace", creationflags=creation_flags(),
                    env=python_env())
                out1 = p1.stdout or ""
                m = re.search(r"pip (\S+)", out1)
                current = m.group(1) if m else ""
                p2 = subprocess.run(
                    py + ["-m", "pip", "index", "versions", "pip"],
                    stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                    text=True, encoding="utf-8", errors="replace",
                    creationflags=creation_flags(), env=python_env())
                out2 = p2.stdout or ""
                m2 = re.search(r"^pip\s*\(([^)]+)\)", out2, re.M)
                if not current or not m2:
                    self.queue.put(("update_failed", (out2 or out1).strip()))
                else:
                    self.queue.put(("update_info", current, m2.group(1)))
            except OSError as exc:
                self.queue.put(("update_failed", str(exc)))

        threading.Thread(target=worker, daemon=True).start()

    @staticmethod
    def _version_tuple(version):
        try:
            return tuple(int(p) for p in version.split(".")[:4])
        except ValueError:
            return (0,)

    def _poll(self):
        try:
            while True:
                item = self.queue.get_nowait()
                kind = item[0]
                if kind == "line":
                    self._append(item[1])
                elif kind == "done":
                    tag, code = item[1], item[2]
                    self._set_busy(False)
                    if tag == "update":
                        if code == 0:
                            self._append(self.t("pipUpdateDone"))
                        else:
                            self._append(self.t("pipUpdateFailed", err="exit code " + str(code)))
                elif kind == "update_failed":
                    self._set_busy(False)
                    self._append(self.t("pipCheckFailed", err=item[1] or "unknown error"))
                elif kind == "update_info":
                    self._set_busy(False)
                    current, latest = item[1], item[2]
                    if self._version_tuple(latest) > self._version_tuple(current):
                        if messagebox.askyesno(
                                self.t("pipInstallTitle"),
                                self.t("pipUpdateQuestion", old=current, new=latest),
                                parent=self.winfo_toplevel()):
                            self._append("pip install --upgrade pip")
                            self._start(["install", "--upgrade", "pip"], tag="update")
                    else:
                        self._append(self.t("pipUpToDate"))
        except queue.Empty:
            pass
        try:
            self.after(50, self._poll)
        except tk.TclError:
            pass

    def stop(self):
        if self.proc is not None:
            try:
                self.proc.terminate()
            except OSError:
                pass

    def apply_theme(self, theme, family, size):
        super().apply_theme(theme, family, size)
        self.top.configure(bg=theme.panel)
        self.row.configure(bg=theme.panel)
        style_label(self.hint, theme, family, max(8, size - 1))
        self.hint.configure(fg=theme.hint)
        style_entry(self.entry, theme, family, max(8, size - 1))
        style_text(self.text, theme, family, max(8, size - 1))
        for button in self.buttons:
            style_button(button, theme)

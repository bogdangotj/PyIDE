"""Tkinter GUI for PyIDE."""
import os
import queue
import tempfile
import tkinter as tk
from tkinter import filedialog, messagebox

from .highlighter import configure_tags, highlight_widget
from .runner import PythonRunner

FONT = ("Consolas", 11)


class IDE:
    def __init__(self, root):
        self.root = root
        self.path = None
        self.dirty = False
        self.runner = PythonRunner()
        self._highlight_job = None

        root.title("PyIDE")
        root.geometry("1000x700")
        root.minsize(640, 420)
        self._build_menu()
        self._build_ui()
        self._bind_keys()
        root.protocol("WM_DELETE_WINDOW", self.close)

        self._update_title()
        self._schedule_highlight()
        self._update_line_numbers()
        self._poll_output()

    # ---------- layout ----------
    def _build_menu(self):
        menubar = tk.Menu(self.root)
        filemenu = tk.Menu(menubar, tearoff=0)
        filemenu.add_command(label="New", accelerator="Ctrl+N", command=self.new_file)
        filemenu.add_command(label="Open...", accelerator="Ctrl+O", command=self.open_file)
        filemenu.add_command(label="Save", accelerator="Ctrl+S", command=self.save_file)
        filemenu.add_command(label="Save As...", accelerator="Ctrl+Shift+S", command=self.save_file_as)
        filemenu.add_separator()
        filemenu.add_command(label="Exit", command=self.close)
        menubar.add_cascade(label="File", menu=filemenu)

        runmenu = tk.Menu(menubar, tearoff=0)
        runmenu.add_command(label="Run", accelerator="F5", command=self.run_script)
        runmenu.add_command(label="Stop", accelerator="Shift+F5", command=self.stop_script)
        menubar.add_cascade(label="Run", menu=runmenu)
        self.root.config(menu=menubar)

    def _build_ui(self):
        paned = tk.PanedWindow(self.root, orient=tk.VERTICAL,
                               sashrelief=tk.RAISED, sashwidth=4)
        paned.pack(fill=tk.BOTH, expand=True)

        # editor
        editor_frame = tk.Frame(paned)
        paned.add(editor_frame, stretch="always", minsize=150)

        self.linenumbers = tk.Text(
            editor_frame, width=4, padx=4, pady=4, font=FONT,
            takefocus=0, border=0, background="#1e1e1e",
            foreground="#858585", state=tk.DISABLED, wrap=tk.NONE)
        self.linenumbers.pack(side=tk.LEFT, fill=tk.Y)

        self.code = tk.Text(
            editor_frame, font=FONT, undo=True, wrap=tk.NONE,
            background="#1e1e1e", foreground="#d4d4d4",
            insertbackground="#aeafad", selectbackground="#264f78",
            border=0, padx=4, pady=4)
        code_scroll = tk.Scrollbar(editor_frame, command=self._on_code_scroll)
        code_scroll.pack(side=tk.RIGHT, fill=tk.Y)
        self.code.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        self.code.configure(yscrollcommand=lambda first, last:
                            self._on_yscroll(code_scroll, first, last))
        configure_tags(self.code)

        # output
        out_frame = tk.Frame(paned)
        paned.add(out_frame, minsize=120)

        header = tk.Frame(out_frame)
        header.pack(fill=tk.X)
        tk.Label(header, text="Output", anchor="w").pack(side=tk.LEFT, padx=6, pady=2)
        tk.Button(header, text="Clear", command=self.clear_output).pack(side=tk.RIGHT, padx=6, pady=2)

        out_body = tk.Frame(out_frame)
        out_body.pack(fill=tk.BOTH, expand=True)
        self.output = tk.Text(
            out_body, font=FONT, height=8, wrap=tk.WORD,
            background="#181818", foreground="#cccccc",
            border=0, padx=4, pady=4, state=tk.DISABLED)
        out_scroll = tk.Scrollbar(out_body, command=self.output.yview)
        out_scroll.pack(side=tk.RIGHT, fill=tk.Y)
        self.output.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        self.output.configure(yscrollcommand=out_scroll.set)

        input_bar = tk.Frame(out_frame)
        input_bar.pack(fill=tk.X)
        tk.Label(input_bar, text="Input:").pack(side=tk.LEFT, padx=6)
        self.stdin = tk.Entry(input_bar)
        self.stdin.pack(side=tk.LEFT, fill=tk.X, expand=True, padx=4, pady=3)
        self.stdin.bind("<Return>", self._send_stdin)

    def _bind_keys(self):
        self.code.bind("<KeyRelease>", self._on_key_release)
        self.code.bind("<Return>", self._on_return)
        self.code.bind("<Tab>", self._on_tab)
        self.code.bind("<MouseWheel>", lambda e: self.root.after_idle(self._update_line_numbers))
        self.code.bind("<Button-1>", lambda e: self.root.after_idle(self._update_line_numbers))

        r = self.root
        r.bind("<Control-n>", lambda e: self.new_file())
        r.bind("<Control-o>", lambda e: self.open_file())
        r.bind("<Control-s>", lambda e: self.save_file())
        r.bind("<Control-S>", lambda e: self.save_file_as())
        r.bind("<Control-Shift-S>", lambda e: self.save_file_as())
        r.bind("<F5>", lambda e: self.run_script())
        r.bind("<Shift-F5>", lambda e: self.stop_script())

    # ---------- scrolling / line numbers ----------
    def _on_code_scroll(self, *args):
        self.code.yview(*args)

    def _on_yscroll(self, scrollbar, first, last):
        scrollbar.set(first, last)
        self.linenumbers.yview_moveto(first)
        self._update_line_numbers()

    def _update_line_numbers(self):
        try:
            top_line = int(self.code.index("@0,0").split(".")[0])
            height = max(1, self.code.winfo_height())
            bottom_line = int(self.code.index(f"@0,{height}").split(".")[0]) + 1
            last_line = int(self.code.index("end-1c").split(".")[0])
            bottom_line = max(top_line, min(bottom_line, last_line))
            lines = "\n".join(str(i) for i in range(top_line, bottom_line + 1))
            self.linenumbers.configure(state=tk.NORMAL)
            self.linenumbers.delete("1.0", tk.END)
            self.linenumbers.insert("1.0", lines)
            self.linenumbers.yview_moveto(self.code.yview()[0])
            self.linenumbers.configure(state=tk.DISABLED)
        except tk.TclError:
            pass

    # ---------- editing helpers ----------
    def _on_key_release(self, event=None):
        self.dirty = True
        self._update_title()
        self._update_line_numbers()
        self._schedule_highlight()

    def _on_return(self, event=None):
        line = self.code.get("insert linestart", "insert")
        indent = line[:len(line) - len(line.lstrip(" \t"))]
        if line.rstrip().endswith(":"):
            indent += "    "
        self.code.insert("insert", "\n" + indent)
        self.code.see("insert")
        self.dirty = True
        self._update_title()
        self._schedule_highlight()
        return "break"

    def _on_tab(self, event=None):
        self.code.insert("insert", "    ")
        self.dirty = True
        self._update_title()
        return "break"

    def _schedule_highlight(self):
        if self._highlight_job is not None:
            self.root.after_cancel(self._highlight_job)
        self._highlight_job = self.root.after(30, self.highlight)

    def highlight(self):
        self._highlight_job = None
        highlight_widget(self.code)
        self._update_line_numbers()

    # ---------- file operations ----------
    def _update_title(self):
        name = os.path.basename(self.path) if self.path else "Untitled"
        mark = "*" if self.dirty else ""
        self.root.title(f"{name}{mark} - PyIDE")

    def new_file(self):
        self.code.delete("1.0", tk.END)
        self.path = None
        self.dirty = False
        self._update_title()
        self._schedule_highlight()
        self._update_line_numbers()

    def open_file(self):
        path = filedialog.askopenfilename(
            filetypes=[("Python files", "*.py"), ("All files", "*.*")])
        if not path:
            return
        try:
            with open(path, "r", encoding="utf-8", errors="replace") as f:
                data = f.read()
        except OSError as exc:
            messagebox.showerror("PyIDE", f"Cannot open file: {exc}")
            return
        self.code.delete("1.0", tk.END)
        self.code.insert("1.0", data)
        self.path = path
        self.dirty = False
        self._update_title()
        self._schedule_highlight()
        self._update_line_numbers()

    def save_file(self):
        if self.path is None:
            return self.save_file_as()
        return self._write(self.path)

    def save_file_as(self):
        path = filedialog.asksaveasfilename(
            defaultextension=".py",
            filetypes=[("Python files", "*.py"), ("All files", "*.*")])
        if not path:
            return False
        return self._write(path)

    def _write(self, path):
        try:
            with open(path, "w", encoding="utf-8") as f:
                f.write(self.code.get("1.0", "end-1c"))
        except OSError as exc:
            messagebox.showerror("PyIDE", f"Cannot save file: {exc}")
            return False
        self.path = path
        self.dirty = False
        self._update_title()
        return True

    # ---------- run ----------
    def run_script(self):
        if self.runner.running:
            messagebox.showinfo("PyIDE", "A script is already running. Stop it first.")
            return
        source = self.code.get("1.0", "end-1c")
        if self.path is None:
            path = os.path.join(tempfile.gettempdir(), "pyide_untitled.py")
        else:
            path = self.path
        try:
            with open(path, "w", encoding="utf-8") as f:
                f.write(source)
        except OSError as exc:
            messagebox.showerror("PyIDE", f"Cannot write script: {exc}")
            return
        self.dirty = False
        self._update_title()
        self._drain_queue()
        self.clear_output()
        self._append_output(f"Running {os.path.basename(path)} ...")
        self.runner.start(path, cwd=os.path.dirname(path) or None)

    def stop_script(self):
        if self.runner.running:
            self.runner.stop()

    def _send_stdin(self, event=None):
        text = self.stdin.get()
        if self.runner.running:
            self.runner.send_input(text)
        self.stdin.delete(0, tk.END)
        return "break"

    def _append_output(self, text):
        self.output.configure(state=tk.NORMAL)
        self.output.insert(tk.END, text + "\n")
        self.output.see(tk.END)
        self.output.configure(state=tk.DISABLED)

    def clear_output(self):
        self.output.configure(state=tk.NORMAL)
        self.output.delete("1.0", tk.END)
        self.output.configure(state=tk.DISABLED)

    def _drain_queue(self):
        try:
            while True:
                self.runner.queue.get_nowait()
        except queue.Empty:
            pass

    def _poll_output(self):
        try:
            while True:
                kind, payload = self.runner.queue.get_nowait()
                if kind == "out":
                    self._append_output(payload)
                elif kind == "done":
                    self._append_output(f"[Finished, exit code {payload}]")
        except queue.Empty:
            pass
        finally:
            self.root.after(50, self._poll_output)

    def close(self):
        if self.dirty:
            if not messagebox.askokcancel("PyIDE", "You have unsaved changes. Quit anyway?"):
                return
        if self.runner.running:
            self.runner.stop()
        self.root.destroy()

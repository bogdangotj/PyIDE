"""Run a Python script in a child process and stream its output."""
import os
import queue
import subprocess
import sys
import threading


class PythonRunner:
    def __init__(self):
        self.proc = None
        self.queue = queue.Queue()
        self.running = False

    def start(self, script_path, cwd=None):
        if self.running:
            return False
        env = os.environ.copy()
        env["PYTHONIOENCODING"] = "utf-8"
        env["PYTHONUNBUFFERED"] = "1"
        creationflags = 0
        if os.name == "nt":
            creationflags = subprocess.CREATE_NO_WINDOW
        self.proc = subprocess.Popen(
            [sys.executable, "-u", script_path],
            cwd=cwd or os.path.dirname(script_path) or None,
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            bufsize=1,
            encoding="utf-8",
            errors="replace",
            env=env,
            creationflags=creationflags,
        )
        self.running = True
        threading.Thread(target=self._pump, daemon=True).start()
        return True

    def _pump(self):
        try:
            for line in self.proc.stdout:
                self.queue.put(("out", line.rstrip("\r\n")))
        except Exception as exc:  # pragma: no cover - defensive
            self.queue.put(("out", f"[reader error: {exc}]"))
        code = self.proc.wait()
        self.running = False
        self.queue.put(("done", code))

    def send_input(self, text):
        if self.running and self.proc and self.proc.stdin:
            try:
                self.proc.stdin.write(text + "\n")
                self.proc.stdin.flush()
                return True
            except (BrokenPipeError, OSError):
                return False
        return False

    def stop(self):
        if self.proc and self.running:
            try:
                self.proc.terminate()
            except OSError:
                pass
            try:
                self.proc.wait(timeout=2)
            except subprocess.TimeoutExpired:
                try:
                    self.proc.kill()
                except OSError:
                    pass

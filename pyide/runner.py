"""Run Python scripts, the Python console and system commands."""
import os
import queue
import shutil
import subprocess
import sys
import threading

from . import pyarchive


def creation_flags():
    return subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0


def system_python_cmd():
    """Command prefix for the Python of the computer, or None."""
    if getattr(sys, "frozen", False):
        for name in ("python3", "python", "py"):
            path = shutil.which(name)
            if path:
                return [path]
        return None
    return [sys.executable]


def python_cmd():
    """Command prefix for user code: archive Python or system Python."""
    meta = pyarchive.load()
    if meta:
        exe = pyarchive.executable_path(meta)
        if exe:
            return [exe]
    return system_python_cmd()


def python_env():
    """Environment for user code, with the archive Python home."""
    env = os.environ.copy()
    env["PYTHONIOENCODING"] = "utf-8"
    env["PYTHONUNBUFFERED"] = "1"
    meta = pyarchive.load()
    if meta:
        home = pyarchive.home_path(meta)
        if home:
            env["PYTHONHOME"] = home
        else:
            env.pop("PYTHONHOME", None)
    return env


def decode(data):
    if isinstance(data, bytes):
        return data.decode("utf-8", errors="replace")
    return data or ""


class PythonRunner:
    """Runs a script file in a child process and streams its output."""

    def __init__(self):
        self.proc = None
        self.queue = queue.Queue()
        self.running = False

    def start(self, script_path, cwd=None):
        if self.running:
            return False
        py = python_cmd()
        if py is None:
            self.queue.put(("out", "Python not found"))
            self.queue.put(("done", 127))
            return False
        env = python_env()
        self.proc = subprocess.Popen(
            py + ["-u", script_path],
            cwd=cwd or os.path.dirname(script_path) or None,
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            bufsize=1,
            encoding="utf-8",
            errors="replace",
            env=env,
            creationflags=creation_flags(),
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


REPL_SOURCE = r'''
import sys, traceback
scope = {"__name__": "__main__"}
while True:
    line = sys.stdin.readline()
    if not line:
        break
    line = line.rstrip("\n")
    if line.strip() == "exit()":
        break
    try:
        try:
            result = eval(compile(line, "<console>", "eval"), scope)
        except SyntaxError:
            exec(compile(line, "<console>", "exec"), scope)
            result = None
        if result is not None:
            sys.stdout.write(repr(result) + "\n")
    except BaseException:
        traceback.print_exc(file=sys.stdout)
    sys.stdout.write("\x1eDONE\n")
    sys.stdout.flush()
'''


class PythonRepl:
    """Line-by-line Python console in a child process."""

    DONE = "\x1eDONE"

    def __init__(self):
        self.proc = None
        self.queue = queue.Queue()
        self.running = False

    def start(self):
        if self.running:
            return True
        py = python_cmd()
        if py is None:
            self.queue.put(("out", "Python not found"))
            self.queue.put(("done", 127))
            return False
        env = python_env()
        self.proc = subprocess.Popen(
            py + ["-u", "-c", REPL_SOURCE],
            stdin=subprocess.PIPE, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, text=True, bufsize=1,
            encoding="utf-8", errors="replace", env=env,
            creationflags=creation_flags(),
        )
        self.running = True
        threading.Thread(target=self._pump, daemon=True).start()
        return True

    def _pump(self):
        try:
            for line in self.proc.stdout:
                line = line.rstrip("\r\n")
                if self.DONE in line:
                    before = line.split(self.DONE, 1)[0]
                    if before:
                        self.queue.put(("out", before))
                    self.queue.put(("done", 0))
                elif line:
                    self.queue.put(("out", line))
        except Exception as exc:  # pragma: no cover - defensive
            self.queue.put(("out", f"[reader error: {exc}]"))
        self.running = False

    def send(self, code):
        if not self.start():
            return False
        try:
            self.proc.stdin.write(code + "\n")
            self.proc.stdin.flush()
            return True
        except (BrokenPipeError, OSError):
            self.running = False
            return False

    def stop(self):
        if self.proc:
            try:
                if self.proc.stdin:
                    self.proc.stdin.close()
            except OSError:
                pass
            try:
                self.proc.terminate()
            except OSError:
                pass
            self.running = False
            self.proc = None

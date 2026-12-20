"""PyIDE Desktop terminal: built-in commands plus system commands."""
import os
import shlex
import shutil
import subprocess

from .runner import creation_flags, python_cmd, python_env


def split_args(line):
    try:
        parts = shlex.split(line, posix=(os.name != "nt"))
    except ValueError:
        parts = line.split()
    if os.name == "nt":
        cleaned = []
        for part in parts:
            if len(part) >= 2 and part[0] == part[-1] and part[0] in "\"'":
                part = part[1:-1]
            cleaned.append(part)
        parts = cleaned
    return parts


class TerminalSession:
    """Executes terminal commands; cwd is kept between commands."""

    def __init__(self, cwd=None, t=None):
        self.cwd = os.path.abspath(cwd or os.getcwd())
        self.t = t or (lambda key, **kw: key)

    def execute(self, line):
        """Run one command line. Returns (clear_screen, output_text)."""
        t = self.t
        line = line.strip()
        if not line:
            return False, ""
        parts = split_args(line)
        if not parts:
            return False, ""
        cmd, args = parts[0], parts[1:]
        try:
            if cmd == "clear":
                return True, ""
            if cmd == "help":
                return False, t("termHelp")
            if cmd == "pypip":
                return False, t("termPypip")
            if cmd == "ls":
                target = os.path.abspath(os.path.join(self.cwd, args[0] if args else "."))
                if not os.path.isdir(target):
                    return False, t("termNoDir", path=target)
                names = sorted(os.listdir(target))
                out = [n + ("/" if os.path.isdir(os.path.join(target, n)) else "")
                       for n in names]
                return False, "\n".join(out) if out else t("termEmptyDir")
            if cmd == "cd":
                target = os.path.expanduser(args[0]) if args else os.path.expanduser("~")
                target = os.path.abspath(os.path.join(self.cwd, target))
                if not os.path.isdir(target):
                    return False, t("termNoDir", path=target)
                self.cwd = target
                return False, ""
            if cmd == "cat":
                if not args:
                    return False, t("termUsage", usage="cat <file>")
                path = os.path.join(self.cwd, args[0])
                with open(path, "r", encoding="utf-8", errors="replace") as f:
                    return False, f.read().rstrip("\n")
            if cmd == "mkdir":
                if not args:
                    return False, t("termUsage", usage="mkdir <dir>")
                for name in args:
                    os.makedirs(os.path.join(self.cwd, name), exist_ok=True)
                return False, ""
            if cmd == "touch":
                if not args:
                    return False, t("termUsage", usage="touch <file>")
                for name in args:
                    open(os.path.join(self.cwd, name), "a").close()
                return False, ""
            if cmd == "rm":
                recursive = "-r" in args or "-rf" in args or "-fr" in args
                targets = [a for a in args if not a.startswith("-")]
                if not targets:
                    return False, t("termUsage", usage="rm [-r] <path>")
                for name in targets:
                    path = os.path.join(self.cwd, name)
                    if os.path.isdir(path):
                        if not recursive:
                            return False, t("termIsDir", path=path)
                        shutil.rmtree(path)
                    else:
                        os.remove(path)
                return False, ""
            if cmd == "echo":
                return False, " ".join(args)
            if cmd == "python":
                py = python_cmd()
                if py is None:
                    return False, t("termNoPython")
                if not args:
                    return False, self._run(py + ["--version"])
                return False, self._run(py + args)
            if cmd == "pip":
                py = python_cmd()
                if py is None:
                    return False, t("termNoPython")
                return False, self._run(py + ["-m", "pip"] + args)
            return False, self._run_shell(line)
        except OSError as exc:
            return False, str(exc)
        except Exception as exc:  # pragma: no cover - defensive
            return False, str(exc)

    def _finish(self, proc):
        out = (proc.stdout or "").rstrip("\r\n")
        return out

    def _run(self, args):
        proc = subprocess.run(
            args, cwd=self.cwd, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, text=True, encoding="utf-8",
            errors="replace", creationflags=creation_flags(),
            env=python_env())
        return self._finish(proc)

    @staticmethod
    def _powershell():
        if os.name != "nt":
            return None
        return shutil.which("powershell.exe") or shutil.which("powershell")

    def _run_shell(self, line):
        ps = self._powershell()
        if ps:
            command = ("[Console]::OutputEncoding="
                       "[System.Text.Encoding]::UTF8; " + line)
            proc = subprocess.run(
                [ps, "-NoLogo", "-NoProfile", "-Command", command],
                cwd=self.cwd, stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT, text=True, encoding="utf-8",
                errors="replace", creationflags=creation_flags(),
                env=python_env())
            return self._finish(proc)
        proc = subprocess.run(
            line, shell=True, cwd=self.cwd, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, text=True, encoding="utf-8",
            errors="replace", creationflags=creation_flags(),
            env=python_env())
        return self._finish(proc)

"""pyflakes linter for PyIDE Desktop (optional: needs pyflakes installed)."""
import importlib.util
import os
import subprocess
import sys
import tempfile

from .runner import creation_flags, system_python_cmd


def pyflakes_available():
    if getattr(sys, "frozen", False):
        # In a frozen build we call the system Python, so just try it.
        return system_python_cmd() is not None
    return importlib.util.find_spec("pyflakes") is not None


def run_pyflakes(source, display_name="script.py"):
    """Lint source with pyflakes.

    Returns (installed, lines). lines is [] for no issues, a list of
    "line:col: message" strings, or ["error: ..."] when pyflakes fails.
    """
    py = system_python_cmd()
    if py is None or not pyflakes_available():
        return False, []
    fd, path = tempfile.mkstemp(suffix=".py", prefix="pyide_lint_")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write(source)
        proc = subprocess.run(
            py + ["-m", "pyflakes", path],
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            text=True, encoding="utf-8", errors="replace",
            creationflags=creation_flags(),
            timeout=30,
        )
    except (OSError, subprocess.SubprocessError) as exc:
        return True, ["error: " + str(exc)]
    finally:
        try:
            os.remove(path)
        except OSError:
            pass
    out = []
    for line in (proc.stdout or "").splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith(path + ":"):
            out.append(line[len(path) + 1:])
        else:
            out.append(line)
    if proc.returncode not in (0, 1) and not out:
        out.append("error: pyflakes exit code " + str(proc.returncode))
    return True, out

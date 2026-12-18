"""Terminal commands and interactive Python interpreter for PyIDE."""
import os
import shlex
import sys
import traceback

from pyide_runner import _Reader, _Writer, _add_pylib, make_tracer

_state = {"cwd": None, "ns": None, "buf": ""}

HELP = """Commands:
  help                 show this help
  clear                clear the screen
  pwd                  show current directory
  cd <dir>             change directory
  ls [dir]             list files
  cat <file>           show file
  mkdir <dir>          create directory
  rm <file>            delete file
  touch <file>         create empty file
  echo <text>          print text
  python <file> [args] run a .py or .pyc file
  python -c <code>     run code
  pip <args>           pip (install, uninstall, list, show, freeze...)
  pypip <cmd>          PyPIP helper (status, search, resolve, install, rollback, clear)
  exit                 leave the terminal
"""

PYPIP_HELP = """Commands:
  pypip status            show helper state, cache size and capabilities
  pypip search <pkg>      list Android-compatible versions of a package
  pypip versions <pkg>    same as search
  pypip resolve <pkg>     find and download an Android wheel
  pypip install <pkg>...  install packages (with dependencies) via PyPIP;
                          builds C extensions from source when no wheel exists
  pypip rollback <pkg>    reinstall the previous version from the local cache
  pypip clear             clear the PyPIP wheel and index cache
"""


def app_info(base=None):
    """Return Python, pip and core versions as 'python\npip\ncore'."""
    import platform
    try:
        core = platform.python_version()
    except BaseException:
        core = "%d.%d.%d" % sys.version_info[:3]
    pyver = core
    if base:
        try:
            from pyide_runner import archive_version
            chosen = archive_version(os.path.join(base, "pyver"))
            if chosen:
                pyver = chosen
        except BaseException:
            pass
    pipver = "?"
    try:
        import importlib.metadata as _md
        pipver = _md.version("pip")
    except BaseException:
        try:
            import pip as _pip
            pipver = getattr(_pip, "__version__", "?")
        except BaseException:
            pipver = "?"
    return pyver + "\n" + pipver + "\n" + core


def _pip_version():
    try:
        import importlib.metadata as _md
        return _md.version("pip")
    except BaseException:
        try:
            import pip as _pip
            return getattr(_pip, "__version__", "?")
        except BaseException:
            return "?"


def check_pip_update():
    """Return 'current\nlatest\nupdateFlag' or 'error:message'."""
    import json
    import urllib.request
    current = _pip_version()
    try:
        req = urllib.request.Request(
            "https://pypi.org/pypi/pip/json",
            headers={"User-Agent": "PyIDE"})
        with urllib.request.urlopen(req, timeout=15) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        latest = str(data["info"]["version"])
    except BaseException as exc:
        return "error:%s" % exc
    if not latest:
        return "error:empty reply"
    newer = False
    try:
        from pip._vendor.packaging.version import parse as _parse
        newer = _parse(latest) > _parse(current)
    except BaseException:
        newer = latest != current
    return "%s\n%s\n%s" % (current, latest, "1" if newer else "0")


def upgrade_pip(workdir, pylib, bridge):
    """Install the latest pip into pylib. Returns the exit code."""
    out = _Writer(bridge)
    return _run_pip(["install", "--upgrade", "pip"], workdir, pylib, bridge, out)


def _cwd(workdir):
    if _state["cwd"] is None or not os.path.isdir(_state["cwd"]):
        _state["cwd"] = workdir
    return _state["cwd"]


def _resolve(cwd, path):
    path = os.path.expanduser(path)
    if not os.path.isabs(path):
        path = os.path.join(cwd, path)
    return os.path.normpath(path)


def _run_pip(args, workdir, pylib, bridge, out):
    try:
        from pip._internal.cli.main import main as pip_main
    except BaseException as exc:
        out.write("pip is not available: %s\n" % exc)
        return 1
    os.makedirs(pylib, exist_ok=True)
    args = list(args)
    while args and args[0] in ("pip", "pip3"):
        args = args[1:]
    if args and args[0] == "install":
        if "--target" not in args and "-t" not in args:
            args += ["--target", pylib]
        if "--upgrade" not in args and "-U" not in args:
            args.append("--upgrade")
        if "--no-input" not in args:
            args.append("--no-input")
        if "--only-binary" not in args:
            args.append("--only-binary=:all:")
    if args and args[0] == "list" and "--path" not in args:
        args += ["--path", pylib]
    if "--disable-pip-version-check" not in args:
        args.append("--disable-pip-version-check")

    old_argv = sys.argv
    old_stdout, old_stderr, old_stdin = sys.stdout, sys.stderr, sys.stdin
    old_cwd = None
    code = 0
    try:
        old_cwd = os.getcwd()
        os.chdir(workdir)
    except OSError:
        old_cwd = None
    try:
        sys.argv = ["pip"] + args
        sys.stdout = out
        sys.stderr = out
        sys.stdin = _Reader(bridge)
        if pylib not in sys.path:
            sys.path.insert(0, pylib)
        sys.settrace(make_tracer(bridge, 40))
        try:
            result = pip_main(args)
            code = result if isinstance(result, int) else 0
        except SystemExit as exc:
            if exc.code is None:
                code = 0
            elif isinstance(exc.code, int):
                code = exc.code
            else:
                out.write(str(exc.code) + "\n")
                code = 1
        except KeyboardInterrupt:
            out.write("\nStopped.\n")
            code = 130
        finally:
            sys.settrace(None)
        if bridge.stopped():
            code = 130
    except BaseException:
        out.write(traceback.format_exc())
        code = 1
    finally:
        sys.settrace(None)
        sys.argv = old_argv
        sys.stdout, sys.stderr, sys.stdin = old_stdout, old_stderr, old_stdin
        if old_cwd is not None:
            try:
                os.chdir(old_cwd)
            except OSError:
                pass
    if code and args and args[0] == "install" and not bridge.stopped():
        try:
            from pyide_pypip import pip_fallback
            code = pip_fallback(bridge, args, pylib, out, code)
        except BaseException:
            out.write(traceback.format_exc())
    if code:
        out.write("[pip exit code %s]\n" % code)
        if args and args[0] == "install":
            out.write(
                "Hint: pip installs pure-Python packages from PyPI. For packages "
                "with native code, install the PyPIP helper app: PyIDE will ask "
                "it for a prebuilt Android wheel or build a simple C extension "
                "from source with the PyPIP clang compiler.\n")
    try:
        import importlib
        importlib.invalidate_caches()
    except BaseException:
        pass
    return code


def _run_pypip(args, pylib, bridge, out):
    try:
        import pyide_pypip as pypip
    except BaseException as exc:
        out.write("PyPIP client is not available: %s\n" % exc)
        return 1
    if not args or args[0] in ("help", "-h", "--help"):
        out.write(PYPIP_HELP)
        return 0
    sub = args[0]
    if sub == "status" or sub == "doctor":
        info = pypip.hello(bridge)
        if not info or not info.get("ok"):
            detail = ""
            if info and info.get("error"):
                detail = " (%s)" % info.get("error")
            out.write("PyPIP helper: not installed (package ru.pypip)%s\n" % detail)
            return 1
        out.write("PyPIP helper: %s (protocol %s)\n"
                  % (info.get("version", "?"), info.get("protocol", "?")))
        caps = info.get("capabilities")
        if isinstance(caps, list):
            out.write("Capabilities: %s\n" % ", ".join(str(c) for c in caps))
        out.write("Python tag: %s, ABI: %s, API: %s\n"
                  % (pypip.python_tag(), pypip.device_abi(), pypip.device_api()))
        if info.get("compiler"):
            out.write("C compiler: clang + Python %s headers (builds from source)\n"
                      % pypip.python_tag())
        else:
            out.write("C compiler: not included\n")
        st = pypip.stats(bridge)
        if st and st.get("ok"):
            size_mb = float(st.get("size", 0)) / (1024.0 * 1024.0)
            out.write("Wheel cache: %s wheel(s), %.1f MB of %s MB\n"
                      % (st.get("wheels", 0), size_mb, st.get("limit_mb", "?")))
            out.write("Index cache: %s page(s) (ETag)\n"
                      % st.get("index_entries", 0))
        out.write("Cache: %s\n" % info.get("cache", "?"))
        warn = pypip.helper_update_hint(info)
        if warn:
            out.write(warn)
        return 0
    if sub == "search" or sub == "versions":
        if len(args) < 2:
            out.write("Usage: pypip search <package>\n")
            return 1
        name = args[1]
        res = pypip.versions(bridge, name)
        if not res or not res.get("ok"):
            out.write("[PyPIP] %s\n" % (res or {}).get("error", "no reply from PyPIP"))
            return 1
        rows = res.get("versions") or []
        if not rows:
            out.write("No Android wheels found for %s (Python %s, ABI %s, API %s)\n"
                      % (name, pypip.python_tag(), pypip.device_abi(),
                         pypip.device_api()))
            return 0
        out.write("Android wheels for %s (Python %s, ABI %s):\n"
                  % (name, pypip.python_tag(), pypip.device_abi()))
        for row in rows:
            out.write("  %-14s %-7s %s\n"
                      % (row.get("version", "?"), row.get("kind", "?"),
                         row.get("filename", "")))
        return 0
    if sub == "resolve":
        if len(args) < 2:
            out.write("Usage: pypip resolve <package>[==version]\n")
            return 1
        spec = args[1]
        name, _, version = spec.partition("==")
        res = pypip.resolve(bridge, name, version)
        if not res or not res.get("ok"):
            out.write("[PyPIP] %s\n" % (res or {}).get("error", "no reply from PyPIP"))
            return 1
        out.write("[PyPIP] %s %s -> %s\n"
                  % (name, res.get("version", "?"), res.get("file", "?")))
        if res.get("index"):
            out.write("[PyPIP] Source: %s (%s wheel)\n"
                      % (res.get("index"), res.get("kind", "?")))
        return 0
    if sub == "rollback":
        if len(args) < 2:
            out.write("Usage: pypip rollback <package>\n")
            return 1
        ok, detail = pypip.rollback(args[1], pylib, out)
        if not ok:
            out.write("[PyPIP] %s\n" % detail)
            return 1
        out.write("[PyPIP] Rolled back %s to %s\n" % (args[1], detail))
        return 0
    if sub == "install":
        if len(args) < 2:
            out.write("Usage: pypip install <package>...\n")
            return 1
        count, errors = pypip.install_requirements(bridge, args[1:], pylib, out)
        for err in errors:
            out.write("[PyPIP] %s\n" % err)
        if count is None:
            return 1
        if errors:
            return 1
        out.write("[PyPIP] Done. Installed %d package(s).\n" % count)
        return 0
    if sub == "clear":
        res = pypip.clear_cache(bridge)
        if not res or not res.get("ok"):
            out.write("[PyPIP] %s\n" % (res or {}).get("error", "no reply from PyPIP"))
            return 1
        out.write("[PyPIP] Removed %s cached item(s), freed %.1f MB.\n"
                  % (res.get("removed", 0),
                     float(res.get("freed", 0)) / (1024.0 * 1024.0)))
        return 0
    out.write("pypip: unknown command %r. Type 'pypip help'.\n" % sub)
    return 1


def _run_file(path, args, workdir, bridge, out):
    if not os.path.isfile(path):
        out.write("No such file: %s\n" % path)
        return 1
    old_argv = sys.argv
    old_stdout, old_stderr, old_stdin = sys.stdout, sys.stderr, sys.stdin
    old_cwd = None
    code = 0
    try:
        old_cwd = os.getcwd()
        os.chdir(os.path.dirname(path) or workdir)
    except OSError:
        old_cwd = None
    try:
        sys.argv = [path] + args
        sys.stdout = out
        sys.stderr = out
        sys.stdin = _Reader(bridge)
        _add_pylib(workdir)
        if path.endswith(".pyc"):
            import marshal
            with open(path, "rb") as handle:
                raw = handle.read()
            if len(raw) >= 16:
                raw = raw[16:]
            program = marshal.loads(raw)
        else:
            with open(path, "r", encoding="utf-8") as handle:
                source = handle.read()
            program = compile(source, path, "exec")
        sys.settrace(make_tracer(bridge))
        namespace = {"__name__": "__main__", "__file__": path}
        try:
            exec(program, namespace)
        except SystemExit as exc:
            if isinstance(exc.code, int):
                code = exc.code
            elif exc.code is not None:
                out.write(str(exc.code) + "\n")
                code = 1
        except KeyboardInterrupt:
            out.write("\nStopped.\n")
            code = 130
        except BaseException:
            out.write(traceback.format_exc())
            code = 1
        finally:
            sys.settrace(None)
    except BaseException:
        out.write(traceback.format_exc())
        code = 1
    finally:
        sys.settrace(None)
        sys.argv = old_argv
        sys.stdout, sys.stderr, sys.stdin = old_stdout, old_stderr, old_stdin
        if old_cwd is not None:
            try:
                os.chdir(old_cwd)
            except OSError:
                pass
    return code


def terminal_command(line, workdir, pylib, bridge):
    out = _Writer(bridge)
    cwd = _cwd(workdir)
    try:
        parts = shlex.split(line)
    except ValueError:
        parts = line.split()
    code = 0
    try:
        if not parts:
            pass
        else:
            cmd = parts[0]
            args = parts[1:]
            if cmd == "help":
                out.write(HELP)
            elif cmd == "clear":
                bridge.clear()
            elif cmd == "pwd":
                out.write(cwd + "\n")
            elif cmd == "cd":
                target = _resolve(cwd, args[0]) if args else workdir
                if os.path.isdir(target):
                    _state["cwd"] = target
                else:
                    out.write("No such directory: %s\n" % target)
                    code = 1
            elif cmd == "ls":
                target = _resolve(cwd, args[0]) if args else cwd
                if os.path.isdir(target):
                    for name in sorted(os.listdir(target)):
                        full = os.path.join(target, name)
                        out.write(name + ("/" if os.path.isdir(full) else "") + "\n")
                else:
                    out.write("No such directory: %s\n" % target)
                    code = 1
            elif cmd == "cat":
                if not args:
                    out.write("Usage: cat <file>\n")
                    code = 1
                else:
                    target = _resolve(cwd, args[0])
                    try:
                        with open(target, "r", encoding="utf-8", errors="replace") as handle:
                            out.write(handle.read())
                    except OSError as exc:
                        out.write("cat: %s\n" % exc)
                        code = 1
            elif cmd == "mkdir":
                if not args:
                    out.write("Usage: mkdir <dir>\n")
                    code = 1
                else:
                    try:
                        os.makedirs(_resolve(cwd, args[0]), exist_ok=True)
                    except OSError as exc:
                        out.write("mkdir: %s\n" % exc)
                        code = 1
            elif cmd == "rm":
                if not args:
                    out.write("Usage: rm <file>\n")
                    code = 1
                else:
                    for arg in args:
                        target = _resolve(cwd, arg)
                        try:
                            if os.path.isdir(target):
                                os.rmdir(target)
                            else:
                                os.remove(target)
                        except OSError as exc:
                            out.write("rm: %s\n" % exc)
                            code = 1
            elif cmd == "touch":
                if not args:
                    out.write("Usage: touch <file>\n")
                    code = 1
                else:
                    try:
                        open(_resolve(cwd, args[0]), "a").close()
                    except OSError as exc:
                        out.write("touch: %s\n" % exc)
                        code = 1
            elif cmd == "echo":
                out.write(" ".join(args) + "\n")
            elif cmd == "python" or cmd == "python3":
                if not args:
                    out.write("Usage: python <file> | python -c <code>\n")
                    out.write("For an interactive interpreter use the Python tab.\n")
                elif args[0] == "-c":
                    if len(args) < 2:
                        out.write("Usage: python -c <code>\n")
                        code = 1
                    else:
                        old_stdout, old_stderr, old_stdin = sys.stdout, sys.stderr, sys.stdin
                        try:
                            sys.stdout = out
                            sys.stderr = out
                            sys.stdin = _Reader(bridge)
                            _add_pylib(workdir)
                            sys.settrace(make_tracer(bridge))
                            try:
                                exec(compile(args[1], "<string>", "exec"),
                                     {"__name__": "__main__"})
                            except SystemExit as exc:
                                code = exc.code if isinstance(exc.code, int) else 0
                            except KeyboardInterrupt:
                                out.write("\nStopped.\n")
                                code = 130
                            except BaseException:
                                out.write(traceback.format_exc())
                                code = 1
                            finally:
                                sys.settrace(None)
                        finally:
                            sys.stdout, sys.stderr, sys.stdin = old_stdout, old_stderr, old_stdin
                else:
                    target = _resolve(cwd, args[0])
                    code = _run_file(target, args[1:], workdir, bridge, out)
            elif cmd == "pip" or cmd == "pip3":
                code = _run_pip(args, workdir, pylib, bridge, out)
            elif cmd == "pypip":
                code = _run_pypip(args, pylib, bridge, out)
            elif cmd in ("exit", "quit"):
                out.write("Use the Code tab to leave the terminal.\n")
            else:
                out.write("%s: command not found. Type 'help'.\n" % cmd)
                code = 1
    except BaseException:
        out.write(traceback.format_exc())
        code = 1
    out.write("$ ")
    bridge.done(code)


def _repl_exec(source, ns, workdir, pylib, bridge, out, mode):
    old_stdout, old_stderr, old_stdin = sys.stdout, sys.stderr, sys.stdin
    old_cwd = None
    try:
        old_cwd = os.getcwd()
        os.chdir(workdir)
    except OSError:
        old_cwd = None
    try:
        sys.stdout = out
        sys.stderr = out
        sys.stdin = _Reader(bridge)
        _add_pylib(workdir)
        if pylib not in sys.path:
            sys.path.insert(0, pylib)
        program = compile(source, "<stdin>", mode)
        sys.settrace(make_tracer(bridge))
        try:
            exec(program, ns)
        except SystemExit:
            ns.clear()
            ns["__name__"] = "__main__"
            ns["exit"] = _make_exit()
            ns["quit"] = ns["exit"]
            out.write("Interpreter reset.\n")
        except KeyboardInterrupt:
            out.write("\nKeyboardInterrupt\n")
        except BaseException:
            out.write(traceback.format_exc())
        finally:
            sys.settrace(None)
    except BaseException:
        out.write(traceback.format_exc())
    finally:
        sys.settrace(None)
        sys.stdout, sys.stderr, sys.stdin = old_stdout, old_stderr, old_stdin
        if old_cwd is not None:
            try:
                os.chdir(old_cwd)
            except OSError:
                pass


def _make_exit():
    def _exit(*args):
        raise SystemExit(0)
    return _exit


def repl_line(line, workdir, pylib, bridge):
    out = _Writer(bridge)
    ns = _state["ns"]
    if ns is None:
        ns = {"__name__": "__main__"}
        ns["exit"] = _make_exit()
        ns["quit"] = ns["exit"]
        _state["ns"] = ns
    buf = _state["buf"]
    if not line.strip():
        if buf:
            _state["buf"] = ""
            _repl_exec(buf, ns, workdir, pylib, bridge, out, "exec")
        out.write(">>> ")
        bridge.done(0)
        return
    candidate = (buf + "\n" + line) if buf else line
    try:
        compile(candidate, "<stdin>", "single")
    except SyntaxError as exc:
        msg = str(exc)
        if ("unexpected EOF" in msg or "expected an indented block" in msg
                or "was never closed" in msg or "incomplete input" in msg):
            _state["buf"] = candidate
            out.write("... ")
            bridge.done(0)
            return
        _state["buf"] = ""
        out.write(traceback.format_exc())
        out.write(">>> ")
        bridge.done(0)
        return
    _state["buf"] = ""
    _repl_exec(candidate, ns, workdir, pylib, bridge, out, "single")
    out.write(">>> ")
    bridge.done(0)

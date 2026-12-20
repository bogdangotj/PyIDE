import os
import tkinter as tk

from .app import IDE
from .config import Config


def _enable_dpi_awareness():
    if os.name == "nt":
        try:
            import ctypes
            ctypes.windll.shcore.SetProcessDpiAwareness(1)
        except Exception:
            pass


def main():
    _enable_dpi_awareness()
    root = tk.Tk()
    IDE(root, Config())
    try:
        root.mainloop()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()

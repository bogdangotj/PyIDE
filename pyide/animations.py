"""Small UI animation helpers for PyIDE Desktop.

All helpers are safe no-ops when animations are turned off in Settings.
"""
import tkinter as tk

SPINNER_FRAMES = ("|", "/", "-", "\\")


def enabled(app):
    try:
        return bool(app.config.get("animations"))
    except Exception:
        return True


def blend(color1, color2, factor):
    """Mix two #RRGGBB colors: 0 gives color1, 1 gives color2."""
    try:
        a = [int(color1[i:i + 2], 16) for i in (1, 3, 5)]
        b = [int(color2[i:i + 2], 16) for i in (1, 3, 5)]
    except (ValueError, IndexError, TypeError):
        return color1
    factor = max(0.0, min(1.0, factor))
    parts = [round(x + (y - x) * factor) for x, y in zip(a, b)]
    return "#%02X%02X%02X" % tuple(parts)


def contrast_text(color, dark="#101010", light="#FFFFFF"):
    """Readable text color for a background color."""
    try:
        r = int(color[1:3], 16)
        g = int(color[3:5], 16)
        b = int(color[5:7], 16)
    except (ValueError, IndexError, TypeError):
        return light
    luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    return dark if luminance > 0.6 else light


def fade_window(window, app, duration=180, slide=0):
    """Fade a Toplevel in, with an optional short slide from below."""
    if not enabled(app):
        return
    try:
        window.attributes("-alpha", 0.0)
    except tk.TclError:
        return
    start_pos = None
    if slide:
        try:
            window.update_idletasks()
            start_pos = (window.winfo_x(), window.winfo_y())
            window.geometry("+%d+%d" % (start_pos[0], start_pos[1] + slide))
        except tk.TclError:
            start_pos = None
    steps = 8
    interval = max(10, duration // steps)

    def step(index):
        try:
            if not window.winfo_exists():
                return
            frac = index / steps
            window.attributes("-alpha", min(1.0, frac))
            if start_pos is not None:
                window.geometry(
                    "+%d+%d" % (start_pos[0],
                                int(round(start_pos[1] + slide * (1 - frac)))))
            if index < steps:
                window.after(interval, lambda: step(index + 1))
        except tk.TclError:
            pass

    try:
        window.after(10, lambda: step(1))
    except tk.TclError:
        pass


class HoverColor:
    """Smooth background/foreground change on mouse enter and leave."""

    def __init__(self, widget, app, normal_bg, hover_bg,
                 normal_fg=None, hover_fg=None, fg_widget=None):
        self.widget = widget
        self.app = app
        self.normal_bg = normal_bg
        self.hover_bg = hover_bg
        self.normal_fg = normal_fg
        self.hover_fg = hover_fg
        self.fg_widget = fg_widget or widget
        self._bg = normal_bg
        self._fg = normal_fg
        self._job = None
        widget.bind("<Enter>", lambda e: self._to(hover_bg, hover_fg), add="+")
        widget.bind("<Leave>", lambda e: self._to(normal_bg, normal_fg), add="+")

    def _cancel(self):
        if self._job is not None:
            try:
                self.widget.after_cancel(self._job)
            except tk.TclError:
                pass
            self._job = None

    def _to(self, bg, fg):
        self._cancel()
        if not enabled(self.app):
            self._apply(bg, fg)
            return
        start_bg, start_fg = self._bg, self._fg
        steps = 6

        def step(index):
            frac = index / steps
            cur_bg = blend(start_bg, bg, frac) if start_bg else bg
            cur_fg = blend(start_fg, fg, frac) if (start_fg and fg) else fg
            self._apply(cur_bg, cur_fg)
            if index < steps:
                try:
                    self._job = self.widget.after(15, lambda: step(index + 1))
                except tk.TclError:
                    pass

        step(1)

    def _apply(self, bg, fg):
        try:
            if bg:
                self.widget.configure(bg=bg)
                self._bg = bg
            if fg:
                self.fg_widget.configure(fg=fg)
                self._fg = fg
        except tk.TclError:
            pass

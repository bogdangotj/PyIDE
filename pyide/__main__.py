import tkinter as tk

from .app import IDE


def main():
    root = tk.Tk()
    IDE(root)
    root.mainloop()


if __name__ == "__main__":
    main()

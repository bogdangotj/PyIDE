"""Interface strings (English / Russian) for PyIDE Desktop."""
import locale
import os

LANGUAGES = ("en", "ru")

EN = {
    "appName": "PyIDE",
    "untitled": "untitled.py",
    "menuFile": "File",
    "menuEdit": "Edit",
    "menuRun": "Run",
    "menuView": "View",
    "menuHelp": "Help",
    "newFile": "New file",
    "open": "Open...",
    "save": "Save",
    "saveAs": "Save as...",
    "closeTab": "Close tab",
    "deleteFile": "Delete file...",
    "exit": "Exit",
    "settings": "Settings",
    "undo": "Undo",
    "redo": "Redo",
    "findReplace": "Find and replace",
    "gotoLine": "Go to line",
    "formatCode": "Format code",
    "run": "Run",
    "stop": "Stop",
    "compilePyc": "Compile to .pyc",
    "lint": "Check code (lint)",
    "panelOutput": "Output",
    "panelTerminal": "Terminal",
    "panelPython": "Python",
    "panelPip": "Pip",
    "help": "Help",
    "about": "About PyIDE",
    "running": "(running)",
    "alreadyRunning": "A script is already running",
    "finished": "[Finished, exit code {code}]",
    "runningLine": "Running {name} ...",
    "stopping": "Stopping...",
    "cantRunText": "Text files cannot be run",
    "inputLabel": "Input:",
    "formatted": "Code formatted",
    "noFileToDelete": "The file is not saved yet",
    "pycNotEditable": ".pyc files cannot be edited. Run them in the terminal: python file.pyc",
    "cancel": "Cancel",
    "ok": "OK",
    "close": "Close",
    "error": "Error",
    "warning": "Warning",
    "unsavedTitle": "Unsaved changes",
    "unsavedText": "Save changes to {name}?",
    "dontSave": "Don't save",
    "openTitle": "Open file",
    "saveAsTitle": "Save as",
    "pyFiles": "Python scripts (*.py)",
    "allFiles": "All files (*.*)",
    "saveFailed": "Cannot save: {err}",
    "openFailed": "Cannot open: {err}",
    "saved": "Saved {name}",
    "findPlaceholder": "Find",
    "replacePlaceholder": "Replace with",
    "findNext": "Find next",
    "findPrev": "Find previous",
    "replace": "Replace",
    "replaceAll": "Replace all",
    "caseSensitive": "Match case",
    "notFound": "Not found",
    "replacedN": "Replaced: {n}",
    "gotoLineTitle": "Go to line",
    "gotoLineLabel": "Line",
    "gotoLineColumn": "Character (optional)",
    "go": "Go",
    "deleteFileTitle": "Delete file?",
    "deleteFileText": "Delete {path} permanently?",
    "deleted": "Deleted {path}",
    "deleteFailed": "Cannot delete: {err}",
    "compiledPyc": "Compiled: {path}",
    "compileFailed": "Compile failed: {err}",
    "lineCol": "Line: {line}  Column: {col}",
    "lintOk": "Lint: no issues",
    "lintIssues": "Lint: {n}",
    "lintFirst": "Lint: {msg}",
    "lintTitle": "Lint results",
    "lintNoIssues": "No issues found",
    "lintMissing": "pyflakes is not installed (pip install pyflakes)",
    "lintFailed": "Lint failed: {err}",
    "lintClickHint": "Click to see all issues",
    "termWelcome": "PyIDE terminal. Type 'help' for commands.\n",
    "termHint": "Command (help, pip, python, ls, cd...)",
    "termHelp": ("Commands: help, ls, cd, cat, mkdir, rm [-r], touch, echo, "
                 "clear, python, pip. Other commands run in PowerShell on Windows "
                 "and in the system shell on Linux. Up/Down arrows show history."),
    "termPypip": "PyPIP is not used on desktop. Use pip.",
    "termNoDir": "Not a directory: {path}",
    "termEmptyDir": "(empty)",
    "termUsage": "Usage: {usage}",
    "termIsDir": "Is a directory (use rm -r): {path}",
    "termNoPython": "Python not found",
    "replWelcome": "Python console. Type 'exit()' to leave.\n",
    "replHint": "Python code",
    "send": "Send",
    "pipPackage": "Package name",
    "pipPackageHint": "Package name (for example requests)",
    "pipInstall": "Install",
    "pipList": "Installed packages",
    "pipCheckUpdates": "pip update",
    "pipUpToDate": "pip is up to date",
    "pipUpdateQuestion": "pip {old} \u2192 {new}. Install?",
    "pipUpdateDone": "pip updated",
    "pipUpdateFailed": "pip update failed: {err}",
    "pipCheckFailed": "Cannot check pip updates: {err}",
    "pipChecking": "Checking pip updates...",
    "pipNoPackage": "Enter a package name",
    "pipUnavailable": "pip is not available: {err}",
    "pipInstallTitle": "Pip update",
    "settingsTitle": "Settings",
    "searchSettings": "Search settings...",
    "noResults": "Nothing found",
    "secGeneral": "General",
    "secAppearance": "Appearance",
    "secEditor": "Editor",
    "secRun": "Run",
    "secUpdates": "Updates",
    "checkUpdates": "Check for updates",
    "updateChecking": "Checking for updates...",
    "updateAvailableTitle": "Update available",
    "updateVersionLine": "Your version: {local}\nOn GitHub: {remote}",
    "updateChangelog": "What's new:",
    "updateInstall": "Install",
    "updateLater": "Later",
    "updateUpToDate": "You have the latest version ({version})",
    "updateLocalNewer": "Your version {local} is newer than on GitHub ({remote})",
    "updateCheckFailed": "Cannot check for updates: {err}",
    "updateNoRelease": "No PyIDE Desktop release on GitHub yet",
    "updateBodyEmpty": "No changelog for this release.",
    "updateDownloading": "Downloading update...",
    "updateDownloadFailed": "Download failed: {err}",
    "updateInstalled": "Update downloaded. PyIDE restarts now.",
    "updateManual": (
        "The update was saved to:\n{path}\n\n"
        "PyIDE cannot replace itself here (it runs from source or has no "
        "write access). Install the file by hand."),
    "updateRestartFailed": (
        "The update was saved to:\n{path}\n\nRestart PyIDE by hand."),
    "fontSystem": "System monospace",
    "fontJetBrains": "JetBrains Mono",
    "fontSourceCode": "Source Code Pro",
    "fontJetBrainsNerd": "JetBrains Mono Nerd",
    "fontHaskligNerd": "Hasklig Nerd",
    "fontCascadia": "Cascadia Code",
    "fontFira": "Fira Code",
    "fontIbmPlex": "IBM Plex Mono",
    "fontUbuntuMono": "Ubuntu Mono",
    "fontRobotoMono": "Roboto Mono",
    "fontMonocraft": "Monocraft",
    "fontCustom": "Custom TTF / OTF...",
    "fontCustomTitle": "Choose a TTF or OTF font file",
    "fontCustomFailed": "Cannot load the font",
    "language": "Language",
    "langAuto": "Auto (system)",
    "langEn": "English",
    "langRu": "\u0420\u0443\u0441\u0441\u043a\u0438\u0439",
    "languageRestart": "The new language applies after restart.",
    "theme": "Theme",
    "font": "Font",
    "fontSize": "Font size",
    "lineNumbers": "Show line numbers",
    "lineNumbersPos": "Line number position",
    "linePosLeft": "Left",
    "linePosRight": "Right",
    "autocomplete": "Autocomplete",
    "autoPairs": "Auto-close brackets and quotes",
    "lintAuto": "Check code automatically (linter)",
    "showInvisible": "Show invisible characters",
    "showInvisibleHint": "Highlights spaces, tabs and line ends",
    "encoding": "File encoding",
    "encodingHint": "Encoding used to open files. Files are saved as UTF-8.",
    "autosave": "Autosave before run",
    "animations": "Animations",
    "animationsHint": "Smooth transitions and button feedback",
    "pyArchive": "Python version archive",
    "pyArchiveNone": "Not selected (system Python {ver})",
    "pyArchiveCurrent": "Selected: {name}",
    "pyArchivePython": "Python {ver}",
    "pickPyArchive": "Choose archive...",
    "pyArchiveHint": "Portable Python with python.exe: Windows embeddable .zip or portable build",
    "pyArchiveFileTypes": "Python archives (*.tar.gz *.tgz *.tar.xz *.tar.bz2 *.zip)",
    "pyArchiveTitle": "Choose a Python version archive",
    "pyArchiveUnpacking": "Unpacking archive...",
    "pyArchiveApplied": "Archive Python is ready",
    "pyArchiveBad": "Cannot use the archive",
    "pyArchiveNoPython": "This archive has no working Python (python.exe). Source archives from python.org cannot be run. Download the Windows embeddable package or a portable Python build.",
    "pyArchiveRemoved": "Archive removed",
    "remove": "Remove",
    "aboutPyArchive": "Python archive",
    "toolbarFind": "Find",
    "themeDark": "Dark",
    "themeLight": "Light",
    "themeMonokai": "Monokai",
    "themeDracula": "Dracula",
    "themeAmoled": "AMOLED",
    "themeMonoIndustrial": "Mono Industrial",
    "themeMerbivore": "Merbivore",
    "themeMerbivoreSoft": "Merbivore Soft",
    "themeIdleFingers": "Idle Fingers",
    "themeGruvboxHard": "Gruvbox Dark Hard",
    "themeGithubDark": "GitHub Dark",
    "helpTitle": "PyIDE help",
    "helpSearchHint": "Search help",
    "helpNoResults": "Nothing found",
    "helpSecBasics": "Basics",
    "helpSecFiles": "Files",
    "helpSecEditor": "Editor",
    "helpSecKeys": "Hotkeys",
    "helpSecTerminal": "Terminal and console",
    "helpSecPip": "Pip",
    "helpSecSettings": "Settings",
    "helpSecDesktop": "Desktop version",
    "helpBasics": (
        "Basics\n\n"
        "PyIDE Desktop is a Python editor and runner for Windows and Linux. "
        "Write code in an editor tab and press F5 (or Run > Run). "
        "Stop (Shift+F5) ends the script. The toolbar under the menu has the "
        "same main buttons.\n\n"
        "The Output panel under the editor shows the result and an Input "
        "field for input(). Buttons at the bottom switch the panels: "
        "Output, Terminal, Python, Pip.\n\n"
        "Scripts run with the system Python of the computer, or with the "
        "Python archive chosen in Settings > Run. "
        "A file without a name runs from a temporary untitled.py."),
    "helpFiles": (
        "Files\n\n"
        "File > New file (Ctrl+N) opens a new tab. Open... (Ctrl+O) opens .py "
        "and text files. Save (Ctrl+S) and Save as... (Ctrl+Shift+S) save the "
        "file in UTF-8.\n\n"
        "Tabs show the open files; the cross on a tab closes it. "
        "A star (*) in the tab title means unsaved changes.\n\n"
        "File > Delete file... deletes the file from disk after a "
        "confirmation. There is no trash, unlike the Android version.\n\n"
        ".txt files open as plain text: no highlight and no run."),
    "helpEditor": (
        "Editor\n\n"
        "Python syntax highlight, line numbers (position and visibility are "
        "in Settings), autocomplete while typing, auto-close for brackets "
        "and quotes.\n\n"
        "Tab inserts 4 spaces, Shift+Tab removes indent. Enter keeps the "
        "indent and adds 4 spaces after a colon.\n\n"
        "Undo and Redo: Ctrl+Z, Ctrl+Shift+Z, Ctrl+Y. Fast typing of one word "
        "is one undo step.\n\n"
        "Edit > Find and replace (Ctrl+F) finds and replaces text, with or "
        "without Match case. Go to line (Ctrl+G) jumps to a line and, if you "
        "want, to a character. Format code fixes indents and trailing "
        "spaces.\n\n"
        "The pyflakes linter checks code while you type and shows the first "
        "error in the status bar. Click it to see all issues. Turn it off in "
        "Settings. If pyflakes is missing: pip install pyflakes.\n\n"
        "Show invisible characters highlights spaces, tabs and line ends."),
    "helpKeys": (
        "Hotkeys\n\n"
        "Ctrl+N - new file\n"
        "Ctrl+O - open\n"
        "Ctrl+S - save\n"
        "Ctrl+Shift+S - save as\n"
        "Ctrl+W - close tab\n"
        "Ctrl+Z - undo\n"
        "Ctrl+Shift+Z or Ctrl+Y - redo\n"
        "Ctrl+F - find and replace\n"
        "Ctrl+G - go to line\n"
        "Ctrl+, - settings\n"
        "F5 - run\n"
        "Shift+F5 - stop\n"
        "F1 - help\n\n"
        "In the terminal and the Python console: Up/Down arrows show history."),
    "helpTerminal": (
        "Terminal and console\n\n"
        "The Terminal panel is a command line. Built-in commands: help, ls, "
        "cd, cat, mkdir, rm, touch, echo, clear, python, pip. Other commands "
        "run in PowerShell on Windows (for example git status) and in the "
        "system shell on Linux.\n\n"
        "The Python panel is a Python console: code runs line by line in one "
        "namespace and the result prints at once. exit() closes it.\n\n"
        "The Output panel shows the result of the run script; the Input field "
        "sends a line to input()."),
    "helpPip": (
        "Pip\n\n"
        "The Pip panel installs packages from PyPI with the system pip: type "
        "a package name and press Install. Installed packages shows the list "
        "(pip list). The pip update button checks and installs a new pip.\n\n"
        "It also works in the terminal: pip install requests.\n\n"
        "The PyPIP helper from the Android version is not needed on desktop "
        "and is removed: it installs Android wheels, and on a computer pip "
        "installs normal packages itself."),
    "helpSettings": (
        "Settings\n\n"
        "The window opens from View > Settings (Ctrl+,). The search field on "
        "top filters settings by name.\n\n"
        "General: interface language (applies after restart).\n"
        "Appearance: theme, font, font size (8-36). Themes: Dark, Light, "
        "Monokai, Dracula, AMOLED, Mono Industrial, Merbivore, Merbivore "
        "Soft, Idle Fingers, Gruvbox Dark Hard, GitHub Dark. Fonts are the "
        "same as on Android: System monospace, JetBrains Mono, Source Code "
        "Pro, JetBrains Mono Nerd, Hasklig Nerd, Cascadia Code, Fira Code, "
        "IBM Plex Mono, Ubuntu Mono, Roboto Mono, Monocraft and your own "
        "TTF / OTF file. Font names in the list are shown in their fonts.\n"
        "Editor: line numbers and their side, autocomplete, auto-pairs, "
        "automatic linter, invisible characters, encoding for opening files "
        "(UTF-8, GBK, GB2312).\n"
        "Run: autosave before run, Python version archive (portable Python "
        "with its own executable: Windows embeddable .zip or a portable "
        "build). The archive is unpacked into the PyIDE config folder, its "
        "Python is started to check it and to read the real version, and "
        "scripts, the Python console, pip and the terminal use it. Source "
        "archives from python.org have no executable and are rejected. The "
        "archive can be removed in Settings.\n"
        "Appearance also has the Animations switch: smooth window and "
        "button transitions.\n"
        "Updates: Check for updates downloads the new PyIDE Desktop from "
        "GitHub Releases and restarts the app.\n\n"
        "Settings are saved to %APPDATA%\\PyIDE\\settings.json on Windows "
        "and to ~/.config/PyIDE/settings.json on Linux."),
    "helpDesktop": (
        "Desktop version\n\n"
        "PyIDE Desktop runs on Windows and Linux with the system Python: the "
        "Python version, packages and pip are the ones installed on the "
        "computer.\n\n"
        "What is reworked or removed compared to the Android version:\n"
        "- PyPIP is removed: on a computer pip installs packages itself.\n"
        "- APK install and smart update are removed. The app checks GitHub "
        "Releases (tags desktop-v...) with the Check for updates button in "
        "Settings and downloads the new version.\n"
        "- On Windows the terminal runs the built-in PowerShell.\n"
        "- The same fonts as on Android are included.\n"
        "- Trash is removed: a file is deleted permanently after a "
        "confirmation.\n"
        "- Background run with a notification and Keep screen on are not "
        "needed: a script runs while the PyIDE window is open.\n"
        "- Animations are simple: dialog fade-in, button hover and a run "
        "spinner. They can be turned off in Settings > Appearance.\n"
        "- The Python version archive is unpacked into the settings folder "
        "and its own Python runs scripts, the console, pip and the terminal.\n"
        "- Invisible characters are highlighted with color, not replaced "
        "with dots.\n"
        "- Menus, tabs and hotkeys replace the phone gesture controls."),
    "aboutTitle": "About PyIDE",
    "aboutVersion": "Version",
    "aboutPython": "Python",
    "aboutTk": "Tk",
    "aboutPlatform": "Platform",
    "aboutStudio": "Kostyl Studios \u00a9 2026",
    "aboutText": "PyIDE Desktop - Python editor and runner for Windows and Linux.",
}

RU = {
    "appName": "PyIDE",
    "untitled": "untitled.py",
    "menuFile": "Файл",
    "menuEdit": "Правка",
    "menuRun": "Запуск",
    "menuView": "Вид",
    "menuHelp": "Справка",
    "newFile": "Новый файл",
    "open": "Открыть...",
    "save": "Сохранить",
    "saveAs": "Сохранить как...",
    "closeTab": "Закрыть вкладку",
    "deleteFile": "Удалить файл...",
    "exit": "Выход",
    "settings": "Настройки",
    "undo": "Отменить",
    "redo": "Повторить",
    "findReplace": "Найти и заменить",
    "gotoLine": "Перейти к строке",
    "formatCode": "Отформатировать",
    "run": "Запуск",
    "stop": "Стоп",
    "compilePyc": "Компилировать в .pyc",
    "lint": "Проверить код (линтер)",
    "panelOutput": "Вывод",
    "panelTerminal": "Терминал",
    "panelPython": "Python",
    "panelPip": "Pip",
    "help": "Справка",
    "about": "О программе",
    "running": "(выполняется)",
    "alreadyRunning": "Скрипт уже выполняется",
    "finished": "[Готово, код выхода {code}]",
    "runningLine": "Запуск {name} ...",
    "stopping": "Остановка...",
    "cantRunText": "Текстовый файл нельзя запустить",
    "inputLabel": "Ввод:",
    "formatted": "Код отформатирован",
    "noFileToDelete": "Файл ещё не сохранён",
    "pycNotEditable": "Файл .pyc нельзя редактировать. Запустите его в терминале: python file.pyc",
    "cancel": "Отмена",
    "ok": "ОК",
    "close": "Закрыть",
    "error": "Ошибка",
    "warning": "Предупреждение",
    "unsavedTitle": "Несохранённые изменения",
    "unsavedText": "Сохранить изменения в {name}?",
    "dontSave": "Не сохранять",
    "openTitle": "Открыть файл",
    "saveAsTitle": "Сохранить как",
    "pyFiles": "Скрипты Python (*.py)",
    "allFiles": "Все файлы (*.*)",
    "saveFailed": "Не удалось сохранить: {err}",
    "openFailed": "Не удалось открыть: {err}",
    "saved": "Сохранено {name}",
    "findPlaceholder": "Найти",
    "replacePlaceholder": "Заменить на",
    "findNext": "Найти далее",
    "findPrev": "Найти назад",
    "replace": "Заменить",
    "replaceAll": "Заменить всё",
    "caseSensitive": "Учитывать регистр",
    "notFound": "Не найдено",
    "replacedN": "Заменено: {n}",
    "gotoLineTitle": "Перейти к строке",
    "gotoLineLabel": "Строка",
    "gotoLineColumn": "Символ (необязательно)",
    "go": "Перейти",
    "deleteFileTitle": "Удалить файл?",
    "deleteFileText": "Удалить {path} навсегда?",
    "deleted": "Удалено {path}",
    "deleteFailed": "Не удалось удалить: {err}",
    "compiledPyc": "Скомпилировано: {path}",
    "compileFailed": "Ошибка компиляции: {err}",
    "lineCol": "Строка: {line}  Символ: {col}",
    "lintOk": "Линтер: ошибок нет",
    "lintIssues": "Линтер: {n}",
    "lintFirst": "Линтер: {msg}",
    "lintTitle": "Результаты проверки",
    "lintNoIssues": "Ошибок не найдено",
    "lintMissing": "pyflakes не установлен (pip install pyflakes)",
    "lintFailed": "Ошибка линтера: {err}",
    "lintClickHint": "Нажмите, чтобы увидеть все",
    "termWelcome": "Терминал PyIDE. Введите 'help' для списка команд.\n",
    "termHint": "Команда (help, pip, python, ls, cd...)",
    "termHelp": ("Команды: help, ls, cd, cat, mkdir, rm [-r], touch, echo, "
                 "clear, python, pip. Другие команды выполняются в PowerShell "
                 "в Windows и в системной оболочке на Linux. Стрелки вверх/вниз "
                 "— история."),
    "termPypip": "PyPIP на ПК не нужен. Используйте pip.",
    "termNoDir": "Не папка: {path}",
    "termEmptyDir": "(пусто)",
    "termUsage": "Использование: {usage}",
    "termIsDir": "Это папка (нужно rm -r): {path}",
    "termNoPython": "Python не найден",
    "replWelcome": "Консоль Python. Введите 'exit()' для выхода.\n",
    "replHint": "Код Python",
    "send": "Отправить",
    "pipPackage": "Имя пакета",
    "pipPackageHint": "Имя пакета (например requests)",
    "pipInstall": "Установить",
    "pipList": "Установленные пакеты",
    "pipCheckUpdates": "pip: обновление",
    "pipUpToDate": "pip последней версии",
    "pipUpdateQuestion": "pip {old} \u2192 {new}. Установить?",
    "pipUpdateDone": "pip обновлён",
    "pipUpdateFailed": "Не удалось обновить pip: {err}",
    "pipCheckFailed": "Не удалось проверить обновления pip: {err}",
    "pipChecking": "Проверка обновлений pip...",
    "pipNoPackage": "Введите имя пакета",
    "pipUnavailable": "pip недоступен: {err}",
    "pipInstallTitle": "Обновление pip",
    "settingsTitle": "Настройки",
    "searchSettings": "Поиск по настройкам...",
    "noResults": "Ничего не найдено",
    "secGeneral": "Главное",
    "secAppearance": "Вид",
    "secEditor": "Редактор",
    "secRun": "Запуск",
    "secUpdates": "Обновления",
    "checkUpdates": "Проверить обновления",
    "updateChecking": "Проверка обновлений...",
    "updateAvailableTitle": "Доступно обновление",
    "updateVersionLine": "Ваша версия: {local}\nНа GitHub: {remote}",
    "updateChangelog": "Что нового:",
    "updateInstall": "Установить",
    "updateLater": "Позже",
    "updateUpToDate": "У вас последняя версия ({version})",
    "updateLocalNewer": "Ваша версия {local} новее, чем на GitHub ({remote})",
    "updateCheckFailed": "Не удалось проверить обновления: {err}",
    "updateNoRelease": "На GitHub пока нет релиза PyIDE Desktop",
    "updateBodyEmpty": "Для этого релиза нет списка изменений.",
    "updateDownloading": "Загрузка обновления...",
    "updateDownloadFailed": "Ошибка загрузки: {err}",
    "updateInstalled": "Обновление скачано. PyIDE сейчас перезапустится.",
    "updateManual": (
        "Обновление сохранено в:\n{path}\n\n"
        "PyIDE не может заменить себя сам (запущен из исходников или нет "
        "доступа на запись). Установите файл вручную."),
    "updateRestartFailed": (
        "Обновление сохранено в:\n{path}\n\nПерезапустите PyIDE вручную."),
    "fontSystem": "Системный моноширинный",
    "fontJetBrains": "JetBrains Mono",
    "fontSourceCode": "Source Code Pro",
    "fontJetBrainsNerd": "JetBrains Mono Nerd",
    "fontHaskligNerd": "Hasklig Nerd",
    "fontCascadia": "Cascadia Code",
    "fontFira": "Fira Code",
    "fontIbmPlex": "IBM Plex Mono",
    "fontUbuntuMono": "Ubuntu Mono",
    "fontRobotoMono": "Roboto Mono",
    "fontMonocraft": "Monocraft",
    "fontCustom": "Свой TTF / OTF...",
    "fontCustomTitle": "Выберите файл шрифта TTF или OTF",
    "fontCustomFailed": "Не удалось загрузить шрифт",
    "language": "Язык",
    "langAuto": "Авто (по системе)",
    "langEn": "English",
    "langRu": "Русский",
    "languageRestart": "Новый язык применится после перезапуска.",
    "theme": "Тема",
    "font": "Шрифт",
    "fontSize": "Размер шрифта",
    "lineNumbers": "Показывать номера строк",
    "lineNumbersPos": "Расположение номеров строк",
    "linePosLeft": "Слева",
    "linePosRight": "Справа",
    "autocomplete": "Автодополнение",
    "autoPairs": "Автозакрытие скобок и кавычек",
    "lintAuto": "Проверять код автоматически (линтер)",
    "showInvisible": "Показывать невидимые символы",
    "showInvisibleHint": "Подсвечивает пробелы, табуляции и концы строк",
    "encoding": "Кодировка файлов",
    "encodingHint": "Кодировка для открытия файлов. Сохраняются файлы в UTF-8.",
    "autosave": "Автосохранение перед запуском",
    "animations": "Анимации",
    "animationsHint": "Плавные переходы и отклик кнопок",
    "pyArchive": "Архив версии Python",
    "pyArchiveNone": "Не выбран (системный Python {ver})",
    "pyArchiveCurrent": "Выбран: {name}",
    "pyArchivePython": "Python {ver}",
    "pickPyArchive": "Выбрать архив...",
    "pyArchiveHint": "Переносной Python с python.exe: Windows embeddable .zip или portable сборка",
    "pyArchiveFileTypes": "Архивы Python (*.tar.gz *.tgz *.tar.xz *.tar.bz2 *.zip)",
    "pyArchiveTitle": "Выберите архив версии Python",
    "pyArchiveUnpacking": "Распаковка архива...",
    "pyArchiveApplied": "Python из архива готов",
    "pyArchiveBad": "Не удалось использовать архив",
    "pyArchiveNoPython": "В архиве нет рабочего Python (python.exe). Архивы исходников с python.org запустить нельзя. Скачайте Windows embeddable package или переносную сборку Python.",
    "pyArchiveRemoved": "Архив удалён",
    "remove": "Удалить",
    "aboutPyArchive": "Архив Python",
    "toolbarFind": "Найти",
    "themeDark": "Тёмная",
    "themeLight": "Светлая",
    "themeMonokai": "Monokai",
    "themeDracula": "Dracula",
    "themeAmoled": "AMOLED",
    "themeMonoIndustrial": "Mono Industrial",
    "themeMerbivore": "Merbivore",
    "themeMerbivoreSoft": "Merbivore Soft",
    "themeIdleFingers": "Idle Fingers",
    "themeGruvboxHard": "Gruvbox Dark Hard",
    "themeGithubDark": "GitHub Dark",
    "helpTitle": "Справка PyIDE",
    "helpSearchHint": "Поиск по справке",
    "helpNoResults": "Ничего не найдено",
    "helpSecBasics": "Основное",
    "helpSecFiles": "Файлы",
    "helpSecEditor": "Редактор",
    "helpSecKeys": "Горячие клавиши",
    "helpSecTerminal": "Терминал и консоль",
    "helpSecPip": "Pip",
    "helpSecSettings": "Настройки",
    "helpSecDesktop": "Версия для ПК",
    "helpBasics": (
        "Основное\n\n"
        "PyIDE Desktop — редактор и среда запуска Python для Windows и Linux. "
        "Напишите код во вкладке редактора и нажмите F5 (или «Запуск → "
        "Запуск»). Кнопка «Стоп» (Shift+F5) останавливает скрипт. На панели "
        "инструментов под меню есть те же главные кнопки.\n\n"
        "Панель «Вывод» под редактором показывает результат и поле «Ввод» "
        "для input(). Панели внизу переключаются кнопками: Вывод, Терминал, "
        "Python, Pip.\n\n"
        "Скрипт запускается системным Python компьютера или архивом Python "
        "из «Настройки → Запуск». Файл без имени запускается из временного "
        "untitled.py."),
    "helpFiles": (
        "Файлы\n\n"
        "«Файл → Новый файл» (Ctrl+N) открывает новую вкладку. «Открыть...» "
        "(Ctrl+O) открывает .py и текстовые файлы. «Сохранить» (Ctrl+S) и "
        "«Сохранить как...» (Ctrl+Shift+S) сохраняют файл в UTF-8.\n\n"
        "Вкладки показывают открытые файлы; крестик на вкладке закрывает её. "
        "Звёздочка (*) в названии вкладки значит, что есть несохранённые "
        "изменения.\n\n"
        "«Файл → Удалить файл...» удаляет файл с диска навсегда после "
        "подтверждения. Корзины, как в Android-версии, нет.\n\n"
        "Файлы .txt открываются как простой текст: без подсветки и запуска."),
    "helpEditor": (
        "Редактор\n\n"
        "Подсветка синтаксиса Python, номера строк (их сторону и показ можно "
        "выбрать в настройках), автодополнение по мере набора, автозакрытие "
        "скобок и кавычек.\n\n"
        "Tab вставляет 4 пробела, Shift+Tab убирает отступ. Enter сохраняет "
        "отступ и добавляет 4 пробела после двоеточия.\n\n"
        "Отменить и повторить: Ctrl+Z, Ctrl+Shift+Z, Ctrl+Y. Быстрый набор "
        "одного слова отменяется одним шагом.\n\n"
        "«Правка → Найти и заменить» (Ctrl+F) ищет и заменяет текст, с учётом "
        "регистра или без. «Перейти к строке» (Ctrl+G) переходит к строке и, "
        "если нужно, к символу. «Отформатировать» выравнивает отступы и "
        "убирает лишние пробелы.\n\n"
        "Линтер pyflakes проверяет код во время набора и показывает первую "
        "ошибку в строке состояния. Нажмите на неё, чтобы увидеть все ошибки. "
        "Отключается в настройках. Если pyflakes не установлен: pip install "
        "pyflakes.\n\n"
        "«Невидимые символы» подсвечивают пробелы, табуляции и концы строк."),
    "helpKeys": (
        "Горячие клавиши\n\n"
        "Ctrl+N — новый файл\n"
        "Ctrl+O — открыть\n"
        "Ctrl+S — сохранить\n"
        "Ctrl+Shift+S — сохранить как\n"
        "Ctrl+W — закрыть вкладку\n"
        "Ctrl+Z — отменить\n"
        "Ctrl+Shift+Z или Ctrl+Y — повторить\n"
        "Ctrl+F — найти и заменить\n"
        "Ctrl+G — перейти к строке\n"
        "Ctrl+, — настройки\n"
        "F5 — запуск\n"
        "Shift+F5 — стоп\n"
        "F1 — справка\n\n"
        "В терминале и консоли Python: стрелки вверх/вниз — история команд."),
    "helpTerminal": (
        "Терминал и консоль\n\n"
        "Панель «Терминал» — командная строка. Встроенные команды: help, ls, "
        "cd, cat, mkdir, rm, touch, echo, clear, python, pip. Остальные "
        "команды выполняются в PowerShell в Windows (например git status) и "
        "в системной оболочке на Linux.\n\n"
        "Панель «Python» — консоль Python: код выполняется построчно в одном "
        "пространстве имён, результат печатается сразу. exit() закрывает её.\n\n"
        "Панель «Вывод» показывает результат запущенного скрипта; поле "
        "«Ввод» отправляет строку в input()."),
    "helpPip": (
        "Pip\n\n"
        "Панель «Pip» ставит пакеты из PyPI системным pip: введите имя "
        "пакета и нажмите «Установить». «Установленные пакеты» показывает "
        "список (pip list). Кнопка «pip: обновление» проверяет и ставит "
        "новую версию pip.\n\n"
        "В терминале тоже работает: pip install requests.\n\n"
        "Помощник PyPIP из Android-версии на ПК не нужен и удалён: он ставит "
        "колёса для Android, а на компьютере pip сам ставит обычные пакеты."),
    "helpSettings": (
        "Настройки\n\n"
        "Окно открывается через «Вид → Настройки» (Ctrl+,). Поле поиска сверху "
        "оставляет только подходящие настройки.\n\n"
        "Главное: язык интерфейса (применится после перезапуска).\n"
        "Вид: тема, шрифт, размер шрифта (8–36). Темы: Dark, Light, Monokai, "
        "Dracula, AMOLED, Mono Industrial, Merbivore, Merbivore Soft, Idle "
        "Fingers, Gruvbox Dark Hard, GitHub Dark. Шрифты те же, что в Android: "
        "Системный моноширинный, JetBrains Mono, Source Code Pro, JetBrains "
        "Mono Nerd, Hasklig Nerd, Cascadia Code, Fira Code, IBM Plex Mono, "
        "Ubuntu Mono, Roboto Mono, Monocraft и свой файл TTF / OTF. Названия "
        "шрифтов в списке показаны этими шрифтами.\n"
        "Редактор: номера строк и их сторона, автодополнение, автозакрытие "
        "скобок, автоматический линтер, невидимые символы, кодировка открытия "
        "файлов (UTF-8, GBK, GB2312).\n"
        "Запуск: автосохранение перед запуском, архив версии Python "
        "(переносной Python со своим исполняемым файлом: Windows embeddable "
        ".zip или portable сборка). Архив распаковывается в папку настроек "
        "PyIDE, его Python запускается для проверки и определения реальной "
        "версии, и скрипты, консоль Python, pip и терминал работают через "
        "него. Архивы исходников с python.org не содержат исполняемого "
        "файла и не принимаются. Архив можно удалить в настройках.\n"
        "В разделе «Вид» есть выключатель «Анимации»: плавное появление "
        "окон и отклик кнопок.\n"
        "Обновления: «Проверить обновления» скачивает новый PyIDE Desktop из "
        "GitHub Releases и перезапускает приложение.\n\n"
        "Настройки сохраняются в %APPDATA%\\PyIDE\\settings.json на Windows и "
        "в ~/.config/PyIDE/settings.json на Linux."),
    "helpDesktop": (
        "Версия для ПК\n\n"
        "PyIDE Desktop работает на Windows и Linux на системном Python: "
        "версия Python, пакеты и pip — те, что установлены на компьютере.\n\n"
        "Что переделано или убрано по сравнению с Android-версией:\n"
        "— PyPIP удалён: на ПК pip ставит пакеты сам.\n"
        "— Установка APK и умное обновление убраны. Приложение проверяет "
        "GitHub Releases (теги desktop-v...) кнопкой «Проверить обновления» "
        "в настройках и скачивает новую версию.\n"
        "— В Windows терминал работает через встроенный PowerShell.\n"
        "— Включены те же шрифты, что в Android-версии.\n"
        "— Корзина убрана: файл удаляется навсегда после подтверждения.\n"
        "— Работа в фоне с уведомлением и «не выключать экран» не нужны: "
        "скрипт работает, пока открыто окно PyIDE.\n"
        "— Анимации простые: появление диалогов, отклик кнопок и индикатор "
        "запуска. Их можно выключить в «Настройки → Вид».\n"
        "— Архив версии Python распаковывается в папку настроек, и его "
        "собственный Python запускает скрипты, консоль, pip и терминал.\n"
        "— Невидимые символы подсвечиваются цветом, а не заменяются точками.\n"
        "— Вместо управления жестами телефона — меню, вкладки и горячие "
        "клавиши."),
    "aboutTitle": "О PyIDE",
    "aboutVersion": "Версия",
    "aboutPython": "Python",
    "aboutTk": "Tk",
    "aboutPlatform": "Платформа",
    "aboutStudio": "Kostyl Studios \u00a9 2026",
    "aboutText": "PyIDE Desktop — редактор и среда запуска Python для Windows и Linux.",
}

_TABLES = {"en": EN, "ru": RU}
_translator = None


def detect_language():
    lang = (os.environ.get("LANG") or os.environ.get("LC_ALL") or "")
    if not lang:
        try:
            lang = locale.getlocale()[0] or ""
        except (ValueError, TypeError):
            lang = ""
    return "ru" if lang.lower().startswith("ru") else "en"


def resolve_language(setting):
    if setting in ("en", "ru"):
        return setting
    return detect_language()


class Translator:
    def __init__(self, lang):
        self.lang = lang if lang in _TABLES else "en"
        self.strings = _TABLES[self.lang]

    def t(self, key, **kw):
        text = self.strings.get(key)
        if text is None:
            text = EN.get(key, key)
        for name, value in kw.items():
            text = text.replace("{" + name + "}", str(value))
        return text


def set_language(lang):
    global _translator
    _translator = Translator(lang)
    return _translator


def translator():
    global _translator
    if _translator is None:
        _translator = Translator(detect_language())
    return _translator


def t(key, **kw):
    return translator().t(key, **kw)

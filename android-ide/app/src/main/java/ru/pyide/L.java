package ru.pyide;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Simple in-app localization (English / Russian). */
public class L {
    public static final String PREFS = "pyide_prefs";
    public static final String KEY_LANG = "lang";
    public static final String KEY_THEME = "theme";
    public static final String KEY_FONT = "font";
    public static final String KEY_CUSTOM_FONT = "custom_font";
    public static final String KEY_AUTOCOMPLETE = "autocomplete";
    public static final String KEY_AUTOSAVE = "autosave";
    public static final String KEY_AUTO_PAIRS = "auto_pairs";
    public static final String KEY_TOASTS = "toasts";
    public static final String KEY_FONT_SIZE = "font_size";
    public static final String KEY_LINE_NUMBERS = "line_numbers";
    public static final String KEY_LINE_NUM_POS = "line_num_pos";
    public static final String KEY_PYARCHIVE_NAME = "py_archive_name";
    public static final String KEY_PYARCHIVE_VERSION = "py_archive_version";
    public static final String KEY_MENU_DISABLED = "menu_disabled";
    public static final String KEY_LINT_AUTO = "lint_auto";
    public static final String KEY_BACKGROUND_RUN = "background_run";
    public static final String KEY_UPDATE_LAST_CHECK = "update_last_check";
    public static final String KEY_ENCODING = "encoding";
    public static final String KEY_SHOW_INVISIBLE = "show_invisible";
    public static final String KEY_KEEP_SCREEN_ON = "keep_screen_on";
    public static final String KEY_ANIMATIONS = "animations";

    private static final Map<String, String> EN = new HashMap<>();
    private static final Map<String, String> RU = new HashMap<>();

    static {
        EN.put("new", "New");
        EN.put("open", "Open");
        EN.put("save", "Save");
        EN.put("run", "Run");
        EN.put("stop", "Stop");
        EN.put("settings", "Settings");
        EN.put("modeCode", "Code");
        EN.put("modeTerminal", "Terminal");
        EN.put("modePython", "Python");
        EN.put("output", "Output");
        EN.put("inputHint", "Input for input()");
        EN.put("terminalHint", "Command (help, pip, python, ls, cd...)");
        EN.put("replHint", "Python code");
        EN.put("send", "Send");
        EN.put("untitled", "untitled.py");
        EN.put("runningSuffix", "   (running)");
        EN.put("openTitle", "Open script");
        EN.put("openFromDevice", "Open from device (.py, .pyc)...");
        EN.put("noFiles", "No .py files yet");
        EN.put("cancel", "Cancel");
        EN.put("saveAsTitle", "Save as");
        EN.put("saveToDevice", "Save to device...");
        EN.put("saved", "Saved ");
        EN.put("stopFirst", "Stop the script first");
        EN.put("alreadyRunning", "A script is already running");
        EN.put("finished", "[Finished, exit code ");
        EN.put("settingsTitle", "Settings");
        EN.put("theme", "Theme");
        EN.put("language", "Language");
        EN.put("themeDark", "Dark");
        EN.put("themeLight", "Light");
        EN.put("themeMonokai", "Monokai");
        EN.put("themeDracula", "Dracula");
        EN.put("themeAmoled", "AMOLED");
        EN.put("themeMonoIndustrial", "Mono Industrial");
        EN.put("themeMerbivore", "Merbivore");
        EN.put("themeMerbivoreSoft", "Merbivore Soft");
        EN.put("themeIdleFingers", "Idle Fingers");
        EN.put("themeGruvboxHard", "Gruvbox Dark Hard");
        EN.put("themeGithubDark", "GitHub Dark");
        EN.put("langEn", "English");
        EN.put("langRu", "Русский");
        EN.put("ok", "OK");
        EN.put("codeHint", "Write Python code here");
        EN.put("pycNotice", "# Binary .pyc file: ");
        EN.put("pycRunHint", "\n# Press Run to execute it.\n");
        EN.put("cannotSave", "Cannot save: ");
        EN.put("cannotOpen", "Cannot open: ");
        EN.put("saveToDeviceTitle", "File name");
        EN.put("terminalWelcome", "PyIDE terminal. Type 'help' for commands.\n");
        EN.put("replWelcome", "Python interpreter. Type 'exit()' to leave.\n");
        EN.put("settingsSaved", "Settings saved");
        EN.put("storageDenied", "Storage permission denied");
        EN.put("interpreter", "Interpreter");
        EN.put("pip", "Pip");
        EN.put("sectionRun", "Run");
        EN.put("menu", "Menu");
        EN.put("more", "More");
        EN.put("saveAs", "Save as...");
        EN.put("lineLabel", "Line: ");
        EN.put("offsetLabel", "Line offset: ");
        EN.put("info", "About");
        EN.put("infoTitle", "About PyIDE");
        EN.put("infoVersion", "Version");
        EN.put("infoPython", "Python");
        EN.put("infoPythonCore", "Python core");
        EN.put("infoPip", "pip");
        EN.put("infoPypip", "PyPIP helper");
        EN.put("pypipMissing", "Not installed");
        EN.put("infoChaquopy", "Chaquopy");
        EN.put("infoAndroid", "Android");
        EN.put("infoStudio", "Kostyl Studios © 2026");
        EN.put("font", "Font");
        EN.put("fontSystem", "System monospace");
        EN.put("fontJetBrains", "JetBrains Mono");
        EN.put("fontSourceCode", "Source Code Pro");
        EN.put("fontCousine", "Cousine");
        EN.put("fontJetBrainsNerd", "JetBrains Mono Nerd");
        EN.put("fontHaskligNerd", "Hasklig Nerd");
        EN.put("editor", "Editor");
        EN.put("autocomplete", "Autocomplete");
        EN.put("stopping", "Stopping...");
        EN.put("fontCustom", "Custom TTF / OTF...");
        EN.put("fontCustomCurrent", "Custom font: ");
        EN.put("pickFont", "Choose font file");
        EN.put("fontBad", "Cannot load font");
        EN.put("fontApplied", "Font saved");
        EN.put("close", "Close");
        EN.put("pickFontTitle", "Choose TTF or OTF file");
        EN.put("tabGeneral", "General");
        EN.put("tabAppearance", "Appearance");
        EN.put("tabEditor", "Editor");
        EN.put("tabRun", "Run");
        EN.put("tabNetwork", "Network");
        EN.put("searchSettings", "Search settings...");
        EN.put("noResults", "Nothing found");
        EN.put("autoPairs", "Auto-close brackets and quotes");
        EN.put("autosave", "Autosave before run");
        EN.put("copyOutput", "Copy output");
        EN.put("clearOutput", "Clear output");
        EN.put("outputCopied", "Output copied");
        EN.put("compilePyc", "Compile to .pyc");
        EN.put("compiledPyc", "Compiled: ");
        EN.put("compileFailed", "Compile failed: ");
        EN.put("licenses", "Open-source licenses");
        EN.put("licensesTitle", "Open-source licenses");
        EN.put("infoLicenses", "Open-source licenses");
        EN.put("licensesHint", "Tap a component to read its license");
        EN.put("showToasts", "Show toast messages");
        EN.put("fontSize", "Font size");
        EN.put("backToOutput", "Return to output");
        EN.put("newFile", "New file");
        EN.put("lineNumbers", "Show line numbers");
        EN.put("lineNumbersPos", "Line number position");
        EN.put("linePosLeft", "Left");
        EN.put("linePosRight", "Right");
        EN.put("cantRunText", "Text files cannot be run");
        EN.put("deleteFile", "Delete file");
        EN.put("deleteFileTitle", "Delete file?");
        EN.put("deleted", "Deleted ");
        EN.put("deleteFailed", "Cannot delete: ");
        EN.put("findReplace", "Find and replace");
        EN.put("find", "Find");
        EN.put("replaceWith", "Replace with");
        EN.put("replace", "Replace");
        EN.put("replaceAll", "Replace all");
        EN.put("caseSensitive", "Match case");
        EN.put("notFound", "Not found");
        EN.put("replacedN", "Replaced: ");
        EN.put("help", "Help");
        EN.put("helpTitle", "PyIDE help");
        EN.put("formatCode", "Format code");
        EN.put("formatted", "Code formatted");
        EN.put("formatFailed", "Format failed: ");
        EN.put("lint", "Check code (lint)");
        EN.put("lintTitle", "Lint results");
        EN.put("lintOk", "No issues found");
        EN.put("lintFailed", "Lint failed: ");
        EN.put("pyArchive", "Python version archive");
        EN.put("pickPyArchive", "Choose .tar.gz archive...");
        EN.put("pyArchiveCurrent", "Selected: ");
        EN.put("pyArchiveNone", "Not selected (bundled Python 3.15)");
        EN.put("pyArchiveRemoved", "Archive removed");
        EN.put("remove", "Remove");
        EN.put("pyArchiveBad", "Cannot unpack archive");
        EN.put("pyArchiveUnpacking", "Unpacking archive...");
        EN.put("pyArchiveApplied", "Archive unpacked");
        EN.put("fontCascadia", "Cascadia Code");
        EN.put("fontFira", "Fira Code");
        EN.put("fontIbmPlex", "IBM Plex Mono");
        EN.put("fontUbuntuMono", "Ubuntu Mono");
        EN.put("fontMonocraft", "Monocraft");
        EN.put("fontRobotoMono", "Roboto Mono");
        EN.put("gotoLine", "Go to line");
        EN.put("gotoLineTitle", "Go to line");
        EN.put("gotoLineLabel", "Line");
        EN.put("gotoLineColumn", "Character (optional)");
        EN.put("encoding", "File encoding");
        EN.put("encodingHint", "Encoding used to open files. Files are saved as UTF-8.");
        EN.put("showInvisible", "Show invisible characters");
        EN.put("showInvisibleHint", "Spaces, tabs and line ends");
        EN.put("keepScreenOn", "Keep screen on while running");
        EN.put("pypipInstall", "Install PyPIP");
        EN.put("pypipInstallTitle", "Install PyPIP");
        EN.put("pypipInstallQuestion", "Choose the PyPIP version to download:");
        EN.put("pypipVersionModern", "PyPIP 3.0 (modern)");
        EN.put("pypipVersionOld", "PyPIP 2.0 (old, much worse)");
        EN.put("pypipVersionOldHint", "2.0 has no wheel cache limit, no index cache, no version search and no rollback.");
        EN.put("pypipDownloading", "Downloading PyPIP %1$s...");
        EN.put("installPermTitle", "Allow installing updates");
        EN.put("installPermText", "Android needs your permission to install APK files from PyIDE. Open the settings and turn on Allow from this source.");
        EN.put("installPermOpen", "Open settings");
        EN.put("installPermNeeded", "Allow PyIDE to install apps first");
        EN.put("updateInstalling", "Downloaded. Opening the installer...");
        EN.put("updateDownloadFailed", "Download failed: ");
        EN.put("movedToTrash", "Moved to trash: ");
        EN.put("trash", "Trash");
        EN.put("trashTitle", "Trash");
        EN.put("trashEmpty", "Trash is empty");
        EN.put("restore", "Restore");
        EN.put("restored", "Restored: ");
        EN.put("restoreFailed", "Cannot restore: ");
        EN.put("emptyTrash", "Empty trash");
        EN.put("emptyTrashTitle", "Empty trash?");
        EN.put("emptyTrashText", "Permanently delete all files in the trash?");
        EN.put("trashEmptied", "Trash emptied");
        EN.put("deletePermanentlyTitle", "Delete permanently?");
        EN.put("deletePermanently", "Delete");
        EN.put("lintAuto", "Check code automatically (linter)");
        EN.put("lintStatusOk", "Lint: no issues");
        EN.put("lintShort", "Lint:");
        EN.put("lintTap", "tap to view");
        EN.put("backgroundRun", "Work in background");
        EN.put("bgChannelName", "Background run");
        EN.put("bgNotificationTitle", "PyIDE");
        EN.put("bgNotificationText", "Code is running in the background...");
        EN.put("menuItems", "Three-dot menu items");
        EN.put("menuMinOne", "At least one menu item must stay on");
        EN.put("notifDenied", "Notifications are off: the background notification will not show");
        EN.put("checkPipUpdates", "Check for pip updates");
        EN.put("pipChecking", "Checking pip updates...");
        EN.put("pipUpToDate", "pip is up to date");
        EN.put("pipUpdateTitle", "pip update");
        EN.put("pipUpdateQuestion", "pip %1$s → %2$s. Install?");
        EN.put("pipUpdateInstall", "Install");
        EN.put("pipUpdateDone", "pip updated");
        EN.put("pipUpdateFailed", "pip update failed: ");
        EN.put("pipCheckFailed", "Cannot check pip updates: ");
        EN.put("helpSecBasics", "Basics");
        EN.put("helpSecFiles", "Files");
        EN.put("helpSecEditor", "Editor");
        EN.put("helpSecMenu", "Menu");
        EN.put("helpSecModes", "Modes");
        EN.put("helpSecPip", "PIP");
        EN.put("helpSecSettings", "Settings");
        EN.put("helpSecBackground", "Background");
        EN.put("helpSecUpdates", "Updates");
        EN.put("helpSecDesktop", "PC version");
        EN.put("cursorPos", "Line: %1$d  Column: %2$d");
        EN.put("tabPermissions", "Permissions");
        EN.put("permOptional", "Optional permissions");
        EN.put("permHint", "PyIDE asks for these permissions only here, when a project needs them. For example, a project can take a photo, use Bluetooth or read files in shared storage.");
        EN.put("permAllFiles", "All files access");
        EN.put("permCamera", "Camera");
        EN.put("permBluetooth", "Bluetooth");
        EN.put("permPhotos", "Photos and video");
        EN.put("permAudio", "Music and audio");
        EN.put("permGrant", "Allow");
        EN.put("permGranted", "Granted");
        EN.put("permNotGranted", "Not granted");
        EN.put("permDenied", "Permission not granted");
        EN.put("permOpenFailed", "Cannot open the settings page");
        EN.put("helpDesktop",
                "PyIDE Desktop\n\n"
                + "PyIDE is also available for Windows and Linux computers: PyIDE "
                + "Desktop. It has the same editor, themes, fonts, linter and "
                + "tabs; on Windows the terminal runs the built-in PowerShell, "
                + "and scripts use the system Python and pip. It has an update "
                + "button (Settings and About), like the Android app.\n\n"
                + "Download PyIDE Desktop from GitHub Releases: "
                + "https://github.com/bogdangotj/PyIDE/releases (releases with the "
                + "desktop-v tag; files PyIDE-Desktop-Windows.exe and "
                + "PyIDE-Desktop-Linux).\n\n"
                + "Permissions: the Permissions tab in Settings has optional "
                + "permissions for projects: all files access, camera, Bluetooth, "
                + "photos and video, music and audio. PyIDE asks for them only "
                + "when you tap Allow.\n");
        EN.put("undo", "Undo");
        EN.put("redo", "Redo");
        EN.put("checkUpdates", "Check for updates");
        EN.put("updateChecking", "Checking for updates...");
        EN.put("updateAvailableTitle", "Update available");
        EN.put("updateVersionLine", "Your version: %1$s\nOn GitHub: %2$s");
        EN.put("updateChangelog", "What's new:");
        EN.put("updateInstall", "Install");
        EN.put("updateLater", "Later");
        EN.put("updateUpToDate", "You have the latest version (%1$s)");
        EN.put("updateLocalNewer", "Your version %1$s is newer than on GitHub (%2$s)");
        EN.put("updateCheckFailed", "Cannot check for updates: ");
        EN.put("updateDownloadStarted", "Downloading update... Open the notification to install it");
        EN.put("updateOpenedPage", "Opening download page...");
        EN.put("updateNoApk", "No APK in the release, opening the release page");
        EN.put("updateBodyEmpty", "No changelog for this release.");
        EN.put("pypipSection", "PyPIP helper");
        EN.put("checkPypipUpdates", "Check PyPIP updates");
        EN.put("pypipChecking", "Checking PyPIP updates...");
        EN.put("pypipNotInstalled", "PyPIP helper is not installed");
        EN.put("pypipUpToDate", "PyPIP is up to date (%1$s)");
        EN.put("pypipLocalNewer", "Installed PyPIP %1$s is newer than on GitHub (%2$s)");
        EN.put("pypipUpdateTitle", "PyPIP update");
        EN.put("pypipInstalled", "Installed: %1$s");
        EN.put("pypipUpdateNeeded", "PyIDE 2.0.0 works best with PyPIP 3.0.");
        EN.put("animations", "Animations");
        EN.put("animationsHint", "Smooth transitions and button feedback");
        EN.put("updateSection", "PyIDE updates");
        EN.put("updateSmart", "Smart update");
        EN.put("updateFull", "Full update");
        EN.put("updateSmartPreparing", "Preparing smart update...");
        EN.put("updateSmartProgress", "Smart update: %1$s → %2$s (%3$d/%4$d)...");
        EN.put("updateSmartFailed", "Smart update failed. Use Full update.");
        EN.put("updateSmartDone", "Patch applied. Opening the installer...");
        EN.put("updateSmartHint", "Smart update downloads only the changes between versions. Full update downloads the whole APK.");
        EN.put("helpSearchHint", "Search help");
        EN.put("helpUpdates",
                "Updates\n\n"
                + "PyIDE checks GitHub for a new release when it starts, no more than "
                + "once a day. If the GitHub version is newer, the app shows both "
                + "versions and the changelog for the new release, and asks whether "
                + "to install it. Tap Install to download the APK; open the finished "
                + "download from the notification to install it.\n\n"
                + "When several new versions exist (for example 1.9.0 → 2.2.1), the "
                + "update window has two buttons.\n\n"
                + "Smart update downloads the patch for each next version and applies "
                + "them in order: 1.9.0 → 2.0.0 → 2.1.0 → 2.2.1. A patch is much "
                + "smaller than the APK. The result is checked against the hash of "
                + "the new release. If a patch is missing or the installed APK does "
                + "not match, use Full update.\n\n"
                + "Full update downloads the whole APK.\n\n"
                + "In Settings > Network tap Check for updates to check by hand. The "
                + "app tells you when you have the latest version, or when your "
                + "version is newer than the release on GitHub.\n\n"
                + "When the GitHub version is not newer, no update is offered.\n");
        EN.put("helpBasics",
                "Run a script\n\n"
                + "Write code in the editor and tap the round button with the triangle. "
                + "Tap the square button to stop. The output window opens during a run. "
                + "Use the top-right menu to return to the editor or to the output.\n\n"
                + "Tabs above the editor keep several files open. Tap a tab to switch "
                + "to it, or tap the × on the tab to close it.\n\n"
                + "Example: print(\"Hello\")\n");
        EN.put("helpFiles",
                "Files\n\n"
                + "Tap the folder icon to open saved scripts (.py, .pyc) and text files "
                + "(.txt). The menu has New file, Save and Save as.\n\n"
                + ".txt files open as plain text: no syntax highlight and no run.\n\n"
                + "In the Open script window tap ✕ next to a file to move it to the "
                + "trash. An open file closes its tab. Open Trash in the same window "
                + "to restore a file or to empty the trash.\n");
        EN.put("helpEditor",
                "Editor\n\n"
                + "Tab inserts 4 spaces, the crossed-out Tab removes them. Brackets and "
                + "quotes close automatically. The quick bar inserts common symbols.\n\n"
                + "Undo and Redo are on the quick bar, in the menu (↶ and ↷), and as "
                + "Ctrl+Z, Ctrl+Shift+Z and Ctrl+Y on a hardware keyboard. Undo is smart: "
                + "fast typing of one word is one step, and auto-closed brackets or "
                + "quotes are removed together with the text that opened them.\n\n"
                + "Find and replace is in the menu. Format code fixes indents and spaces. "
                + "The linter (pyflakes) checks the code while you type and shows a status "
                + "line under the editor. A short first error is shown right in this line; "
                + "tap it to see all issues. Turn it off in Settings > Editor.\n\n"
                + "Go to line in the menu jumps to a line and, if you want, to a "
                + "character in that line.\n\n"
                + "Line numbers are in Settings > Editor: turn them on or off and pick "
                + "Left or Right. Settings > Editor also has Show invisible characters "
                + "(spaces, tabs and line ends) and File encoding (UTF-8, GBK, GB2312) "
                + "for opening files.\n");
        EN.put("helpMenu",
                "Top-right menu (three dots)\n\n"
                + "New file, Save, Save as, Undo, Redo, Find and replace, Format code, "
                + "Compile to .pyc, Help, Settings, About. In the output view it has "
                + "Copy output, Clear output and Return to output.\n\n"
                + "In Settings > General you can turn each menu item on or off. "
                + "At least one item must stay on.\n\n"
                + "The top bar is always blue. Help opens a full-screen window "
                + "with sections and a keyword search.\n");
        EN.put("helpModes",
                "Modes\n\n"
                + "The left menu opens the interpreter (Python console), the terminal, "
                + "Pip and PyPIP.\n\n"
                + "Terminal commands: help, ls, cd, cat, mkdir, rm, touch, echo, python, "
                + "pip, pypip.\n\n"
                + "The Python console runs code line by line.\n");
        EN.put("helpPip",
                "PIP\n\n"
                + "Use the Pip item in the left menu or type pip install <package> in the "
                + "terminal. pip installs pure-Python packages from PyPI.\n\n"
                + "PyPIP is an optional helper app that finds prebuilt Android wheels "
                + "and builds simple C extensions. PyPIP 3.0 adds a wheel cache "
                + "limit, an index cache, version search, local rollback and faster "
                + "installs.\n\n"
                + "Terminal PyPIP commands: pypip status (state, cache, capabilities), "
                + "pypip search <pkg> or pypip versions <pkg>, pypip resolve <pkg>, "
                + "pypip install <pkg>..., pypip rollback <pkg>, pypip clear.\n\n"
                + "In Settings > Network tap Check for pip updates. The same tab has "
                + "Check PyPIP updates: it compares the installed helper with the "
                + "latest PyPIP release on GitHub and offers to download it. If PyPIP "
                + "is not installed, the button Install PyPIP offers PyPIP 3.0 (modern) "
                + "or PyPIP 2.0 (old, much worse).\n");
        EN.put("helpSettings",
                "Settings\n\n"
                + "Tabs: General, Appearance, Editor, Run, Permissions, Network. The "
                + "search field finds settings by name.\n\n"
                + "General: language, toast messages, three-dot menu items.\n"
                + "Appearance: theme, font and animations. Animations add smooth "
                + "transitions and button feedback; turn them off if you want. "
                + "Themes: Dark, Light, Monokai, Dracula, "
                + "AMOLED, Mono Industrial, Merbivore, Merbivore Soft, Idle Fingers, "
                + "Gruvbox Dark Hard, GitHub Dark.\n"
                + "Editor: font size, line numbers and their side, autocomplete, "
                + "auto-pairs, automatic linter, invisible characters, file encoding "
                + "(UTF-8, GBK, GB2312).\n"
                + "Run: autosave before run, work in background, keep screen on while "
                + "running, Python version archive.\n"
                + "Permissions: optional permissions for projects (all files "
                + "access, camera, Bluetooth, photos and video, music and audio).\n"
                + "Network: Check for updates (PyIDE), pip updates and PyPIP updates.\n\n"
                + "The Python version archive is a .tar.gz file (as on python.org). "
                + "It is unpacked and its Lib folder is used first for imports, so "
                + "the standard library comes from the archive. The interpreter core "
                + "stays embedded.\n");
        EN.put("helpBackground",
                "Work in background\n\n"
                + "Turn on Settings > Run > Work in background. When you minimize the "
                + "app, the running script keeps running and a notification stays in the "
                + "status bar. Use the Stop button to end the script.\n\n"
                + "Without this setting the system can stop the script when you leave "
                + "the app.\n");
        EN.put("helpText",
                "PyIDE quick help\n\n"
                + "RUN: write code and tap the round button with the triangle. "
                + "Tap the square button to stop. The output window opens during a run. "
                + "Use the top-right menu to return to the output.\n\n"
                + "FILES: the folder icon opens saved scripts (.py, .pyc) and text "
                + "files (.txt). Tabs above the editor let you keep several files open; "
                + "tap a tab to switch and tap x to close it. The menu has New file, "
                + "Save, Save as, Delete in the open dialog.\n\n"
                + "TEXT: .txt files open as plain text without syntax highlighting "
                + "and cannot be run.\n\n"
                + "EDITOR: Tab inserts 4 spaces, the crossed-out Tab removes them. "
                + "Brackets and quotes close automatically. The quick bar inserts "
                + "common symbols. Line numbers can be turned on or off and moved "
                + "to the left or right in Settings > Editor.\n\n"
                + "MENU: Find and replace (with Match case), Format code, "
                + "Check code with the pyflakes linter, Compile to .pyc.\n\n"
                + "MODES: the left drawer has Interpreter (Python console), Terminal, "
                + "Pip and PyPIP.\n\n"
                + "SETTINGS: theme, language, font and font size (8-36), line "
                + "numbers, autocomplete, auto-pairs, autosave, toasts, and a "
                + "Python version archive (.zip). The archive is unpacked and added "
                + "to the import path; the embedded Python 3.15 stays the engine. "
                + "Settings has a search field.\n\n"
                + "Eg: print(\"Hello\")\n");

        RU.put("new", "Новый");
        RU.put("open", "Открыть");
        RU.put("save", "Сохранить");
        RU.put("run", "Запуск");
        RU.put("stop", "Стоп");
        RU.put("settings", "Настройки");
        RU.put("modeCode", "Код");
        RU.put("modeTerminal", "Терминал");
        RU.put("modePython", "Python");
        RU.put("output", "Вывод");
        RU.put("inputHint", "Ввод для input()");
        RU.put("terminalHint", "Команда (help, pip, python, ls, cd...)");
        RU.put("replHint", "Код Python");
        RU.put("send", "Отправить");
        RU.put("untitled", "untitled.py");
        RU.put("runningSuffix", "   (выполняется)");
        RU.put("openTitle", "Открыть скрипт");
        RU.put("openFromDevice", "Открыть с устройства (.py, .pyc)...");
        RU.put("noFiles", "Файлов .py пока нет");
        RU.put("cancel", "Отмена");
        RU.put("saveAsTitle", "Сохранить как");
        RU.put("saveToDevice", "Сохранить на устройство...");
        RU.put("saved", "Сохранено ");
        RU.put("stopFirst", "Сначала остановите скрипт");
        RU.put("alreadyRunning", "Скрипт уже выполняется");
        RU.put("finished", "[Готово, код выхода ");
        RU.put("settingsTitle", "Настройки");
        RU.put("theme", "Тема");
        RU.put("language", "Язык");
        RU.put("themeDark", "Тёмная");
        RU.put("themeLight", "Светлая");
        RU.put("themeMonokai", "Monokai");
        RU.put("themeDracula", "Dracula");
        RU.put("themeAmoled", "AMOLED");
        RU.put("themeMonoIndustrial", "Mono Industrial");
        RU.put("themeMerbivore", "Merbivore");
        RU.put("themeMerbivoreSoft", "Merbivore Soft");
        RU.put("themeIdleFingers", "Idle Fingers");
        RU.put("themeGruvboxHard", "Gruvbox Dark Hard");
        RU.put("themeGithubDark", "GitHub Dark");
        RU.put("langEn", "English");
        RU.put("langRu", "Русский");
        RU.put("ok", "ОК");
        RU.put("codeHint", "Пишите код Python здесь");
        RU.put("pycNotice", "# Бинарный файл .pyc: ");
        RU.put("pycRunHint", "\n# Нажмите «Запуск», чтобы выполнить его.\n");
        RU.put("cannotSave", "Не удалось сохранить: ");
        RU.put("cannotOpen", "Не удалось открыть: ");
        RU.put("saveToDeviceTitle", "Имя файла");
        RU.put("terminalWelcome", "Терминал PyIDE. Введите 'help' для списка команд.\n");
        RU.put("replWelcome", "Интерпретатор Python. Введите 'exit()' для выхода.\n");
        RU.put("settingsSaved", "Настройки сохранены");
        RU.put("storageDenied", "Нет разрешения на хранилище");
        RU.put("interpreter", "Интерпретатор");
        RU.put("pip", "Pip");
        RU.put("sectionRun", "Запуск");
        RU.put("menu", "Меню");
        RU.put("more", "Ещё");
        RU.put("saveAs", "Сохранить как...");
        RU.put("lineLabel", "Строка: ");
        RU.put("offsetLabel", "Смещение: ");
        RU.put("info", "О программе");
        RU.put("infoTitle", "О PyIDE");
        RU.put("infoVersion", "Версия");
        RU.put("infoPython", "Python");
        RU.put("infoPythonCore", "Ядро Python");
        RU.put("infoPip", "pip");
        RU.put("infoPypip", "Помощник PyPIP");
        RU.put("pypipMissing", "Не установлен");
        RU.put("infoChaquopy", "Chaquopy");
        RU.put("infoAndroid", "Android");
        RU.put("infoStudio", "Kostyl Studios © 2026");
        RU.put("font", "Шрифт");
        RU.put("fontSystem", "Системный моноширинный");
        RU.put("fontJetBrains", "JetBrains Mono");
        RU.put("fontSourceCode", "Source Code Pro");
        RU.put("fontCousine", "Cousine");
        RU.put("fontJetBrainsNerd", "JetBrains Mono Nerd");
        RU.put("fontHaskligNerd", "Hasklig Nerd");
        RU.put("editor", "Редактор");
        RU.put("autocomplete", "Автодополнение");
        RU.put("stopping", "Остановка...");
        RU.put("fontCustom", "Свой TTF / OTF...");
        RU.put("fontCustomCurrent", "Свой шрифт: ");
        RU.put("pickFont", "Выбрать файл шрифта");
        RU.put("fontBad", "Не удалось загрузить шрифт");
        RU.put("fontApplied", "Шрифт сохранён");
        RU.put("close", "Закрыть");
        RU.put("pickFontTitle", "Выберите файл TTF или OTF");
        RU.put("tabGeneral", "Главное");
        RU.put("tabAppearance", "Вид");
        RU.put("tabEditor", "Редактор");
        RU.put("tabRun", "Запуск");
        RU.put("tabNetwork", "Сеть");
        RU.put("searchSettings", "Поиск по настройкам...");
        RU.put("noResults", "Ничего не найдено");
        RU.put("autoPairs", "Автозакрытие скобок и кавычек");
        RU.put("autosave", "Автосохранение перед запуском");
        RU.put("copyOutput", "Копировать вывод");
        RU.put("clearOutput", "Очистить вывод");
        RU.put("outputCopied", "Вывод скопирован");
        RU.put("compilePyc", "Компилировать в .pyc");
        RU.put("compiledPyc", "Скомпилировано: ");
        RU.put("compileFailed", "Ошибка компиляции: ");
        RU.put("licenses", "Лицензии с открытым исходным кодом");
        RU.put("licensesTitle", "Лицензии с открытым исходным кодом");
        RU.put("infoLicenses", "Лицензии с открытым исходным кодом");
        RU.put("licensesHint", "Нажмите на компонент, чтобы прочитать лицензию");
        RU.put("showToasts", "Показывать всплывающие сообщения");
        RU.put("fontSize", "Размер шрифта");
        RU.put("backToOutput", "Вернуться к выводу");
        RU.put("newFile", "Новый файл");
        RU.put("lineNumbers", "Показывать номера строк");
        RU.put("lineNumbersPos", "Расположение номеров строк");
        RU.put("linePosLeft", "Слева");
        RU.put("linePosRight", "Справа");
        RU.put("cantRunText", "Текстовый файл нельзя запустить");
        RU.put("deleteFile", "Удалить файл");
        RU.put("deleteFileTitle", "Удалить файл?");
        RU.put("deleted", "Удалено ");
        RU.put("deleteFailed", "Не удалось удалить: ");
        RU.put("findReplace", "Найти и заменить");
        RU.put("find", "Найти");
        RU.put("replaceWith", "Заменить на");
        RU.put("replace", "Заменить");
        RU.put("replaceAll", "Заменить всё");
        RU.put("caseSensitive", "Учитывать регистр");
        RU.put("notFound", "Не найдено");
        RU.put("replacedN", "Заменено: ");
        RU.put("help", "Справка");
        RU.put("helpTitle", "Справка PyIDE");
        RU.put("formatCode", "Отформатировать");
        RU.put("formatted", "Код отформатирован");
        RU.put("formatFailed", "Ошибка форматирования: ");
        RU.put("lint", "Проверить код (линтер)");
        RU.put("lintTitle", "Результаты проверки");
        RU.put("lintOk", "Ошибок не найдено");
        RU.put("lintFailed", "Ошибка линтера: ");
        RU.put("pyArchive", "Архив версии Python");
        RU.put("pickPyArchive", "Выбрать архив .tar.gz...");
        RU.put("pyArchiveCurrent", "Выбран: ");
        RU.put("pyArchiveNone", "Не выбран (встроенный Python 3.15)");
        RU.put("pyArchiveRemoved", "Архив удалён");
        RU.put("remove", "Удалить");
        RU.put("pyArchiveBad", "Не удалось распаковать архив");
        RU.put("pyArchiveUnpacking", "Распаковка архива...");
        RU.put("pyArchiveApplied", "Архив распакован");
        RU.put("fontCascadia", "Cascadia Code");
        RU.put("fontFira", "Fira Code");
        RU.put("fontIbmPlex", "IBM Plex Mono");
        RU.put("fontUbuntuMono", "Ubuntu Mono");
        RU.put("fontMonocraft", "Monocraft");
        RU.put("fontRobotoMono", "Roboto Mono");
        RU.put("gotoLine", "Перейти к строке");
        RU.put("gotoLineTitle", "Перейти к строке");
        RU.put("gotoLineLabel", "Строка");
        RU.put("gotoLineColumn", "Символ (необязательно)");
        RU.put("encoding", "Кодировка файлов");
        RU.put("encodingHint", "Кодировка для открытия файлов. Сохраняются файлы в UTF-8.");
        RU.put("showInvisible", "Показывать невидимые символы");
        RU.put("showInvisibleHint", "Пробелы, табуляции и концы строк");
        RU.put("keepScreenOn", "Не выключать экран во время выполнения");
        RU.put("pypipInstall", "Установить PyPIP");
        RU.put("pypipInstallTitle", "Установка PyPIP");
        RU.put("pypipInstallQuestion", "Выберите версию PyPIP для загрузки:");
        RU.put("pypipVersionModern", "PyPIP 3.0 (современная)");
        RU.put("pypipVersionOld", "PyPIP 2.0 (старая, намного хуже)");
        RU.put("pypipVersionOldHint", "В 2.0 нет лимита кэша колёс, кэша индексов, поиска версий и отката.");
        RU.put("pypipDownloading", "Загрузка PyPIP %1$s...");
        RU.put("installPermTitle", "Разрешите установку обновлений");
        RU.put("installPermText", "Android нужно ваше разрешение на установку APK из PyIDE. Откройте настройки и включите «Разрешить установку из этого источника».");
        RU.put("installPermOpen", "Открыть настройки");
        RU.put("installPermNeeded", "Сначала разрешите PyIDE устанавливать приложения");
        RU.put("updateInstalling", "Загружено. Открываю установщик...");
        RU.put("updateDownloadFailed", "Ошибка загрузки: ");
        RU.put("movedToTrash", "Перемещено в корзину: ");
        RU.put("trash", "Корзина");
        RU.put("trashTitle", "Корзина");
        RU.put("trashEmpty", "Корзина пуста");
        RU.put("restore", "Восстановить");
        RU.put("restored", "Восстановлено: ");
        RU.put("restoreFailed", "Не удалось восстановить: ");
        RU.put("emptyTrash", "Очистить корзину");
        RU.put("emptyTrashTitle", "Очистить корзину?");
        RU.put("emptyTrashText", "Навсегда удалить все файлы из корзины?");
        RU.put("trashEmptied", "Корзина очищена");
        RU.put("deletePermanentlyTitle", "Удалить навсегда?");
        RU.put("deletePermanently", "Удалить");
        RU.put("lintAuto", "Проверять код автоматически (линтер)");
        RU.put("lintStatusOk", "Линтер: ошибок нет");
        RU.put("lintShort", "Линтер:");
        RU.put("lintTap", "нажмите");
        RU.put("backgroundRun", "Работать в фоне");
        RU.put("bgChannelName", "Работа в фоне");
        RU.put("bgNotificationTitle", "PyIDE");
        RU.put("bgNotificationText", "Код выполняется в фоне...");
        RU.put("menuItems", "Пункты меню (три точки)");
        RU.put("menuMinOne", "Хотя бы один пункт меню должен остаться включённым");
        RU.put("notifDenied", "Уведомления выключены: уведомление в фоне не появится");
        RU.put("checkPipUpdates", "Проверить обновления pip");
        RU.put("pipChecking", "Проверка обновлений pip...");
        RU.put("pipUpToDate", "pip последней версии");
        RU.put("pipUpdateTitle", "Обновление pip");
        RU.put("pipUpdateQuestion", "pip %1$s → %2$s. Установить?");
        RU.put("pipUpdateInstall", "Установить");
        RU.put("pipUpdateDone", "pip обновлён");
        RU.put("pipUpdateFailed", "Не удалось обновить pip: ");
        RU.put("pipCheckFailed", "Не удалось проверить обновления pip: ");
        RU.put("helpSecBasics", "Основное");
        RU.put("helpSecFiles", "Файлы");
        RU.put("helpSecEditor", "Редактор");
        RU.put("helpSecMenu", "Меню");
        RU.put("helpSecModes", "Режимы");
        RU.put("helpSecPip", "PIP");
        RU.put("helpSecSettings", "Настройки");
        RU.put("helpSecBackground", "Фон");
        RU.put("helpSecUpdates", "Обновления");
        RU.put("helpSecDesktop", "Версия для ПК");
        RU.put("cursorPos", "Строка: %1$d  Символ: %2$d");
        RU.put("tabPermissions", "Разрешения");
        RU.put("permOptional", "Необязательные разрешения");
        RU.put("permHint", "PyIDE запрашивает эти разрешения только здесь, когда они нужны проекту. Например, чтобы проект мог сделать фото, использовать Bluetooth или читать файлы в общем хранилище.");
        RU.put("permAllFiles", "Доступ ко всем файлам");
        RU.put("permCamera", "Камера");
        RU.put("permBluetooth", "Bluetooth");
        RU.put("permPhotos", "Фото и видео");
        RU.put("permAudio", "Музыка и аудио");
        RU.put("permGrant", "Разрешить");
        RU.put("permGranted", "Разрешено");
        RU.put("permNotGranted", "Не разрешено");
        RU.put("permDenied", "Разрешение не выдано");
        RU.put("permOpenFailed", "Не удалось открыть настройки");
        RU.put("helpDesktop",
                "PyIDE Desktop\n\n"
                + "PyIDE есть и для компьютеров на Windows и Linux — PyIDE Desktop. "
                + "Там тот же редактор, темы, шрифты, линтер и вкладки; в Windows "
                + "терминал работает через встроенный PowerShell, а скрипты " + "запускаются системным Python и pip. Есть кнопка обновления "
                + "(в настройках и в окне «О программе»), как в Android-версии.\n\n"
                + "Скачать PyIDE Desktop можно в GitHub Releases: "
                + "https://github.com/bogdangotj/PyIDE/releases (релизы с тегом "
                + "desktop-v; файлы PyIDE-Desktop-Windows.exe и "
                + "PyIDE-Desktop-Linux).\n\n"
                + "Разрешения: вкладка «Разрешения» в настройках содержит "
                + "необязательные разрешения для проектов: доступ ко всем файлам, "
                + "камера, Bluetooth, фото и видео, музыка и аудио. PyIDE "
                + "запрашивает их только при нажатии «Разрешить».\n");
        RU.put("undo", "Отменить");
        RU.put("redo", "Повторить");
        RU.put("checkUpdates", "Проверить обновления");
        RU.put("updateChecking", "Проверка обновлений...");
        RU.put("updateAvailableTitle", "Доступно обновление");
        RU.put("updateVersionLine", "Ваша версия: %1$s\nНа GitHub: %2$s");
        RU.put("updateChangelog", "Что нового:");
        RU.put("updateInstall", "Установить");
        RU.put("updateLater", "Позже");
        RU.put("updateUpToDate", "У вас последняя версия (%1$s)");
        RU.put("updateLocalNewer", "Ваша версия %1$s новее, чем на GitHub (%2$s)");
        RU.put("updateCheckFailed", "Не удалось проверить обновления: ");
        RU.put("updateDownloadStarted", "Идёт загрузка обновления... Откройте уведомление, чтобы установить");
        RU.put("updateOpenedPage", "Открываю страницу загрузки...");
        RU.put("updateNoApk", "В релизе нет APK, открываю страницу релиза");
        RU.put("updateBodyEmpty", "Для этого релиза нет списка изменений.");
        RU.put("pypipSection", "Помощник PyPIP");
        RU.put("checkPypipUpdates", "Проверить обновления PyPIP");
        RU.put("pypipChecking", "Проверка обновлений PyPIP...");
        RU.put("pypipNotInstalled", "Помощник PyPIP не установлен");
        RU.put("pypipUpToDate", "PyPIP последней версии (%1$s)");
        RU.put("pypipLocalNewer", "Установлен PyPIP %1$s — новее, чем на GitHub (%2$s)");
        RU.put("pypipUpdateTitle", "Обновление PyPIP");
        RU.put("pypipInstalled", "Установлен: %1$s");
        RU.put("pypipUpdateNeeded", "PyIDE 2.0.0 лучше всего работает с PyPIP 3.0.");
        RU.put("animations", "Анимации");
        RU.put("animationsHint", "Плавные переходы и отклик кнопок");
        RU.put("updateSection", "Обновления PyIDE");
        RU.put("updateSmart", "Умное обновление");
        RU.put("updateFull", "Полное обновление");
        RU.put("updateSmartPreparing", "Подготовка умного обновления...");
        RU.put("updateSmartProgress", "Умное обновление: %1$s → %2$s (%3$d/%4$d)...");
        RU.put("updateSmartFailed", "Не удалось применить патч. Скачайте полное обновление.");
        RU.put("updateSmartDone", "Патч применён. Открываю установщик...");
        RU.put("updateSmartHint", "Умное обновление скачивает только изменения между версиями. Полное обновление скачивает весь APK.");
        RU.put("helpSearchHint", "Поиск по справке");
        RU.put("helpUpdates",
                "Обновления\n\n"
                + "При запуске PyIDE проверяет на GitHub новый релиз, не чаще одного "
                + "раза в сутки. Если версия на GitHub новее, приложение показывает обе "
                + "версии и список изменений нового релиза и спрашивает, устанавливать "
                + "ли его. Нажмите Установить — APK скачается, а открыть его для "
                + "установки можно из уведомления.\n\n"
                + "Если новых версий несколько (например 1.9.0 → 2.2.1), в окне "
                + "обновления две кнопки.\n\n"
                + "Умное обновление скачает патч для каждой следующей версии и применит "
                + "их по порядку: 1.9.0 → 2.0.0 → 2.1.0 → 2.2.1. Патч намного меньше "
                + "APK. Результат сверяется с хешем нового релиза. Если патча нет или "
                + "установленный APK не совпадает, используйте Полное обновление.\n\n"
                + "Полное обновление скачивает весь APK.\n\n"
                + "В Настройки > Сеть нажмите Проверить обновления, чтобы проверить "
                + "вручную. Приложение скажет, если у вас последняя версия или если "
                + "ваша версия новее релиза на GitHub.\n\n"
                + "Если версия на GitHub не новее, обновление не предлагается.\n");
        RU.put("helpBasics",
                "Запуск\n\n"
                + "Напишите код в редакторе и нажмите круглую кнопку с треугольником. "
                + "Кнопка с квадратом останавливает скрипт. Во время запуска открывается "
                + "окно вывода. Вернуться к редактору или выводу можно через меню "
                + "в правом верхнем углу.\n\n"
                + "Вкладки над редактором держат открытыми несколько файлов. Нажмите "
                + "вкладку для переключения, крестик закрывает её.\n\n"
                + "Пример: print(\"Привет\")\n");
        RU.put("helpFiles",
                "Файлы\n\n"
                + "Значок папки открывает сохранённые скрипты (.py, .pyc) и текстовые "
                + "файлы (.txt). В меню есть Новый файл, Сохранить и Сохранить как.\n\n"
                + "Файлы .txt открываются как обычный текст: без подсветки и без запуска.\n\n"
                + "В окне открытия нажмите ✕ рядом с файлом, чтобы переместить его "
                + "в корзину. Открытый файл закрывает свою вкладку. Откройте Корзину "
                + "в том же окне, чтобы восстановить файл или очистить корзину.\n");
        RU.put("helpEditor",
                "Редактор\n\n"
                + "Tab ставит 4 пробела, зачёркнутый Tab убирает их. Скобки и кавычки "
                + "закрываются автоматически. Нижняя панель вставляет частые символы.\n\n"
                + "Отменить и Повторить есть на нижней панели, в меню (↶ и ↷), а также "
                + "на аппаратной клавиатуре: Ctrl+Z, Ctrl+Shift+Z и Ctrl+Y. Отмена "
                + "умная: быстрый набор слова отменяется одним шагом, а автоматически "
                + "закрытая скобка или кавычка убирается вместе с открывшим её текстом.\n\n"
                + "Найти и заменить есть в меню. Отформатировать исправляет отступы "
                + "и пробелы. Линтер (pyflakes) проверяет код во время набора и показывает "
                + "строку статуса под редактором. Короткая первая ошибка показывается "
                + "прямо в этой строке; нажмите на неё, чтобы увидеть все замечания. "
                + "Выключается в Настройки > Редактор.\n\n"
                + "Перейти к строке в меню переносит курсор на нужную строку и, "
                + "если нужно, на символ в ней.\n\n"
                + "Номера строк включаются в Настройки > Редактор, там же выбор "
                + "слева или справа. Там же есть Показывать невидимые символы "
                + "(пробелы, табуляции и концы строк) и Кодировка файлов "
                + "(UTF-8, GBK, GB2312) для открытия файлов.\n");
        RU.put("helpMenu",
                "Меню справа вверху (три точки)\n\n"
                + "Новый файл, Сохранить, Сохранить как, Отменить, Повторить, "
                + "Найти и заменить, Отформатировать, Компилировать в .pyc, Справка, "
                + "Настройки, О программе. В окне вывода есть Копировать вывод, "
                + "Очистить вывод и Вернуться к выводу.\n\n"
                + "В Настройки > Главное можно включать и выключать каждый пункт меню. "
                + "Хотя бы один пункт должен остаться включённым.\n\n"
                + "Верхняя панель всегда синяя. Справка открывается на весь экран, "
                + "разделена на разделы и ищет по ключевым словам.\n");
        RU.put("helpModes",
                "Режимы\n\n"
                + "В левом меню есть интерпретатор (консоль Python), терминал, "
                + "Pip и PyPIP.\n\n"
                + "Команды терминала: help, ls, cd, cat, mkdir, rm, touch, echo, python, "
                + "pip, pypip.\n\n"
                + "Консоль Python выполняет код построчно.\n");
        RU.put("helpPip",
                "PIP\n\n"
                + "Откройте Pip в левом меню или введите pip install <пакет> "
                + "в терминале. pip ставит чистые Python-пакеты с PyPI.\n\n"
                + "PyPIP — необязательное приложение-помощник: находит готовые "
                + "Android-колёса и собирает простые C-расширения. PyPIP 3.0 "
                + "добавляет лимит кэша колёс, кэш индексов, поиск версий, откат "
                + "на прошлую версию и более быструю установку.\n\n"
                + "Команды терминала: pypip status (состояние, кэш, возможности), "
                + "pypip search <пакет> или pypip versions <пакет>, pypip resolve "
                + "<пакет>, pypip install <пакет>..., pypip rollback <пакет>, "
                + "pypip clear.\n\n"
                + "В Настройки > Сеть нажмите Проверить обновления pip. Там же "
                + "есть Проверить обновления PyPIP: приложение сравнит установленный "
                + "помощник с последним релизом PyPIP на GitHub и предложит скачать "
                + "новый. Если PyPIP не установлен, кнопка Установить PyPIP предложит "
                + "PyPIP 3.0 (современную) или PyPIP 2.0 (старую, намного хуже).\n");
        RU.put("helpSettings",
                "Настройки\n\n"
                + "Вкладки: Главное, Вид, Редактор, Запуск, Разрешения, Сеть. Поиск "
                + "находит настройки по названию.\n\n"
                + "Главное: язык, всплывающие сообщения, пункты меню трёх точек.\n"
                + "Вид: тема, шрифт и анимации. Анимации добавляют плавные переходы "
                + "и отклик кнопок; их можно выключить. Темы: Тёмная, Светлая, Monokai, Dracula, AMOLED, "
                + "Mono Industrial, Merbivore, Merbivore Soft, Idle Fingers, "
                + "Gruvbox Dark Hard, GitHub Dark.\n"
                + "Редактор: размер шрифта, номера строк и их сторона, автодополнение, "
                + "автозакрытие скобок, автоматический линтер, невидимые символы, "
                + "кодировка файлов (UTF-8, GBK, GB2312).\n"
                + "Запуск: автосохранение перед запуском, работа в фоне, «не выключать "
                + "экран во время выполнения», архив версии Python.\n"
                + "Разрешения: необязательные разрешения для проектов (доступ ко "
                + "всем файлам, камера, Bluetooth, фото и видео, музыка и аудио).\n"
                + "Сеть: Проверить обновления PyIDE, обновления pip и PyPIP.\n\n"
                + "Архив версии Python — файл .tar.gz (как на сайте python.org). "
                + "Он распаковывается, его папка Lib ставится первой в путь импорта, "
                + "поэтому стандартная библиотека берётся из архива. Ядро "
                + "интерпретатора остаётся встроенным.\n");
        RU.put("helpBackground",
                "Работа в фоне\n\n"
                + "Включите Настройки > Запуск > Работать в фоне. Когда вы сворачиваете "
                + "приложение, скрипт продолжает работать, а в строке состояния висит "
                + "уведомление. Кнопка Стоп останавливает скрипт.\n\n"
                + "Без этой настройки система может остановить скрипт, когда вы "
                + "выходите из приложения.\n");
        RU.put("helpText",
                "Краткая справка по PyIDE\n\n"
                + "ЗАПУСК: напишите код и нажмите круглую кнопку с треугольником. "
                + "Кнопка с квадратом останавливает скрипт. Во время запуска "
                + "открывается окно вывода. Вернуться к нему можно через меню "
                + "в правом верхнем углу.\n\n"
                + "ФАЙЛЫ: значок папки открывает сохранённые скрипты (.py, .pyc) "
                + "и текстовые файлы (.txt). Вкладки над редактором позволяют "
                + "держать открытыми несколько файлов: нажмите вкладку для "
                + "переключения, крестик закрывает её. В меню есть Новый файл, "
                + "Сохранить, Сохранить как, а в окне открытия — удаление файла.\n\n"
                + "ТЕКСТ: файлы .txt открываются как обычный текст без подсветки "
                + "и не запускаются.\n\n"
                + "РЕДАКТОР: Tab ставит 4 пробела, зачёркнутый Tab убирает их. "
                + "Скобки и кавычки закрываются автоматически. Нижняя панель "
                + "вставляет частые символы. Номера строк включаются в "
                + "Настройки > Редактор и ставятся слева или справа.\n\n"
                + "МЕНЮ: Найти и заменить (с учётом регистра), Отформатировать, "
                + "Проверить код линтером pyflakes, Компилировать в .pyc.\n\n"
                + "РЕЖИМЫ: в левом меню есть Интерпретатор (консоль Python), "
                + "Терминал, Pip и PyPIP.\n\n"
                + "НАСТРОЙКИ: тема, язык, шрифт и размер (8–36), номера строк, "
                + "автодополнение, автозакрытие скобок, автосохранение, "
                + "всплывающие сообщения и архив версии Python (.zip). Архив "
                + "распаковывается и добавляется в путь импорта; встроенный "
                + "Python 3.15 остаётся движком. В настройках есть поиск.\n\n"
                + "Пример: print(\"Привет\")\n");
    }

    private static String lang = "en";

    public static void init(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        lang = prefs.getString(KEY_LANG, defaultLang());
    }

    public static String defaultLang() {
        return "ru".equalsIgnoreCase(Locale.getDefault().getLanguage()) ? "ru" : "en";
    }

    public static void setLang(String value) {
        lang = value;
    }

    public static String get(String key) {
        Map<String, String> map = "ru".equals(lang) ? RU : EN;
        String value = map.get(key);
        return value != null ? value : key;
    }
}

package ru.pyide;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.Layout;
import android.text.Selection;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.chaquo.python.Python;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MainActivity extends Activity implements PythonBridge.Listener, PythonBridge.PypipHost {

    private static final String KEYWORDS =
            "False|None|True|and|as|assert|async|await|break|class|continue|def|del|"
            + "elif|else|except|finally|for|from|global|if|import|in|is|lambda|nonlocal|"
            + "not|or|pass|raise|return|try|while|with|yield|match|case";

    private static final String BUILTINS =
            "print|len|range|input|str|int|float|bool|list|dict|set|tuple|open|"
            + "enumerate|zip|map|filter|sum|min|max|abs|round|sorted|reversed|"
            + "isinstance|issubclass|type|super|self|object|callable|iter|next|"
            + "hasattr|getattr|setattr|delattr|format|repr|chr|ord|hex|oct|bin|"
            + "divmod|pow|all|any|bytes|bytearray|frozenset|complex|property|id|"
            + "hash|slice|vars|dir|globals|locals|eval|exec|compile|staticmethod|"
            + "classmethod|Exception|BaseException|ValueError|TypeError|KeyError|"
            + "IndexError|AttributeError|RuntimeError|StopIteration|ZeroDivisionError|"
            + "FileNotFoundError|OSError|ImportError|NameError|NotImplementedError";

    private static final Pattern TOKEN = Pattern.compile(
            "#[^\\n]*"
            + "|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'"
            + "|\\b(?:" + KEYWORDS + ")\\b"
            + "|\\b(?:" + BUILTINS + ")\\b"
            + "|\\b\\d+(?:\\.\\d+)?\\b");

    private static final Pattern WORD_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private static final int MAX_HIGHLIGHT_CHARS = 30000;
    private static final int MAX_WORD_SCAN_CHARS = 60000;

    private static final String[] KEYWORD_WORDS = KEYWORDS.split("\\|");
    private static final String[] BUILTIN_WORDS = BUILTINS.split("\\|");
    private static final HashSet<String> KEYWORD_SET =
            new HashSet<>(Arrays.asList(KEYWORD_WORDS));
    private static final HashSet<String> BUILTIN_SET =
            new HashSet<>(Arrays.asList(BUILTIN_WORDS));

    private static final int REQ_OPEN = 1001;
    private static final int REQ_SAVE = 1002;
    private static final int REQ_STORAGE = 1003;
    private static final int REQ_FONT = 1004;
    private static final int REQ_PYVER = 1005;
    private static final int REQ_NOTIF = 1006;
    private static final int REQ_PERM_CAMERA = 1007;
    private static final int REQ_PERM_BLUETOOTH = 1008;
    private static final int REQ_PERM_PHOTOS = 1009;
    private static final int REQ_PERM_AUDIO = 1010;
    private static final int REQ_PERM_STORAGE = 1011;

    private static final String[] MENU_ITEM_KEYS = {"newFile", "save", "saveAs",
            "undo", "redo", "gotoLine", "findReplace", "formatCode", "compilePyc",
            "copyOutput", "clearOutput", "backToOutput", "help", "settings", "info"};
    private static final int[] MENU_ITEM_ICONS = {R.drawable.ic_new, R.drawable.ic_save,
            R.drawable.ic_save_as, R.drawable.ic_undo, R.drawable.ic_redo,
            R.drawable.ic_goto_line, R.drawable.ic_search, R.drawable.ic_format,
            R.drawable.ic_binary, R.drawable.ic_copy, R.drawable.ic_clear,
            R.drawable.ic_terminal, R.drawable.ic_help, R.drawable.ic_settings,
            R.drawable.ic_info};

    private static final int MODE_CODE = 0;
    private static final int MODE_TERMINAL = 1;
    private static final int MODE_PYTHON = 2;

    private FrameLayout root;
    private View scrim;
    private LinearLayout content;
    private LinearLayout appBar;
    private LinearLayout body;
    private FrameLayout codeWrap;
    private LinearLayout drawer;
    private LinearLayout drawerHeader;
    private LinearLayout inputBar;
    private LinearLayout quickBar;
    private ImageButton menuButton;
    private ImageButton openButton;
    private ImageButton moreButton;
    private TextView fab;
    private TextView title;
    private TextView outputLabel;
    private TextView output;
    private FrameLayout outputWrap;
    private HorizontalScrollView tabScroll;
    private LinearLayout tabStrip;
    private TextView drawerFile;
    private TextView drawerLine;
    private TextView drawerOffset;
    private TextView drawerInterpreter;
    private TextView drawerTerminal;
    private TextView drawerPip;
    private TextView drawerNew;
    private TextView drawerOpen;
    private TextView drawerSave;
    private TextView drawerSettings;
    private TextView drawerHelp;
    private TextView drawerInfo;
    private TextView sectionRun;
    private ScrollView outputScroll;
    private CodeEditText code;
    private EditText inputField;
    private Button sendButton;
    private FastScroller fastScroller;

    private final int[] quickIds = {R.id.quickTab, R.id.quickColon, R.id.quickSemi,
            R.id.quickQuote, R.id.quickHash, R.id.quickOpenParen,
            R.id.quickCloseParen, R.id.quickDQuote};
    private final String[] quickKeys = {"    ", ":", ";", "'", "#", "(", ")", "\""};

    private static final class EditorTab {
        File file;
        Uri uri;
        String name;
        boolean isPyc;
        byte[] pycBytes;
        String text;
        int selection;
    }

    private final List<EditorTab> tabs = new ArrayList<>();
    private EditorTab activeTab;

    private SharedPreferences prefs;
    private Theme theme;
    private int mode = MODE_CODE;
    private boolean showOutput = false;
    private boolean isDrawerOpen = false;
    private int drawerWidth = 300;

    private File scriptsDir;
    private File trashDir;
    private File pylibDir;
    private File currentFile;
    private Uri currentUri;
    private String currentName;
    private boolean isPyc = false;
    private byte[] pycBytes;

    private PythonBridge bridge;
    private boolean running = false;
    private boolean highlighting = false;
    private boolean terminalStarted = false;
    private boolean replStarted = false;

    private TextView lintStatus;
    private LinearLayout statusRow;
    private TextView cursorStatus;
    private final Handler lintHandler = new Handler(Looper.getMainLooper());
    private final Runnable lintTask = this::runLintNow;
    private int lintGeneration = 0;
    private String lintResult = "";

    private LinearLayout helpOverlay;
    private LinearLayout helpBody;
    private LinearLayout helpTabsRow;
    private HorizontalScrollView helpTabsScroll;
    private ScrollView helpScroll;
    private EditText helpSearch;
    private String helpTab = "basics";
    private String helpQuery = "";

    private final Handler highlightHandler = new Handler(Looper.getMainLooper());
    private final Runnable highlightTask = this::applyHighlight;
    private final Runnable autocompleteTask = this::maybeAutocomplete;
    private PopupWindow completionPopup;
    private boolean completing = false;
    private boolean adjustingText = false;
    private boolean programmaticEdit = false;
    private int changeStart;
    private int changeBefore;
    private int changeCount;
    private char deletedChar;

    private static final class Snapshot {
        final String text;
        final int selStart;
        final int selEnd;

        Snapshot(String text, int selStart, int selEnd) {
            this.text = text;
            this.selStart = selStart;
            this.selEnd = selEnd;
        }
    }

    private static final int KIND_TYPE = 1;
    private static final int KIND_DELETE = 2;
    private static final int KIND_OTHER = 3;
    private static final int UNDO_LIMIT = 200;
    private static final long UNDO_GROUP_MS = 800L;

    private final List<Snapshot> undoStack = new ArrayList<>();
    private final List<Snapshot> redoStack = new ArrayList<>();
    private Snapshot pendingSnapshot;
    private int pendingChangeStart;
    private int pendingChangeBefore;
    private int pendingChangeAfter;
    private int lastEditKind = KIND_OTHER;
    private long lastEditTime = 0L;
    private int lastEditStart = 0;
    private int lastEditEnd = 0;
    private boolean undoRedoInProgress = false;
    private Button quickUndo;
    private Button quickRedo;

    private boolean updateChecking = false;
    private boolean pypipChecking = false;
    private Runnable pendingUpdateAction;
    private UpdateChecker.Plan activePlan;
    private UpdateChecker.Result activeDownload;
    private long activeDownloadId = -1;
    private BroadcastReceiver downloadReceiver;
    private final Runnable autoUpdateTask = () -> checkForUpdates(false);

    private LinearLayout settingsOverlay;
    private LinearLayout settingsHeader;
    private TextView settingsTitleView;
    private EditText settingsSearch;
    private LinearLayout settingsTabsRow;
    private HorizontalScrollView settingsTabsScroll;
    private LinearLayout settingsBody;
    private ScrollView settingsScroll;
    private ImageButton settingsBackView;
    private String settingsTab = "general";
    private String settingsQuery = "";
    private int insetTop = 0;
    private int insetBottom = 0;

    private static final class SettingSpec {
        final String sectionKey;
        final String sectionTitle;
        final String title;
        final String keywords;
        final View view;

        SettingSpec(String sectionKey, String sectionTitle, String title,
                    String keywords, View view) {
            this.sectionKey = sectionKey;
            this.sectionTitle = sectionTitle;
            this.title = title;
            this.keywords = keywords;
            this.view = view;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        L.init(this);
        prefs = getSharedPreferences(L.PREFS, MODE_PRIVATE);
        theme = Theme.byKey(prefs.getString(L.KEY_THEME, "dark"));
        drawerWidth = px(300);

        setContentView(R.layout.activity_main);


        scriptsDir = new File(getFilesDir(), "scripts");
        if (!scriptsDir.exists()) {
            scriptsDir.mkdirs();
        }
        trashDir = new File(getFilesDir(), "trash");
        pylibDir = new File(getFilesDir(), "pylib");

        root = findViewById(R.id.root);
        content = findViewById(R.id.content);
        scrim = findViewById(R.id.scrim);
        appBar = findViewById(R.id.appBar);
        body = findViewById(R.id.body);
        codeWrap = findViewById(R.id.codeWrap);
        drawer = findViewById(R.id.drawer);
        drawerHeader = findViewById(R.id.drawerHeader);
        inputBar = findViewById(R.id.inputBar);
        quickBar = findViewById(R.id.quickBar);
        menuButton = findViewById(R.id.menuButton);
        openButton = findViewById(R.id.openButton);
        moreButton = findViewById(R.id.moreButton);
        fab = findViewById(R.id.fab);
        title = findViewById(R.id.title);
        outputLabel = findViewById(R.id.outputLabel);
        output = findViewById(R.id.output);
        outputWrap = findViewById(R.id.outputWrap);
        tabScroll = findViewById(R.id.tabScroll);
        tabStrip = findViewById(R.id.tabStrip);
        outputScroll = findViewById(R.id.outputScroll);
        code = findViewById(R.id.code);
        inputField = findViewById(R.id.input);
        sendButton = findViewById(R.id.sendButton);
        drawerFile = findViewById(R.id.drawerFile);
        drawerLine = findViewById(R.id.drawerLine);
        drawerOffset = findViewById(R.id.drawerOffset);
        drawerInterpreter = findViewById(R.id.drawerInterpreter);
        drawerTerminal = findViewById(R.id.drawerTerminal);
        drawerPip = findViewById(R.id.drawerPip);
        drawerNew = findViewById(R.id.drawerNew);
        drawerOpen = findViewById(R.id.drawerOpen);
        drawerSave = findViewById(R.id.drawerSave);
        drawerSettings = findViewById(R.id.drawerSettings);
        drawerHelp = findViewById(R.id.drawerHelp);
        drawerInfo = findViewById(R.id.drawerInfo);
        sectionRun = findViewById(R.id.sectionRun);
        fastScroller = findViewById(R.id.fastScroller);
        lintStatus = findViewById(R.id.lintStatus);
        statusRow = findViewById(R.id.statusRow);
        cursorStatus = findViewById(R.id.cursorStatus);
        updateCursorStatus();
        lintStatus.setOnClickListener(v -> {
            if (lintResult != null && !lintResult.isEmpty()) {
                showLintResult(lintResult);
            } else {
                toast(L.get("lintStatusOk"));
            }
        });

        code.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                changeStart = start;
                changeBefore = count;
                changeCount = after;
                if (count == 1 && after == 0 && start < s.length()) {
                    deletedChar = s.charAt(start);
                }
                if (!programmaticEdit && !adjustingText && !highlighting
                        && !undoRedoInProgress) {
                    int selStart = code.getSelectionStart();
                    int selEnd = code.getSelectionEnd();
                    if (selStart < 0) {
                        selStart = 0;
                    }
                    if (selEnd < selStart) {
                        selEnd = selStart;
                    }
                    pendingSnapshot = new Snapshot(s.toString(), selStart, selEnd);
                    pendingChangeStart = start;
                    pendingChangeBefore = count;
                    pendingChangeAfter = after;
                }
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!programmaticEdit && !adjustingText && !highlighting
                        && !undoRedoInProgress) {
                    handleAutoEdit(s);
                }
                if (!programmaticEdit && !adjustingText && !undoRedoInProgress) {
                    commitPendingEdit();
                }
                if (!highlighting && !completing && !adjustingText) {
                    highlightHandler.removeCallbacks(highlightTask);
                    highlightHandler.postDelayed(highlightTask, 160);
                }
                if (!completing && !adjustingText) {
                    highlightHandler.removeCallbacks(autocompleteTask);
                    highlightHandler.postDelayed(autocompleteTask, 200);
                }
                if (!highlighting && !completing && !adjustingText) {
                    scheduleLint(900);
                }
                code.post(() -> code.refreshLineNumbers());
                code.post(MainActivity.this::syncScroller);
            }
        });
        code.setOnCursorListener(() -> {
            updateLineInfo();
            if (!highlighting && !adjustingText) {
                highlightHandler.removeCallbacks(highlightTask);
                highlightHandler.postDelayed(highlightTask, 70);
            }
        });
        code.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN
                    && (event.isCtrlPressed() || event.isMetaPressed())) {
                if (keyCode == android.view.KeyEvent.KEYCODE_Z) {
                    if (event.isShiftPressed()) {
                        redoEdit();
                    } else {
                        undoEdit();
                    }
                    return true;
                }
                if (keyCode == android.view.KeyEvent.KEYCODE_Y) {
                    redoEdit();
                    return true;
                }
            }
            if (keyCode == android.view.KeyEvent.KEYCODE_TAB
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                insertText("    ");
                return true;
            }
            return false;
        });
        code.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                dismissCompletion();
            }
        });

        fastScroller.setListener(progress -> {
            dismissCompletion();
            int max = maxCodeScroll();
            int target = Math.max(0, Math.min(progress, max));
            if (code.getScrollY() != target) {
                code.scrollTo(0, target);
            }
        });
        code.getViewTreeObserver().addOnScrollChangedListener(this::syncScroller);

        menuButton.setOnClickListener(v -> {
            if (mode == MODE_CODE && !showOutput) {
                if (isDrawerOpen) {
                    closeDrawer();
                } else {
                    openDrawer();
                }
            } else {
                backToEditor();
            }
        });
        openButton.setOnClickListener(v -> openFile());
        moreButton.setOnClickListener(v -> showMoreMenu());
        fab.setOnClickListener(v -> onFabClick());
        sendButton.setOnClickListener(v -> sendInput());
        scrim.setOnClickListener(v -> closeDrawer());

        drawerInterpreter.setOnClickListener(v -> {
            closeDrawer();
            switchMode(MODE_PYTHON);
        });
        drawerTerminal.setOnClickListener(v -> {
            closeDrawer();
            switchMode(MODE_TERMINAL);
        });
        drawerPip.setOnClickListener(v -> {
            closeDrawer();
            openPip();
        });
        drawerNew.setOnClickListener(v -> {
            closeDrawer();
            newFile();
        });
        drawerOpen.setOnClickListener(v -> {
            closeDrawer();
            openFile();
        });
        drawerSave.setOnClickListener(v -> {
            closeDrawer();
            saveFile();
        });
        drawerSettings.setOnClickListener(v -> {
            closeDrawer();
            showSettings();
        });
        drawerHelp.setOnClickListener(v -> {
            closeDrawer();
            showHelp();
        });
        drawerInfo.setOnClickListener(v -> {
            closeDrawer();
            showInfo();
        });

        for (int i = 0; i < quickIds.length; i++) {
            final String key = quickKeys[i];
            Button b = findViewById(quickIds[i]);
            b.setOnClickListener(v -> insertText(key));
        }
        Button untab = findViewById(R.id.quickUntab);
        untab.setPaintFlags(untab.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        untab.setOnClickListener(v -> removeIndent());
        quickUndo = findViewById(R.id.quickUndo);
        quickRedo = findViewById(R.id.quickRedo);
        quickUndo.setOnClickListener(v -> undoEdit());
        quickRedo.setOnClickListener(v -> redoEdit());
        quickUndo.setContentDescription(L.get("undo"));
        quickRedo.setContentDescription(L.get("redo"));
        updateUndoButtons();

        File main = new File(scriptsDir, "main.py");
        String mainText;
        if (main.exists()) {
            mainText = readFile(main);
        } else {
            mainText = "print(\":)\")\n";
            writeFile(main, mainText);
        }
        EditorTab initial = new EditorTab();
        initial.file = main;
        initial.name = main.getName();
        initial.text = mainText;
        tabs.add(initial);
        activeTab = initial;
        currentFile = main;
        currentName = main.getName();
        setCodeText(mainText);
        updateTabStrip();

        applyFont();
        applyTheme();
        applyLanguage();
        applyMode();
        updateTitle();
        setupInsets();
        showSplash();
        highlightHandler.postDelayed(autoUpdateTask, 1800);

        if (Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_STORAGE);
        }
    }

    private int px(float dpValue) {
        return Math.round(dpValue * getResources().getDisplayMetrics().density);
    }

    // ---- Subtle Material You style animations ----

    private boolean animationsEnabled() {
        if (!prefs.getBoolean(L.KEY_ANIMATIONS, true)) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            return ValueAnimator.areAnimatorsEnabled();
        }
        return true;
    }

    private void animateIn(View view) {
        if (view == null || !animationsEnabled()) {
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(px(10));
        view.animate().alpha(1f).translationY(0f).setDuration(200)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    private void animateOut(View view, Runnable after) {
        if (view == null || !animationsEnabled()) {
            after.run();
            return;
        }
        view.animate().alpha(0f).translationY(px(8)).setDuration(140)
                .withEndAction(after).start();
    }

    private void pressFeedback(View view) {
        if (view == null || !animationsEnabled()) {
            return;
        }
        view.setOnTouchListener((v, e) -> {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90)
                        .setInterpolator(new DecelerateInterpolator()).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
            return false;
        });
    }

    // Android 15+ (API 35+) draws the app edge-to-edge and ignores window flags.
    private void setupInsets() {
        if (Build.VERSION.SDK_INT < 35) {
            return;
        }
        final int headerPadTop = drawerHeader.getPaddingTop();
        final int fabMargin = ((ViewGroup.MarginLayoutParams) fab.getLayoutParams()).bottomMargin;
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            int bottom = Math.max(bars.bottom, ime.bottom);
            insetTop = bars.top;
            insetBottom = bars.bottom;
            content.setPadding(0, bars.top, 0, bottom);
            drawerHeader.setPadding(drawerHeader.getPaddingLeft(), headerPadTop + bars.top,
                    drawerHeader.getPaddingRight(), drawerHeader.getPaddingBottom());
            drawer.setPadding(0, 0, 0, bars.bottom);
            if (settingsOverlay != null) {
                settingsOverlay.setPadding(0, bars.top, 0, bottom);
            }
            ViewGroup.MarginLayoutParams lp =
                    (ViewGroup.MarginLayoutParams) fab.getLayoutParams();
            lp.bottomMargin = fabMargin + bottom;
            fab.setLayoutParams(lp);
            return insets;
        });
        root.requestApplyInsets();
    }

    private void applySystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                boolean light = "light".equals(theme.key);
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(light ? mask : 0, mask);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE && grantResults.length > 0
                && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            toast(L.get("storageDenied"));
        }
        if (requestCode == REQ_NOTIF && grantResults.length > 0
                && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            toast(L.get("notifDenied"));
        }
        if (requestCode == REQ_PERM_CAMERA || requestCode == REQ_PERM_BLUETOOTH
                || requestCode == REQ_PERM_PHOTOS || requestCode == REQ_PERM_AUDIO
                || requestCode == REQ_PERM_STORAGE) {
            boolean denied = false;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    denied = true;
                }
            }
            if (denied) {
                toast(L.get("permDenied"));
            }
            if (settingsOverlay != null) {
                rebuildSettings();
            }
        }
    }

    private void ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIF);
        }
    }

    @Override
    public void onBackPressed() {
        if (helpOverlay != null) {
            closeHelp();
            return;
        }
        if (settingsOverlay != null) {
            closeSettings();
            return;
        }
        if (completionPopup != null) {
            dismissCompletion();
            return;
        }
        if (isDrawerOpen) {
            closeDrawer();
            return;
        }
        if (mode != MODE_CODE || showOutput) {
            backToEditor();
            return;
        }
        super.onBackPressed();
    }

    private void backToEditor() {
        if (mode == MODE_CODE && showOutput) {
            showOutput = false;
            applyMode();
        } else {
            switchMode(MODE_CODE);
        }
    }

    private void openDrawer() {
        if (isDrawerOpen) {
            return;
        }
        isDrawerOpen = true;
        updateLineInfo();
        drawer.setVisibility(View.VISIBLE);
        drawer.setTranslationX(-drawerWidth);
        drawer.animate().translationX(0f).setDuration(180).start();
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0f);
        scrim.animate().alpha(0.5f).setDuration(180).start();
    }

    private void closeDrawer() {
        if (!isDrawerOpen) {
            return;
        }
        isDrawerOpen = false;
        drawer.animate().translationX(-drawerWidth).setDuration(150)
                .withEndAction(() -> drawer.setVisibility(View.GONE)).start();
        scrim.animate().alpha(0f).setDuration(150)
                .withEndAction(() -> scrim.setVisibility(View.GONE)).start();
    }

    // ---- Fast scroll ----

    private int maxCodeScroll() {
        Layout layout = code.getLayout();
        if (layout == null || code.getHeight() <= 0) {
            return 0;
        }
        int content = layout.getHeight() + code.getCompoundPaddingTop()
                + code.getCompoundPaddingBottom();
        return Math.max(0, content - code.getHeight());
    }

    private void syncScroller() {
        if (fastScroller == null) {
            return;
        }
        int max = maxCodeScroll();
        fastScroller.setRange(max);
        if (!fastScroller.isDragging()) {
            fastScroller.setProgress(Math.max(0, code.getScrollY()));
        }
        boolean editorVisible = mode == MODE_CODE && !showOutput;
        fastScroller.setVisibility(editorVisible && max > 0 ? View.VISIBLE : View.INVISIBLE);
        code.invalidate();
    }

    // ---- Fonts ----

    private Typeface typefaceForKey(String key) {
        Typeface tf = Typeface.MONOSPACE;
        try {
            if ("jetbrains".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/jetbrains_mono.ttf");
            } else if ("sourcecode".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/source_code_pro.ttf");
            } else if ("jetbrains_nerd".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/jetbrains_nerd.ttf");
            } else if ("hasklig_nerd".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/hasklig_nerd.otf");
            } else if ("cascadia".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/cascadia_code.ttf");
            } else if ("fira".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/fira_code.ttf");
            } else if ("plex".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/ibm_plex_mono.ttf");
            } else if ("ubuntu".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/ubuntu_mono.ttf");
            } else if ("monocraft".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/monocraft.ttf");
            } else if ("robotomono".equals(key)) {
                tf = Typeface.createFromAsset(getAssets(), "fonts/roboto_mono.ttf");
            } else if ("custom".equals(key)) {
                String path = prefs.getString(L.KEY_CUSTOM_FONT, null);
                if (path != null) {
                    File file = new File(path);
                    if (file.exists()) {
                        tf = Typeface.createFromFile(file);
                    }
                }
            }
        } catch (Exception e) {
            tf = Typeface.MONOSPACE;
        }
        return tf != null ? tf : Typeface.MONOSPACE;
    }

    private void applyFont() {
        String key = prefs.getString(L.KEY_FONT, "system");
        Typeface tf = typefaceForKey(key);
        code.setTypeface(tf);
        output.setTypeface(tf);
        inputField.setTypeface(tf);
        applyFontSize();
        code.post(this::syncScroller);
    }

    private int fontSize() {
        int size = prefs.getInt(L.KEY_FONT_SIZE, 14);
        if (size < 8) {
            size = 8;
        }
        if (size > 36) {
            size = 36;
        }
        return size;
    }

    private void applyFontSize() {
        code.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize());
        applyLineNumbers();
        code.post(this::syncScroller);
    }

    private void applyLineNumbers() {
        boolean show = prefs.getBoolean(L.KEY_LINE_NUMBERS, true);
        boolean right = "right".equals(prefs.getString(L.KEY_LINE_NUM_POS, "left"));
        code.setLineNumberStyle(show, right, theme.labelText, code.getTextSize() * 0.85f);
        boolean invisible = prefs.getBoolean(L.KEY_SHOW_INVISIBLE, false);
        code.setInvisibleStyle(invisible, theme.labelText, code.getTextSize() * 0.85f);
        code.post(this::syncScroller);
    }

    private Charset openCharset() {
        String key = prefs.getString(L.KEY_ENCODING, "utf-8");
        try {
            if ("gbk".equals(key)) {
                return Charset.forName("GBK");
            }
            if ("gb2312".equals(key)) {
                try {
                    return Charset.forName("GB2312");
                } catch (Exception e) {
                    return Charset.forName("GBK");
                }
            }
        } catch (Exception ignored) {
        }
        return StandardCharsets.UTF_8;
    }

    private static boolean isPlainName(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(".txt");
    }

    private boolean isPlainFile() {
        return isPlainName(currentName);
    }

    private static String normalizeFileName(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".py") || lower.endsWith(".txt") || lower.endsWith(".pyc")) {
            return name;
        }
        return name + ".py";
    }

    private void pickCustomFont() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_FONT);
        } catch (Exception e) {
            toast(L.get("cannotOpen") + e.getMessage());
        }
    }

    // ---- Splash ----

    private void showSplash() {
        final FrameLayout splash = new FrameLayout(this);
        splash.setBackgroundColor(theme.bg);
        splash.setClickable(true);
        splash.setFocusable(true);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_splash);
        int size = px(96);
        box.addView(logo, new LinearLayout.LayoutParams(size, size));

        TextView name = new TextView(this);
        name.setText("PyIDE");
        name.setTextSize(34);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(theme.titleText);
        name.setPadding(0, px(16), 0, 0);
        box.addView(name);

        TextView sub = new TextView(this);
        sub.setText(L.get("infoStudio"));
        sub.setTextSize(13);
        sub.setTextColor(theme.labelText);
        sub.setPadding(0, px(4), 0, px(22));
        box.addView(sub);

        ProgressBar bar = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        bar.setIndeterminateTintList(ColorStateList.valueOf(theme.accent));
        box.addView(bar, new LinearLayout.LayoutParams(px(140), px(4)));

        splash.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        root.addView(splash, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        splash.postDelayed(() -> splash.animate().alpha(0f).setDuration(250)
                .withEndAction(() -> root.removeView(splash)).start(), 900);
    }

    // ---- Autocomplete ----

    private void addMatches(List<String> out, String[] words, String prefix) {
        for (String w : words) {
            if (out.size() >= 6) {
                return;
            }
            if (w.startsWith(prefix) && !w.equals(prefix) && !out.contains(w)) {
                out.add(w);
            }
        }
    }

    private void maybeAutocomplete() {
        if (mode != MODE_CODE || showOutput || adjustingText || isPlainFile()
                || !prefs.getBoolean(L.KEY_AUTOCOMPLETE, true)) {
            dismissCompletion();
            return;
        }
        Editable text = code.getText();
        if (text == null) {
            return;
        }
        int cursor = code.getSelectionStart();
        if (cursor <= 0 || cursor != code.getSelectionEnd()) {
            dismissCompletion();
            return;
        }
        int start = cursor;
        while (start > 0) {
            char c = text.charAt(start - 1);
            if (Character.isLetterOrDigit(c) || c == '_') {
                start--;
            } else {
                break;
            }
        }
        int len = cursor - start;
        boolean afterDot = start > 0 && text.charAt(start - 1) == '.';
        if (len == 0 || (len < 2 && !afterDot)) {
            dismissCompletion();
            return;
        }
        int lineStart = start;
        while (lineStart > 0 && text.charAt(lineStart - 1) != '\n') {
            lineStart--;
        }
        String before = text.toString().substring(lineStart, start);
        if (before.indexOf('#') >= 0) {
            dismissCompletion();
            return;
        }
        int single = 0;
        int dbl = 0;
        for (int i = 0; i < before.length(); i++) {
            char c = before.charAt(i);
            if (c == '\'') {
                single++;
            } else if (c == '"') {
                dbl++;
            }
        }
        if (single % 2 == 1 || dbl % 2 == 1) {
            dismissCompletion();
            return;
        }
        String prefix = text.subSequence(start, cursor).toString();
        List<String> results = new ArrayList<>();
        addMatches(results, KEYWORD_WORDS, prefix);
        addMatches(results, BUILTIN_WORDS, prefix);
        Matcher m = WORD_PATTERN.matcher(text);
        while (m.find() && results.size() < 6) {
            String w = m.group();
            if (w.startsWith(prefix) && !w.equals(prefix) && !results.contains(w)) {
                results.add(w);
            }
        }
        if (results.isEmpty()) {
            dismissCompletion();
            return;
        }
        showCompletion(results, start, cursor);
    }

    private void showCompletion(List<String> items, int start, int cursor) {
        dismissCompletion();
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackground(roundBg(theme.panel, 10));
        list.setPadding(px(2), px(2), px(2), px(2));
        for (int i = 0; i < Math.min(6, items.size()); i++) {
            final String word = items.get(i);
            TextView row = new TextView(this);
            row.setText(word);
            row.setTextSize(15);
            row.setTextColor(theme.text);
            row.setPadding(px(12), px(9), px(12), px(9));
            row.setBackgroundResource(R.drawable.row_bg);
            row.setClickable(true);
            row.setOnClickListener(v -> acceptCompletion(word, start, cursor));
            list.addView(row);
        }
        int width = px(190);
        PopupWindow popup = new PopupWindow(list, width,
                ViewGroup.LayoutParams.WRAP_CONTENT, false);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(px(6));
        popup.setOutsideTouchable(true);
        popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        completionPopup = popup;
        int x = px(10);
        int y = px(40);
        Layout layout = code.getLayout();
        if (layout != null) {
            int line = layout.getLineForOffset(start);
            x = (int) layout.getPrimaryHorizontal(start)
                    + code.getTotalPaddingLeft() - code.getScrollX();
            y = layout.getLineBottom(line)
                    + code.getTotalPaddingTop() - code.getScrollY();
        }
        int[] loc = new int[2];
        code.getLocationOnScreen(loc);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int sx = Math.max(px(8), Math.min(loc[0] + x, screenW - width - px(8)));
        try {
            popup.showAtLocation(root, Gravity.NO_GRAVITY, sx, loc[1] + y);
        } catch (Exception ignored) {
            completionPopup = null;
        }
    }

    private void acceptCompletion(String word, int start, int end) {
        dismissCompletion();
        Editable text = code.getText();
        if (text == null || end > text.length()) {
            return;
        }
        completing = true;
        try {
            text.replace(start, end, word);
            code.setSelection(Math.min(start + word.length(), text.length()));
        } finally {
            completing = false;
        }
        highlightHandler.removeCallbacks(highlightTask);
        highlightHandler.postDelayed(highlightTask, 300);
        code.post(this::syncScroller);
    }

    private void dismissCompletion() {
        if (completionPopup != null) {
            try {
                completionPopup.dismiss();
            } catch (Exception ignored) {
            }
            completionPopup = null;
        }
    }

    // ---- Styled dialogs ----

    private GradientDrawable roundBg(int color, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(px(radiusDp));
        return bg;
    }

    private LinearLayout dialogContent() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackground(roundBg(theme.panel, 16));
        layout.setPadding(px(18), px(16), px(18), px(12));
        return layout;
    }

    private TextView dialogTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(19);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(theme.titleText);
        tv.setPadding(0, 0, 0, px(10));
        return tv;
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(theme.labelText);
        tv.setPadding(0, px(12), 0, px(2));
        return tv;
    }

    private TextView menuRow(int iconRes, String text, Runnable action) {
        TextView row = new TextView(this);
        row.setText(text);
        row.setTextSize(15);
        row.setTextColor(theme.text);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(10), px(14), px(10), px(14));
        row.setBackgroundResource(R.drawable.row_bg);
        Drawable icon = getDrawable(iconRes).mutate();
        icon.setTint(theme.text);
        row.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
        row.setCompoundDrawablePadding(px(16));
        row.setClickable(true);
        row.setOnClickListener(v -> action.run());
        pressFeedback(row);
        return row;
    }

    private Button dialogButton(String text, int color, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(color);
        b.setBackgroundResource(R.drawable.row_bg);
        b.setPadding(px(12), px(8), px(12), px(8));
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setOnClickListener(v -> action.run());
        pressFeedback(b);
        return b;
    }

    private LinearLayout buttonsRow(Button... buttons) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, px(10), 0, 0);
        for (Button b : buttons) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = px(4);
            row.addView(b, lp);
        }
        return row;
    }

    private AlertDialog showCustomDialog(LinearLayout content) {
        AlertDialog dialog = new AlertDialog.Builder(this).setView(content).create();
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = Math.min(px(520),
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.92f));
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        if (animationsEnabled()) {
            content.setAlpha(0f);
            content.setScaleX(0.95f);
            content.setScaleY(0.95f);
            content.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        return dialog;
    }

    private RadioButton radioButton(String text, boolean checked, RadioGroup group) {
        RadioButton rb = new RadioButton(this);
        rb.setText(text);
        rb.setTextSize(15);
        rb.setTextColor(theme.text);
        rb.setId(View.generateViewId());
        rb.setButtonTintList(ColorStateList.valueOf(theme.accent));
        rb.setChecked(checked);
        rb.setPadding(px(4), px(6), px(4), px(6));
        group.addView(rb);
        return rb;
    }

    // ---- Menus ----

    private void showMoreMenu() {
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackground(roundBg(theme.panel, 12));
        menu.setPadding(0, px(6), 0, px(6));
        int width = px(270);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(menu);
        PopupWindow popup = new PopupWindow(scroll, width,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(px(8));
        popup.setOutsideTouchable(true);
        if (animationsEnabled()) {
            popup.setAnimationStyle(R.style.PopupAnim);
        }

        boolean editorContext = mode == MODE_CODE && !showOutput;
        boolean codeFile = editorContext && !isPyc && !isPlainFile();
        if (running && editorContext && menuItemEnabled("backToOutput")) {
            menu.addView(popupItem(R.drawable.ic_terminal, L.get("backToOutput"), popup,
                    this::backToOutputView));
        }
        if (mode != MODE_CODE || showOutput) {
            if (menuItemEnabled("copyOutput")) {
                menu.addView(popupItem(R.drawable.ic_copy, L.get("copyOutput"), popup,
                        this::copyOutput));
            }
            if (menuItemEnabled("clearOutput")) {
                menu.addView(popupItem(R.drawable.ic_clear, L.get("clearOutput"), popup,
                        () -> output.setText("")));
            }
        }
        if (menuItemEnabled("newFile")) {
            menu.addView(popupItem(R.drawable.ic_new, L.get("newFile"), popup, this::newFile));
        }
        if (menuItemEnabled("save")) {
            menu.addView(popupItem(R.drawable.ic_save, L.get("save"), popup, this::saveFile));
        }
        if (menuItemEnabled("saveAs")) {
            menu.addView(popupItem(R.drawable.ic_save_as, L.get("saveAs"), popup, this::saveAs));
        }
        if (!isPyc && menuItemEnabled("undo")) {
            TextView undoItem = popupItem(R.drawable.ic_undo, L.get("undo"), popup,
                    this::undoEdit);
            undoItem.setAlpha(canUndo() ? 1f : 0.4f);
            menu.addView(undoItem);
        }
        if (!isPyc && menuItemEnabled("redo")) {
            TextView redoItem = popupItem(R.drawable.ic_redo, L.get("redo"), popup,
                    this::redoEdit);
            redoItem.setAlpha(canRedo() ? 1f : 0.4f);
            menu.addView(redoItem);
        }
        if (!isPyc && menuItemEnabled("gotoLine")) {
            menu.addView(popupItem(R.drawable.ic_goto_line, L.get("gotoLine"), popup,
                    this::showGoToLine));
        }
        if (!isPyc && menuItemEnabled("findReplace")) {
            menu.addView(popupItem(R.drawable.ic_search, L.get("findReplace"), popup,
                    this::showFindReplace));
        }
        if (codeFile) {
            if (menuItemEnabled("formatCode")) {
                menu.addView(popupItem(R.drawable.ic_format, L.get("formatCode"), popup,
                        this::formatCode));
            }
            if (menuItemEnabled("compilePyc")) {
                menu.addView(popupItem(R.drawable.ic_binary, L.get("compilePyc"), popup,
                        this::compileToPyc));
            }
        }
        if (menuItemEnabled("help")) {
            menu.addView(popupItem(R.drawable.ic_help, L.get("help"), popup, this::showHelp));
        }
        if (menuItemEnabled("settings")) {
            menu.addView(popupItem(R.drawable.ic_settings, L.get("settings"), popup,
                    this::showSettings));
        }
        if (menuItemEnabled("info")) {
            menu.addView(popupItem(R.drawable.ic_info, L.get("info"), popup, this::showInfo));
        }
        if (menu.getChildCount() == 0) {
            menu.addView(popupItem(R.drawable.ic_settings, L.get("settings"), popup,
                    this::showSettings));
        }

        int menuHeight = menu.getChildCount() * px(46) + px(12);
        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.62f);
        popup.setHeight(Math.min(menuHeight, maxHeight));
        popup.showAsDropDown(moreButton, moreButton.getWidth() - width + px(4), px(4));
    }

    private boolean menuItemEnabled(String id) {
        Set<String> disabled = prefs.getStringSet(L.KEY_MENU_DISABLED, null);
        return disabled == null || !disabled.contains(id);
    }

    private void setMenuItemEnabled(String id, boolean enabled) {
        Set<String> current = prefs.getStringSet(L.KEY_MENU_DISABLED, null);
        Set<String> next = new HashSet<>();
        if (current != null) {
            next.addAll(current);
        }
        if (enabled) {
            next.remove(id);
        } else {
            next.add(id);
        }
        prefs.edit().putStringSet(L.KEY_MENU_DISABLED, next).apply();
    }

    private void backToOutputView() {
        if (mode == MODE_CODE) {
            showOutput = true;
            applyMode();
        }
    }

    private TextView popupItem(int iconRes, String text, PopupWindow popup, Runnable action) {
        TextView row = menuRow(iconRes, text, () -> {
            popup.dismiss();
            action.run();
        });
        row.setPadding(px(16), px(12), px(16), px(12));
        return row;
    }

    private void onFabClick() {
        if (running) {
            stopScript();
            return;
        }
        if (mode == MODE_CODE) {
            runScript();
        } else {
            sendInput();
        }
    }

    private void updateFab() {
        if (running) {
            fab.setText("■");
            fab.setVisibility(View.VISIBLE);
            return;
        }
        fab.setText("▶");
        boolean editorVisible = mode == MODE_CODE && !showOutput;
        boolean runnable = !isPlainFile();
        fab.setVisibility((editorVisible && runnable) || mode != MODE_CODE
                ? View.VISIBLE : View.GONE);
    }

    private void insertText(String text) {
        EditText target = inputField.hasFocus() ? inputField : code;
        int start = Math.max(0, target.getSelectionStart());
        int end = Math.max(0, target.getSelectionEnd());
        if (start > end) {
            int tmp = start;
            start = end;
            end = tmp;
        }
        Editable editable = target.getText();
        editable.replace(start, Math.min(end, editable.length()), text);
        target.setSelection(Math.min(start + text.length(), editable.length()));
    }

    private void updateLineInfo() {
        int offset = code.getSelectionStart();
        if (offset < 0) {
            offset = 0;
        }
        int total = Math.max(1, code.getLineCount());
        int line = code.getLayout() != null
                ? code.getLayout().getLineForOffset(offset) + 1
                : 1;
        drawerLine.setText(L.get("lineLabel") + line + "/" + total);
        drawerOffset.setText(L.get("offsetLabel") + offset);
        String name = currentName != null ? currentName
                : (currentFile != null ? currentFile.getName() : L.get("untitled"));
        drawerFile.setText(name);
        updateCursorStatus();
    }

    private void updateCursorStatus() {
        if (cursorStatus == null) {
            return;
        }
        int offset = Math.max(0, code.getSelectionStart());
        int line = 1;
        int col = 1;
        if (code.getLayout() != null) {
            int lineIndex = code.getLayout().getLineForOffset(offset);
            line = lineIndex + 1;
            col = offset - code.getLayout().getLineStart(lineIndex) + 1;
        }
        cursorStatus.setText(String.format(L.get("cursorPos"), line, col));
    }

    private void tintIcon(ImageButton button, int color) {
        button.setColorFilter(color);
    }

    private void applyTheme() {
        root.setBackgroundColor(theme.bg);
        appBar.setBackgroundColor(theme.toolbar);
        body.setBackgroundColor(theme.bg);
        title.setTextColor(theme.text);
        tintIcon(menuButton, theme.text);
        tintIcon(openButton, theme.text);
        tintIcon(moreButton, theme.text);

        code.setBackgroundColor(theme.bg);
        code.setTextColor(theme.text);
        code.setHintTextColor(theme.hint);
        code.setHighlightColor(theme.selection);

        fastScroller.setColors(theme.accent, Color.argb(70, Color.red(theme.text),
                Color.green(theme.text), Color.blue(theme.text)));

        outputLabel.setBackgroundColor(theme.outputBg);
        outputLabel.setTextColor(theme.labelText);
        outputScroll.setBackgroundColor(theme.outputBg);
        outputWrap.setBackgroundColor(theme.outputBg);
        output.setTextColor(theme.outputText);
        tabScroll.setBackgroundColor(theme.panel);
        updateTabStrip();
        if (statusRow != null) {
            statusRow.setBackgroundColor(theme.panel);
        }
        lintStatus.setTextColor(theme.labelText);
        if (cursorStatus != null) {
            cursorStatus.setTextColor(theme.labelText);
        }

        inputBar.setBackgroundColor(theme.toolbar);
        quickBar.setBackgroundColor(theme.panel);
        for (int id : quickIds) {
            Button b = findViewById(id);
            b.setTextColor(theme.buttonText);
        }
        ((Button) findViewById(R.id.quickUntab)).setTextColor(theme.buttonText);
        if (quickUndo != null) {
            quickUndo.setTextColor(theme.buttonText);
        }
        if (quickRedo != null) {
            quickRedo.setTextColor(theme.buttonText);
        }
        updateUndoButtons();
        inputField.setBackgroundColor(theme.buttonBg);
        inputField.setTextColor(theme.text);
        inputField.setHintTextColor(theme.hint);
        sendButton.setBackgroundColor(theme.buttonBg);
        sendButton.setTextColor(theme.buttonText);

        drawerHeader.setBackgroundColor(theme.toolbar);
        drawerFile.setTextColor(theme.text);
        drawerLine.setTextColor(theme.labelText);
        drawerOffset.setTextColor(theme.labelText);
        drawer.setBackgroundColor(theme.panel);
        TextView[] rows = {drawerInterpreter, drawerTerminal, drawerPip,
                drawerNew, drawerOpen, drawerSave, drawerSettings, drawerHelp,
                drawerInfo};
        for (TextView row : rows) {
            row.setTextColor(theme.text);
            row.setCompoundDrawableTintList(ColorStateList.valueOf(theme.text));
        }
        sectionRun.setTextColor(theme.labelText);

        applyModeColors();
        applyLineNumbers();
        applySystemBars();
        applyHighlight();
        updateLintStatusUi();
    }

    private void applyModeColors() {
        // Mode is chosen from the drawer; tabs are no longer shown.
    }

    private void applyLanguage() {
        openButton.setContentDescription(L.get("open"));
        menuButton.setContentDescription(L.get("menu"));
        moreButton.setContentDescription(L.get("more"));
        sendButton.setText(L.get("send"));
        code.setHint(L.get("codeHint"));
        outputLabel.setText(L.get("output"));
        sectionRun.setText(L.get("sectionRun"));
        updateTabStrip();
        drawerInterpreter.setText(L.get("interpreter"));
        drawerTerminal.setText(L.get("modeTerminal"));
        drawerPip.setText(L.get("pip"));
        drawerNew.setText(L.get("new"));
        drawerOpen.setText(L.get("open"));
        drawerSave.setText(L.get("save"));
        drawerSettings.setText(L.get("settings"));
        drawerHelp.setText(L.get("help"));
        drawerInfo.setText(L.get("info"));
        updateInputHint();
        updateTitle();
    }

    private void updateInputHint() {
        if (mode == MODE_TERMINAL) {
            inputField.setHint(L.get("terminalHint"));
        } else if (mode == MODE_PYTHON) {
            inputField.setHint(L.get("replHint"));
        } else {
            inputField.setHint(L.get("inputHint"));
        }
    }

    private void applyMode() {
        dismissCompletion();
        boolean editorVisible = mode == MODE_CODE && !showOutput;
        codeWrap.setVisibility(editorVisible ? View.VISIBLE : View.GONE);
        outputLabel.setVisibility(View.GONE);
        outputWrap.setVisibility(editorVisible ? View.GONE : View.VISIBLE);
        outputScroll.setVisibility(View.VISIBLE);
        tabScroll.setVisibility(editorVisible ? View.VISIBLE : View.GONE);
        quickBar.setVisibility(editorVisible ? View.VISIBLE : View.GONE);
        inputBar.setVisibility(editorVisible ? View.GONE : View.VISIBLE);
        menuButton.setImageResource(editorVisible ? R.drawable.ic_menu : R.drawable.ic_back);
        tintIcon(menuButton, theme.text);
        updateFab();
        updateInputHint();
        updateTitle();
        updateLintVisibility();
        code.post(this::syncScroller);
    }

    private void switchMode(int newMode) {
        if (newMode == mode) {
            return;
        }
        if (running && mode == MODE_CODE) {
            toast(L.get("stopFirst"));
            return;
        }
        if (running && newMode == MODE_CODE) {
            toast(L.get("stopFirst"));
            return;
        }
        mode = newMode;
        showOutput = false;
        if (mode == MODE_TERMINAL) {
            output.setText("");
            if (!terminalStarted) {
                terminalStarted = true;
                appendOutput(L.get("terminalWelcome") + "$ ");
            } else {
                appendOutput("$ ");
            }
        } else if (mode == MODE_PYTHON) {
            output.setText("");
            if (!replStarted) {
                replStarted = true;
                appendOutput(L.get("replWelcome") + ">>> ");
            } else {
                appendOutput(">>> ");
            }
        }
        applyMode();
    }

    private void openPip() {
        if (running) {
            toast(L.get("stopFirst"));
            return;
        }
        if (mode != MODE_TERMINAL) {
            mode = MODE_TERMINAL;
            showOutput = false;
            output.setText("");
            if (!terminalStarted) {
                terminalStarted = true;
                appendOutput(L.get("terminalWelcome"));
            }
            appendOutput("$ ");
            applyMode();
        }
        inputField.setText("pip ");
        inputField.setSelection(inputField.getText().length());
        inputField.requestFocus();
    }

    private void setCodeText(String text) {
        programmaticEdit = true;
        try {
            code.setText(text);
        } finally {
            programmaticEdit = false;
        }
    }

    private static boolean isOpening(char c) {
        return c == '(' || c == '[' || c == '{';
    }

    private static boolean isClosing(char c) {
        return c == ')' || c == ']' || c == '}';
    }

    private static boolean isBracket(char c) {
        return isOpening(c) || isClosing(c);
    }

    private static char closingFor(char c) {
        if (c == '(') {
            return ')';
        }
        if (c == '[') {
            return ']';
        }
        if (c == '{') {
            return '}';
        }
        if (c == '\'' || c == '"') {
            return c;
        }
        return 0;
    }

    private static boolean isIdentChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    /** Auto-close brackets and quotes, auto-indent after ':', Tab to spaces. */
    private void handleAutoEdit(Editable s) {
        if (!prefs.getBoolean(L.KEY_AUTO_PAIRS, true)) {
            return;
        }
        int start = changeStart;
        int before = changeBefore;
        int count = changeCount;
        char deleted = deletedChar;
        if (count == 1 && before == 0 && start >= 0 && start < s.length()) {
            char c = s.charAt(start);
            if (c == '\t') {
                adjustingText = true;
                try {
                    s.replace(start, start + 1, "    ");
                    code.setSelection(Math.min(start + 4, s.length()));
                } finally {
                    adjustingText = false;
                }
                return;
            }
            if (c == '\n') {
                int lineStart = start;
                while (lineStart > 0 && s.charAt(lineStart - 1) != '\n') {
                    lineStart--;
                }
                String line = s.subSequence(lineStart, start).toString();
                int indentLen = 0;
                while (indentLen < line.length() && line.charAt(indentLen) == ' ') {
                    indentLen++;
                }
                String indent = line.substring(0, indentLen);
                String trimmed = line.trim();
                if (trimmed.endsWith(":") || trimmed.endsWith("(")
                        || trimmed.endsWith("[") || trimmed.endsWith("{")) {
                    indent += "    ";
                }
                if (!indent.isEmpty()) {
                    adjustingText = true;
                    try {
                        s.insert(start + 1, indent);
                        code.setSelection(Math.min(start + 1 + indent.length(), s.length()));
                    } finally {
                        adjustingText = false;
                    }
                }
                return;
            }
            char close = closingFor(c);
            if (close != 0) {
                boolean quote = c == '\'' || c == '"';
                if (quote && start + 1 < s.length() && s.charAt(start + 1) == close) {
                    adjustingText = true;
                    try {
                        s.delete(start, start + 1);
                        code.setSelection(Math.min(start + 1, s.length()));
                    } finally {
                        adjustingText = false;
                    }
                    return;
                }
                if (quote && start > 0 && isIdentChar(s.charAt(start - 1))) {
                    return;
                }
                if (start + 1 >= s.length() || s.charAt(start + 1) != close) {
                    adjustingText = true;
                    try {
                        s.insert(start + 1, String.valueOf(close));
                        code.setSelection(Math.min(start + 1, s.length()));
                    } finally {
                        adjustingText = false;
                    }
                }
                return;
            }
            if (isClosing(c) && start + 1 < s.length() && s.charAt(start + 1) == c) {
                adjustingText = true;
                try {
                    s.delete(start, start + 1);
                    code.setSelection(Math.min(start + 1, s.length()));
                } finally {
                    adjustingText = false;
                }
                return;
            }
        } else if (before == 1 && count == 0 && start >= 0) {
            char close = closingFor(deleted);
            if (close != 0 && start < s.length() && s.charAt(start) == close
                    && code.getSelectionStart() == start
                    && code.getSelectionEnd() == start) {
                adjustingText = true;
                try {
                    s.delete(start, start + 1);
                    code.setSelection(Math.min(start, s.length()));
                } finally {
                    adjustingText = false;
                }
            }
        }
    }

    private void applyHighlight() {
        Editable text = code.getText();
        if (text == null || highlighting) {
            return;
        }
        highlighting = true;
        try {
            Object[] fg = text.getSpans(0, text.length(), ForegroundColorSpan.class);
            for (Object span : fg) {
                text.removeSpan(span);
            }
            Object[] bg = text.getSpans(0, text.length(), BackgroundColorSpan.class);
            for (Object span : bg) {
                text.removeSpan(span);
            }
            if (mode != MODE_CODE || isPlainFile() || text.length() > MAX_HIGHLIGHT_CHARS) {
                return;
            }
            Matcher matcher = TOKEN.matcher(text);
            while (matcher.find()) {
                int start = matcher.start();
                int end = matcher.end();
                String token = matcher.group();
                char first = token.charAt(0);
                int color;
                if (first == '#') {
                    color = theme.comment;
                } else if (first == '\"' || first == '\'') {
                    color = theme.string;
                } else if (first >= '0' && first <= '9') {
                    color = theme.number;
                } else if (KEYWORD_SET.contains(token)) {
                    color = theme.keyword;
                } else {
                    color = theme.builtin;
                }
                text.setSpan(new ForegroundColorSpan(color), start, end,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (code.hasFocus()) {
                applyCursorHighlights(text);
            }
        } finally {
            highlighting = false;
        }
    }

    private void applyCursorHighlights(Editable text) {
        int len = text.length();
        int selStart = code.getSelectionStart();
        int selEnd = code.getSelectionEnd();
        if (selStart < 0 || selEnd < 0) {
            return;
        }
        int pos = Math.min(selStart, selEnd);
        int pairColor = theme.selection;
        int wordColor = Color.argb(64, Color.red(theme.accent),
                Color.green(theme.accent), Color.blue(theme.accent));
        // Matching bracket around the cursor.
        int bracketIndex = -1;
        if (selStart == selEnd) {
            if (pos > 0 && isBracket(text.charAt(pos - 1))) {
                bracketIndex = pos - 1;
            } else if (pos < len && isBracket(text.charAt(pos))) {
                bracketIndex = pos;
            }
        }
        if (bracketIndex >= 0) {
            int match = findMatchingBracket(text, bracketIndex);
            if (match >= 0) {
                text.setSpan(new BackgroundColorSpan(pairColor), bracketIndex,
                        bracketIndex + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.setSpan(new BackgroundColorSpan(pairColor), match, match + 1,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        // Matching quote around the cursor or on the same line.
        int quoteIndex = -1;
        if (selStart == selEnd) {
            if (pos > 0 && (text.charAt(pos - 1) == '\'' || text.charAt(pos - 1) == '"')) {
                quoteIndex = pos - 1;
            } else if (pos < len && (text.charAt(pos) == '\'' || text.charAt(pos) == '"')) {
                quoteIndex = pos;
            }
        }
        if (quoteIndex >= 0) {
            int match = findMatchingQuote(text, quoteIndex);
            if (match >= 0) {
                text.setSpan(new BackgroundColorSpan(pairColor), quoteIndex,
                        quoteIndex + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.setSpan(new BackgroundColorSpan(pairColor), match, match + 1,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        // All occurrences of the word under the cursor.
        if (bracketIndex < 0 && quoteIndex < 0 && len <= MAX_WORD_SCAN_CHARS) {
            int wordStart = pos;
            int wordEnd = pos;
            while (wordStart > 0 && isIdentChar(text.charAt(wordStart - 1))) {
                wordStart--;
            }
            while (wordEnd < len && isIdentChar(text.charAt(wordEnd))) {
                wordEnd++;
            }
            if (wordEnd > wordStart && text.charAt(wordStart) != '\n') {
                String word = text.subSequence(wordStart, wordEnd).toString();
                if (!word.isEmpty() && (Character.isLetter(word.charAt(0)) || word.charAt(0) == '_')) {
                    Matcher m = WORD_PATTERN.matcher(text);
                    int count = 0;
                    while (m.find() && count < 400) {
                        if (m.group().equals(word)) {
                            text.setSpan(new BackgroundColorSpan(wordColor), m.start(),
                                    m.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                            count++;
                        }
                    }
                }
            }
        }
    }

    private int findMatchingBracket(Editable text, int index) {
        char c = text.charAt(index);
        boolean forward;
        char other;
        if (isOpening(c)) {
            forward = true;
            other = closingFor(c);
        } else if (isClosing(c)) {
            forward = false;
            if (c == ')') {
                other = '(';
            } else if (c == ']') {
                other = '[';
            } else {
                other = '{';
            }
        } else {
            return -1;
        }
        int depth = 0;
        int len = text.length();
        for (int i = index; i >= 0 && i < len; i += forward ? 1 : -1) {
            char x = text.charAt(i);
            if (x == c) {
                depth++;
            } else if (x == other) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private int findMatchingQuote(Editable text, int index) {
        char q = text.charAt(index);
        int len = text.length();
        int lineStart = index;
        while (lineStart > 0 && text.charAt(lineStart - 1) != '\n') {
            lineStart--;
        }
        int lineEnd = index + 1;
        while (lineEnd < len && text.charAt(lineEnd) != '\n') {
            lineEnd++;
        }
        // Find the other unescaped quote on the same line.
        int forward = -1;
        for (int i = index + 1; i < lineEnd; i++) {
            char x = text.charAt(i);
            if (x == '\\') {
                i++;
                continue;
            }
            if (x == q) {
                forward = i;
                break;
            }
        }
        if (forward >= 0) {
            return forward;
        }
        int backward = -1;
        for (int i = index - 1; i >= lineStart; i--) {
            char x = text.charAt(i);
            if (x == q && (i == 0 || text.charAt(i - 1) != '\\')) {
                backward = i;
                break;
            }
        }
        return backward;
    }

    private void newFile() {
        if (running) {
            toast(L.get("stopFirst"));
            return;
        }
        openNewTab(null, null, null, false, null, "");
    }

    private void saveCurrentTabState() {
        if (activeTab == null) {
            return;
        }
        syncActiveTab();
        if (!isPyc) {
            activeTab.text = code.getText().toString();
            activeTab.selection = Math.max(0, code.getSelectionStart());
        }
    }

    private void syncActiveTab() {
        if (activeTab == null) {
            return;
        }
        activeTab.file = currentFile;
        activeTab.uri = currentUri;
        activeTab.name = currentName;
        activeTab.isPyc = isPyc;
        activeTab.pycBytes = pycBytes;
    }

    private void openNewTab(File file, Uri uri, String name, boolean pyc,
                            byte[] bytes, String text) {
        saveCurrentTabState();
        EditorTab tab = new EditorTab();
        tab.file = file;
        tab.uri = uri;
        tab.name = name;
        tab.isPyc = pyc;
        tab.pycBytes = bytes;
        tab.text = text;
        tabs.add(tab);
        switchTab(tab);
    }

    private void switchTab(EditorTab tab) {
        if (tab == activeTab) {
            updateTabStrip();
            scheduleLint(250);
            return;
        }
        saveCurrentTabState();
        resetUndoHistory();
        activeTab = tab;
        currentFile = tab.file;
        currentUri = tab.uri;
        currentName = tab.name;
        isPyc = tab.isPyc;
        pycBytes = tab.pycBytes;
        if (isPyc) {
            setCodeText(L.get("pycNotice") + tab.name + L.get("pycRunHint"));
        } else {
            setCodeText(tab.text != null ? tab.text : "");
            int sel = Math.max(0, Math.min(tab.selection, code.getText().length()));
            code.setSelection(sel);
        }
        updateTitle();
        updateTabStrip();
        updateLineInfo();
        applyHighlight();
        updateFab();
        scheduleLint(250);
    }

    private void closeTab(EditorTab tab) {
        int index = tabs.indexOf(tab);
        if (index < 0) {
            return;
        }
        if (tabs.size() == 1) {
            tab.file = null;
            tab.uri = null;
            tab.name = null;
            tab.isPyc = false;
            tab.pycBytes = null;
            tab.text = "";
            tab.selection = 0;
            currentFile = null;
            currentUri = null;
            currentName = null;
            isPyc = false;
            pycBytes = null;
            resetUndoHistory();
            setCodeText("");
            updateTitle();
            updateTabStrip();
            updateLineInfo();
            applyHighlight();
            updateFab();
            scheduleLint(250);
            return;
        }
        tabs.remove(index);
        if (tab == activeTab) {
            activeTab = null;
            switchTab(tabs.get(Math.min(index, tabs.size() - 1)));
        } else {
            updateTabStrip();
        }
    }

    private void updateTabStrip() {
        if (tabStrip == null) {
            return;
        }
        tabStrip.removeAllViews();
        for (final EditorTab tab : tabs) {
            boolean selected = tab == activeTab;
            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(px(12), px(8), px(4), px(8));
            chip.setBackground(roundBg(selected ? theme.buttonBg : Color.TRANSPARENT, 8));
            chip.setClickable(true);
            chip.setOnClickListener(v -> switchTab(tab));
            TextView nameView = new TextView(this);
            nameView.setText(tab.name != null ? tab.name : L.get("untitled"));
            nameView.setTextSize(13);
            nameView.setMaxLines(1);
            nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            nameView.setMaxWidth(px(150));
            nameView.setTextColor(selected ? theme.accent : theme.text);
            if (selected) {
                nameView.setTypeface(Typeface.DEFAULT_BOLD);
            }
            chip.addView(nameView);
            TextView close = new TextView(this);
            close.setText("×");
            close.setTextSize(15);
            close.setTextColor(selected ? theme.accent : theme.labelText);
            close.setPadding(px(8), 0, px(6), 0);
            close.setClickable(true);
            close.setOnClickListener(v -> closeTab(tab));
            chip.addView(close);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = px(4);
            tabStrip.addView(chip, lp);
        }
    }

    private void openFile() {
        if (running) {
            toast(L.get("stopFirst"));
            return;
        }
        File[] files = scriptsDir.listFiles((dir, name) ->
                name.endsWith(".py") || name.endsWith(".pyc") || name.endsWith(".txt"));
        List<File> fileList = new ArrayList<>();
        if (files != null && files.length > 0) {
            Arrays.sort(files, Comparator.comparing(File::getName));
            fileList.addAll(Arrays.asList(files));
        }

        LinearLayout content = dialogContent();
        content.addView(dialogTitle(L.get("openTitle")));

        ScrollView scroll = new ScrollView(this);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.55f);
        int rows = fileList.size() + 1;
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.min(px(50) * rows, maxH)));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);

        final AlertDialog[] holder = new AlertDialog[1];
        for (File f : fileList) {
            boolean pyc = f.getName().endsWith(".pyc");
            list.addView(fileRow(f, pyc, holder));
        }
        File[] trashed = trashDir.listFiles();
        int trashCount = trashed != null ? trashed.length : 0;
        list.addView(menuRow(R.drawable.ic_clear,
                L.get("trash") + (trashCount > 0 ? " (" + trashCount + ")" : ""), () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    showTrashDialog();
                }));
        list.addView(menuRow(R.drawable.ic_device, L.get("openFromDevice"), () -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
            pickDeviceFile();
        }));
        content.addView(scroll);
        content.addView(buttonsRow(dialogButton(L.get("cancel"), theme.labelText, () -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        })));
        holder[0] = showCustomDialog(content);
    }

    private void openInternalFile(File file) {
        for (EditorTab tab : tabs) {
            if (file.equals(tab.file)) {
                switchTab(tab);
                return;
            }
        }
        if (file.getName().endsWith(".pyc")) {
            try {
                byte[] bytes = readBytes(new FileInputStream(file));
                openNewTab(file, null, file.getName(), true, bytes, null);
            } catch (Exception e) {
                toast(L.get("cannotOpen") + e.getMessage());
            }
        } else {
            openNewTab(file, null, file.getName(), false, null, readFile(file));
        }
    }

    private void pickDeviceFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_OPEN);
        } catch (Exception e) {
            toast(L.get("cannotOpen") + e.getMessage());
        }
    }

    private void saveFile() {
        if (isPyc) {
            toast(L.get("cannotSave") + currentName);
            return;
        }
        if (currentUri != null) {
            if (writeUri(currentUri, code.getText().toString())) {
                toast(L.get("saved") + (currentName != null ? currentName : ""));
            }
            return;
        }
        if (currentFile == null) {
            saveAs();
            return;
        }
        if (writeFile(currentFile, code.getText().toString())) {
            toast(L.get("saved") + currentFile.getName());
        }
    }

    private void saveAs() {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("saveAsTitle")));

        EditText nameBox = new EditText(this);
        nameBox.setSingleLine(true);
        nameBox.setTextColor(theme.text);
        nameBox.setHintTextColor(theme.hint);
        nameBox.setBackground(roundBg(theme.buttonBg, 8));
        nameBox.setPadding(px(12), px(10), px(12), px(10));
        String defaultName = currentName != null ? currentName
                : (currentFile != null ? currentFile.getName() : "main.py");
        nameBox.setText(defaultName);
        nameBox.setSelection(defaultName.length());
        layout.addView(nameBox);

        final AlertDialog[] holder = new AlertDialog[1];
        Button deviceBtn = dialogButton(L.get("saveToDevice"), theme.labelText, () -> {
            String name = normalizeFileName(nameBox.getText().toString().trim());
            if (holder[0] != null) {
                holder[0].dismiss();
            }
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_TITLE, name);
            try {
                startActivityForResult(intent, REQ_SAVE);
            } catch (Exception e) {
                toast(L.get("cannotSave") + e.getMessage());
            }
        });
        deviceBtn.setSingleLine(true);
        deviceBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams deviceLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        layout.addView(deviceBtn, deviceLp);

        Button cancelBtn = dialogButton(L.get("cancel"), theme.labelText, () -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        });
        cancelBtn.setSingleLine(true);
        Button saveBtn = dialogButton(L.get("save"), theme.accent, () -> {
            String raw = nameBox.getText().toString().trim();
            if (raw.isEmpty()) {
                return;
            }
            String name = normalizeFileName(raw);
            name = name.replaceAll("[^A-Za-z0-9_.-]", "_");
            File file = new File(scriptsDir, name);
            if (writeFile(file, code.getText().toString())) {
                currentFile = file;
                currentUri = null;
                currentName = name;
                isPyc = false;
                pycBytes = null;
                syncActiveTab();
                updateTitle();
                updateTabStrip();
                applyHighlight();
                updateFab();
                toast(L.get("saved") + file.getName());
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
            }
        });
        saveBtn.setSingleLine(true);
        layout.addView(buttonsRow(cancelBtn, saveBtn));
        holder[0] = showCustomDialog(layout);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_FONT) {
            try {
                byte[] bytes = readUriBytes(uri);
                if (bytes.length == 0) {
                    throw new Exception("empty file");
                }
                File dir = new File(getFilesDir(), "fonts");
                if (!dir.exists()) {
                    dir.mkdirs();
                }
                File out = new File(dir, "custom_font");
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(bytes);
                }
                Typeface tf = Typeface.createFromFile(out);
                if (tf == null) {
                    throw new Exception("bad typeface");
                }
                prefs.edit()
                        .putString(L.KEY_FONT, "custom")
                        .putString(L.KEY_CUSTOM_FONT, out.getAbsolutePath())
                        .apply();
                applyFont();
                if (settingsOverlay != null) {
                    rebuildSettings();
                }
                toast(L.get("fontApplied"));
            } catch (Exception e) {
                toast(L.get("fontBad"));
            }
        } else if (requestCode == REQ_OPEN) {
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) {
            }
            String name = queryName(uri);
            if (name == null) {
                name = uri.getLastPathSegment();
            }
            for (EditorTab tab : tabs) {
                if (uri.equals(tab.uri)) {
                    switchTab(tab);
                    return;
                }
            }
            if (name != null && name.endsWith(".pyc")) {
                byte[] bytes;
                try {
                    bytes = readUriBytes(uri);
                } catch (Exception e) {
                    toast(L.get("cannotOpen") + e.getMessage());
                    return;
                }
                openNewTab(null, uri, name, true, bytes, null);
            } else {
                String text;
                try {
                    text = new String(readUriBytes(uri), openCharset());
                } catch (Exception e) {
                    toast(L.get("cannotOpen") + e.getMessage());
                    return;
                }
                openNewTab(null, uri, name, false, null, text);
            }
        } else if (requestCode == REQ_PYVER) {
            final Uri archiveUri = uri;
            toast(L.get("pyArchiveUnpacking"));
            new Thread(() -> {
                File tmp = new File(getCacheDir(), "pyver_archive.tmp");
                try {
                    copyUriToFile(archiveUri, tmp);
                    File dir = new File(getFilesDir(), "pyver");
                    deleteRecursively(dir);
                    dir.mkdirs();
                    int count;
                    try {
                        count = Integer.parseInt(String.valueOf(Python.getInstance()
                                .getModule("pyide_runner")
                                .callAttr("extract_archive_file", tmp.getAbsolutePath(),
                                        dir.getAbsolutePath())));
                    } catch (Throwable err) {
                        throw new Exception(String.valueOf(err.getMessage()));
                    }
                    if (count <= 0) {
                        throw new Exception("empty archive");
                    }
                    String archiveName = queryName(archiveUri);
                    if (archiveName == null) {
                        archiveName = archiveUri.getLastPathSegment();
                    }
                    final String finalName = archiveName;
                    String archiveVer = archiveVersion(dir);
                    if (archiveVer.isEmpty()) {
                        archiveVer = versionFromName(finalName);
                    }
                    final String finalVer = archiveVer;
                    runOnUiThread(() -> {
                        prefs.edit().putString(L.KEY_PYARCHIVE_NAME, finalName)
                                .putString(L.KEY_PYARCHIVE_VERSION, finalVer).apply();
                        if (settingsOverlay != null) {
                            rebuildSettings();
                        }
                        toast(L.get("pyArchiveApplied"));
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> toast(L.get("pyArchiveBad")));
                } finally {
                    tmp.delete();
                }
            }, "pyide-pyver").start();
        } else if (requestCode == REQ_SAVE) {
            if (writeUri(uri, code.getText().toString())) {
                currentUri = uri;
                currentFile = null;
                currentName = queryName(uri);
                isPyc = false;
                pycBytes = null;
                syncActiveTab();
                updateTitle();
                updateTabStrip();
                toast(L.get("saved") + (currentName != null ? currentName : ""));
            }
        }
    }

    private String queryName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    return cursor.getString(index);
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private byte[] readUriBytes(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new Exception("stream is null");
            }
            return readBytes(in);
        }
    }

    private byte[] readBytes(InputStream in) throws Exception {
        try (InputStream stream = in) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = stream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toByteArray();
        }
    }

    private boolean writeUri(Uri uri, String text) {
        try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) {
                throw new Exception("stream is null");
            }
            out.write(text.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            toast(L.get("cannotSave") + e.getMessage());
            return false;
        }
    }

    // ---- Settings (fullscreen with tabs and search) ----

    private void showSettings() {
        if (settingsOverlay != null) {
            return;
        }
        dismissCompletion();
        final LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setBackgroundColor(theme.bg);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setElevation(px(16));
        overlay.setPadding(0, insetTop, 0, insetBottom);
        settingsOverlay = overlay;

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(theme.toolbar);
        header.setPadding(px(8), px(6), px(8), px(10));
        settingsHeader = header;

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_back);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setColorFilter(theme.text);
        back.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        back.setOnClickListener(v -> closeSettings());
        settingsBackView = back;
        top.addView(back, new LinearLayout.LayoutParams(px(44), px(44)));
        TextView title = new TextView(this);
        title.setText(L.get("settingsTitle"));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.text);
        title.setPadding(px(8), 0, 0, 0);
        top.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        settingsTitleView = title;
        header.addView(top);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setHint(L.get("searchSettings"));
        search.setTextColor(theme.text);
        search.setHintTextColor(theme.hint);
        search.setBackground(roundBg(theme.buttonBg, 10));
        search.setPadding(px(12), px(9), px(12), px(9));
        search.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        search.setText(settingsQuery);
        search.setSelection(search.getText().length());
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                settingsQuery = s.toString();
                rebuildSettings();
            }
        });
        settingsSearch = search;
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = px(8);
        header.addView(search, slp);
        overlay.addView(header);

        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsScroll.setBackgroundColor(theme.panel);
        settingsTabsRow = new LinearLayout(this);
        settingsTabsRow.setOrientation(LinearLayout.HORIZONTAL);
        settingsTabsRow.setPadding(px(8), px(8), px(8), px(8));
        tabsScroll.addView(settingsTabsRow);
        settingsTabsScroll = tabsScroll;
        overlay.addView(tabsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(theme.bg);
        settingsScroll = scroll;
        settingsBody = new LinearLayout(this);
        settingsBody.setOrientation(LinearLayout.VERTICAL);
        settingsBody.setPadding(px(12), px(8), px(12), px(24));
        scroll.addView(settingsBody);
        overlay.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rebuildSettings();
        animateIn(overlay);
    }

    private void closeSettings() {
        if (settingsOverlay == null) {
            return;
        }
        View view = settingsOverlay;
        settingsOverlay = null;
        settingsHeader = null;
        settingsTitleView = null;
        settingsBackView = null;
        settingsSearch = null;
        settingsTabsRow = null;
        settingsTabsScroll = null;
        settingsBody = null;
        settingsScroll = null;
        animateOut(view, () -> root.removeView(view));
        applyFont();
        updateTitle();
        updateFab();
    }

    private void applySettingsThemeColors() {
        if (settingsOverlay == null) {
            return;
        }
        settingsOverlay.setBackgroundColor(theme.bg);
        settingsHeader.setBackgroundColor(theme.toolbar);
        settingsTitleView.setTextColor(theme.text);
        if (settingsBackView != null) {
            settingsBackView.setColorFilter(theme.text);
        }
        settingsTitleView.setText(L.get("settingsTitle"));
        settingsSearch.setTextColor(theme.text);
        settingsSearch.setHintTextColor(theme.hint);
        settingsSearch.setHint(L.get("searchSettings"));
        settingsSearch.setBackground(roundBg(theme.buttonBg, 10));
        settingsTabsScroll.setBackgroundColor(theme.panel);
        if (settingsScroll != null) {
            settingsScroll.setBackgroundColor(theme.bg);
        }
    }

    private void rebuildSettings() {
        if (settingsOverlay == null) {
            return;
        }
        applySettingsThemeColors();
        String query = settingsQuery == null ? "" : settingsQuery.trim().toLowerCase();
        boolean searching = !query.isEmpty();
        settingsTabsScroll.setVisibility(searching ? View.GONE : View.VISIBLE);

        settingsTabsRow.removeAllViews();
        String[] tabKeys = {"general", "appearance", "editor", "run", "permissions", "network"};
        String[] tabNames = {L.get("tabGeneral"), L.get("tabAppearance"),
                L.get("tabEditor"), L.get("tabRun"), L.get("tabPermissions"),
                L.get("tabNetwork")};
        int[] tabIcons = {R.drawable.ic_settings, R.drawable.ic_font,
                R.drawable.ic_python, R.drawable.ic_terminal, R.drawable.ic_device,
                R.drawable.ic_network};
        for (int i = 0; i < tabKeys.length; i++) {
            final String key = tabKeys[i];
            boolean selected = key.equals(settingsTab);
            TextView chip = new TextView(this);
            chip.setText(tabNames[i]);
            chip.setTextSize(14);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(px(12), px(8), px(12), px(8));
            Drawable icon = getDrawable(tabIcons[i]).mutate();
            icon.setTint(selected ? theme.accent : theme.text);
            chip.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
            chip.setCompoundDrawablePadding(px(6));
            chip.setTextColor(selected ? theme.accent : theme.text);
            chip.setBackground(roundBg(selected ? theme.buttonBg : Color.TRANSPARENT, 18));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                settingsTab = key;
                if (!settingsQuery.isEmpty()) {
                    settingsQuery = "";
                    settingsSearch.setText("");
                } else {
                    rebuildSettings();
                    animateIn(settingsBody);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = px(6);
            settingsTabsRow.addView(chip, lp);
        }

        settingsBody.removeAllViews();
        List<SettingSpec> all = new ArrayList<>();
        all.add(new SettingSpec("general", L.get("tabGeneral"), L.get("language"),
                "language язык locale english русский en ru", buildLanguageControl()));
        all.add(new SettingSpec("general", L.get("tabGeneral"), L.get("showToasts"),
                "toast toasts уведомления всплывающие сообщения",
                buildCheckSetting(L.get("showToasts"), L.KEY_TOASTS, true)));
        all.add(new SettingSpec("general", L.get("tabGeneral"), L.get("menuItems"),
                "menu three dot items пункты меню три точки справка",
                settingBox(L.get("menuItems"), buildMenuToggleControl())));
        all.add(new SettingSpec("appearance", L.get("tabAppearance"), L.get("theme"),
                "theme тема dark light monokai dracula amoled mono industrial merbivore "
                        + "soft idle fingers gruvbox hard github тёмная светлая",
                buildThemeControl()));
        all.add(new SettingSpec("appearance", L.get("tabAppearance"), L.get("font"),
                "font шрифт ttf otf jetbrains source code hasklig nerd cascadia fira plex ubuntu monocraft roboto mono",
                buildFontControl()));
        if ("custom".equals(prefs.getString(L.KEY_FONT, "system"))) {
            all.add(new SettingSpec("appearance", L.get("tabAppearance"),
                    L.get("pickFont"), "custom font свой шрифт файл выбрать pick",
                    buildCustomFontControl()));
        }
        all.add(new SettingSpec("appearance", L.get("tabAppearance"), L.get("animations"),
                "animations animation transitions анимации переходы плавность отклик",
                buildCheckSetting(L.get("animations"), L.KEY_ANIMATIONS, true,
                        L.get("animationsHint"))));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("fontSize"),
                "font size шрифт размер кегль", buildFontSizeControl()));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("lineNumbers"),
                "line numbers номера строк нумерация",
                buildCheckSetting(L.get("lineNumbers"), L.KEY_LINE_NUMBERS, true)));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("lineNumbersPos"),
                "line numbers position номера строк расположение слева справа left right",
                buildLinePosControl()));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("autocomplete"),
                "autocomplete автодополнение подсказки",
                buildCheckSetting(L.get("autocomplete"), L.KEY_AUTOCOMPLETE, true)));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("autoPairs"),
                "auto pairs brackets quotes скобки кавычки автозакрытие",
                buildCheckSetting(L.get("autoPairs"), L.KEY_AUTO_PAIRS, true)));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("lintAuto"),
                "lint linter pyflakes линтер проверка код code automatically",
                buildCheckSetting(L.get("lintAuto"), L.KEY_LINT_AUTO, true)));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("showInvisible"),
                "invisible invisible characters show пробелы табуляция невидимые символы показать",
                buildCheckSetting(L.get("showInvisible"), L.KEY_SHOW_INVISIBLE, false)));
        all.add(new SettingSpec("editor", L.get("tabEditor"), L.get("encoding"),
                "encoding charset кодировка utf-8 utf8 gbk gb2312 открыть файл file",
                buildEncodingControl()));
        all.add(new SettingSpec("run", L.get("tabRun"), L.get("autosave"),
                "autosave автосохранение save сохранить запуск run",
                buildCheckSetting(L.get("autosave"), L.KEY_AUTOSAVE, true)));
        all.add(new SettingSpec("run", L.get("tabRun"), L.get("backgroundRun"),
                "background background run фон работать в фоне minimize свернуть",
                buildCheckSetting(L.get("backgroundRun"), L.KEY_BACKGROUND_RUN, false)));
        all.add(new SettingSpec("run", L.get("tabRun"), L.get("keepScreenOn"),
                "keep screen on display экран не выключать выполнение run",
                buildCheckSetting(L.get("keepScreenOn"), L.KEY_KEEP_SCREEN_ON, false)));
        all.add(new SettingSpec("run", L.get("tabRun"), L.get("pyArchive"),
                "python version archive архив версии python tar.gz",
                buildPyArchiveControl()));
        all.add(new SettingSpec("permissions", L.get("tabPermissions"), L.get("permCamera"),
                "permissions разрешения доступ камера фото видео музыка аудио bluetooth блютуз файлы all files camera photos audio",
                buildPermissionsControl()));
        all.add(new SettingSpec("network", L.get("tabNetwork"), L.get("updateSection"),
                "pyide update updates github обновление обновления проверить скачать patch патч",
                buildAppUpdateControl()));
        all.add(new SettingSpec("network", L.get("tabNetwork"), L.get("checkPipUpdates"),
                "pip update upgrade обновления обновить проверить pip",
                buildPipUpdateControl()));
        all.add(new SettingSpec("network", L.get("tabNetwork"), L.get("pypipSection"),
                "pypip helper update обновления помощник проверить обновить",
                buildPypipUpdateControl()));

        String lastSection = "";
        boolean any = false;
        for (SettingSpec spec : all) {
            if (searching) {
                String hay = (spec.sectionTitle + " " + spec.title + " " + spec.keywords)
                        .toLowerCase();
                if (!hay.contains(query)) {
                    continue;
                }
            } else if (!spec.sectionKey.equals(settingsTab)) {
                continue;
            }
            any = true;
            if (!spec.sectionKey.equals(lastSection)) {
                lastSection = spec.sectionKey;
                settingsBody.addView(sectionLabel(spec.sectionTitle));
            }
            settingsBody.addView(spec.view);
        }
        if (!any) {
            TextView empty = new TextView(this);
            empty.setText(L.get("noResults"));
            empty.setTextSize(15);
            empty.setTextColor(theme.labelText);
            empty.setPadding(px(4), px(24), px(4), px(4));
            settingsBody.addView(empty);
        }
    }

    private LinearLayout settingBox(String title, View control) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, px(4), 0, px(8));
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(14);
        label.setTextColor(theme.labelText);
        label.setPadding(0, 0, 0, px(2));
        box.addView(label);
        box.addView(control);
        return box;
    }

    private View buildLanguageControl() {
        String current = prefs.getString(L.KEY_LANG, L.defaultLang());
        RadioGroup group = new RadioGroup(this);
        String[] keys = {"en", "ru"};
        String[] names = {L.get("langEn"), L.get("langRu")};
        RadioButton[] buttons = new RadioButton[keys.length];
        for (int i = 0; i < keys.length; i++) {
            buttons[i] = radioButton(names[i], keys[i].equals(current), group);
            buttons[i].setTag(keys[i]);
        }
        group.setOnCheckedChangeListener((g, id) -> {
            for (RadioButton rb : buttons) {
                if (rb.getId() == id) {
                    String value = String.valueOf(rb.getTag());
                    if (!value.equals(prefs.getString(L.KEY_LANG, L.defaultLang()))) {
                        prefs.edit().putString(L.KEY_LANG, value).apply();
                        L.setLang(value);
                        applyLanguage();
                    }
                }
            }
            rebuildSettings();
        });
        return settingBox(L.get("language"), group);
    }

    private View buildThemeControl() {
        RadioGroup group = new RadioGroup(this);
        String[] keys = {"dark", "light", "monokai", "dracula", "amoled",
                "mono_industrial", "merbivore", "merbivore_soft", "idle_fingers",
                "gruvbox_dark_hard", "github_dark"};
        String[] names = {L.get("themeDark"), L.get("themeLight"),
                L.get("themeMonokai"), L.get("themeDracula"), L.get("themeAmoled"),
                L.get("themeMonoIndustrial"), L.get("themeMerbivore"),
                L.get("themeMerbivoreSoft"), L.get("themeIdleFingers"),
                L.get("themeGruvboxHard"), L.get("themeGithubDark")};
        RadioButton[] buttons = new RadioButton[keys.length];
        for (int i = 0; i < keys.length; i++) {
            buttons[i] = radioButton(names[i], keys[i].equals(theme.key), group);
            buttons[i].setTag(keys[i]);
        }
        group.setOnCheckedChangeListener((g, id) -> {
            for (RadioButton rb : buttons) {
                if (rb.getId() == id) {
                    String value = String.valueOf(rb.getTag());
                    prefs.edit().putString(L.KEY_THEME, value).apply();
                    theme = Theme.byKey(value);
                    applyTheme();
                }
            }
            rebuildSettings();
        });
        return settingBox(L.get("theme"), group);
    }

    private View buildFontControl() {
        String current = prefs.getString(L.KEY_FONT, "system");
        RadioGroup group = new RadioGroup(this);
        String[] keys = {"system", "jetbrains", "sourcecode",
                "jetbrains_nerd", "hasklig_nerd", "cascadia", "fira", "plex",
                "ubuntu", "robotomono", "monocraft", "custom"};
        String[] names = {L.get("fontSystem"), L.get("fontJetBrains"),
                L.get("fontSourceCode"), L.get("fontJetBrainsNerd"),
                L.get("fontHaskligNerd"), L.get("fontCascadia"),
                L.get("fontFira"), L.get("fontIbmPlex"),
                L.get("fontUbuntuMono"), L.get("fontRobotoMono"),
                L.get("fontMonocraft"), L.get("fontCustom")};
        RadioButton[] buttons = new RadioButton[keys.length];
        for (int i = 0; i < keys.length; i++) {
            buttons[i] = radioButton(names[i], keys[i].equals(current), group);
            buttons[i].setTag(keys[i]);
            buttons[i].setTypeface(typefaceForKey(keys[i]));
            buttons[i].setTextSize(16);
        }
        group.setOnCheckedChangeListener((g, id) -> {
            for (RadioButton rb : buttons) {
                if (rb.getId() == id) {
                    String value = String.valueOf(rb.getTag());
                    prefs.edit().putString(L.KEY_FONT, value).apply();
                    applyFont();
                }
            }
            rebuildSettings();
        });
        return settingBox(L.get("font"), group);
    }

    private View buildCustomFontControl() {
        String path = prefs.getString(L.KEY_CUSTOM_FONT, null);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (path != null) {
            TextView info = new TextView(this);
            info.setText(L.get("fontCustomCurrent") + new File(path).getName());
            info.setTextSize(13);
            info.setTextColor(theme.labelText);
            info.setPadding(0, 0, 0, px(6));
            box.addView(info);
        }
        Button pick = dialogButton(L.get("pickFont"), theme.accent, this::pickCustomFont);
        box.addView(pick);
        return settingBox(L.get("pickFont"), box);
    }

    private View buildFontSizeControl() {
        int current = fontSize();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, px(4), 0, px(8));
        final TextView value = new TextView(this);
        value.setText(L.get("fontSize") + ": " + current);
        value.setTextSize(15);
        value.setTextColor(theme.text);
        box.addView(value);
        SeekBar bar = new SeekBar(this);
        bar.setMax(36 - 8);
        bar.setProgress(current - 8);
        bar.setProgressTintList(ColorStateList.valueOf(theme.accent));
        bar.setThumbTintList(ColorStateList.valueOf(theme.accent));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int size = 8 + progress;
                value.setText(L.get("fontSize") + ": " + size);
                if (fromUser) {
                    prefs.edit().putInt(L.KEY_FONT_SIZE, size).apply();
                    applyFontSize();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        box.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private View buildCheckSetting(String title, String key, boolean defValue) {
        return buildCheckSetting(title, key, defValue,
                L.KEY_SHOW_INVISIBLE.equals(key) ? L.get("showInvisibleHint") : null);
    }

    private View buildCheckSetting(String title, String key, boolean defValue, String hintText) {
        CheckBox box = new CheckBox(this);
        box.setText(title);
        box.setTextSize(15);
        box.setTextColor(theme.text);
        box.setButtonTintList(ColorStateList.valueOf(theme.accent));
        box.setChecked(prefs.getBoolean(key, defValue));
        box.setPadding(px(4), px(8), px(4), px(8));
        box.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean(key, isChecked).apply();
            if (L.KEY_AUTOCOMPLETE.equals(key) && !isChecked) {
                dismissCompletion();
            }
            if (L.KEY_LINE_NUMBERS.equals(key)) {
                applyLineNumbers();
            }
            if (L.KEY_LINT_AUTO.equals(key)) {
                if (isChecked) {
                    scheduleLint(200);
                } else {
                    lintHandler.removeCallbacks(lintTask);
                    lintGeneration++;
                    lintResult = "";
                    updateLintStatusUi();
                }
            }
            if (L.KEY_BACKGROUND_RUN.equals(key)) {
                if (isChecked && running) {
                    ensureNotificationPermission();
                    RunService.start(MainActivity.this);
                } else if (!isChecked) {
                    RunService.stop(MainActivity.this);
                }
            }
            if (L.KEY_SHOW_INVISIBLE.equals(key)) {
                applyLineNumbers();
            }
            if (L.KEY_KEEP_SCREEN_ON.equals(key) && running) {
                setKeepScreenOn(isChecked);
            }
        });
        if (hintText != null) {
            TextView hint = new TextView(this);
            hint.setText(hintText);
            hint.setTextSize(12);
            hint.setTextColor(theme.labelText);
            hint.setPadding(px(30), 0, 0, px(4));
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.addView(box);
            wrap.addView(hint);
            return wrap;
        }
        return box;
    }

    private void setKeepScreenOn(boolean on) {
        if (on) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private View buildEncodingControl() {
        String current = prefs.getString(L.KEY_ENCODING, "utf-8");
        RadioGroup group = new RadioGroup(this);
        String[] keys = {"utf-8", "gbk", "gb2312"};
        String[] names = {"UTF-8", "GBK", "GB2312"};
        RadioButton[] buttons = new RadioButton[keys.length];
        for (int i = 0; i < keys.length; i++) {
            buttons[i] = radioButton(names[i], keys[i].equals(current), group);
            buttons[i].setTag(keys[i]);
        }
        group.setOnCheckedChangeListener((g, id) -> {
            for (RadioButton rb : buttons) {
                if (rb.getId() == id) {
                    prefs.edit().putString(L.KEY_ENCODING,
                            String.valueOf(rb.getTag())).apply();
                }
            }
        });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(group);
        TextView hint = new TextView(this);
        hint.setText(L.get("encodingHint"));
        hint.setTextSize(12);
        hint.setTextColor(theme.labelText);
        hint.setPadding(px(4), 0, 0, px(4));
        box.addView(hint);
        return settingBox(L.get("encoding"), box);
    }

    // ---- File delete ----

    private View fileRow(final File f, boolean pyc, final AlertDialog[] holder) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = menuRow(pyc ? R.drawable.ic_binary : R.drawable.ic_file,
                f.getName(), () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    openInternalFile(f);
                });
        row.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView del = new TextView(this);
        del.setText("✕");
        del.setTextSize(18);
        del.setTextColor(theme.labelText);
        del.setPadding(px(12), px(10), px(12), px(10));
        del.setBackgroundResource(R.drawable.row_bg);
        del.setClickable(true);
        del.setContentDescription(L.get("deleteFile"));
        del.setContentDescription(L.get("deleteFile"));
        del.setOnClickListener(v -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
            moveToTrash(f);
        });
        row.addView(del);
        return row;
    }

    private boolean moveFile(File from, File to) {
        if (from.renameTo(to)) {
            return true;
        }
        try (InputStream in = new FileInputStream(from);
             OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return from.delete();
        } catch (Exception e) {
            return false;
        }
    }

    private void moveToTrash(File f) {
        if (running) {
            toast(L.get("stopFirst"));
            return;
        }
        for (EditorTab tab : new ArrayList<>(tabs)) {
            if (f.equals(tab.file)) {
                closeTab(tab);
                break;
            }
        }
        if (!trashDir.exists()) {
            trashDir.mkdirs();
        }
        File dest = new File(trashDir, System.currentTimeMillis() + "_" + f.getName());
        if (!f.exists() || !moveFile(f, dest)) {
            toast(L.get("deleteFailed") + f.getName());
            return;
        }
        toast(L.get("movedToTrash") + f.getName());
        updateFab();
        updateLineInfo();
    }

    private static String trashOriginalName(String name) {
        int i = name.indexOf('_');
        return i >= 0 && i + 1 < name.length() ? name.substring(i + 1) : name;
    }

    private static File uniqueTarget(File dir, String name) {
        File target = new File(dir, name);
        if (!target.exists()) {
            return target;
        }
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; i < 10000; i++) {
            target = new File(dir, base + "_" + i + ext);
            if (!target.exists()) {
                return target;
            }
        }
        return new File(dir, System.currentTimeMillis() + "_" + name);
    }

    private void showTrashDialog() {
        File[] trashed = trashDir.listFiles();
        if (trashed == null || trashed.length == 0) {
            toast(L.get("trashEmpty"));
            return;
        }
        final List<File> items = new ArrayList<>(Arrays.asList(trashed));
        items.sort((a, b) -> b.getName().compareTo(a.getName()));
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("trashTitle")));
        ScrollView scroll = new ScrollView(this);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.5f);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(px(50) * (items.size() + 1), maxH)));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        final AlertDialog[] holder = new AlertDialog[1];
        for (final File f : items) {
            final String original = trashOriginalName(f.getName());
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = menuRow(R.drawable.ic_file, original, () -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                restoreFromTrash(f);
            });
            row.addView(name, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = new TextView(this);
            del.setText("✕");
            del.setTextSize(18);
            del.setTextColor(theme.labelText);
            del.setPadding(px(12), px(10), px(12), px(10));
            del.setBackgroundResource(R.drawable.row_bg);
            del.setClickable(true);
            del.setContentDescription(L.get("deletePermanently"));
            del.setOnClickListener(v -> confirmPermanentDelete(f, holder[0]));
            row.addView(del);
            list.addView(row);
        }
        layout.addView(scroll);
        layout.addView(buttonsRow(
                dialogButton(L.get("emptyTrash"), 0xFFE53935,
                        () -> confirmEmptyTrash(holder[0])),
                dialogButton(L.get("close"), theme.accent, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                })));
        holder[0] = showCustomDialog(layout);
    }

    private void restoreFromTrash(File f) {
        if (running) {
            toast(L.get("stopFirst"));
            return;
        }
        String name = trashOriginalName(f.getName());
        File target = uniqueTarget(scriptsDir, name);
        if (!moveFile(f, target)) {
            toast(L.get("restoreFailed") + name);
            return;
        }
        toast(L.get("restored") + target.getName());
    }

    private void confirmPermanentDelete(final File f, final AlertDialog parent) {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("deletePermanentlyTitle")));
        TextView msg = new TextView(this);
        msg.setText(trashOriginalName(f.getName()));
        msg.setTextSize(15);
        msg.setTextColor(theme.text);
        msg.setPadding(0, 0, 0, px(6));
        layout.addView(msg);
        final AlertDialog[] holder = new AlertDialog[1];
        layout.addView(buttonsRow(
                dialogButton(L.get("cancel"), theme.labelText, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }),
                dialogButton(L.get("deletePermanently"), 0xFFE53935, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    if (parent != null) {
                        parent.dismiss();
                    }
                    if (f.exists() && !f.delete()) {
                        toast(L.get("deleteFailed") + f.getName());
                    } else {
                        toast(L.get("deleted") + trashOriginalName(f.getName()));
                    }
                })));
        holder[0] = showCustomDialog(layout);
    }

    private void confirmEmptyTrash(final AlertDialog parent) {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("emptyTrashTitle")));
        TextView msg = new TextView(this);
        msg.setText(L.get("emptyTrashText"));
        msg.setTextSize(15);
        msg.setTextColor(theme.text);
        msg.setPadding(0, 0, 0, px(6));
        layout.addView(msg);
        final AlertDialog[] holder = new AlertDialog[1];
        layout.addView(buttonsRow(
                dialogButton(L.get("cancel"), theme.labelText, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }),
                dialogButton(L.get("emptyTrash"), 0xFFE53935, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    if (parent != null) {
                        parent.dismiss();
                    }
                    File[] trashed = trashDir.listFiles();
                    if (trashed != null) {
                        for (File t : trashed) {
                            t.delete();
                        }
                    }
                    toast(L.get("trashEmptied"));
                })));
        holder[0] = showCustomDialog(layout);
    }

    // ---- Go to line ----

    private void showGoToLine() {
        dismissCompletion();
        int offset = Math.max(0, code.getSelectionStart());
        int line = 1;
        int column = 1;
        Layout layout = code.getLayout();
        if (layout != null) {
            line = layout.getLineForOffset(Math.min(offset, code.getText().length())) + 1;
            column = offset - layout.getLineStart(line - 1) + 1;
        }
        LinearLayout layoutBox = dialogContent();
        layoutBox.addView(dialogTitle(L.get("gotoLineTitle")));
        TextView lineLabel = sectionLabel(L.get("gotoLineLabel"));
        layoutBox.addView(lineLabel);
        final EditText lineBox = styledInput("1", String.valueOf(line));
        lineBox.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        layoutBox.addView(lineBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView colLabel = sectionLabel(L.get("gotoLineColumn"));
        layoutBox.addView(colLabel);
        final EditText colBox = styledInput("1", String.valueOf(column));
        colBox.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        layoutBox.addView(colBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final AlertDialog[] holder = new AlertDialog[1];
        final int initLine = line;
        final int initCol = column;
        layoutBox.addView(buttonsRow(
                dialogButton(L.get("cancel"), theme.labelText, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }),
                dialogButton(L.get("ok"), theme.accent, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    int wantLine = initLine;
                    int wantCol = initCol;
                    try {
                        wantLine = Integer.parseInt(lineBox.getText().toString().trim());
                    } catch (Exception ignored) {
                    }
                    try {
                        String colText = colBox.getText().toString().trim();
                        if (!colText.isEmpty()) {
                            wantCol = Integer.parseInt(colText);
                        }
                    } catch (Exception ignored) {
                    }
                    goToLine(wantLine, wantCol);
                })));
        holder[0] = showCustomDialog(layoutBox);
    }

    private void goToLine(int line, int column) {
        Editable text = code.getText();
        Layout layout = code.getLayout();
        if (text == null || layout == null || layout.getLineCount() == 0) {
            return;
        }
        int targetLine = Math.max(1, Math.min(line, layout.getLineCount()));
        int start = layout.getLineStart(targetLine - 1);
        int end = layout.getLineEnd(targetLine - 1);
        int lineEnd = end;
        if (lineEnd > start && lineEnd <= text.length()
                && text.charAt(lineEnd - 1) == '\n') {
            lineEnd--;
        }
        int target = start + Math.max(0, column - 1);
        target = Math.max(start, Math.min(target, lineEnd));
        code.requestFocus();
        code.setSelection(target);
        int y = layout.getLineTop(targetLine - 1);
        code.scrollTo(0, Math.max(0, y - code.getHeight() / 3));
        updateLineInfo();
        highlightHandler.removeCallbacks(highlightTask);
        highlightHandler.postDelayed(highlightTask, 80);
    }

    // ---- Find and replace ----

    private View buildMenuToggleControl() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, px(2), 0, px(4));
        for (final String key : MENU_ITEM_KEYS) {
            CheckBox cb = new CheckBox(this);
            cb.setText(L.get(key));
            cb.setTextSize(15);
            cb.setTextColor(theme.text);
            cb.setButtonTintList(ColorStateList.valueOf(theme.accent));
            cb.setPadding(px(4), px(2), px(4), px(2));
            cb.setChecked(menuItemEnabled(key));
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!isChecked) {
                    boolean anyOther = false;
                    for (String other : MENU_ITEM_KEYS) {
                        if (!other.equals(key) && menuItemEnabled(other)) {
                            anyOther = true;
                            break;
                        }
                    }
                    if (!anyOther) {
                        buttonView.setChecked(true);
                        toast(L.get("menuMinOne"));
                        return;
                    }
                }
                setMenuItemEnabled(key, isChecked);
            });
            box.addView(cb);
        }
        return box;
    }

    private EditText styledInput(String hint, String value) {
        EditText box = new EditText(this);
        box.setSingleLine(true);
        box.setTextColor(theme.text);
        box.setHintTextColor(theme.hint);
        box.setBackground(roundBg(theme.buttonBg, 8));
        box.setPadding(px(12), px(10), px(12), px(10));
        box.setHint(hint);
        if (value != null) {
            box.setText(value);
            box.setSelection(value.length());
        }
        return box;
    }

    private void showFindReplace() {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("findReplace")));
        final EditText findBox = styledInput(L.get("find"), null);
        layout.addView(findBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final EditText replaceBox = styledInput(L.get("replaceWith"), null);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = px(8);
        layout.addView(replaceBox, rlp);
        final CheckBox caseBox = new CheckBox(this);
        caseBox.setText(L.get("caseSensitive"));
        caseBox.setTextSize(14);
        caseBox.setTextColor(theme.text);
        caseBox.setButtonTintList(ColorStateList.valueOf(theme.accent));
        caseBox.setPadding(px(4), px(6), px(4), px(2));
        layout.addView(caseBox);

        final Runnable[] doFindRef = new Runnable[1];
        final AlertDialog[] holder = new AlertDialog[1];
        doFindRef[0] = () -> {
            Editable text = code.getText();
            String query = findBox.getText().toString();
            if (text == null || query.isEmpty()) {
                return;
            }
            String hay = text.toString();
            String cmpHay = caseBox.isChecked() ? hay : hay.toLowerCase(Locale.ROOT);
            String cmpNeedle = caseBox.isChecked() ? query : query.toLowerCase(Locale.ROOT);
            int selStart = Math.max(0, code.getSelectionStart());
            int selEnd = Math.max(0, code.getSelectionEnd());
            int from = selEnd > selStart ? selEnd : selStart;
            int index = cmpHay.indexOf(cmpNeedle, from);
            if (index < 0 && from > 0) {
                index = cmpHay.indexOf(cmpNeedle, 0);
            }
            if (index < 0) {
                toast(L.get("notFound"));
                return;
            }
            code.requestFocus();
            code.setSelection(index, index + query.length());
            if (code.getLayout() != null) {
                int line = code.getLayout().getLineForOffset(index);
                int y = code.getLayout().getLineTop(line);
                code.scrollTo(0, Math.max(0, y - code.getHeight() / 3));
            }
        };
        final Runnable replaceOne = () -> {
            Editable editable = code.getText();
            String query = findBox.getText().toString();
            if (editable == null || query.isEmpty()) {
                return;
            }
            int start = code.getSelectionStart();
            int end = code.getSelectionEnd();
            if (start < 0 || end < 0 || start == end) {
                doFindRef[0].run();
                return;
            }
            if (start > end) {
                int tmp = start;
                start = end;
                end = tmp;
            }
            String selected = editable.subSequence(start, end).toString();
            boolean same = caseBox.isChecked() ? selected.equals(query)
                    : selected.equalsIgnoreCase(query);
            if (!same) {
                doFindRef[0].run();
                return;
            }
            String replacement = replaceBox.getText().toString();
            programmaticEdit = true;
            try {
                editable.replace(start, end, replacement);
                code.setSelection(Math.min(start + replacement.length(), editable.length()));
            } finally {
                programmaticEdit = false;
            }
            doFindRef[0].run();
        };
        final Runnable replaceAll = () -> {
            Editable editable = code.getText();
            String query = findBox.getText().toString();
            if (editable == null || query.isEmpty()) {
                return;
            }
            String hay = editable.toString();
            boolean cs = caseBox.isChecked();
            String cmpHay = cs ? hay : hay.toLowerCase(Locale.ROOT);
            String cmpNeedle = cs ? query : query.toLowerCase(Locale.ROOT);
            String replacement = replaceBox.getText().toString();
            StringBuilder sb = new StringBuilder();
            int pos = 0;
            int count = 0;
            while (true) {
                int idx = cmpHay.indexOf(cmpNeedle, pos);
                if (idx < 0) {
                    break;
                }
                sb.append(hay, pos, idx).append(replacement);
                pos = idx + cmpNeedle.length();
                count++;
            }
            sb.append(hay.substring(pos));
            if (count == 0) {
                toast(L.get("notFound"));
                return;
            }
            programmaticEdit = true;
            try {
                editable.replace(0, editable.length(), sb.toString());
            } finally {
                programmaticEdit = false;
            }
            toast(L.get("replacedN") + count);
        };
        layout.addView(buttonsRow(
                dialogButton(L.get("replace"), theme.accent, replaceOne),
                dialogButton(L.get("replaceAll"), theme.accent, replaceAll)));
        layout.addView(buttonsRow(
                dialogButton(L.get("cancel"), theme.labelText, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }),
                dialogButton(L.get("find"), theme.accent, doFindRef[0])));
        holder[0] = showCustomDialog(layout);
    }

    // ---- Help ----

    private void showHelp() {
        if (helpOverlay != null) {
            return;
        }
        dismissCompletion();
        final LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setBackgroundColor(theme.bg);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setElevation(px(16));
        overlay.setPadding(0, insetTop, 0, insetBottom);
        helpOverlay = overlay;

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(theme.toolbar);
        header.setPadding(px(8), px(6), px(8), px(10));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_back);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setColorFilter(theme.text);
        back.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        back.setOnClickListener(v -> closeHelp());
        top.addView(back, new LinearLayout.LayoutParams(px(44), px(44)));
        TextView title = new TextView(this);
        title.setText(L.get("helpTitle"));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.text);
        title.setPadding(px(8), 0, 0, 0);
        top.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(top);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setHint(L.get("helpSearchHint"));
        search.setTextColor(theme.text);
        search.setHintTextColor(theme.hint);
        search.setBackground(roundBg(theme.buttonBg, 10));
        search.setPadding(px(12), px(9), px(12), px(9));
        search.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        search.setText(helpQuery);
        search.setSelection(search.getText().length());
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                helpQuery = s.toString();
                rebuildHelp();
            }
        });
        helpSearch = search;
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = px(8);
        header.addView(search, slp);
        overlay.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsScroll.setBackgroundColor(theme.panel);
        helpTabsRow = new LinearLayout(this);
        helpTabsRow.setOrientation(LinearLayout.HORIZONTAL);
        helpTabsRow.setPadding(px(8), px(8), px(8), px(8));
        tabsScroll.addView(helpTabsRow);
        helpTabsScroll = tabsScroll;
        overlay.addView(tabsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(theme.bg);
        helpScroll = scroll;
        helpBody = new LinearLayout(this);
        helpBody.setOrientation(LinearLayout.VERTICAL);
        helpBody.setPadding(px(16), px(12), px(16), px(28));
        scroll.addView(helpBody);
        overlay.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rebuildHelp();
        animateIn(overlay);
    }

    private void closeHelp() {
        if (helpOverlay == null) {
            return;
        }
        View view = helpOverlay;
        helpOverlay = null;
        helpBody = null;
        helpTabsRow = null;
        helpTabsScroll = null;
        helpScroll = null;
        helpSearch = null;
        helpQuery = "";
        animateOut(view, () -> root.removeView(view));
    }

    private CharSequence highlightHelpTokens(String line, String[] tokens) {
        SpannableString span = new SpannableString(line);
        String low = line.toLowerCase(Locale.ROOT);
        for (String t : tokens) {
            if (t.isEmpty()) {
                continue;
            }
            int from = 0;
            while (true) {
                int idx = low.indexOf(t, from);
                if (idx < 0) {
                    break;
                }
                span.setSpan(new ForegroundColorSpan(theme.accent), idx,
                        idx + t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                span.setSpan(new StyleSpan(Typeface.BOLD), idx,
                        idx + t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                from = idx + t.length();
            }
        }
        return span;
    }

    private void rebuildHelp() {
        if (helpOverlay == null) {
            return;
        }
        String[] keys = {"basics", "files", "editor", "menu", "modes", "pip",
                "settings", "background", "updates", "desktop"};
        String[] names = {L.get("helpSecBasics"), L.get("helpSecFiles"),
                L.get("helpSecEditor"), L.get("helpSecMenu"), L.get("helpSecModes"),
                L.get("helpSecPip"), L.get("helpSecSettings"), L.get("helpSecBackground"),
                L.get("helpSecUpdates"), L.get("helpSecDesktop")};
        String[] bodies = {L.get("helpBasics"), L.get("helpFiles"), L.get("helpEditor"),
                L.get("helpMenu"), L.get("helpModes"), L.get("helpPip"),
                L.get("helpSettings"), L.get("helpBackground"), L.get("helpUpdates"),
                L.get("helpDesktop")};
        String query = helpQuery == null ? "" : helpQuery.trim().toLowerCase(Locale.ROOT);
        boolean searching = !query.isEmpty();
        helpTabsScroll.setVisibility(searching ? View.GONE : View.VISIBLE);
        helpTabsRow.removeAllViews();
        int selectedIndex = 0;
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            boolean selected = key.equals(helpTab);
            if (selected) {
                selectedIndex = i;
            }
            TextView chip = new TextView(this);
            chip.setText(names[i]);
            chip.setTextSize(14);
            chip.setPadding(px(12), px(8), px(12), px(8));
            chip.setTextColor(selected ? theme.accent : theme.text);
            chip.setBackground(roundBg(selected ? theme.buttonBg : Color.TRANSPARENT, 18));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                helpTab = key;
                if (!helpQuery.isEmpty() && helpSearch != null) {
                    helpSearch.setText("");
                } else {
                    rebuildHelp();
                    animateIn(helpBody);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = px(6);
            helpTabsRow.addView(chip, lp);
        }
        helpBody.removeAllViews();
        if (!searching) {
            TextView text = new TextView(this);
            text.setText(bodies[selectedIndex]);
            text.setTextSize(15);
            text.setTextColor(theme.text);
            text.setLineSpacing(px(3), 1f);
            helpBody.addView(text);
            helpScroll.scrollTo(0, 0);
            return;
        }
        String[] tokens = query.split("\\s+");
        final List<Integer> hits = new ArrayList<>();
        final int[] scores = new int[keys.length];
        for (int i = 0; i < keys.length; i++) {
            String hay = (names[i] + "\n" + bodies[i]).toLowerCase(Locale.ROOT);
            boolean all = true;
            int count = 0;
            for (String t : tokens) {
                if (t.isEmpty()) {
                    continue;
                }
                int found = 0;
                int pos = 0;
                while ((pos = hay.indexOf(t, pos)) >= 0) {
                    found++;
                    pos += t.length();
                }
                if (found == 0) {
                    all = false;
                    break;
                }
                count += found;
            }
            if (all) {
                hits.add(i);
                scores[i] = count;
            }
        }
        Collections.sort(hits, (a, b) -> scores[b] - scores[a]);
        if (hits.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(L.get("noResults"));
            empty.setTextSize(15);
            empty.setTextColor(theme.labelText);
            empty.setPadding(px(4), px(24), px(4), px(4));
            helpBody.addView(empty);
        }
        for (final int idx : hits) {
            TextView head = new TextView(this);
            head.setText(names[idx]);
            head.setTextSize(16);
            head.setTypeface(Typeface.DEFAULT_BOLD);
            head.setTextColor(theme.accent);
            head.setPadding(px(4), px(14), px(4), px(6));
            head.setClickable(true);
            head.setOnClickListener(v -> {
                helpTab = keys[idx];
                if (helpSearch != null) {
                    helpSearch.setText("");
                }
            });
            helpBody.addView(head);
            String[] lines = bodies[idx].split("\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String low = trimmed.toLowerCase(Locale.ROOT);
                boolean hit = false;
                for (String t : tokens) {
                    if (!t.isEmpty() && low.contains(t)) {
                        hit = true;
                        break;
                    }
                }
                if (!hit) {
                    continue;
                }
                TextView row = new TextView(this);
                row.setText(highlightHelpTokens(trimmed, tokens));
                row.setTextSize(14);
                row.setTextColor(theme.text);
                row.setLineSpacing(px(2), 1f);
                row.setPadding(px(12), px(9), px(12), px(9));
                row.setBackground(roundBg(theme.panel, 12));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = px(4);
                helpBody.addView(row, rlp);
            }
        }
        helpScroll.scrollTo(0, 0);
    }

    // ---- Linter and formatter ----

    private void scheduleLint(long delay) {
        lintHandler.removeCallbacks(lintTask);
        if (!prefs.getBoolean(L.KEY_LINT_AUTO, true)) {
            return;
        }
        if (mode != MODE_CODE || isPyc || isPlainFile()) {
            return;
        }
        lintHandler.postDelayed(lintTask, delay);
    }

    private void updateLintVisibility() {
        boolean editorVisible = mode == MODE_CODE && !showOutput;
        boolean showRow = editorVisible && !isPyc;
        boolean showLint = showRow && !isPlainFile()
                && prefs.getBoolean(L.KEY_LINT_AUTO, true);
        if (statusRow != null) {
            statusRow.setVisibility(showRow ? View.VISIBLE : View.GONE);
        }
        lintStatus.setVisibility(showLint ? View.VISIBLE : View.GONE);
        if (showRow) {
            updateCursorStatus();
        }
    }

    private void runLintNow() {
        if (!prefs.getBoolean(L.KEY_LINT_AUTO, true)
                || mode != MODE_CODE || isPyc || isPlainFile()) {
            updateLintVisibility();
            return;
        }
        final String source = code.getText().toString();
        final String name = currentName != null ? currentName : "untitled.py";
        final int generation = ++lintGeneration;
        if (source.trim().isEmpty()) {
            lintResult = "";
            updateLintStatusUi();
            return;
        }
        new Thread(() -> {
            String result;
            try {
                result = String.valueOf(Python.getInstance().getModule("pyide_runner")
                        .callAttr("lint_code", source, name));
            } catch (Throwable err) {
                result = L.get("lintFailed") + err.getMessage();
            }
            final String textResult = result == null || "null".equals(result) ? "" : result;
            runOnUiThread(() -> {
                if (generation != lintGeneration) {
                    return;
                }
                lintResult = textResult;
                updateLintStatusUi();
            });
        }, "pyide-lint").start();
    }

    private void updateLintStatusUi() {
        updateLintVisibility();
        if (lintStatus.getVisibility() != View.VISIBLE) {
            return;
        }
        if (lintResult == null || lintResult.isEmpty()) {
            lintStatus.setText(L.get("lintStatusOk"));
            lintStatus.setTextColor(theme.labelText);
            return;
        }
        int count = 0;
        String first = null;
        for (String line : lintResult.split("\n")) {
            if (!line.isEmpty() && !line.startsWith(" ")) {
                count++;
                if (first == null) {
                    first = line;
                }
            }
        }
        if (first == null) {
            first = lintResult.split("\n")[0];
        }
        String shortMsg = first;
        Matcher m = Pattern.compile("^.*?:(\\d+)(?::\\d+)?:\\s*(.+)$").matcher(first);
        if (m.matches()) {
            shortMsg = "L" + m.group(1) + ": " + m.group(2);
        }
        if (shortMsg.length() <= 60) {
            String line = L.get("lintShort") + " " + shortMsg;
            if (count > 1) {
                line += "  +" + (count - 1);
            }
            lintStatus.setText(line);
        } else {
            lintStatus.setText(L.get("lintShort") + " " + count + " — " + L.get("lintTap"));
        }
        lintStatus.setTextColor(0xFFFFB74D);
    }

    private void showLintResult(String result) {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("lintTitle")));
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.45f)));
        TextView textView = new TextView(this);
        textView.setText(result.isEmpty() ? L.get("lintOk") : result);
        textView.setTextSize(13);
        textView.setTypeface(Typeface.MONOSPACE);
        textView.setTextColor(theme.text);
        textView.setPadding(px(4), px(4), px(4), px(4));
        scroll.addView(textView);
        layout.addView(scroll);
        final AlertDialog[] holder = new AlertDialog[1];
        layout.addView(buttonsRow(dialogButton(L.get("close"), theme.accent, () -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        })));
        holder[0] = showCustomDialog(layout);
    }

    private void formatCode() {
        if (running) {
            toast(L.get("stopFirst"));
            return;
        }
        if (isPyc || isPlainFile()) {
            return;
        }
        final String source = code.getText().toString();
        new Thread(() -> {
            try {
                String formatted = String.valueOf(Python.getInstance().getModule("pyide_runner")
                        .callAttr("format_code", source));
                if (formatted == null || "null".equals(formatted)) {
                    return;
                }
                final String result = formatted;
                runOnUiThread(() -> {
                    int sel = Math.max(0, code.getSelectionStart());
                    pushManualUndo();
                    setCodeText(result);
                    int len = code.getText().length();
                    code.setSelection(Math.min(sel, len));
                    saveCurrentTabState();
                    highlightHandler.removeCallbacks(highlightTask);
                    highlightHandler.postDelayed(highlightTask, 160);
                    scheduleLint(400);
                    toast(L.get("formatted"));
                });
            } catch (Throwable err) {
                final String msg = String.valueOf(err.getMessage());
                runOnUiThread(() -> toast(L.get("formatFailed") + msg));
            }
        }, "pyide-format").start();
    }

    // ---- Line number position and Python archive settings ----

    private View buildLinePosControl() {
        String current = prefs.getString(L.KEY_LINE_NUM_POS, "left");
        RadioGroup group = new RadioGroup(this);
        String[] keys = {"left", "right"};
        String[] names = {L.get("linePosLeft"), L.get("linePosRight")};
        RadioButton[] buttons = new RadioButton[keys.length];
        for (int i = 0; i < keys.length; i++) {
            buttons[i] = radioButton(names[i], keys[i].equals(current), group);
            buttons[i].setTag(keys[i]);
        }
        group.setOnCheckedChangeListener((g, id) -> {
            for (RadioButton rb : buttons) {
                if (rb.getId() == id) {
                    prefs.edit().putString(L.KEY_LINE_NUM_POS,
                            String.valueOf(rb.getTag())).apply();
                    applyLineNumbers();
                }
            }
        });
        return settingBox(L.get("lineNumbersPos"), group);
    }

    private boolean permGranted(String permission) {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean allFilesGranted() {
        return Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
    }

    private boolean bluetoothGranted() {
        if (Build.VERSION.SDK_INT >= 31) {
            return permGranted(Manifest.permission.BLUETOOTH_CONNECT)
                    && permGranted(Manifest.permission.BLUETOOTH_SCAN);
        }
        return permGranted(Manifest.permission.BLUETOOTH);
    }

    private boolean photosGranted() {
        if (Build.VERSION.SDK_INT >= 33) {
            return permGranted(Manifest.permission.READ_MEDIA_IMAGES)
                    && permGranted(Manifest.permission.READ_MEDIA_VIDEO);
        }
        return permGranted(Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    private boolean audioGranted() {
        if (Build.VERSION.SDK_INT >= 33) {
            return permGranted(Manifest.permission.READ_MEDIA_AUDIO);
        }
        return permGranted(Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    private View permissionRow(String title, boolean granted, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, px(4), 0, px(4));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(title);
        name.setTextSize(15);
        name.setTextColor(theme.text);
        texts.addView(name);
        TextView status = new TextView(this);
        status.setText(granted ? L.get("permGranted") : L.get("permNotGranted"));
        status.setTextSize(12);
        status.setTextColor(granted ? theme.accent : theme.labelText);
        texts.addView(status);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!granted) {
            Button button = dialogButton(L.get("permGrant"), theme.accent, action);
            button.setSingleLine(true);
            row.addView(button, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return row;
    }

    private View buildPermissionsControl() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView hint = new TextView(this);
        hint.setText(L.get("permHint"));
        hint.setTextSize(13);
        hint.setTextColor(theme.labelText);
        hint.setPadding(0, 0, 0, px(8));
        box.addView(hint);

        box.addView(permissionRow(L.get("permAllFiles"), allFilesGranted(), () -> {
            if (Build.VERSION.SDK_INT >= 30) {
                try {
                    Intent intent = new Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                } catch (Exception e) {
                    try {
                        startActivity(new Intent(
                                Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                    } catch (Exception e2) {
                        toast(L.get("permOpenFailed"));
                    }
                }
            } else {
                requestPermissions(new String[]{
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                }, REQ_PERM_STORAGE);
            }
        }));
        box.addView(permissionRow(L.get("permCamera"),
                permGranted(Manifest.permission.CAMERA), () -> requestPermissions(
                        new String[]{Manifest.permission.CAMERA}, REQ_PERM_CAMERA)));
        box.addView(permissionRow(L.get("permBluetooth"), bluetoothGranted(), () -> {
            if (Build.VERSION.SDK_INT >= 31) {
                requestPermissions(new String[]{
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                }, REQ_PERM_BLUETOOTH);
            }
        }));
        box.addView(permissionRow(L.get("permPhotos"), photosGranted(), () -> {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{
                        Manifest.permission.READ_MEDIA_IMAGES,
                        Manifest.permission.READ_MEDIA_VIDEO
                }, REQ_PERM_PHOTOS);
            } else {
                requestPermissions(new String[]{
                        Manifest.permission.READ_EXTERNAL_STORAGE
                }, REQ_PERM_PHOTOS);
            }
        }));
        box.addView(permissionRow(L.get("permAudio"), audioGranted(), () -> {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{
                        Manifest.permission.READ_MEDIA_AUDIO
                }, REQ_PERM_AUDIO);
            } else {
                requestPermissions(new String[]{
                        Manifest.permission.READ_EXTERNAL_STORAGE
                }, REQ_PERM_AUDIO);
            }
        }));
        return settingBox(L.get("permOptional"), box);
    }

    private View buildAppUpdateControl() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView info = new TextView(this);
        info.setText(String.format(L.get("pypipInstalled"), currentVersionName())
                + "\n" + L.get("updateSmartHint"));
        info.setTextSize(13);
        info.setTextColor(theme.labelText);
        info.setPadding(0, 0, 0, px(6));
        box.addView(info);
        Button check = dialogButton(L.get("checkUpdates"), theme.accent,
                () -> checkForUpdates(true));
        check.setSingleLine(true);
        box.addView(check, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return settingBox(L.get("updateSection"), box);
    }

    private View buildPipUpdateControl() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        Button check = dialogButton(L.get("checkPipUpdates"), theme.accent,
                this::checkPipUpdates);
        check.setSingleLine(true);
        box.addView(check, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return settingBox(L.get("checkPipUpdates"), box);
    }

    private View buildPypipUpdateControl() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        String installed = PypipClient.installedVersion(this);
        TextView info = new TextView(this);
        info.setText(installed != null
                ? String.format(L.get("pypipInstalled"), installed) + "\n"
                    + L.get("pypipUpdateNeeded")
                : L.get("pypipMissing"));
        info.setTextSize(13);
        info.setTextColor(theme.labelText);
        info.setPadding(0, 0, 0, px(6));
        box.addView(info);
        if (installed == null) {
            Button install = dialogButton(L.get("pypipInstall"), theme.accent,
                    this::showPypipInstallDialog);
            install.setSingleLine(true);
            box.addView(install, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            Button check = dialogButton(L.get("checkPypipUpdates"), theme.accent,
                    () -> checkPypipUpdates(true));
            check.setSingleLine(true);
            box.addView(check, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return settingBox(L.get("pypipSection"), box);
    }

    private void showPypipInstallDialog() {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("pypipInstallTitle")));
        TextView msg = new TextView(this);
        msg.setText(L.get("pypipInstallQuestion"));
        msg.setTextSize(15);
        msg.setTextColor(theme.text);
        msg.setPadding(0, 0, 0, px(6));
        layout.addView(msg);
        RadioGroup group = new RadioGroup(this);
        RadioButton modern = radioButton(L.get("pypipVersionModern"), true, group);
        modern.setTag("3.0");
        RadioButton old = radioButton(L.get("pypipVersionOld"), false, group);
        old.setTag("2.0");
        layout.addView(group);
        TextView hint = new TextView(this);
        hint.setText(L.get("pypipVersionOldHint"));
        hint.setTextSize(12);
        hint.setTextColor(theme.labelText);
        hint.setPadding(0, px(4), 0, px(8));
        layout.addView(hint);
        final AlertDialog[] holder = new AlertDialog[1];
        layout.addView(buttonsRow(
                dialogButton(L.get("cancel"), theme.labelText, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }),
                dialogButton(L.get("updateInstall"), theme.accent, () -> {
                    String version = "3.0";
                    int checked = group.getCheckedRadioButtonId();
                    if (checked == old.getId()) {
                        version = "2.0";
                    }
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    installPypipVersion(version);
                })));
        holder[0] = showCustomDialog(layout);
    }

    private void installPypipVersion(String version) {
        toast(String.format(L.get("pypipDownloading"), version));
        new Thread(() -> {
            UpdateChecker.Result res = UpdateChecker.fetchPypipVersion(version);
            runOnUiThread(() -> {
                if (res.error != null) {
                    toast(L.get("updateCheckFailed") + res.error);
                    return;
                }
                installUpdate(res);
            });
        }, "pyide-pypip-install").start();
    }

    private void checkPypipUpdates(boolean manual) {
        if (pypipChecking) {
            if (manual) {
                toast(L.get("pypipChecking"));
            }
            return;
        }
        String installed = PypipClient.installedVersion(this);
        if (installed == null) {
            toast(L.get("pypipNotInstalled"));
            return;
        }
        pypipChecking = true;
        if (manual) {
            toast(L.get("pypipChecking"));
        }
        new Thread(() -> {
            UpdateChecker.Result res = UpdateChecker.fetchLatestPypip();
            runOnUiThread(() -> {
                pypipChecking = false;
                handlePypipUpdateResult(installed, res, manual);
            });
        }, "pyide-pypip-update").start();
    }

    private void handlePypipUpdateResult(String installed, UpdateChecker.Result res,
                                         boolean manual) {
        if (res.error != null) {
            if (manual) {
                toast(L.get("updateCheckFailed") + res.error);
            }
            return;
        }
        int cmp = UpdateChecker.compareVersions(res.version, installed);
        if (cmp > 0) {
            showReleaseDialog(L.get("pypipUpdateTitle"), installed, res);
        } else if (cmp == 0) {
            if (manual) {
                toast(String.format(L.get("pypipUpToDate"), installed));
            }
        } else {
            if (manual) {
                toast(String.format(L.get("pypipLocalNewer"), installed, res.version));
            }
        }
    }

    private void checkPipUpdates() {
        toast(L.get("pipChecking"));
        new Thread(() -> {
            String res;
            try {
                res = String.valueOf(Python.getInstance().getModule("pyide_terminal")
                        .callAttr("check_pip_update"));
            } catch (Throwable err) {
                res = "error:" + err.getMessage();
            }
            final String result = res == null ? "" : res;
            runOnUiThread(() -> handlePipUpdateResult(result));
        }, "pyide-pipcheck").start();
    }

    private void handlePipUpdateResult(String result) {
        if (result.startsWith("error:")) {
            toast(L.get("pipCheckFailed") + result.substring("error:".length()));
            return;
        }
        String[] parts = result.split("\n");
        if (parts.length < 2) {
            toast(L.get("pipCheckFailed") + result);
            return;
        }
        String current = parts[0].trim();
        String latest = parts[1].trim();
        boolean newer = parts.length > 2 && "1".equals(parts[2].trim());
        if (!newer) {
            toast(L.get("pipUpToDate") + " (" + current + ")");
            return;
        }
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("pipUpdateTitle")));
        TextView msg = new TextView(this);
        msg.setText(String.format(L.get("pipUpdateQuestion"), current, latest));
        msg.setTextSize(15);
        msg.setTextColor(theme.text);
        msg.setPadding(0, 0, 0, px(6));
        layout.addView(msg);
        final AlertDialog[] holder = new AlertDialog[1];
        layout.addView(buttonsRow(
                dialogButton(L.get("cancel"), theme.labelText, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                }),
                dialogButton(L.get("pipUpdateInstall"), theme.accent, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    installPipUpdate();
                })));
        holder[0] = showCustomDialog(layout);
    }

    private void installPipUpdate() {
        new Thread(() -> {
            int code = 1;
            String error = "";
            try {
                PythonBridge quiet = new PythonBridge(new PythonBridge.Listener() {
                    @Override
                    public void onOutput(String text) {
                    }

                    @Override
                    public void onFinished(int code) {
                    }

                    @Override
                    public void onClear() {
                    }
                });
                code = Integer.parseInt(String.valueOf(Python.getInstance()
                        .getModule("pyide_terminal")
                        .callAttr("upgrade_pip", scriptsDir.getAbsolutePath(),
                                pylibDir.getAbsolutePath(), quiet)));
            } catch (Throwable err) {
                error = String.valueOf(err.getMessage());
            }
            final int finalCode = code;
            final String finalError = error;
            runOnUiThread(() -> {
                if (finalCode == 0) {
                    toast(L.get("pipUpdateDone"));
                } else {
                    toast(L.get("pipUpdateFailed")
                            + (finalError.isEmpty() ? String.valueOf(finalCode) : finalError));
                }
            });
        }, "pyide-pipupdate").start();
    }

    private View buildPyArchiveControl() {
        final String name = prefs.getString(L.KEY_PYARCHIVE_NAME, null);
        final String ver = prefs.getString(L.KEY_PYARCHIVE_VERSION, "");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView info = new TextView(this);
        info.setText(name != null
                ? L.get("pyArchiveCurrent") + name
                    + (ver == null || ver.isEmpty() ? "" : " (Python " + ver + ")")
                : L.get("pyArchiveNone"));
        info.setTextSize(13);
        info.setTextColor(theme.labelText);
        info.setPadding(0, 0, 0, px(6));
        box.addView(info);
        Button pick = dialogButton(L.get("pickPyArchive"), theme.accent, this::pickPyArchive);
        pick.setSingleLine(true);
        box.addView(pick);
        if (name != null) {
            Button remove = dialogButton(L.get("remove"), theme.labelText,
                    this::removePyArchive);
            remove.setSingleLine(true);
            box.addView(remove);
        }
        return settingBox(L.get("pyArchive"), box);
    }

    private void pickPyArchive() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_PYVER);
        } catch (Exception e) {
            toast(L.get("cannotOpen") + e.getMessage());
        }
    }

    private void copyUriToFile(Uri uri, File out) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new Exception("stream is null");
            }
            try (FileOutputStream stream = new FileOutputStream(out)) {
                byte[] chunk = new byte[65536];
                int read;
                while ((read = in.read(chunk)) != -1) {
                    stream.write(chunk, 0, read);
                }
            }
        }
    }

    private String versionFromName(String name) {
        if (name == null) {
            return "";
        }
        Matcher m = Pattern.compile("(?i)python[-_ ]?(\\d+\\.\\d+(?:\\.\\d+)?)")
                .matcher(name);
        if (m.find()) {
            return m.group(1);
        }
        m = Pattern.compile("(?i)python[-_ ]?(\\d)(\\d)").matcher(name);
        if (m.find()) {
            return m.group(1) + "." + m.group(2);
        }
        return "";
    }

    private String archiveVersion(File dir) {
        try {
            Object res = Python.getInstance().getModule("pyide_runner")
                    .callAttr("archive_version", dir.getAbsolutePath()).toJava(Object.class);
            String ver = res == null ? "" : String.valueOf(res).trim();
            if (ver.matches("\\d+\\.\\d+(\\.\\d+)?")) {
                return ver;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private void removePyArchive() {
        deleteRecursively(new File(getFilesDir(), "pyver"));
        prefs.edit().remove(L.KEY_PYARCHIVE_NAME)
                .remove(L.KEY_PYARCHIVE_VERSION).apply();
        if (settingsOverlay != null) {
            rebuildSettings();
        }
        toast(L.get("pyArchiveRemoved"));
    }

    private int unzipTo(Uri uri, File dir) throws Exception {
        if (!dir.exists()) {
            dir.mkdirs();
        }
        int count = 0;
        String basePath = dir.getCanonicalPath();
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new Exception("stream is null");
        }
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            byte[] buf = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                if (count > 20000) {
                    break;
                }
                File target = new File(dir, entry.getName());
                if (!target.getCanonicalPath().startsWith(basePath)) {
                    zip.closeEntry();
                    continue;
                }
                if (entry.isDirectory()) {
                    target.mkdirs();
                } else {
                    File parent = target.getParentFile();
                    if (parent != null) {
                        parent.mkdirs();
                    }
                    try (FileOutputStream out = new FileOutputStream(target)) {
                        int n;
                        while ((n = zip.read(buf)) != -1) {
                            out.write(buf, 0, n);
                        }
                    }
                    count++;
                }
                zip.closeEntry();
            }
        }
        return count;
    }

    private void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        file.delete();
    }

    // ---- About ----

    private TextView infoRow(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, px(5), 0, px(5));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(14);
        l.setTextColor(theme.labelText);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(14);
        v.setTextColor(theme.text);
        v.setGravity(Gravity.END);
        row.addView(l);
        row.addView(v);
        parent.addView(row);
        return v;
    }

    private void showInfo() {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("infoTitle")));

        TextView studio = new TextView(this);
        studio.setText(L.get("infoStudio"));
        studio.setTextSize(14);
        studio.setTextColor(theme.accent);
        studio.setPadding(0, 0, 0, px(10));
        layout.addView(studio);

        String versionName = "2.0.0";
        long versionCode = 14;
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            versionName = pi.versionName;
            versionCode = Build.VERSION.SDK_INT >= 28
                    ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception ignored) {
        }

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        final TextView pythonValue = infoRow(grid, L.get("infoPython"), "…");
        final TextView coreValue = infoRow(grid, L.get("infoPythonCore"), "…");
        infoRow(grid, L.get("infoVersion"), versionName + " (" + versionCode + ")");
        final TextView pipValue = infoRow(grid, L.get("infoPip"), "…");
        String pypipVersion = PypipClient.installedVersion(this);
        infoRow(grid, L.get("infoPypip"),
                pypipVersion != null ? pypipVersion : L.get("pypipMissing"));
        infoRow(grid, L.get("infoChaquopy"), "17.2.0");
        infoRow(grid, L.get("infoAndroid"),
                Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        layout.addView(grid);

        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout infoButtons = new LinearLayout(this);
        infoButtons.setOrientation(LinearLayout.VERTICAL);
        infoButtons.setPadding(0, px(10), 0, 0);
        Button licensesBtn = dialogButton(L.get("infoLicenses"), theme.accent, this::showLicenses);
        licensesBtn.setSingleLine(true);
        LinearLayout.LayoutParams licensesLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        licensesLp.topMargin = px(4);
        infoButtons.addView(licensesBtn, licensesLp);
        Button closeBtn = dialogButton(L.get("close"), theme.accent, () -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        });
        closeBtn.setSingleLine(true);
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        closeLp.topMargin = px(6);
        closeLp.gravity = Gravity.END;
        infoButtons.addView(closeBtn, closeLp);
        layout.addView(infoButtons);
        holder[0] = showCustomDialog(layout);

        new Thread(() -> {
            String py = "?";
            String pip = "?";
            String core = "?";
            try {
                String res = String.valueOf(Python.getInstance()
                        .getModule("pyide_terminal")
                        .callAttr("app_info", getFilesDir().getAbsolutePath()));
                String[] parts = res.split("\n");
                if (parts.length > 0) {
                    py = parts[0].trim();
                }
                if (parts.length > 1) {
                    pip = parts[1].trim();
                }
                if (parts.length > 2) {
                    core = parts[2].trim();
                }
            } catch (Throwable ignored) {
            }
            if ("?".equals(py)) {
                String prefVer = prefs.getString(L.KEY_PYARCHIVE_VERSION, "");
                if (prefVer != null && !prefVer.isEmpty()) {
                    py = prefVer;
                }
            }
            final String fpy = py;
            final String fpip = pip;
            final String fcore = core;
            runOnUiThread(() -> {
                pythonValue.setText(fpy);
                coreValue.setText(fcore);
                pipValue.setText(fpip);
            });
        }, "pyide-info").start();
    }

    // ---- Smart undo / redo ----

    private boolean canUndo() {
        return !undoStack.isEmpty();
    }

    private boolean canRedo() {
        return !redoStack.isEmpty();
    }

    private void updateUndoButtons() {
        if (quickUndo != null) {
            quickUndo.setAlpha(canUndo() ? 1f : 0.35f);
        }
        if (quickRedo != null) {
            quickRedo.setAlpha(canRedo() ? 1f : 0.35f);
        }
    }

    private void resetUndoHistory() {
        undoStack.clear();
        redoStack.clear();
        pendingSnapshot = null;
        lastEditKind = KIND_OTHER;
        lastEditTime = 0L;
        updateUndoButtons();
    }

    private void pushManualUndo() {
        Editable cur = code.getText();
        if (cur == null) {
            return;
        }
        int s = Math.max(0, code.getSelectionStart());
        int e = Math.max(s, code.getSelectionEnd());
        undoStack.add(new Snapshot(cur.toString(), s, e));
        if (undoStack.size() > UNDO_LIMIT) {
            undoStack.remove(0);
        }
        redoStack.clear();
        pendingSnapshot = null;
        lastEditKind = KIND_OTHER;
        lastEditTime = 0L;
        updateUndoButtons();
    }

    private void commitPendingEdit() {
        Snapshot snap = pendingSnapshot;
        pendingSnapshot = null;
        if (snap == null) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        boolean typing = pendingChangeBefore == 0 && pendingChangeAfter == 1;
        boolean deleting = pendingChangeBefore == 1 && pendingChangeAfter == 0;
        int kind = typing ? KIND_TYPE : (deleting ? KIND_DELETE : KIND_OTHER);
        if (typing) {
            Editable cur = code.getText();
            if (cur != null && pendingChangeStart >= 0
                    && pendingChangeStart < cur.length()
                    && cur.charAt(pendingChangeStart) == '\n') {
                kind = KIND_OTHER;
            }
        }
        boolean coalesce = kind != KIND_OTHER && kind == lastEditKind
                && now - lastEditTime < UNDO_GROUP_MS
                && ((kind == KIND_TYPE && pendingChangeStart == lastEditEnd)
                    || (kind == KIND_DELETE
                        && (pendingChangeStart == lastEditStart
                            || pendingChangeStart == lastEditStart - 1)));
        if (!coalesce) {
            undoStack.add(snap);
            if (undoStack.size() > UNDO_LIMIT) {
                undoStack.remove(0);
            }
            redoStack.clear();
        }
        lastEditKind = kind;
        lastEditTime = now;
        lastEditStart = pendingChangeStart;
        lastEditEnd = pendingChangeStart + pendingChangeAfter;
        updateUndoButtons();
    }

    private void undoEdit() {
        if (isPyc || undoStack.isEmpty()) {
            return;
        }
        dismissCompletion();
        Snapshot prev = undoStack.remove(undoStack.size() - 1);
        Snapshot cur = new Snapshot(code.getText().toString(),
                Math.max(0, code.getSelectionStart()), Math.max(0, code.getSelectionEnd()));
        redoStack.add(cur);
        applySnapshot(prev);
    }

    private void redoEdit() {
        if (isPyc || redoStack.isEmpty()) {
            return;
        }
        dismissCompletion();
        Snapshot next = redoStack.remove(redoStack.size() - 1);
        Snapshot cur = new Snapshot(code.getText().toString(),
                Math.max(0, code.getSelectionStart()), Math.max(0, code.getSelectionEnd()));
        undoStack.add(cur);
        if (undoStack.size() > UNDO_LIMIT) {
            undoStack.remove(0);
        }
        applySnapshot(next);
    }

    private void applySnapshot(Snapshot snap) {
        undoRedoInProgress = true;
        pendingSnapshot = null;
        lastEditKind = KIND_OTHER;
        lastEditTime = 0L;
        try {
            code.setText(snap.text);
            int len = snap.text.length();
            int s = Math.max(0, Math.min(snap.selStart, len));
            int e = Math.max(s, Math.min(snap.selEnd, len));
            code.setSelection(s, e);
        } finally {
            undoRedoInProgress = false;
        }
        saveCurrentTabState();
        updateLineInfo();
        highlightHandler.removeCallbacks(highlightTask);
        highlightHandler.postDelayed(highlightTask, 160);
        scheduleLint(400);
        updateUndoButtons();
        code.post(() -> {
            code.refreshLineNumbers();
            syncScroller();
        });
    }

    // ---- GitHub updates ----

    private String currentVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "2.0.0";
        }
    }

    private void checkForUpdates(boolean manual) {
        if (updateChecking) {
            if (manual) {
                toast(L.get("updateChecking"));
            }
            return;
        }
        updateChecking = true;
        final String localVersion = currentVersionName();
        if (manual) {
            toast(L.get("updateChecking"));
        }
        new Thread(() -> {
            UpdateChecker.Plan plan = UpdateChecker.planUpdate(localVersion);
            runOnUiThread(() -> {
                updateChecking = false;
                handleUpdatePlan(plan, localVersion, manual);
            });
        }, "pyide-update").start();
    }

    private void handleUpdatePlan(UpdateChecker.Plan plan, String localVersion,
                                  boolean manual) {
        if (plan.error != null) {
            if (manual) {
                toast(L.get("updateCheckFailed") + plan.error);
            }
            return;
        }
        prefs.edit().putLong(L.KEY_UPDATE_LAST_CHECK, System.currentTimeMillis()).apply();
        if (plan.latest != null) {
            activePlan = plan;
            showUpdateDialog(localVersion, plan);
            return;
        }
        int cmp = UpdateChecker.compareVersions(localVersion, plan.newestVersion);
        if (cmp > 0) {
            if (manual) {
                toast(String.format(L.get("updateLocalNewer"), localVersion,
                        plan.newestVersion));
            }
        } else if (manual) {
            toast(String.format(L.get("updateUpToDate"), localVersion));
        }
    }

    private void showUpdateDialog(String localVersion, UpdateChecker.Plan plan) {
        showReleaseDialog(L.get("updateAvailableTitle"), localVersion, plan.latest, plan);
    }

    private void showReleaseDialog(String title, String localVersion, UpdateChecker.Result res) {
        showReleaseDialog(title, localVersion, res, null);
    }

    private void showReleaseDialog(String title, String localVersion, UpdateChecker.Result res,
                                   final UpdateChecker.Plan plan) {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(title));
        String notes = res.notes == null ? "" : res.notes.trim();
        if (notes.length() > 1500) {
            notes = notes.substring(0, 1500) + "…";
        }
        if (notes.isEmpty()) {
            notes = L.get("updateBodyEmpty");
        }
        TextView msg = new TextView(this);
        msg.setText(String.format(L.get("updateVersionLine"), localVersion, res.version)
                + "\n\n" + L.get("updateChangelog") + "\n" + notes);
        msg.setTextSize(14);
        msg.setTextColor(theme.text);
        msg.setLineSpacing(px(2), 1f);
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.45f)));
        scroll.addView(msg);
        layout.addView(scroll);
        final AlertDialog[] holder = new AlertDialog[1];
        if (plan != null && plan.smartAvailable) {
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setPadding(0, px(10), 0, 0);
            Button smart = dialogButton(L.get("updateSmart"), theme.accent, () -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                startSmartUpdate(plan);
            });
            smart.setSingleLine(true);
            column.addView(smart, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            Button full = dialogButton(L.get("updateFull"), theme.accent, () -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                installUpdate(res);
            });
            full.setSingleLine(true);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.topMargin = px(4);
            column.addView(full, flp);
            layout.addView(column);
            layout.addView(buttonsRow(
                    dialogButton(L.get("updateLater"), theme.labelText, () -> {
                        if (holder[0] != null) {
                            holder[0].dismiss();
                        }
                    })));
        } else {
            layout.addView(buttonsRow(
                    dialogButton(L.get("updateLater"), theme.labelText, () -> {
                        if (holder[0] != null) {
                            holder[0].dismiss();
                        }
                    }),
                    dialogButton(plan != null ? L.get("updateFull") : L.get("updateInstall"),
                            theme.accent, () -> {
                                if (holder[0] != null) {
                                    holder[0].dismiss();
                                }
                                installUpdate(res);
                            })));
        }
        holder[0] = showCustomDialog(layout);
    }

    private boolean canInstallPackages() {
        return Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls();
    }

    private boolean ensureInstallPermission(Runnable retry) {
        if (canInstallPackages()) {
            return true;
        }
        pendingUpdateAction = retry;
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("installPermTitle")));
        TextView msg = new TextView(this);
        msg.setText(L.get("installPermText"));
        msg.setTextSize(15);
        msg.setTextColor(theme.text);
        msg.setLineSpacing(px(2), 1f);
        msg.setPadding(0, 0, 0, px(6));
        layout.addView(msg);
        final AlertDialog[] holder = new AlertDialog[1];
        layout.addView(buttonsRow(
                dialogButton(L.get("updateLater"), theme.labelText, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    pendingUpdateAction = null;
                }),
                dialogButton(L.get("installPermOpen"), theme.accent, () -> {
                    if (holder[0] != null) {
                        holder[0].dismiss();
                    }
                    try {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                        intent.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                    } catch (Exception e) {
                        toast(L.get("installPermNeeded"));
                    }
                })));
        holder[0] = showCustomDialog(layout);
        return false;
    }

    private void installUpdate(UpdateChecker.Result res) {
        if (res.apkUrl == null || res.apkUrl.isEmpty()) {
            if (res.pageUrl != null && !res.pageUrl.isEmpty()) {
                toast(L.get("updateNoApk"));
                openUrl(res.pageUrl);
            } else {
                toast(L.get("updateCheckFailed") + "no apk");
            }
            return;
        }
        if (!ensureInstallPermission(() -> installUpdate(res))) {
            return;
        }
        try {
            String prefix = res.isPypip ? "PyPIP-" : "PyIDE-";
            String fileName = prefix + res.version + ".apk";
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(res.apkUrl));
            req.setMimeType("application/vnd.android.package-archive");
            req.setTitle(fileName);
            req.setDescription(prefix.replace("-", "") + " " + res.version);
            req.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalFilesDir(this,
                    android.os.Environment.DIRECTORY_DOWNLOADS, fileName);
            long id = dm.enqueue(req);
            activeDownload = res;
            activeDownloadId = id;
            registerDownloadReceiver();
            toast(L.get("updateDownloadStarted"));
        } catch (Exception e) {
            toast(L.get("updateOpenedPage"));
            if (res.pageUrl != null && !res.pageUrl.isEmpty()) {
                openUrl(res.pageUrl);
            } else {
                openUrl(res.apkUrl);
            }
        }
    }

    private void registerDownloadReceiver() {
        if (downloadReceiver != null) {
            return;
        }
        downloadReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id != -1 && id == activeDownloadId) {
                    handleDownloadFinished(id);
                }
            }
        };
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(downloadReceiver, filter);
            }
        } catch (Exception e) {
            downloadReceiver = null;
        }
    }

    private void handleDownloadFinished(long id) {
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        boolean ok = false;
        try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                int status = idx >= 0 ? c.getInt(idx) : -1;
                ok = status == DownloadManager.STATUS_SUCCESSFUL;
            }
        } catch (Exception ignored) {
        }
        UpdateChecker.Result res = activeDownload;
        activeDownload = null;
        activeDownloadId = -1;
        if (!ok) {
            toast(L.get("updateDownloadFailed") + (res != null ? res.version : ""));
            return;
        }
        if (res == null) {
            return;
        }
        final long downloadId = id;
        if (!ensureInstallPermission(() -> openDownloadedApk(downloadId, res))) {
            return;
        }
        openDownloadedApk(id, res);
    }

    private void openDownloadedApk(long id, UpdateChecker.Result res) {
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        try {
            Uri uri = dm.getUriForDownloadedFile(id);
            if (uri == null) {
                throw new Exception("no file");
            }
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            toast(L.get("updateInstalling"));
        } catch (Exception e) {
            toast(L.get("updateInstalling"));
            if (res.pageUrl != null && !res.pageUrl.isEmpty()) {
                openUrl(res.pageUrl);
            }
        }
    }

    // ---- Smart update: apply patches one by one ----

    private void startSmartUpdate(final UpdateChecker.Plan plan) {
        if (plan == null || !plan.smartAvailable) {
            toast(L.get("updateSmartFailed"));
            return;
        }
        if (!ensureInstallPermission(() -> startSmartUpdate(plan))) {
            return;
        }
        toast(L.get("updateSmartPreparing"));
        new Thread(() -> {
            final File dir = new File(getCacheDir(), "patch_update");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File[] old = dir.listFiles();
            if (old != null) {
                for (File f : old) {
                    f.delete();
                }
            }
            final File base = new File(dir, "base.apk");
            File current = base;
            try {
                copyLocalFile(new File(getApplicationInfo().sourceDir), base);
                final int total = plan.stepFrom.size();
                for (int i = 0; i < total; i++) {
                    final int step = i + 1;
                    final String from = plan.stepFrom.get(i);
                    final String to = plan.stepTo.get(i);
                    runOnUiThread(() -> toast(String.format(L.get("updateSmartProgress"),
                            from, to, step, total)));
                    File patch = new File(dir, "step-" + i + ".patch");
                    downloadToFile(plan.patchUrls.get(i), patch);
                    File next = new File(dir, "step-" + i + ".apk");
                    Patch.apply(current, patch, next);
                    patch.delete();
                    if (current != base) {
                        current.delete();
                    }
                    current = next;
                }
                File result = new File(dir, "update-" + plan.latestVersion + ".apk");
                if (result.exists()) {
                    result.delete();
                }
                if (!current.renameTo(result)) {
                    copyLocalFile(current, result);
                }
                File[] rest = dir.listFiles();
                if (rest != null) {
                    for (File f : rest) {
                        if (!f.equals(result)) {
                            f.delete();
                        }
                    }
                }
                final File finalApk = result;
                runOnUiThread(() -> {
                    toast(L.get("updateSmartDone"));
                    openPatchedApk(finalApk);
                });
            } catch (Exception e) {
                final String detail = e.getMessage() != null ? e.getMessage() : e.toString();
                runOnUiThread(() -> toast(L.get("updateSmartFailed") + " " + detail));
            }
        }, "pyide-smart-update").start();
    }

    private void openPatchedApk(File apk) {
        try {
            Uri uri = ApkProvider.uriFor(this, apk.getName());
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            toast(L.get("updateSmartFailed"));
        }
    }

    private void copyLocalFile(File src, File dst) throws IOException {
        try (InputStream in = new FileInputStream(src);
             OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
    }

    private void downloadToFile(String urlStr, File out) throws IOException {
        URL url = new URL(urlStr);
        for (int redirect = 0; redirect < 6; redirect++) {
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            try {
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", "PyIDE-Android");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null) {
                        throw new IOException("HTTP " + code);
                    }
                    url = new URL(url, loc);
                    continue;
                }
                if (code != 200) {
                    throw new IOException("HTTP " + code);
                }
                try (InputStream in = conn.getInputStream();
                     OutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                    }
                    fos.flush();
                }
                return;
            } finally {
                conn.disconnect();
            }
        }
        throw new IOException("too many redirects");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingUpdateAction != null && canInstallPackages()) {
            Runnable action = pendingUpdateAction;
            pendingUpdateAction = null;
            action.run();
        }
        if (settingsOverlay != null) {
            rebuildSettings();
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast(L.get("updateCheckFailed") + e.getMessage());
        }
    }

    private void removeIndent() {
        Editable text = code.getText();
        if (text == null) {
            return;
        }
        int selStart = code.getSelectionStart();
        int selEnd = code.getSelectionEnd();
        if (selStart < 0 || selEnd < 0) {
            return;
        }
        if (selStart > selEnd) {
            int tmp = selStart;
            selStart = selEnd;
            selEnd = tmp;
        }
        int firstLineStart = selStart;
        while (firstLineStart > 0 && text.charAt(firstLineStart - 1) != '\n') {
            firstLineStart--;
        }
        int lastLineEnd = selEnd;
        while (lastLineEnd < text.length() && text.charAt(lastLineEnd) != '\n') {
            lastLineEnd++;
        }
        boolean multi = false;
        for (int i = firstLineStart; i < lastLineEnd; i++) {
            if (text.charAt(i) == '\n') {
                multi = true;
                break;
            }
        }
        if (multi) {
            adjustingText = true;
            try {
                int removedBefore = 0;
                int p = lastLineEnd;
                for (int guard = 0; guard < 10000; guard++) {
                    int ls = p;
                    while (ls > 0 && text.charAt(ls - 1) != '\n') {
                        ls--;
                    }
                    int cut = 0;
                    if (ls < text.length() && text.charAt(ls) == '\t') {
                        cut = 1;
                    } else {
                        while (cut < 4 && ls + cut < text.length()
                                && text.charAt(ls + cut) == ' ') {
                            cut++;
                        }
                    }
                    if (cut > 0) {
                        text.delete(ls, ls + cut);
                        if (ls + cut <= selStart) {
                            removedBefore += cut;
                        } else if (ls < selStart) {
                            removedBefore += selStart - ls;
                        }
                    }
                    if (ls <= firstLineStart) {
                        break;
                    }
                    p = ls - 1;
                }
                int newStart = Math.max(0, selStart - removedBefore);
                int newEnd = Math.max(newStart, selEnd - removedBefore);
                code.setSelection(Math.min(newStart, text.length()),
                        Math.min(newEnd, text.length()));
            } finally {
                adjustingText = false;
            }
            return;
        }
        if (selStart != selEnd || selStart == 0) {
            return;
        }
        for (int i = firstLineStart; i < selStart; i++) {
            char c = text.charAt(i);
            if (c != ' ' && c != '\t') {
                return;
            }
        }
        int cut = 0;
        if (text.charAt(selStart - 1) == '\t') {
            cut = 1;
        } else {
            while (cut < 4 && selStart - cut - 1 >= firstLineStart
                    && text.charAt(selStart - cut - 1) == ' ') {
                cut++;
            }
        }
        if (cut > 0) {
            adjustingText = true;
            try {
                text.delete(selStart - cut, selStart);
                code.setSelection(selStart - cut);
            } finally {
                adjustingText = false;
            }
        }
    }

    private void copyOutput() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("PyIDE output",
                    output.getText().toString()));
            toast(L.get("outputCopied"));
        } catch (Exception e) {
            toast(L.get("cannotSave") + e.getMessage());
        }
    }

    // ---- Compile to .pyc ----

    private void compileToPyc() {
        if (running) {
            toast(L.get("stopFirst"));
            return;
        }
        if (isPyc) {
            toast(L.get("cannotSave") + currentName);
            return;
        }
        if (isPlainFile()) {
            toast(L.get("cantRunText"));
            return;
        }
        final String source = code.getText().toString();
        String name = currentName != null ? currentName
                : (currentFile != null ? currentFile.getName() : "main.py");
        final String fileName = name;
        new Thread(() -> {
            try {
                String path = String.valueOf(Python.getInstance()
                        .getModule("pyide_runner")
                        .callAttr("compile_to_pyc", source, fileName,
                                scriptsDir.getAbsolutePath()));
                runOnUiThread(() -> toast(L.get("compiledPyc")
                        + new File(path).getName()));
            } catch (Throwable err) {
                final String message = String.valueOf(err.getMessage());
                runOnUiThread(() -> toast(L.get("compileFailed") + message));
            }
        }, "pyide-pyc").start();
    }

    // ---- Licenses ----

    private static final String[][] LICENSE_COMPONENTS = {
            {"Python 3.15", "PSF License 2.0", "licenses/python_license.txt"},
            {"Chaquopy 17.2", "MIT License", "licenses/chaquopy_license.txt"},
            {"pip", "MIT License", "licenses/pip_license.txt"},
            {"setuptools", "MIT License", "licenses/setuptools_license.txt"},
            {"packaging", "Apache 2.0 or BSD 2-Clause", "licenses/packaging_license.txt"},
            {"Clang, LLVM, lld, libc++", "Apache 2.0 with LLVM Exception",
                    "licenses/llvm_license.txt"},
            {"JetBrains Mono", "SIL Open Font License 1.1",
                    "licenses/jetbrains_mono_ofl.txt"},
            {"JetBrains Mono Nerd, Hasklig Nerd", "SIL Open Font License 1.1",
                    "licenses/jetbrains_mono_ofl.txt"},
            {"Source Code Pro", "SIL Open Font License 1.1",
                    "licenses/source_code_pro_ofl.txt"},
            {"Cascadia Code", "SIL Open Font License 1.1",
                    "licenses/cascadia_ofl.txt"},
            {"Fira Code", "SIL Open Font License 1.1", "licenses/fira_ofl.txt"},
            {"IBM Plex Mono", "SIL Open Font License 1.1", "licenses/plex_license.txt"},
            {"Ubuntu Mono", "Ubuntu Font License 1.0", "licenses/ubuntu_ofl.txt"},
            {"Monocraft", "SIL Open Font License 1.1", "licenses/monocraft_ofl.txt"},
            {"Roboto Mono", "SIL Open Font License 1.1",
                    "licenses/roboto_mono_ofl.txt"},
            {"libxml2", "MIT License", "licenses/libxml2_license.txt"},
            {"libffi", "MIT License", "licenses/libffi_license.txt"},
            {"zlib", "zlib License", "licenses/zlib_license.txt"},
            {"zstd", "BSD 3-Clause License", "licenses/zstd_license.txt"},
            {"libiconv", "LGPL 2.1", "licenses/libiconv_lgpl.txt"},
    };

    private String readAssetText(String path) {
        try (InputStream in = getAssets().open(path);
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, n);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return L.get("cannotOpen") + e.getMessage();
        }
    }

    private void showLicenses() {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(L.get("licensesTitle")));
        TextView hint = new TextView(this);
        hint.setText(L.get("licensesHint"));
        hint.setTextSize(12);
        hint.setTextColor(theme.labelText);
        hint.setPadding(0, 0, 0, px(8));
        layout.addView(hint);
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.55f)));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        final AlertDialog[] holder = new AlertDialog[1];
        for (final String[] item : LICENSE_COMPONENTS) {
            list.addView(menuRow(R.drawable.ic_file,
                    item[0] + " — " + item[1], () -> showLicenseText(item[0], item[2])));
        }
        layout.addView(scroll);
        layout.addView(buttonsRow(dialogButton(L.get("close"), theme.accent, () -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        })));
        holder[0] = showCustomDialog(layout);
    }

    private void showLicenseText(String name, String assetPath) {
        LinearLayout layout = dialogContent();
        layout.addView(dialogTitle(name));
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.6f)));
        TextView text = new TextView(this);
        text.setText(readAssetText(assetPath));
        text.setTextSize(11);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextColor(theme.text);
        text.setPadding(px(4), px(4), px(4), px(4));
        scroll.addView(text);
        layout.addView(scroll);
        final AlertDialog[] holder = new AlertDialog[1];
        layout.addView(buttonsRow(dialogButton(L.get("close"), theme.accent, () -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        })));
        holder[0] = showCustomDialog(layout);
    }

    private void updateTitle() {
        if (mode == MODE_TERMINAL) {
            title.setText(L.get("modeTerminal"));
            return;
        }
        if (mode == MODE_PYTHON) {
            title.setText(L.get("modePython"));
            return;
        }
        if (showOutput) {
            title.setText(L.get("output") + (running ? L.get("runningSuffix") : ""));
            return;
        }
        String name = currentName != null ? currentName
                : (currentFile != null ? currentFile.getName() : L.get("untitled"));
        title.setText(name + (running ? L.get("runningSuffix") : ""));
    }

    private String readFile(File file) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), openCharset()))) {
            String line;
            boolean first = true;
            while ((line = reader.readLine()) != null) {
                if (!first) {
                    sb.append('\n');
                }
                sb.append(line);
                first = false;
            }
        } catch (Exception e) {
            return "";
        }
        return sb.toString();
    }

    private boolean writeFile(File file, String text) {
        try (Writer writer = new OutputStreamWriter(
                new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write(text);
            return true;
        } catch (Exception e) {
            toast(L.get("cannotSave") + e.getMessage());
            return false;
        }
    }

    private void runScript() {
        if (running) {
            toast(L.get("alreadyRunning"));
            return;
        }
        if (mode != MODE_CODE) {
            return;
        }
        if (isPlainFile()) {
            toast(L.get("cantRunText"));
            return;
        }
        final boolean runPyc = isPyc && pycBytes != null;
        final byte[] bytes = pycBytes;
        String source = code.getText().toString();
        String filename;
        if (runPyc) {
            filename = currentFile != null ? currentFile.getAbsolutePath()
                    : (currentName != null ? currentName : "script.pyc");
        } else {
            if (prefs.getBoolean(L.KEY_AUTOSAVE, true)) {
                if (currentFile != null) {
                    writeFile(currentFile, source);
                    syncActiveTab();
                } else if (currentUri != null) {
                    writeUri(currentUri, source);
                    syncActiveTab();
                } else {
                    String name = currentName != null && !currentName.isEmpty()
                            ? currentName : "untitled.py";
                    if (!name.endsWith(".py")) {
                        name += ".py";
                    }
                    File file = new File(scriptsDir, name);
                    if (writeFile(file, source)) {
                        currentFile = file;
                        currentName = name;
                        syncActiveTab();
                        updateTitle();
                        updateTabStrip();
                    }
                }
            }
            if (currentFile != null) {
                filename = currentFile.getAbsolutePath();
            } else if (currentUri != null) {
                filename = currentName != null ? currentName : "untitled.py";
            } else {
                File file = new File(scriptsDir, "untitled.py");
                if (prefs.getBoolean(L.KEY_AUTOSAVE, true)) {
                    currentFile = file;
                    currentName = file.getName();
                    syncActiveTab();
                    updateTabStrip();
                }
                filename = file.getAbsolutePath();
            }
        }

        final String finalFilename = filename;
        output.setText("");
        showOutput = true;
        applyMode();
        startRun(new PythonBridge(this, this), () -> {
            Python py = Python.getInstance();
            if (runPyc) {
                py.getModule("pyide_runner").callAttr(
                        "run_pyc", bytes, finalFilename, scriptsDir.getAbsolutePath(),
                        bridge);
            } else {
                py.getModule("pyide_runner").callAttr(
                        "run", source, finalFilename, scriptsDir.getAbsolutePath(), bridge);
            }
        });
    }

    private void startRun(PythonBridge newBridge, Runnable task) {
        running = true;
        updateFab();
        updateTitle();
        if (prefs.getBoolean(L.KEY_BACKGROUND_RUN, false)) {
            ensureNotificationPermission();
            RunService.start(this);
        }
        setKeepScreenOn(prefs.getBoolean(L.KEY_KEEP_SCREEN_ON, false));
        this.bridge = newBridge;
        Thread worker = new Thread(() -> {
            try {
                task.run();
            } catch (Throwable error) {
                newBridge.write("Error: " + error + "\n");
                newBridge.done(1);
            }
        }, "pyide-runner");
        worker.start();
    }

    private void runTerminal(String line) {
        final PythonBridge newBridge = new PythonBridge(this, this);
        startRun(newBridge, () -> {
            Python py = Python.getInstance();
            py.getModule("pyide_terminal").callAttr(
                    "terminal_command", line, scriptsDir.getAbsolutePath(),
                    pylibDir.getAbsolutePath(), newBridge);
        });
    }

    private void runRepl(String line) {
        final PythonBridge newBridge = new PythonBridge(this, this);
        startRun(newBridge, () -> {
            Python py = Python.getInstance();
            py.getModule("pyide_terminal").callAttr(
                    "repl_line", line, scriptsDir.getAbsolutePath(),
                    pylibDir.getAbsolutePath(), newBridge);
        });
    }

    private void stopScript() {
        if (bridge != null) {
            bridge.stop();
        }
        if (running) {
            toast(L.get("stopping"));
        }
    }

    private void sendInput() {
        String text = inputField.getText().toString();
        if (mode == MODE_CODE) {
            inputField.setText("");
            if (bridge != null && running) {
                bridge.submitInput(text);
                appendOutput(text + "\n");
            }
            return;
        }
        if (running) {
            toast(L.get("alreadyRunning"));
            return;
        }
        inputField.setText("");
        if (mode == MODE_TERMINAL) {
            appendOutput(text + "\n");
            runTerminal(text);
        } else if (mode == MODE_PYTHON) {
            appendOutput(text + "\n");
            runRepl(text);
        }
    }

    @Override
    public void onOutput(String text) {
        appendOutput(text);
    }

    @Override
    public void onClear() {
        output.setText("");
    }

    private void appendOutput(String text) {
        output.append(text);
        outputScroll.post(() -> outputScroll.fullScroll(View.FOCUS_DOWN));
    }

    @Override
    public void onFinished(int code) {
        running = false;
        RunService.stop(this);
        setKeepScreenOn(false);
        updateFab();
        updateTitle();
        if (mode == MODE_CODE) {
            appendOutput("\n" + L.get("finished") + code + "]\n");
        }
    }

    @Override
    public String pypipRequest(String requestJson) {
        return PypipClient.request(this, requestJson, 300000L);
    }

    @Override
    protected void onDestroy() {
        highlightHandler.removeCallbacks(highlightTask);
        highlightHandler.removeCallbacks(autoUpdateTask);
        lintHandler.removeCallbacks(lintTask);
        boolean keepRunning = running && prefs != null
                && prefs.getBoolean(L.KEY_BACKGROUND_RUN, false);
        setKeepScreenOn(false);
        if (downloadReceiver != null) {
            try {
                unregisterReceiver(downloadReceiver);
            } catch (Exception ignored) {
            }
            downloadReceiver = null;
        }
        if (!keepRunning) {
            RunService.stop(this);
            if (bridge != null) {
                bridge.stop();
            }
        }
        super.onDestroy();
    }

    private void toast(String message) {
        if (prefs != null && !prefs.getBoolean(L.KEY_TOASTS, true)) {
            return;
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}

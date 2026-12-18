package ru.pyide;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Connects the Python runner (background thread) with the UI thread.
 * Python calls write(), readline(), stopped() and done() directly.
 */
public class PythonBridge {
    public interface Listener {
        void onOutput(String text);
        void onFinished(int code);
        void onClear();
    }

    /** Handles JSON requests for the optional PyPIP helper app. */
    public interface PypipHost {
        String pypipRequest(String requestJson);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final BlockingQueue<String> inputQueue = new LinkedBlockingQueue<>();
    private final Listener listener;
    private final PypipHost pypipHost;
    private final AtomicBoolean finished = new AtomicBoolean(false);
    private volatile boolean stopped = false;
    private volatile boolean running = true;

    public PythonBridge(Listener listener) {
        this(listener, null);
    }

    public PythonBridge(Listener listener, PypipHost pypipHost) {
        this.listener = listener;
        this.pypipHost = pypipHost;
    }

    // Called from Python: send output text.
    public void write(String text) {
        if (text == null) {
            return;
        }
        mainHandler.post(() -> listener.onOutput(text));
    }

    // Called from Python: clear the output area.
    public void clear() {
        mainHandler.post(() -> listener.onClear());
    }

    // Called from Python: block until the user sends a line or the run is stopped.
    public String readline() {
        while (true) {
            if (stopped && inputQueue.isEmpty()) {
                return null;
            }
            try {
                String line = inputQueue.poll(100, TimeUnit.MILLISECONDS);
                if (line != null) {
                    return line;
                }
            } catch (InterruptedException e) {
                return null;
            }
        }
    }

    // Called from Python: true if the user pressed Stop.
    public boolean stopped() {
        return stopped;
    }

    // Called from Python when the script has finished.
    public void done(int code) {
        running = false;
        if (finished.compareAndSet(false, true)) {
            mainHandler.post(() -> listener.onFinished(code));
        }
    }

    // Called from Python: send a JSON request to the PyPIP helper app.
    // Returns the JSON reply, or an empty string when PyPIP is unavailable.
    public String pypip(String requestJson) {
        if (pypipHost == null || requestJson == null) {
            return "";
        }
        try {
            String res = pypipHost.pypipRequest(requestJson);
            return res == null ? "" : res;
        } catch (Throwable exc) {
            return "";
        }
    }

    // Called from the UI: send a line to input().
    public void submitInput(String line) {
        inputQueue.offer(line);
    }

    // Called from the UI: request the running script to stop.
    public void stop() {
        stopped = true;
    }

    public boolean isRunning() {
        return running;
    }
}

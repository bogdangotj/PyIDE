package ru.pyide;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.Layout;
import android.util.AttributeSet;
import android.widget.EditText;

/** Code editor view that reports cursor and selection changes and draws line numbers. */
public class CodeEditText extends EditText {

    public interface OnCursorListener {
        void onCursorChanged();
    }

    private OnCursorListener cursorListener;
    private boolean showLineNumbers = true;
    private boolean numbersRight = false;
    private boolean showInvisible = false;
    private final Paint numberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint invisiblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int basePadLeft;
    private int basePadRight;

    public CodeEditText(Context context, AttributeSet attrs) {
        super(context, attrs);
        basePadLeft = getPaddingLeft();
        basePadRight = getPaddingRight();
        numberPaint.setTypeface(Typeface.MONOSPACE);
        numberPaint.setTextAlign(Paint.Align.RIGHT);
        invisiblePaint.setTypeface(Typeface.MONOSPACE);
        invisiblePaint.setTextAlign(Paint.Align.LEFT);
    }

    public void setOnCursorListener(OnCursorListener listener) {
        this.cursorListener = listener;
    }

    public void setLineNumberStyle(boolean show, boolean right, int color, float sizePx) {
        showLineNumbers = show;
        numbersRight = right;
        numberPaint.setColor(color);
        numberPaint.setTextSize(sizePx);
        applyGutterPadding();
        invalidate();
    }

    /** Marks spaces (·), tabs (→) and line ends (¶) when enabled. */
    public void setInvisibleStyle(boolean show, int color, float sizePx) {
        showInvisible = show;
        invisiblePaint.setColor(color);
        invisiblePaint.setTextSize(sizePx);
        invalidate();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int gutterWidth() {
        if (!showLineNumbers) {
            return 0;
        }
        int lines = Math.max(1, getLineCount());
        int digits = String.valueOf(lines).length();
        float charWidth = numberPaint.measureText("0");
        return (int) Math.ceil(digits * charWidth) + dp(10);
    }

    private void applyGutterPadding() {
        int gutter = gutterWidth();
        int left = gutter > 0 && !numbersRight ? gutter : basePadLeft;
        int right = gutter > 0 && numbersRight ? gutter : basePadRight;
        if (getPaddingLeft() != left || getPaddingRight() != right) {
            setPadding(left, getPaddingTop(), right, getPaddingBottom());
        }
    }

    public void refreshLineNumbers() {
        applyGutterPadding();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Layout layout = getLayout();
        if (layout == null) {
            return;
        }
        int padTop = getExtendedPaddingTop();
        int scrollY = getScrollY();
        int first = layout.getLineForVertical(Math.max(0, scrollY - padTop));
        int last = layout.getLineForVertical(Math.max(0, scrollY - padTop + getHeight()));
        if (showInvisible) {
            drawInvisible(canvas, layout, first, last, padTop, scrollY);
        }
        if (!showLineNumbers) {
            return;
        }
        int gutter = gutterWidth();
        int rightEdge = numbersRight
                ? getWidth() - dp(6)
                : getPaddingLeft() - dp(4);
        canvas.save();
        canvas.translate(getScrollX(), scrollY);
        for (int line = first; line <= last && line < layout.getLineCount(); line++) {
            float baseline = padTop + layout.getLineBaseline(line) - scrollY;
            canvas.drawText(String.valueOf(line + 1), rightEdge, baseline, numberPaint);
        }
        canvas.restore();
    }

    private void drawInvisible(Canvas canvas, Layout layout, int first, int last,
                               int padTop, int scrollY) {
        Editable text = getText();
        if (text == null) {
            return;
        }
        int len = text.length();
        int baseX = getCompoundPaddingLeft() - getScrollX();
        int width = getWidth();
        int count = layout.getLineCount();
        for (int line = first; line <= last && line < count; line++) {
            int start = layout.getLineStart(line);
            int end = Math.min(layout.getLineEnd(line), len);
            if (end - start > 4000) {
                continue;
            }
            float baseline = padTop + layout.getLineBaseline(line) - scrollY;
            for (int i = start; i < end; i++) {
                char c = text.charAt(i);
                if (c != ' ' && c != '\t') {
                    continue;
                }
                float x = baseX + layout.getPrimaryHorizontal(i);
                if (x < -dp(20) || x > width) {
                    continue;
                }
                canvas.drawText(c == ' ' ? "·" : "→", x, baseline, invisiblePaint);
            }
            if (end > start && text.charAt(end - 1) == '\n') {
                float x = baseX + layout.getPrimaryHorizontal(end - 1);
                if (x >= -dp(20) && x <= width) {
                    canvas.drawText("¶", x, baseline, invisiblePaint);
                }
            }
        }
    }

    @Override
    protected void onSelectionChanged(int selStart, int selEnd) {
        super.onSelectionChanged(selStart, selEnd);
        if (cursorListener != null) {
            cursorListener.onCursorChanged();
        }
    }
}

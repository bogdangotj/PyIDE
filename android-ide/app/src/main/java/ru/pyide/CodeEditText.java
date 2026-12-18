package ru.pyide;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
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
    private final Paint numberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int basePadLeft;
    private int basePadRight;

    public CodeEditText(Context context, AttributeSet attrs) {
        super(context, attrs);
        basePadLeft = getPaddingLeft();
        basePadRight = getPaddingRight();
        numberPaint.setTypeface(Typeface.MONOSPACE);
        numberPaint.setTextAlign(Paint.Align.RIGHT);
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
        if (!showLineNumbers) {
            return;
        }
        Layout layout = getLayout();
        if (layout == null) {
            return;
        }
        int gutter = gutterWidth();
        int padTop = getExtendedPaddingTop();
        int scrollY = getScrollY();
        int first = layout.getLineForVertical(Math.max(0, scrollY - padTop));
        int last = layout.getLineForVertical(Math.max(0, scrollY - padTop + getHeight()));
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

    @Override
    protected void onSelectionChanged(int selStart, int selEnd) {
        super.onSelectionChanged(selStart, selEnd);
        if (cursorListener != null) {
            cursorListener.onCursorChanged();
        }
    }
}

package ru.pyide;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Vertical fast-scroll slider for the code editor. */
public class FastScroller extends View {

    public interface Listener {
        void onScrolled(int progress);
    }

    private int range = 0;
    private int progress = 0;
    private int thumbColor = 0xFF9CDCFE;
    private int trackColor = 0x33000000;
    private Listener listener;
    private boolean dragging = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public FastScroller(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setColors(int thumb, int track) {
        thumbColor = thumb;
        trackColor = track;
        invalidate();
    }

    public boolean isDragging() {
        return dragging;
    }

    public void setRange(int newRange) {
        if (newRange < 0) {
            newRange = 0;
        }
        if (range != newRange) {
            range = newRange;
            if (progress > range) {
                progress = range;
            }
            invalidate();
        }
    }

    public void setProgress(int newProgress) {
        if (newProgress < 0) {
            newProgress = 0;
        }
        if (newProgress > range) {
            newProgress = range;
        }
        if (progress != newProgress) {
            progress = newProgress;
            invalidate();
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private float trackTop() {
        return dp(10);
    }

    private float trackBottom() {
        return Math.max(trackTop() + 1, getHeight() - dp(10));
    }

    private float thumbHeight() {
        float track = trackBottom() - trackTop();
        float ratio = getHeight() > 0 ? (float) getHeight() / (getHeight() + range) : 1f;
        float h = track * ratio;
        return Math.max(dp(36), Math.min(track, h));
    }

    private float thumbTop() {
        float track = trackBottom() - trackTop();
        float spare = Math.max(0, track - thumbHeight());
        float ratio = range > 0 ? (float) progress / range : 0f;
        return trackTop() + spare * ratio;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (range <= 0 || getHeight() <= 0) {
            return;
        }
        float cx = getWidth() / 2f;
        float trackW = dp(4);
        paint.setColor(trackColor);
        rect.set(cx - trackW / 2f, trackTop(), cx + trackW / 2f, trackBottom());
        canvas.drawRoundRect(rect, trackW / 2f, trackW / 2f, paint);

        float thumbW = dp(8);
        float top = thumbTop();
        paint.setColor(thumbColor);
        rect.set(cx - thumbW / 2f, top, cx + thumbW / 2f, top + thumbHeight());
        canvas.drawRoundRect(rect, thumbW / 2f, thumbW / 2f, paint);
    }

    private void updateFromTouch(float y, boolean notify) {
        float track = trackBottom() - trackTop();
        float spare = Math.max(0, track - thumbHeight());
        if (spare <= 0 || range <= 0) {
            return;
        }
        float ratio = (y - trackTop() - thumbHeight() / 2f) / spare;
        ratio = Math.max(0f, Math.min(1f, ratio));
        int newProgress = Math.round(ratio * range);
        if (newProgress != progress) {
            progress = newProgress;
            invalidate();
            if (notify && listener != null) {
                listener.onScrolled(progress);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (range <= 0) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                updateFromTouch(event.getY(), true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    updateFromTouch(event.getY(), true);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}

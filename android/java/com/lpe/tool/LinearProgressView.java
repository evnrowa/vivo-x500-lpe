package com.lpe.tool;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/**
 * Rounded Material 3 style linear progress indicator with determinate and
 * smooth indeterminate sweep modes, requiring no third-party UI libraries.
 */
public class LinearProgressView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int trackColor = 0x26000000;
    private int barColor = 0xFF006B5A;
    private float fraction = 0f;
    private boolean indeterminate = false;

    public LinearProgressView(Context context) {
        super(context);
        init();
    }

    public LinearProgressView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        trackPaint.setStyle(Paint.Style.FILL);
        barPaint.setStyle(Paint.Style.FILL);
    }

    public void setState(int track, int color, float frac, boolean indet) {
        trackColor = track;
        barColor = color;
        fraction = Math.max(0f, Math.min(1f, frac));
        indeterminate = indet;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f) {
            return;
        }
        float radius = h / 2f;

        trackPaint.setColor(trackColor);
        rect.set(0f, 0f, w, h);
        canvas.drawRoundRect(rect, radius, radius, trackPaint);

        barPaint.setColor(barColor);
        if (indeterminate) {
            float cycle = (SystemClock.uptimeMillis() % 1400L) / 1400f;
            float eased = (float) (0.5 - 0.5 * Math.cos(cycle * Math.PI * 2.0));
            float segW = w * (0.24f + 0.14f * eased);
            float travel = w + segW;
            float left = cycle * travel - segW;
            float right = left + segW;
            float cl = Math.max(0f, left);
            float cr = Math.min(w, right);
            if (cr > cl) {
                rect.set(cl, 0f, cr, h);
                canvas.drawRoundRect(rect, radius, radius, barPaint);
            }
            postInvalidateOnAnimation();
        } else if (fraction > 0f) {
            float barW = Math.max(h, w * fraction);
            rect.set(0f, 0f, Math.min(w, barW), h);
            canvas.drawRoundRect(rect, radius, radius, barPaint);
        }
    }
}

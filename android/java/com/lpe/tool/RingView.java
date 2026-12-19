package com.lpe.tool;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

public class RingView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private int trackColor = 0x33000000;
    private int arcColor = 0xFF4C56C8;
    private float fraction = 0f;
    private boolean indeterminate = false;

    public RingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float d = context.getResources().getDisplayMetrics().density;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(5f * d);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(5f * d);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setState(int track, int color, float frac, boolean indet) {
        trackColor = track;
        arcColor = color;
        fraction = Math.max(0f, Math.min(1f, frac));
        indeterminate = indet;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float inset = arcPaint.getStrokeWidth() / 2f;
        oval.set(inset, inset, getWidth() - inset, getHeight() - inset);
        trackPaint.setColor(trackColor);
        canvas.drawArc(oval, 0, 360, false, trackPaint);
        arcPaint.setColor(arcColor);
        if (indeterminate) {
            float t = (SystemClock.uptimeMillis() % 1100L) / 1100f;
            canvas.drawArc(oval, -90f + t * 360f, 86f, false, arcPaint);
            postInvalidateOnAnimation();
        } else if (fraction > 0f) {
            canvas.drawArc(oval, -90f, 360f * fraction, false, arcPaint);
        }
    }
}

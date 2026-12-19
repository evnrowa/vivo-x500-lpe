package com.lpe.tool;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Subtle Dopamine-inspired atmospheric tonal wash anchored near the top edge.
 * Kept intentionally restrained so Android Material surfaces remain crisp.
 */
public class AmbientBackdropView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int tintColor = 0xFF006B5A;
    private float maxAlpha = 0.14f;
    private int cachedW = -1;
    private int cachedH = -1;
    private int cachedColor = 0;
    private float cachedAlpha = -1f;

    public AmbientBackdropView(Context context) {
        super(context);
    }

    public AmbientBackdropView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setTint(int color, float alphaFraction) {
        if (tintColor == color && Math.abs(maxAlpha - alphaFraction) < 0.001f) {
            return;
        }
        tintColor = color;
        maxAlpha = Math.max(0f, Math.min(0.35f, alphaFraction));
        cachedW = -1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (w != cachedW || h != cachedH || tintColor != cachedColor || maxAlpha != cachedAlpha) {
            int r = Color.red(tintColor);
            int g = Color.green(tintColor);
            int b = Color.blue(tintColor);
            int aPeak = Math.round(255f * maxAlpha);
            int aMid = Math.round(255f * maxAlpha * 0.42f);
            float cx = w * 0.28f;
            float cy = -h * 0.06f;
            float radius = Math.max(w * 0.92f, h * 0.48f);
            paint.setShader(new RadialGradient(
                    cx, cy, radius,
                    new int[]{
                            Color.argb(aPeak, r, g, b),
                            Color.argb(aMid, r, g, b),
                            Color.argb(0, r, g, b)
                    },
                    new float[]{0f, 0.48f, 1f},
                    Shader.TileMode.CLAMP
            ));
            cachedW = w;
            cachedH = h;
            cachedColor = tintColor;
            cachedAlpha = maxAlpha;
        }
        canvas.drawRect(0f, 0f, w, h, paint);
    }
}

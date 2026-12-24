package com.doneysflow.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

public class FlowWaveView extends View {
    private final Paint paintPrimary = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintSecondary = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path1 = new Path();
    private final Path path2 = new Path();
    private final int c1;
    private final int c2;
    private float phase = 0f;
    private ValueAnimator waveAnimator;

    public FlowWaveView(Context ctx) {
        super(ctx);
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        this.c1 = p.accent;
        this.c2 = p.accent2;
        float d = ctx.getResources().getDisplayMetrics().density;
        paintPrimary.setStyle(Paint.Style.STROKE);
        paintPrimary.setStrokeWidth(3f * d);
        paintPrimary.setStrokeCap(Paint.Cap.ROUND);

        paintSecondary.setStyle(Paint.Style.STROKE);
        paintSecondary.setStrokeWidth(2f * d);
        paintSecondary.setStrokeCap(Paint.Cap.ROUND);
    }

    public void startWave() {
        stopWave();
        waveAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
        waveAnimator.setDuration(1400L);
        waveAnimator.setRepeatCount(ValueAnimator.INFINITE);
        waveAnimator.setInterpolator(new LinearInterpolator());
        waveAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                phase = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        waveAnimator.start();
    }

    public void stopWave() {
        if (waveAnimator != null) {
            waveAnimator.cancel();
            waveAnimator = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopWave();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0) {
            paintPrimary.setShader(new LinearGradient(
                    0, 0, w, 0,
                    new int[]{Color.TRANSPARENT, c1, c2, Color.TRANSPARENT},
                    new float[]{0f, 0.35f, 0.65f, 1f},
                    Shader.TileMode.CLAMP));
            paintSecondary.setShader(new LinearGradient(
                    0, 0, w, 0,
                    new int[]{Color.TRANSPARENT, c2, c1, Color.TRANSPARENT},
                    new float[]{0f, 0.3f, 0.7f, 1f},
                    Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float midY = h * 0.5f;
        float amp1 = h * 0.28f;
        float amp2 = h * 0.18f;

        path1.reset();
        path2.reset();
        int steps = 48;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float x = t * w;
            float env = (float) Math.sin(t * Math.PI);
            float y1 = midY + (float) Math.sin(t * Math.PI * 3.0 - phase) * amp1 * env;
            float y2 = midY + (float) Math.cos(t * Math.PI * 2.5 - phase * 1.2) * amp2 * env;
            if (i == 0) {
                path1.moveTo(x, y1);
                path2.moveTo(x, y2);
            } else {
                path1.lineTo(x, y1);
                path2.lineTo(x, y2);
            }
        }
        canvas.drawPath(path2, paintSecondary);
        canvas.drawPath(path1, paintPrimary);
    }
}

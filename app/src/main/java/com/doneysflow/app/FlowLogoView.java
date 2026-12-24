package com.doneysflow.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

public class FlowLogoView extends View {
    private static final String LOGO_TEXT = "FLOW";

    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();
    private final Matrix shaderMatrix = new Matrix();

    private final int colText;
    private final int colAccent;
    private final int colAccent2;
    private final float density;

    private LinearGradient textShader;
    private LinearGradient waveShader;
    private ValueAnimator animator;
    private float progress = 0f;
    private float textWidth = 0f;

    public FlowLogoView(Context ctx) {
        super(ctx);
        ThemeEngine.Palette p = ThemeEngine.current(ctx);
        this.colText = p.text;
        this.colAccent = p.accent;
        this.colAccent2 = p.accent2;
        this.density = ctx.getResources().getDisplayMetrics().density;

        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        textPaint.setTextSize(26f * density);
        textPaint.setLetterSpacing(0.22f);
        textPaint.setColor(colText);

        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeWidth(2.4f * density);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        textWidth = textPaint.measureText(LOGO_TEXT);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        int desiredW = (int) Math.ceil(textWidth + 12f * density);
        int textH = (int) Math.ceil(fm.descent - fm.ascent);
        int desiredH = textH + (int) Math.ceil(10f * density);
        setMeasuredDimension(
                resolveSize(desiredW, widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0) {
            float span = Math.max(textWidth, w);
            textShader = new LinearGradient(
                    0f, 0f, span, 0f,
                    new int[]{colText, colAccent, colAccent2, colText},
                    new float[]{0f, 0.35f, 0.65f, 1f},
                    Shader.TileMode.MIRROR);
            textPaint.setShader(textShader);

            waveShader = new LinearGradient(
                    0f, 0f, span, 0f,
                    new int[]{Color.TRANSPARENT, colAccent, colAccent2, Color.TRANSPARENT},
                    new float[]{0f, 0.25f, 0.75f, 1f},
                    Shader.TileMode.CLAMP);
            wavePaint.setShader(waveShader);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAnim();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnim();
        super.onDetachedFromWindow();
    }

    private void startAnim() {
        stopAnim();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(2400L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                progress = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    private void stopAnim() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float span = Math.max(textWidth, 1f);
        if (textShader != null) {
            shaderMatrix.setTranslate(progress * span * 2f, 0f);
            textShader.setLocalMatrix(shaderMatrix);
        }

        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = -fm.ascent;
        canvas.drawText(LOGO_TEXT, 0f, baseline, textPaint);

        float waveY = baseline + 5.5f * density;
        float amp = 2.6f * density;
        float phase = (float) (progress * Math.PI * 2.0);
        int steps = 28;
        wavePath.reset();
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / (float) steps;
            float x = t * span;
            float env = (float) Math.sin(t * Math.PI);
            float y = waveY + (float) Math.sin(t * Math.PI * 3.0 - phase) * amp * env;
            if (i == 0) {
                wavePath.moveTo(x, y);
            } else {
                wavePath.lineTo(x, y);
            }
        }
        canvas.drawPath(wavePath, wavePaint);
    }
}

package com.doneysflow.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

public class NavIcons extends View {
    public static final int ICON_HOME = 0;
    public static final int ICON_ENQ = 1;
    public static final int ICON_CUSTOMERS = 2;
    public static final int ICON_VEHICLES = 3;
    public static final int ICON_RECORDS = 4;

    private final int iconType;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public NavIcons(Context ctx, int iconType, int color, boolean active) {
        super(ctx);
        this.iconType = iconType;
        float d = ctx.getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((active ? 2.1f : 1.7f) * d);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    public void setIconColor(int color, boolean active) {
        float d = getResources().getDisplayMetrics().density;
        paint.setColor(color);
        paint.setStrokeWidth((active ? 2.1f : 1.7f) * d);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        path.reset();
        if (iconType == ICON_HOME) {
            path.moveTo(w * 0.14f, h * 0.48f);
            path.lineTo(w * 0.50f, h * 0.16f);
            path.lineTo(w * 0.86f, h * 0.48f);
            c.drawPath(path, paint);
            path.reset();
            path.moveTo(w * 0.24f, h * 0.46f);
            path.lineTo(w * 0.24f, h * 0.84f);
            path.lineTo(w * 0.76f, h * 0.84f);
            path.lineTo(w * 0.76f, h * 0.46f);
            c.drawPath(path, paint);
        } else if (iconType == ICON_ENQ) {
            rect.set(w * 0.18f, h * 0.14f, w * 0.82f, h * 0.86f);
            c.drawRoundRect(rect, w * 0.1f, w * 0.1f, paint);
            c.drawLine(w * 0.32f, h * 0.36f, w * 0.68f, h * 0.36f, paint);
            c.drawLine(w * 0.32f, h * 0.52f, w * 0.68f, h * 0.52f, paint);
            c.drawLine(w * 0.32f, h * 0.68f, w * 0.54f, h * 0.68f, paint);
        } else if (iconType == ICON_CUSTOMERS) {
            c.drawCircle(w * 0.50f, h * 0.33f, w * 0.17f, paint);
            rect.set(w * 0.20f, h * 0.57f, w * 0.80f, h * 1.02f);
            c.drawArc(rect, 180f, 180f, false, paint);
        } else if (iconType == ICON_VEHICLES) {
            path.moveTo(w * 0.16f, h * 0.62f);
            path.lineTo(w * 0.26f, h * 0.32f);
            path.lineTo(w * 0.74f, h * 0.32f);
            path.lineTo(w * 0.84f, h * 0.62f);
            c.drawPath(path, paint);
            rect.set(w * 0.12f, h * 0.54f, w * 0.88f, h * 0.76f);
            c.drawRoundRect(rect, w * 0.08f, w * 0.08f, paint);
            c.drawCircle(w * 0.28f, h * 0.78f, w * 0.07f, paint);
            c.drawCircle(w * 0.72f, h * 0.78f, w * 0.07f, paint);
        } else {
            rect.set(w * 0.14f, h * 0.18f, w * 0.86f, h * 0.82f);
            c.drawRoundRect(rect, w * 0.08f, w * 0.08f, paint);
            c.drawLine(w * 0.14f, h * 0.40f, w * 0.86f, h * 0.40f, paint);
            c.drawLine(w * 0.14f, h * 0.61f, w * 0.86f, h * 0.61f, paint);
            c.drawLine(w * 0.44f, h * 0.40f, w * 0.44f, h * 0.82f, paint);
        }
    }
}

package com.example.crosshair;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

public class CrosshairView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private int color = Color.RED, alpha = 255, thick = 3, arm = 20, gap = 6, offX = 0, offY = 0;

    public CrosshairView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    public void load(SharedPreferences p) {
        color = p.getInt("color", Color.RED);
        alpha = p.getInt("alpha", 255);
        thick = p.getInt("thick", 3);
        arm = p.getInt("arm", 20);
        gap = p.getInt("gap", 6);
        offX = p.getInt("offx", 0);
        offY = p.getInt("offy", 0);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f + offX * density;
        float cy = getHeight() / 2f + offY * density;
        float g = gap * density;
        float a = arm * density;
        paint.setColor(color);
        paint.setAlpha(alpha);
        paint.setStrokeWidth(thick * density);
        c.drawLine(cx - g - a, cy, cx - g, cy, paint); // лево
        c.drawLine(cx + g, cy, cx + g + a, cy, paint); // право
        c.drawLine(cx, cy - g - a, cx, cy - g, paint); // верх
        c.drawLine(cx, cy + g, cx, cy + g + a, paint); // низ
    }
}

package com.example.crosshair;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.MotionEvent;
import android.view.View;

public class ColorWheelView extends View {
    public interface Listener { void onColor(int color); }

    private final Paint huePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint satPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float hue = 0f, sat = 1f, val = 1f;
    private float cx, cy, r;
    private Listener listener;

    public ColorWheelView(Context c) {
        super(c);
        dimPaint.setColor(Color.BLACK);
        ringPaint.setStyle(Paint.Style.STROKE);
    }

    public void setListener(Listener l) { listener = l; }

    public int getColor() {
        return Color.HSVToColor(new float[]{hue, sat, val});
    }

    /** Устанавливает цвет без вызова слушателя. */
    public void setColor(int col) {
        float[] hsv = new float[3];
        Color.colorToHSV(col, hsv);
        hue = hsv[0];
        sat = hsv[1];
        val = hsv[2];
        invalidate();
    }

    public float getBrightness() { return val; }

    public void setBrightness(float v) {
        val = v;
        invalidate();
        fire();
    }

    private void fire() {
        if (listener != null) listener.onColor(getColor());
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        cx = w / 2f;
        cy = h / 2f;
        r = Math.min(w, h) / 2f - 8f;
        int[] cols = {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF,
                0xFF0000FF, 0xFFFF00FF, 0xFFFF0000};
        huePaint.setShader(new SweepGradient(cx, cy, cols, null));
        satPaint.setShader(new RadialGradient(cx, cy, r, 0xFFFFFFFF, 0x00FFFFFF,
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawCircle(cx, cy, r, huePaint);
        c.drawCircle(cx, cy, r, satPaint);
        dimPaint.setAlpha((int) ((1f - val) * 255));
        c.drawCircle(cx, cy, r, dimPaint);

        double a = Math.toRadians(hue);
        float px = cx + (float) Math.cos(a) * sat * r;
        float py = cy + (float) Math.sin(a) * sat * r;
        ringPaint.setColor(Color.WHITE);
        ringPaint.setStrokeWidth(5f);
        c.drawCircle(px, py, 16f, ringPaint);
        ringPaint.setColor(Color.BLACK);
        ringPaint.setStrokeWidth(2f);
        c.drawCircle(px, py, 16f, ringPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
            float dx = e.getX() - cx, dy = e.getY() - cy;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            sat = Math.min(1f, d / r);
            hue = (float) Math.toDegrees(Math.atan2(dy, dx));
            if (hue < 0) hue += 360f;
            invalidate();
            fire();
        }
        return true;
    }
}

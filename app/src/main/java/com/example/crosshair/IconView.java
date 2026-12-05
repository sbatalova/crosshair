package com.example.crosshair;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

public class IconView extends View {
    public static final int CROSSHAIR = 0, HEART = 1, PENCIL = 2, PLAYPAUSE = 3, UNDO = 4,
            ERASER = 5, LAYERS = 6, GRID = 7, IMAGE = 8, COLOR = 9;

    private final int type;
    private boolean active = false;
    private int dotColor = 0xFFFF0000;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public IconView(Context c, int type) {
        super(c);
        this.type = type;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setActive(boolean a) {
        active = a;
        invalidate();
    }

    public void setDotColor(int c) {
        dotColor = c;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) * 0.32f;
        p.setColor(active ? Ui.ACCENT : Ui.MUTED);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * 0.2f);

        switch (type) {
            case CROSSHAIR: {
                float g = r * 0.3f;
                c.drawLine(cx - r, cy, cx - g, cy, p);
                c.drawLine(cx + g, cy, cx + r, cy, p);
                c.drawLine(cx, cy - r, cx, cy - g, p);
                c.drawLine(cx, cy + g, cx, cy + r, p);
                break;
            }
            case HEART: {
                float s = r * 0.95f;
                path.reset();
                path.moveTo(cx, cy + s * 0.85f);
                path.cubicTo(cx - s * 1.35f, cy + s * 0.05f, cx - s * 0.85f, cy - s * 0.95f,
                        cx, cy - s * 0.30f);
                path.cubicTo(cx + s * 0.85f, cy - s * 0.95f, cx + s * 1.35f, cy + s * 0.05f,
                        cx, cy + s * 0.85f);
                path.close();
                if (active) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            }
            case PENCIL: {
                c.save();
                c.rotate(45, cx, cy);
                float w = r * 0.3f;
                path.reset();
                path.moveTo(cx - w, cy - r);
                path.lineTo(cx + w, cy - r);
                path.lineTo(cx + w, cy + r * 0.35f);
                path.lineTo(cx, cy + r);
                path.lineTo(cx - w, cy + r * 0.35f);
                path.close();
                c.drawPath(path, p);
                c.drawLine(cx - w, cy - r * 0.55f, cx + w, cy - r * 0.55f, p);
                c.drawLine(cx - w, cy + r * 0.35f, cx + w, cy + r * 0.35f, p);
                c.restore();
                break;
            }
            case PLAYPAUSE: {
                p.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(cx - r, cy - r * 0.6f);
                path.lineTo(cx - r, cy + r * 0.6f);
                path.lineTo(cx - r * 0.1f, cy);
                path.close();
                c.drawPath(path, p);
                c.drawRect(cx + r * 0.25f, cy - r * 0.6f, cx + r * 0.5f, cy + r * 0.6f, p);
                c.drawRect(cx + r * 0.75f, cy - r * 0.6f, cx + r, cy + r * 0.6f, p);
                break;
            }
            case UNDO: {
                float rad = r * 0.75f;
                float ccy = cy + r * 0.1f;
                rect.set(cx - rad, ccy - rad, cx + rad, ccy + rad);
                c.drawArc(rect, 200f, 250f, false, p);
                double a0 = Math.toRadians(200);
                float px = (float) (cx + rad * Math.cos(a0));
                float py = (float) (ccy + rad * Math.sin(a0));
                float dx = (float) Math.sin(a0), dy = (float) -Math.cos(a0);
                float rx = (float) Math.cos(a0), ry = (float) Math.sin(a0);
                float h = r * 0.5f, w = r * 0.35f;
                p.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(px + dx * h, py + dy * h);
                path.lineTo(px + rx * w, py + ry * w);
                path.lineTo(px - rx * w, py - ry * w);
                path.close();
                c.drawPath(path, p);
                break;
            }
            case ERASER: {
                c.save();
                c.rotate(-45, cx, cy);
                rect.set(cx - r, cy - r * 0.45f, cx + r, cy + r * 0.45f);
                c.drawRoundRect(rect, r * 0.15f, r * 0.15f, p);
                c.drawLine(cx - r * 0.2f, cy - r * 0.45f, cx - r * 0.2f, cy + r * 0.45f, p);
                c.restore();
                break;
            }
            case LAYERS: {
                for (int i = 0; i < 3; i++) {
                    float y = cy - r * 0.85f + i * r * 0.5f;
                    path.reset();
                    path.moveTo(cx, y);
                    path.lineTo(cx + r, y + r * 0.35f);
                    path.lineTo(cx, y + r * 0.7f);
                    path.lineTo(cx - r, y + r * 0.35f);
                    path.close();
                    c.drawPath(path, p);
                }
                break;
            }
            case GRID: {
                rect.set(cx - r, cy - r, cx + r, cy + r);
                c.drawRoundRect(rect, r * 0.15f, r * 0.15f, p);
                float t = r * 2f / 3f;
                c.drawLine(cx - r + t, cy - r, cx - r + t, cy + r, p);
                c.drawLine(cx - r + 2 * t, cy - r, cx - r + 2 * t, cy + r, p);
                c.drawLine(cx - r, cy - r + t, cx + r, cy - r + t, p);
                c.drawLine(cx - r, cy - r + 2 * t, cx + r, cy - r + 2 * t, p);
                break;
            }
            case IMAGE: {
                rect.set(cx - r, cy - r * 0.75f, cx + r, cy + r * 0.75f);
                c.drawRoundRect(rect, r * 0.15f, r * 0.15f, p);
                path.reset();
                path.moveTo(cx - r * 0.9f, cy + r * 0.6f);
                path.lineTo(cx - r * 0.3f, cy);
                path.lineTo(cx + r * 0.1f, cy + r * 0.4f);
                path.lineTo(cx + r * 0.4f, cy + r * 0.1f);
                path.lineTo(cx + r * 0.9f, cy + r * 0.6f);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx - r * 0.45f, cy - r * 0.3f, r * 0.15f, p);
                break;
            }
            case COLOR: {
                p.setStyle(Paint.Style.FILL);
                p.setColor(dotColor);
                c.drawCircle(cx, cy, r * 0.95f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(r * 0.15f);
                p.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, r * 0.95f, p);
                break;
            }
            default:
                break;
        }
    }
}

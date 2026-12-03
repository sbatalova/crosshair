package com.example.crosshair;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayDeque;

public class DrawView extends View {
    public static final int N = 512; // размер рисунка в пикселях (квадрат)

    private final Bitmap bmp = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
    private final Canvas bc = new Canvas(bmp);
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint guide = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint();
    private final RectF dst = new RectF();
    private final ArrayDeque<Bitmap> undo = new ArrayDeque<>();

    private boolean eraser = false;
    private boolean showGuide = true;
    private int color = Color.RED;
    private float size = 16f;
    private float lx, ly;

    public DrawView(Context c) {
        super(c);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
        guide.setStyle(Paint.Style.STROKE);
        guide.setColor(0x99FFFFFF);
        guide.setStrokeWidth(2f);
        bg.setColor(0xFF2B2B2B);
    }

    public void setColor(int c) { color = c; }
    public void setSize(float s) { size = s; }
    public void setEraser(boolean e) { eraser = e; }
    public void setShowGuide(boolean g) { showGuide = g; invalidate(); }
    public boolean isShowGuide() { return showGuide; }
    public Bitmap getBitmap() { return bmp; }

    public void loadBitmap(Bitmap b) {
        bc.drawBitmap(b, null, new RectF(0, 0, N, N), bmpPaint);
        invalidate();
    }

    public void insertImage(Bitmap src) {
        pushUndo();
        float s = Math.min((float) N / src.getWidth(), (float) N / src.getHeight());
        float w = src.getWidth() * s, h = src.getHeight() * s;
        RectF r = new RectF((N - w) / 2f, (N - h) / 2f, (N + w) / 2f, (N + h) / 2f);
        bc.drawBitmap(src, null, r, bmpPaint);
        invalidate();
    }

    private void pushUndo() {
        Bitmap copy = bmp.copy(Bitmap.Config.ARGB_8888, false);
        if (copy == null) return;
        undo.push(copy);
        if (undo.size() > 20) undo.removeLast();
    }

    public void undo() {
        if (undo.isEmpty()) return;
        Bitmap b = undo.pop();
        bc.drawColor(0, PorterDuff.Mode.CLEAR);
        bc.drawBitmap(b, 0, 0, null);
        b.recycle();
        invalidate();
    }

    public void clearAll() {
        pushUndo();
        bc.drawColor(0, PorterDuff.Mode.CLEAR);
        invalidate();
    }

    private void setupBrush() {
        brush.setStrokeWidth(size);
        if (eraser) {
            brush.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            brush.setColor(Color.TRANSPARENT);
        } else {
            brush.setXfermode(null);
            brush.setColor(color);
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        int s = MeasureSpec.getSize(w);
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, bg);
        dst.set(0, 0, w, h);
        c.drawBitmap(bmp, null, dst, bmpPaint);
        if (showGuide) {
            float cx = w / 2f, cy = h / 2f;
            c.drawLine(cx, 0, cx, h, guide);
            c.drawLine(0, cy, w, cy, guide);
            c.drawCircle(cx, cy, w * 0.02f, guide);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() * N / getWidth();
        float y = e.getY() * N / getHeight();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                pushUndo();
                setupBrush();
                lx = x;
                ly = y;
                bc.drawPoint(x, y, brush);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getHistorySize(); i++) {
                    float hx = e.getHistoricalX(i) * N / getWidth();
                    float hy = e.getHistoricalY(i) * N / getHeight();
                    bc.drawLine(lx, ly, hx, hy, brush);
                    lx = hx;
                    ly = hy;
                }
                bc.drawLine(lx, ly, x, y, brush);
                lx = x;
                ly = y;
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }
}

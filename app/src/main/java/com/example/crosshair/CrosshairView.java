package com.example.crosshair;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.io.File;
import java.util.ArrayList;

public class CrosshairView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF dst = new RectF();
    private final float density;
    private int alpha = 255, offX = 0, offY = 0;
    private boolean crisp = false;
    private int imgSize = 100, fps = 8, frameIdx = 0;
    private long customVer = -1;
    private final ArrayList<Bitmap> frames = new ArrayList<>();
    private boolean animating = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!animating || frames.size() < 2) {
                animating = false;
                return;
            }
            frameIdx = (frameIdx + 1) % frames.size();
            invalidate();
            postDelayed(this, 1000L / Math.max(1, fps));
        }
    };

    public CrosshairView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0xFFFF0000);
    }

    public void load(SharedPreferences p) {
        alpha = p.getInt("alpha", 255);
        offX = p.getInt("offx", 0);
        offY = p.getInt("offy", 0);
        imgSize = p.getInt("imgsize", 100);
        fps = Math.max(1, p.getInt("fps", 8));
        crisp = p.getBoolean("crisp", false);

        long ver = p.getLong("imgver", 0);
        int count = p.getInt("framecount", 0);
        if (ver != customVer || (frames.isEmpty() && count > 0)) {
            loadFrames(count);
            customVer = ver;
        }
        updateAnim();
        invalidate();
    }

    private void loadFrames(int count) {
        for (Bitmap b : frames) b.recycle();
        frames.clear();
        File dir = new File(getContext().getFilesDir(), "out");
        for (int i = 0; i < count; i++) {
            File f = new File(dir, "frame_" + i + ".png");
            if (!f.exists()) break;
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (b != null) frames.add(b);
        }
        frameIdx = 0;
    }

    private void updateAnim() {
        boolean need = frames.size() > 1 && isAttachedToWindow();
        if (need && !animating) {
            animating = true;
            postDelayed(tick, 1000L / Math.max(1, fps));
        } else if (!need && animating) {
            animating = false;
            removeCallbacks(tick);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnim();
    }

    @Override
    protected void onDetachedFromWindow() {
        animating = false;
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f + offX * density;
        float cy = getHeight() / 2f + offY * density;
        float s = imgSize * density;

        if (!frames.isEmpty()) {
            Bitmap fb = frames.get(frameIdx % frames.size());
            float half = s / 2f;
            dst.set(cx - half, cy - half, cx + half, cy + half);
            bmpPaint.setAlpha(alpha);
            bmpPaint.setFilterBitmap(!crisp);
            c.drawBitmap(fb, null, dst, bmpPaint);
            return;
        }

        // Запасной вариант, пока рисунок не сохранён: обычный плюс с пустым центром
        float g = s * 0.086f, a = s * 0.25f;
        paint.setAlpha(alpha);
        paint.setStrokeWidth(s * 0.027f);
        c.drawLine(cx - g - a, cy, cx - g, cy, paint);
        c.drawLine(cx + g, cy, cx + g + a, cy, paint);
        c.drawLine(cx, cy - g - a, cx, cy - g, paint);
        c.drawLine(cx, cy + g, cx, cy + g + a, paint);
    }
}

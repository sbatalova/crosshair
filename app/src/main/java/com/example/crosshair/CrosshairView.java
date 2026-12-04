package com.example.crosshair;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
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
    private int color = Color.RED, alpha = 255, thick = 3, arm = 20, gap = 6, offX = 0, offY = 0;

    private boolean useCustom = false, crisp = false;
    private int imgSize = 150, fps = 8, frameIdx = 0;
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
        imgSize = p.getInt("imgsize", 150);
        fps = Math.max(1, p.getInt("fps", 8));
        crisp = p.getBoolean("crisp", false);
        useCustom = p.getBoolean("custom", false);

        if (useCustom) {
            long ver = p.getLong("imgver", 0);
            if (frames.isEmpty() || ver != customVer) {
                loadFrames(p.getInt("framecount", 0));
                customVer = ver;
            }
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
        boolean need = useCustom && frames.size() > 1 && isAttachedToWindow();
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

        // Свой рисунок (или анимация): центр картинки = центр прицела
        if (useCustom && !frames.isEmpty()) {
            Bitmap fb = frames.get(frameIdx % frames.size());
            float half = imgSize * density / 2f;
            dst.set(cx - half, cy - half, cx + half, cy + half);
            bmpPaint.setAlpha(alpha);
            bmpPaint.setFilterBitmap(!crisp);
            c.drawBitmap(fb, null, dst, bmpPaint);
            return;
        }

        // Обычный прицел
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

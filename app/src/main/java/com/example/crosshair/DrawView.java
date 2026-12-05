package com.example.crosshair;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;

public class DrawView extends View {
    public static final int N = 512;        // размер рисунка (квадрат, пикселей)
    public static final int MAX_FRAMES = 10;
    public static final int MAX_LAYERS = 4;

    private static class UndoStep { int f, l; Bitmap b; }

    // frames.get(кадр).get(слой)
    private final ArrayList<ArrayList<Bitmap>> frames = new ArrayList<>();
    private final ArrayList<Boolean> layerVis = new ArrayList<>();
    private int curFrame = 0, curLayer = 0;
    private Canvas bc;

    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cellPaint = new Paint();
    private final Paint viewPaint = new Paint();
    private final Paint smoothPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint onionPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint guide = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint();
    private final Paint bg = new Paint();
    private final RectF dst = new RectF();
    private final ArrayDeque<UndoStep> undo = new ArrayDeque<>();

    private boolean eraser = false, showGuide = true, onion = false;
    private boolean previewMode = false, modified = false;
    private int color = 0xFFFF0000;
    private float size = 16f;
    private int gridN = 0;
    private float lx, ly;
    private int lcx, lcy;
    private Runnable onChange;

    // вставка картинки
    private Bitmap pending;
    private float pendX, pendY, pendScale = 0.5f, grabDx, grabDy;

    // проигрывание
    private boolean playing = false;
    private int playIdx = 0, playFps = 8;
    private final Runnable playTick = new Runnable() {
        @Override public void run() {
            if (!playing) return;
            playIdx = (playIdx + 1) % frames.size();
            invalidate();
            postDelayed(this, 1000L / Math.max(1, playFps));
        }
    };

    public DrawView(Context c) {
        super(c);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
        cellPaint.setStyle(Paint.Style.FILL);
        cellPaint.setAntiAlias(false);
        guide.setStyle(Paint.Style.STROKE);
        guide.setColor(0x99FFFFFF);
        guide.setStrokeWidth(2f);
        gridPaint.setColor(0x44FFFFFF);
        gridPaint.setStrokeWidth(1f);
        bg.setColor(0xFF2B2B2B);

        ArrayList<Bitmap> first = new ArrayList<>();
        first.add(newBitmap());
        frames.add(first);
        layerVis.add(true);
        selectCurrent();
    }

    private static Bitmap newBitmap() {
        return Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
    }

    private void selectCurrent() {
        bc = new Canvas(frames.get(curFrame).get(curLayer));
    }

    private void fire() {
        if (onChange != null) onChange.run();
    }

    // ===== настройки =====
    public void setOnChange(Runnable r) { onChange = r; }
    public void setColor(int c) { color = c; }
    public void setSize(float s) { size = s; }
    public void setEraser(boolean e) { eraser = e; }
    public void setShowGuide(boolean g) { showGuide = g; invalidate(); }
    public boolean isShowGuide() { return showGuide; }
    public void setOnion(boolean o) { onion = o; invalidate(); }
    public boolean isOnion() { return onion; }
    public void setGrid(int n) { gridN = n; invalidate(); }
    public int getGrid() { return gridN; }
    public void setPreviewMode(boolean b) { previewMode = b; invalidate(); }
    public void markModified() { modified = true; }

    /** Возвращает true, если были изменения с прошлого вызова. */
    public boolean consumeModified() {
        boolean m = modified;
        modified = false;
        return m;
    }

    // ===== кадры и слои =====
    public int frameCount() { return frames.size(); }
    public int layerCount() { return layerVis.size(); }
    public int getCurFrame() { return curFrame; }
    public int getCurLayer() { return curLayer; }
    public boolean isLayerVisible(int l) { return layerVis.get(l); }

    public void selectFrame(int f) {
        if (f < 0 || f >= frames.size()) return;
        curFrame = f;
        selectCurrent();
        invalidate();
        fire();
    }

    public void selectLayer(int l) {
        if (l < 0 || l >= layerVis.size()) return;
        curLayer = l;
        selectCurrent();
        invalidate();
        fire();
    }

    public void toggleLayer(int l) {
        layerVis.set(l, !layerVis.get(l));
        modified = true;
        invalidate();
        fire();
    }

    public boolean addLayer() {
        if (layerVis.size() >= MAX_LAYERS) return false;
        int pos = curLayer + 1;
        for (ArrayList<Bitmap> fr : frames) fr.add(pos, newBitmap());
        layerVis.add(pos, true);
        curLayer = pos;
        modified = true;
        clearUndo();
        selectCurrent();
        invalidate();
        fire();
        return true;
    }

    public boolean deleteLayer() {
        if (layerVis.size() <= 1) return false;
        int pos = curLayer;
        for (ArrayList<Bitmap> fr : frames) {
            Bitmap b = fr.remove(pos);
            b.recycle();
        }
        layerVis.remove(pos);
        curLayer = Math.min(pos, layerVis.size() - 1);
        modified = true;
        clearUndo();
        selectCurrent();
        invalidate();
        fire();
        return true;
    }

    public void moveLayer(int dir) {
        int to = curLayer + dir;
        if (to < 0 || to >= layerVis.size()) return;
        for (ArrayList<Bitmap> fr : frames) Collections.swap(fr, curLayer, to);
        Collections.swap(layerVis, curLayer, to);
        curLayer = to;
        modified = true;
        clearUndo();
        selectCurrent();
        invalidate();
        fire();
    }

    public boolean addFrame(boolean copy) {
        if (frames.size() >= MAX_FRAMES) return false;
        ArrayList<Bitmap> nf = new ArrayList<>();
        for (Bitmap src : frames.get(curFrame)) {
            Bitmap b = newBitmap();
            if (copy) new Canvas(b).drawBitmap(src, 0, 0, null);
            nf.add(b);
        }
        frames.add(curFrame + 1, nf);
        curFrame++;
        modified = true;
        clearUndo();
        selectCurrent();
        invalidate();
        fire();
        return true;
    }

    public boolean deleteFrame() {
        if (frames.size() <= 1) return false;
        ArrayList<Bitmap> removed = frames.remove(curFrame);
        for (Bitmap b : removed) b.recycle();
        curFrame = Math.min(curFrame, frames.size() - 1);
        modified = true;
        clearUndo();
        selectCurrent();
        invalidate();
        fire();
        return true;
    }

    public void moveFrame(int dir) {
        int to = curFrame + dir;
        if (to < 0 || to >= frames.size()) return;
        Collections.swap(frames, curFrame, to);
        curFrame = to;
        modified = true;
        clearUndo();
        selectCurrent();
        invalidate();
        fire();
    }

    // ===== проект =====
    public void initProject(int fc, int lc, String vis) {
        stopPlay();
        clearUndo();
        pending = null;
        for (ArrayList<Bitmap> fr : frames) for (Bitmap b : fr) b.recycle();
        frames.clear();
        layerVis.clear();
        fc = Math.max(1, Math.min(MAX_FRAMES, fc));
        lc = Math.max(1, Math.min(MAX_LAYERS, lc));
        for (int f = 0; f < fc; f++) {
            ArrayList<Bitmap> fr = new ArrayList<>();
            for (int l = 0; l < lc; l++) fr.add(newBitmap());
            frames.add(fr);
        }
        for (int l = 0; l < lc; l++) {
            layerVis.add(vis == null || l >= vis.length() || vis.charAt(l) != '0');
        }
        curFrame = 0;
        curLayer = 0;
        selectCurrent();
        invalidate();
        fire();
    }

    /** Стандартный прицел: красный плюс с пустым центром. */
    public void resetToDefault() {
        initProject(1, 1, "1");
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFF0000);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(14f);
        p.setStrokeCap(Paint.Cap.ROUND);
        float c = N / 2f, gap = 44f, arm = 128f;
        bc.drawLine(c - gap - arm, c, c - gap, c, p);
        bc.drawLine(c + gap, c, c + gap + arm, c, p);
        bc.drawLine(c, c - gap - arm, c, c - gap, p);
        bc.drawLine(c, c + gap, c, c + gap + arm, p);
        modified = true;
        invalidate();
    }

    public void resetToBlank() {
        initProject(1, 1, "1");
        modified = true;
    }

    public void setLayerBitmap(int f, int l, Bitmap src) {
        if (f >= frames.size() || l >= layerVis.size()) return;
        new Canvas(frames.get(f).get(l)).drawBitmap(src, null, new RectF(0, 0, N, N), smoothPaint);
        invalidate();
    }

    public Bitmap getLayerBitmap(int f, int l) { return frames.get(f).get(l); }

    public Bitmap compositeFrame(int f) {
        Bitmap out = newBitmap();
        Canvas c = new Canvas(out);
        ArrayList<Bitmap> ls = frames.get(f);
        for (int l = 0; l < ls.size(); l++) {
            if (layerVis.get(l)) c.drawBitmap(ls.get(l), 0, 0, null);
        }
        return out;
    }

    public void drawFrameTo(Canvas c, int f, RectF d, Paint p) {
        if (f < 0 || f >= frames.size()) return;
        ArrayList<Bitmap> ls = frames.get(f);
        for (int l = 0; l < ls.size(); l++) {
            if (layerVis.get(l)) c.drawBitmap(ls.get(l), null, d, p);
        }
    }

    public String visString() {
        StringBuilder sb = new StringBuilder();
        for (Boolean v : layerVis) sb.append(v ? '1' : '0');
        return sb.toString();
    }

    // ===== отмена =====
    private void pushUndo() {
        Bitmap copy = frames.get(curFrame).get(curLayer).copy(Bitmap.Config.ARGB_8888, false);
        modified = true;
        if (copy == null) return;
        UndoStep s = new UndoStep();
        s.f = curFrame;
        s.l = curLayer;
        s.b = copy;
        undo.push(s);
        if (undo.size() > 15) {
            UndoStep old = undo.removeLast();
            old.b.recycle();
        }
    }

    private void clearUndo() {
        for (UndoStep s : undo) s.b.recycle();
        undo.clear();
    }

    public void undo() {
        if (undo.isEmpty()) return;
        UndoStep s = undo.pop();
        curFrame = s.f;
        curLayer = s.l;
        selectCurrent();
        bc.drawColor(0, PorterDuff.Mode.CLEAR);
        bc.drawBitmap(s.b, 0, 0, null);
        s.b.recycle();
        modified = true;
        invalidate();
        fire();
    }

    public void clearLayer() {
        pushUndo();
        bc.drawColor(0, PorterDuff.Mode.CLEAR);
        invalidate();
    }

    // ===== вставка картинки =====
    public void beginPlacement(Bitmap b) {
        pending = b;
        pendScale = 0.5f;
        pendX = N / 2f;
        pendY = N / 2f;
        invalidate();
    }

    public boolean isPlacing() { return pending != null; }

    public void setPlacementScale(float s) {
        pendScale = s;
        invalidate();
    }

    public void cancelPlacement() {
        pending = null;
        invalidate();
    }

    private RectF pendRect(float k) {
        float s = pendScale * N;
        float pw, ph;
        if (pending.getWidth() >= pending.getHeight()) {
            pw = s;
            ph = s * pending.getHeight() / pending.getWidth();
        } else {
            ph = s;
            pw = s * pending.getWidth() / pending.getHeight();
        }
        return new RectF((pendX - pw / 2f) * k, (pendY - ph / 2f) * k,
                (pendX + pw / 2f) * k, (pendY + ph / 2f) * k);
    }

    /** Картинка кладётся на новый слой (если есть место), иначе на текущий. */
    public void commitPlacement() {
        if (pending == null) return;
        if (layerVis.size() < MAX_LAYERS) addLayer(); else pushUndo();
        bc.drawBitmap(pending, null, pendRect(1f), smoothPaint);
        pending = null;
        modified = true;
        invalidate();
        fire();
    }

    // ===== проигрывание =====
    public boolean isPlaying() { return playing; }
    public void setPlayFps(int f) { playFps = f; }

    public void startPlay(int fps) {
        if (frames.size() < 2) return;
        playFps = fps;
        playing = true;
        playIdx = 0;
        removeCallbacks(playTick);
        postDelayed(playTick, 1000L / Math.max(1, fps));
        invalidate();
    }

    public void stopPlay() {
        playing = false;
        removeCallbacks(playTick);
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopPlay();
        super.onDetachedFromWindow();
    }

    // ===== рисование =====
    private void setupBrush() {
        brush.setStrokeWidth(size);
        if (eraser) {
            brush.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            brush.setColor(0);
        } else {
            brush.setXfermode(null);
            brush.setColor(color);
        }
    }

    private void setupCell() {
        if (eraser) {
            cellPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            cellPaint.setColor(0);
        } else {
            cellPaint.setXfermode(null);
            cellPaint.setColor(color);
        }
    }

    private void fillCell(int cx, int cy) {
        int cs = N / gridN;
        bc.drawRect(cx * cs, cy * cs, (cx + 1) * cs, (cy + 1) * cs, cellPaint);
    }

    private void gridLine(int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            fillCell(x0, y0);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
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
        boolean clean = playing || previewMode;
        c.drawRect(0, 0, w, h, bg);
        dst.set(0, 0, w, h);
        viewPaint.setFilterBitmap(gridN == 0);

        // призрак предыдущего кадра
        if (!clean && onion && curFrame > 0) {
            onionPaint.setAlpha(70);
            ArrayList<Bitmap> prev = frames.get(curFrame - 1);
            for (int l = 0; l < prev.size(); l++) {
                if (layerVis.get(l)) c.drawBitmap(prev.get(l), null, dst, onionPaint);
            }
        }

        int fi = playing ? Math.min(playIdx, frames.size() - 1) : curFrame;
        ArrayList<Bitmap> ls = frames.get(fi);
        for (int l = 0; l < ls.size(); l++) {
            if (layerVis.get(l)) c.drawBitmap(ls.get(l), null, dst, viewPaint);
        }
        if (clean) return;

        if (pending != null) {
            smoothPaint.setAlpha(200);
            RectF r = pendRect(w / N);
            c.drawBitmap(pending, null, r, smoothPaint);
            smoothPaint.setAlpha(255);
            c.drawRect(r, guide);
        }

        if (gridN > 0) {
            for (int i = 1; i < gridN; i++) {
                float p = w * i / gridN;
                c.drawLine(p, 0, p, h, gridPaint);
                c.drawLine(0, p, w, p, gridPaint);
            }
        }

        if (showGuide) {
            float cx = w / 2f, cy = h / 2f;
            c.drawLine(cx, 0, cx, h, guide);
            c.drawLine(0, cy, w, cy, guide);
            c.drawCircle(cx, cy, w * 0.02f, guide);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (playing || previewMode) return false;
        float x = e.getX() * N / getWidth();
        float y = e.getY() * N / getHeight();
        int act = e.getActionMasked();

        // двигаем вставляемую картинку
        if (pending != null) {
            if (act == MotionEvent.ACTION_DOWN) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                grabDx = pendX - x;
                grabDy = pendY - y;
            } else if (act == MotionEvent.ACTION_MOVE) {
                pendX = x + grabDx;
                pendY = y + grabDy;
                invalidate();
            }
            return true;
        }

        // режим сетки: закрашиваем клеточки
        if (gridN > 0) {
            int cs = N / gridN;
            int cx = Math.max(0, Math.min(gridN - 1, (int) (x / cs)));
            int cy = Math.max(0, Math.min(gridN - 1, (int) (y / cs)));
            if (act == MotionEvent.ACTION_DOWN) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                pushUndo();
                setupCell();
                gridLine(cx, cy, cx, cy);
                lcx = cx;
                lcy = cy;
            } else if (act == MotionEvent.ACTION_MOVE) {
                if (cx != lcx || cy != lcy) {
                    gridLine(lcx, lcy, cx, cy);
                    lcx = cx;
                    lcy = cy;
                }
            }
            invalidate();
            return true;
        }

        // свободное рисование
        switch (act) {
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

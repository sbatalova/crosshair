package com.example.crosshair;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

public class ThumbView extends View {
    private final DrawView dv;
    private final int idx;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint bg = new Paint();
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public ThumbView(Context c, DrawView dv, int idx, boolean selected) {
        super(c);
        this.dv = dv;
        this.idx = idx;
        bg.setColor(0xFF2B2B2B);
        border.setStyle(Paint.Style.STROKE);
        border.setColor(selected ? Ui.ACCENT : 0xFF55555E);
        border.setStrokeWidth(Ui.dp(c, selected ? 3 : 1));
        txt.setColor(0xFFFFFFFF);
        txt.setTextSize(Ui.dp(c, 12));
        txt.setShadowLayer(3f, 0f, 0f, 0xFF000000);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int s = Ui.dp(getContext(), 72);
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        r.set(2, 2, w - 2, h - 2);
        c.drawRect(r, bg);
        dv.drawFrameTo(c, idx, r, paint);
        c.drawRect(r, border);
        c.drawText(String.valueOf(idx + 1), 8, h - 8, txt);
    }
}

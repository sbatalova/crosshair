package com.example.crosshair;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.function.IntConsumer;

final class Ui {
    static final int BG = 0xFF17171B, PANEL = 0xFF24242A, NORM = 0xFF33333B,
            ACCENT = 0xFF4C8DFF, TEXT = 0xFFEDEDED, MUTED = 0xFF9A9AA3, DANGER = 0xFFD64545;

    private Ui() {}

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable rounded(Context c, int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static Button button(Context c, String text, int bg, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(Color.WHITE);
        b.setBackground(rounded(c, bg, 10));
        b.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(l);
        return b;
    }

    static TextView label(Context c, String t) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextColor(MUTED);
        v.setTextSize(13);
        v.setPadding(0, dp(c, 12), 0, dp(c, 4));
        return v;
    }

    static LinearLayout row(Context c, View... vs) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : vs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
            r.addView(v, lp);
        }
        return r;
    }

    static SeekBar seek(Context c, LinearLayout parent, String title, int min, int max,
                        int value, IntConsumer cb) {
        TextView t = label(c, title + ": " + value);
        parent.addView(t);
        SeekBar s = new SeekBar(c);
        s.setMax(max - min);
        s.setProgress(value - min);
        ColorStateList cs = ColorStateList.valueOf(ACCENT);
        s.setProgressTintList(cs);
        s.setThumbTintList(cs);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                int v = p + min;
                t.setText(title + ": " + v);
                cb.accept(v);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        parent.addView(s);
        return s;
    }
}

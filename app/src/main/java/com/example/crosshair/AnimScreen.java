package com.example.crosshair;

import android.view.Gravity;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

class AnimScreen extends LinearLayout {
    private final MainActivity a;
    private final DrawView dv;
    private final LinearLayout box;
    private final LinearLayout thumbBox;
    private TextView counter;
    private Button playBtn;

    AnimScreen(MainActivity a) {
        super(a);
        this.a = a;
        this.dv = a.drawView;
        setOrientation(VERTICAL);

        ScrollView body = new ScrollView(a);
        box = new LinearLayout(a);
        box.setOrientation(VERTICAL);
        int pad = Ui.dp(a, 16);
        box.setPadding(pad, pad, pad, pad);
        body.addView(box);
        addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Нижняя лента с мини-картинками кадров
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setBackgroundColor(Ui.PANEL);
        thumbBox = new LinearLayout(a);
        thumbBox.setOrientation(HORIZONTAL);
        thumbBox.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        hs.addView(thumbBox);
        addView(hs, new LinearLayout.LayoutParams(-1, -2));
    }

    private void toast(String s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }

    void onShow() {
        ViewParent p = dv.getParent();
        if (p instanceof ViewGroup) ((ViewGroup) p).removeView(dv);

        box.removeAllViews();
        FrameLayout holder = new FrameLayout(a);
        holder.setBackground(Ui.rounded(a, 0xFF2B2B2B, 12));
        holder.addView(dv, new FrameLayout.LayoutParams(Ui.dp(a, 260), -2, Gravity.CENTER_HORIZONTAL));
        box.addView(holder, new LinearLayout.LayoutParams(-1, -2));
        dv.setPreviewMode(true);
        dv.setOnChange(this::refresh);

        counter = new TextView(a);
        counter.setTextColor(Ui.MUTED);
        counter.setTextSize(13);
        counter.setGravity(Gravity.CENTER);
        counter.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
        box.addView(counter, new LinearLayout.LayoutParams(-1, -2));

        playBtn = Ui.button(a, "Играть", Ui.ACCENT, v -> togglePlay());
        box.addView(Ui.row(a, playBtn,
                Ui.button(a, "Изменить кадр", Ui.NORM, v -> a.showTab(2))));

        Ui.seek(a, box, "Скорость (кадров/сек)", 1, 30, a.cfg.getInt("fps", 8), v -> {
            a.cfg.edit().putInt("fps", v).apply();
            dv.setPlayFps(v);
        });

        box.addView(Ui.label(a, "Кадры (внизу — все кадры, нажми, чтобы выбрать)"));
        box.addView(Ui.row(a,
                Ui.button(a, "+ Пустой", Ui.NORM, v -> {
                    stopIfPlaying();
                    if (!dv.addFrame(false)) toast("Максимум кадров: " + DrawView.MAX_FRAMES);
                }),
                Ui.button(a, "Дубль", Ui.NORM, v -> {
                    stopIfPlaying();
                    if (!dv.addFrame(true)) toast("Максимум кадров: " + DrawView.MAX_FRAMES);
                }),
                Ui.button(a, "Удалить", Ui.DANGER, v -> {
                    stopIfPlaying();
                    if (!dv.deleteFrame()) toast("Нельзя удалить единственный кадр");
                })));
        box.addView(Ui.row(a,
                Ui.button(a, "← Сдвинуть влево", Ui.NORM, v -> {
                    stopIfPlaying();
                    dv.moveFrame(-1);
                }),
                Ui.button(a, "Сдвинуть вправо →", Ui.NORM, v -> {
                    stopIfPlaying();
                    dv.moveFrame(1);
                })));

        TextView hint = Ui.label(a, "Один кадр — обычный прицел. Два и больше — анимация: "
                + "кадры сменяются по кругу. Рисовать на кадре можно во вкладке с карандашом.");
        box.addView(hint);

        refresh();
    }

    void onHide() {
        dv.stopPlay();
    }

    private void stopIfPlaying() {
        if (dv.isPlaying()) dv.stopPlay();
    }

    private void togglePlay() {
        if (dv.isPlaying()) {
            dv.stopPlay();
        } else {
            if (dv.frameCount() < 2) {
                toast("Добавь второй кадр");
                return;
            }
            dv.startPlay(a.cfg.getInt("fps", 8));
        }
        refresh();
    }

    private void refresh() {
        if (counter == null) return;
        int n = dv.frameCount();
        counter.setText("Кадр " + (dv.getCurFrame() + 1) + " из " + n
                + (n == 1 ? " — пока это обычный прицел" : ""));
        playBtn.setText(dv.isPlaying() ? "Пауза" : "Играть");

        thumbBox.removeAllViews();
        for (int f = 0; f < n; f++) {
            final int fi = f;
            ThumbView tv = new ThumbView(a, dv, f, f == dv.getCurFrame());
            tv.setOnClickListener(v -> {
                stopIfPlaying();
                dv.selectFrame(fi);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
            thumbBox.addView(tv, lp);
        }
    }
}

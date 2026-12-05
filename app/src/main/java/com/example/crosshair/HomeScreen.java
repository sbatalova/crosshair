package com.example.crosshair;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.Toast;

class HomeScreen extends ScrollView {
    private final MainActivity a;
    private final LinearLayout root;
    private CrosshairView preview;
    private Button toggle;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener;

    HomeScreen(MainActivity a) {
        super(a);
        this.a = a;
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 16);
        root.setPadding(pad, pad, pad, pad);
        addView(root);
        listener = (p, k) -> {
            if (preview != null) preview.load(p);
        };
        a.cfg.registerOnSharedPreferenceChangeListener(listener);
        build();
    }

    void onShow() {
        root.removeAllViews();
        build();
    }

    private void build() {
        FrameLayout box = new FrameLayout(a);
        box.setBackground(Ui.rounded(a, 0xFF000000, 14));
        preview = new CrosshairView(a);
        box.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        root.addView(box, new LinearLayout.LayoutParams(-1, Ui.dp(a, 200)));
        preview.load(a.cfg);

        toggle = Ui.button(a, "", Ui.ACCENT, v -> onToggle());
        toggle.setTextSize(16);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, Ui.dp(a, 52));
        tl.topMargin = Ui.dp(a, 12);
        root.addView(toggle, tl);
        updateToggle();

        Ui.seek(a, root, "Размер (dp)", 20, 400, a.cfg.getInt("imgsize", 100),
                v -> a.cfg.edit().putInt("imgsize", v).apply());
        Ui.seek(a, root, "Прозрачность", 20, 255, a.cfg.getInt("alpha", 255),
                v -> a.cfg.edit().putInt("alpha", v).apply());

        root.addView(Ui.label(a, "Положение на экране"));
        final SeekBar sx = Ui.seek(a, root, "Влево / вправо", -400, 400,
                a.cfg.getInt("offx", 0), v -> a.cfg.edit().putInt("offx", v).apply());
        final SeekBar sy = Ui.seek(a, root, "Вверх / вниз", -400, 400,
                a.cfg.getInt("offy", 0), v -> a.cfg.edit().putInt("offy", v).apply());
        root.addView(Ui.row(a,
                Ui.button(a, "←", Ui.NORM, v -> sx.setProgress(sx.getProgress() - 1)),
                Ui.button(a, "→", Ui.NORM, v -> sx.setProgress(sx.getProgress() + 1)),
                Ui.button(a, "↑", Ui.NORM, v -> sy.setProgress(sy.getProgress() - 1)),
                Ui.button(a, "↓", Ui.NORM, v -> sy.setProgress(sy.getProgress() + 1)),
                Ui.button(a, "Центр", Ui.NORM, v -> {
                    sx.setProgress(400);
                    sy.setProgress(400);
                })));

        Ui.seek(a, root, "Скорость анимации (кадров/сек)", 1, 30, a.cfg.getInt("fps", 8),
                v -> a.cfg.edit().putInt("fps", v).apply());

        Switch crisp = new Switch(a);
        crisp.setText("Чёткие пиксели (для рисунков по клеточкам)");
        crisp.setTextColor(Ui.TEXT);
        crisp.setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 8));
        crisp.setChecked(a.cfg.getBoolean("crisp", false));
        crisp.setOnCheckedChangeListener((bv, checked) ->
                a.cfg.edit().putBoolean("crisp", checked).apply());
        root.addView(crisp);

        Button reset = Ui.button(a, "Сбросить размер и положение", Ui.NORM, v -> {
            a.cfg.edit().remove("imgsize").remove("alpha").remove("offx").remove("offy").apply();
            onShow();
        });
        root.addView(reset, new LinearLayout.LayoutParams(-1, -2));
    }

    void updateToggle() {
        if (toggle == null) return;
        boolean on = OverlayService.running;
        toggle.setText(on ? "ВЫКЛЮЧИТЬ ПРИЦЕЛ" : "ВКЛЮЧИТЬ ПРИЦЕЛ");
        toggle.setBackground(Ui.rounded(a, on ? Ui.DANGER : Ui.ACCENT, 12));
    }

    private void onToggle() {
        if (OverlayService.running) {
            a.stopService(new Intent(a, OverlayService.class));
            OverlayService.running = false;
        } else {
            if (!Settings.canDrawOverlays(a)) {
                Toast.makeText(a, "Разреши показ поверх других окон и вернись назад",
                        Toast.LENGTH_LONG).show();
                a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + a.getPackageName())));
                return;
            }
            a.startForegroundService(new Intent(a, OverlayService.class));
            OverlayService.running = true;
        }
        updateToggle();
    }
}

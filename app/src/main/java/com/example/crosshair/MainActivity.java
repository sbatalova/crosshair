package com.example.crosshair;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private CrosshairView preview;
    private Button toggle;
    private Switch customSwitch;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        sv.addView(root);

        // Предпросмотр
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(Color.BLACK);
        preview = new CrosshairView(this);
        box.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        root.addView(box, new LinearLayout.LayoutParams(-1, dp(200)));
        preview.load(prefs);

        // Кнопка вкл/выкл
        toggle = new Button(this);
        toggle.setOnClickListener(v -> onToggle());
        root.addView(toggle, new LinearLayout.LayoutParams(-1, -2));

        // Свой рисунок
        Button draw = new Button(this);
        draw.setText("Нарисовать свой прицел");
        draw.setOnClickListener(v -> startActivity(new Intent(this, DrawActivity.class)));
        root.addView(draw, new LinearLayout.LayoutParams(-1, -2));

        customSwitch = new Switch(this);
        customSwitch.setText("Использовать свой рисунок");
        customSwitch.setPadding(0, dp(12), 0, dp(4));
        customSwitch.setChecked(prefs.getBoolean("custom", false));
        customSwitch.setOnCheckedChangeListener((bv, checked) -> {
            if (checked && !new File(new File(getFilesDir(), "out"), "frame_0.png").exists()) {
                Toast.makeText(this, "Сначала нарисуй прицел", Toast.LENGTH_SHORT).show();
                customSwitch.setChecked(false);
                return;
            }
            prefs.edit().putBoolean("custom", checked).apply();
            preview.load(prefs);
        });
        root.addView(customSwitch);

        addSeek(root, "Размер рисунка", "imgsize", 40, 500, 150);
        addSeek(root, "Скорость анимации (кадров в секунду)", "fps", 1, 30, 8);

        Switch crisp = new Switch(this);
        crisp.setText("Чёткие пиксели (для режима сетки)");
        crisp.setPadding(0, dp(12), 0, dp(4));
        crisp.setChecked(prefs.getBoolean("crisp", false));
        crisp.setOnCheckedChangeListener((bv, checked) -> {
            prefs.edit().putBoolean("crisp", checked).apply();
            preview.load(prefs);
        });
        root.addView(crisp);

        // Обычный прицел: цвета
        TextView ct = new TextView(this);
        ct.setText("Обычный прицел — цвет");
        ct.setPadding(0, dp(16), 0, dp(4));
        root.addView(ct);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int[] colors = {Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW,
                Color.WHITE, Color.CYAN, Color.MAGENTA, 0xFFFF8800};
        for (int col : colors) {
            Button cb = new Button(this);
            cb.setBackgroundColor(col);
            cb.setOnClickListener(v -> {
                prefs.edit().putInt("color", col).apply();
                preview.load(prefs);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            row.addView(cb, lp);
        }
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));

        // Ползунки
        addSeek(root, "Толщина", "thick", 1, 20, 3);
        addSeek(root, "Длина луча", "arm", 2, 100, 20);
        addSeek(root, "Пустота в центре", "gap", 0, 60, 6);
        addSeek(root, "Прозрачность (для обоих режимов)", "alpha", 20, 255, 255);
        addSeek(root, "Сдвиг влево / вправо", "offx", -300, 300, 0);
        addSeek(root, "Сдвиг вверх / вниз", "offy", -300, 300, 0);

        // Сброс
        Button reset = new Button(this);
        reset.setText("Сбросить настройки");
        reset.setOnClickListener(v -> {
            prefs.edit().clear().apply();
            recreate();
        });
        root.addView(reset, new LinearLayout.LayoutParams(-1, -2));

        setContentView(sv);
    }

    private void addSeek(LinearLayout root, String title, String key, int min, int max, int def) {
        TextView t = new TextView(this);
        t.setPadding(0, dp(16), 0, 0);
        int val = prefs.getInt(key, def);
        t.setText(title + ": " + val);
        root.addView(t);

        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setProgress(val - min);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                int v = p + min;
                prefs.edit().putInt(key, v).apply();
                t.setText(title + ": " + v);
                preview.load(prefs);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(s);
    }

    private void onToggle() {
        if (OverlayService.running) {
            stopService(new Intent(this, OverlayService.class));
            OverlayService.running = false;
        } else {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Разреши показ поверх других окон и вернись назад",
                        Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
            startForegroundService(new Intent(this, OverlayService.class));
            OverlayService.running = true;
        }
        updateButton();
    }

    private void updateButton() {
        toggle.setText(OverlayService.running ? "ВЫКЛЮЧИТЬ ПРИЦЕЛ" : "ВКЛЮЧИТЬ ПРИЦЕЛ");
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateButton();
        customSwitch.setChecked(prefs.getBoolean("custom", false));
        preview.load(prefs);
    }
}

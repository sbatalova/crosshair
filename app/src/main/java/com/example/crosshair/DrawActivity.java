package com.example.crosshair;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class DrawActivity extends Activity {
    private static final int REQ_IMAGE = 11;
    private static final int SEL = 0xFF90CAF9, NORM = 0xFFE0E0E0;

    private DrawView drawView;
    private LinearLayout frameBox, layerBox, placeBox;
    private Button playBtn, gridBtn, onionBtn;
    private SharedPreferences cfg;
    private boolean saving = false;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private Button btn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setTextColor(Color.BLACK);
        b.setBackgroundColor(NORM);
        b.setOnClickListener(l);
        return b;
    }

    private void sel(Button b, boolean selected) {
        b.setBackgroundColor(selected ? SEL : NORM);
        b.setTextColor(Color.BLACK);
    }

    private LinearLayout row(Button... bs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (Button b : bs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            r.addView(b, lp);
        }
        return r;
    }

    private TextView label(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setPadding(0, dp(14), 0, dp(4));
        return v;
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        cfg = getSharedPreferences("cfg", MODE_PRIVATE);

        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        sv.addView(root);

        TextView hint = new TextView(this);
        hint.setText("Центр прицела — пересечение линий-направляющих. "
                + "Направляющие и сетка видны только здесь, на экране их не будет.");
        root.addView(hint);

        // ---------- Кадры ----------
        root.addView(label("Кадры (анимация):"));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        frameBox = new LinearLayout(this);
        frameBox.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(frameBox);
        root.addView(hs, new LinearLayout.LayoutParams(-1, -2));

        playBtn = btn("Играть", v -> togglePlay());
        root.addView(row(
                btn("+ Кадр", v -> {
                    if (!drawView.addFrame(false)) toast("Максимум кадров: " + DrawView.MAX_FRAMES);
                }),
                btn("Дубль кадра", v -> {
                    if (!drawView.addFrame(true)) toast("Максимум кадров: " + DrawView.MAX_FRAMES);
                }),
                btn("Удалить кадр", v -> {
                    if (!drawView.deleteFrame()) toast("Нельзя удалить единственный кадр");
                }),
                playBtn));

        // ---------- Холст ----------
        drawView = new DrawView(this);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.topMargin = dp(8);
        root.addView(drawView, dl);

        // Продолжаем прошлый проект, если он сохранён
        SharedPreferences pp = getSharedPreferences("proj", MODE_PRIVATE);
        int fc = pp.getInt("frames", 0), lc = pp.getInt("layers", 0);
        if (fc > 0 && lc > 0) {
            drawView.initProject(fc, lc, pp.getString("vis", ""));
            File pd = new File(getFilesDir(), "proj");
            for (int f = 0; f < drawView.frameCount(); f++) {
                for (int l = 0; l < drawView.layerCount(); l++) {
                    File file = new File(pd, "f" + f + "_l" + l + ".png");
                    if (!file.exists()) continue;
                    Bitmap b = BitmapFactory.decodeFile(file.getAbsolutePath());
                    if (b != null) {
                        drawView.setLayerBitmap(f, l, b);
                        b.recycle();
                    }
                }
            }
        }

        // ---------- Инструменты ----------
        root.addView(row(
                btn("Кисть", v -> drawView.setEraser(false)),
                btn("Ластик", v -> drawView.setEraser(true)),
                btn("Отменить", v -> drawView.undo()),
                btn("Очистить слой", v -> drawView.clearLayer())));

        gridBtn = btn("Сетка: выкл", v -> {
            int[] opts = {0, 16, 32, 64};
            int cur = drawView.getGrid();
            int next = 0;
            for (int i = 0; i < opts.length; i++) {
                if (opts[i] == cur) next = opts[(i + 1) % opts.length];
            }
            drawView.setGrid(next);
            gridBtn.setText(next == 0 ? "Сетка: выкл" : "Сетка: " + next + "x" + next);
        });
        onionBtn = btn("Призрак кадра: выкл", v -> {
            drawView.setOnion(!drawView.isOnion());
            onionBtn.setText(drawView.isOnion() ? "Призрак кадра: вкл" : "Призрак кадра: выкл");
        });
        root.addView(row(gridBtn, onionBtn));
        root.addView(row(
                btn("Направляющие вкл/выкл",
                        v -> drawView.setShowGuide(!drawView.isShowGuide())),
                btn("Вставить картинку", v -> pickImage())));

        // ---------- Вставка картинки ----------
        placeBox = new LinearLayout(this);
        placeBox.setOrientation(LinearLayout.VERTICAL);
        placeBox.setVisibility(View.GONE);
        placeBox.addView(label("Тяни картинку пальцем по холсту. Размер:"));
        SeekBar ps = new SeekBar(this);
        ps.setMax(145);
        ps.setProgress(45);
        ps.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                drawView.setPlacementScale((p + 5) / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        placeBox.addView(ps);
        placeBox.addView(row(
                btn("Готово (на новый слой)", v -> {
                    drawView.commitPlacement();
                    placeBox.setVisibility(View.GONE);
                }),
                btn("Отмена", v -> {
                    drawView.cancelPlacement();
                    placeBox.setVisibility(View.GONE);
                })));
        root.addView(placeBox);

        // ---------- Слои ----------
        root.addView(label("Слои (верхний слой лежит поверх остальных):"));
        layerBox = new LinearLayout(this);
        layerBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(layerBox);
        root.addView(row(
                btn("+ Слой", v -> {
                    if (!drawView.addLayer()) toast("Максимум слоёв: " + DrawView.MAX_LAYERS);
                }),
                btn("Удалить слой", v -> {
                    if (!drawView.deleteLayer()) toast("Нельзя удалить единственный слой");
                }),
                btn("Выше", v -> drawView.moveLayer(1)),
                btn("Ниже", v -> drawView.moveLayer(-1))));

        // ---------- Кисть ----------
        TextView st = label("Размер кисти: 16");
        root.addView(st);
        SeekBar ss = new SeekBar(this);
        ss.setMax(79);
        ss.setProgress(15);
        ss.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                drawView.setSize(p + 1);
                st.setText("Размер кисти: " + (p + 1) + " (в режиме сетки кисть = 1 клеточка)");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(ss);
        drawView.setSize(16);

        // ---------- Цвет ----------
        root.addView(label("Цвет (води пальцем по кругу):"));
        View swatch = new View(this);
        swatch.setBackgroundColor(Color.RED);
        root.addView(swatch, new LinearLayout.LayoutParams(-1, dp(28)));

        ColorWheelView wheel = new ColorWheelView(this);
        wheel.setListener(col -> {
            drawView.setColor(col);
            drawView.setEraser(false);
            swatch.setBackgroundColor(col);
        });
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(dp(240), dp(240));
        wl.gravity = Gravity.CENTER_HORIZONTAL;
        wl.topMargin = dp(8);
        root.addView(wheel, wl);
        drawView.setColor(Color.RED);

        root.addView(label("Яркость"));
        SeekBar bs = new SeekBar(this);
        bs.setMax(100);
        bs.setProgress(100);
        bs.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                wheel.setBrightness(p / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(bs);

        // ---------- Скорость анимации ----------
        int fps0 = cfg.getInt("fps", 8);
        TextView ft = label("Скорость анимации: " + fps0 + " кадров/сек");
        root.addView(ft);
        SeekBar fs = new SeekBar(this);
        fs.setMax(29);
        fs.setProgress(fps0 - 1);
        fs.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                int v = p + 1;
                cfg.edit().putInt("fps", v).apply();
                ft.setText("Скорость анимации: " + v + " кадров/сек");
                drawView.setPlayFps(v);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(fs);

        // ---------- Сохранить ----------
        Button save = btn("Сохранить как прицел", v -> save());
        save.setTextSize(14);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = dp(16);
        root.addView(save, sl);

        setContentView(sv);
        drawView.setOnChange(this::refreshUi);
        refreshUi();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void togglePlay() {
        if (drawView.isPlaying()) {
            drawView.stopPlay();
            playBtn.setText("Играть");
        } else {
            if (drawView.frameCount() < 2) {
                toast("Добавь второй кадр");
                return;
            }
            drawView.startPlay(cfg.getInt("fps", 8));
            playBtn.setText("Стоп");
        }
    }

    private void refreshUi() {
        frameBox.removeAllViews();
        for (int f = 0; f < drawView.frameCount(); f++) {
            final int fi = f;
            Button b = btn(String.valueOf(f + 1), v -> {
                if (drawView.isPlaying()) togglePlay();
                drawView.selectFrame(fi);
            });
            sel(b, f == drawView.getCurFrame());
            frameBox.addView(b);
        }

        layerBox.removeAllViews();
        int top = drawView.layerCount() - 1;
        for (int l = top; l >= 0; l--) {
            final int li = l;
            Button vis = btn(drawView.isLayerVisible(l) ? "Виден" : "Скрыт",
                    v -> drawView.toggleLayer(li));
            Button pick = btn("Слой " + (l + 1) + (l == top ? " (сверху)" : ""),
                    v -> drawView.selectLayer(li));
            sel(pick, l == drawView.getCurLayer());
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, -2, 1f);
            LinearLayout.LayoutParams c = new LinearLayout.LayoutParams(0, -2, 2f);
            a.setMargins(dp(2), dp(2), dp(2), dp(2));
            c.setMargins(dp(2), dp(2), dp(2), dp(2));
            r.addView(vis, a);
            r.addView(pick, c);
            layerBox.addView(r);
        }
    }

    // ---------- Картинки ----------
    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(Intent.createChooser(i, "Выбери картинку"), REQ_IMAGE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMAGE && res == RESULT_OK && data != null && data.getData() != null) {
            Bitmap bm = decodeScaled(data.getData(), 1024);
            if (bm != null) {
                drawView.beginPlacement(bm);
                placeBox.setVisibility(View.VISIBLE);
            } else {
                toast("Не удалось открыть картинку");
            }
        }
    }

    private Bitmap decodeScaled(Uri uri, int max) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            in.close();
            int s = 1;
            while (o.outWidth / s > max * 2 || o.outHeight / s > max * 2) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            in = getContentResolver().openInputStream(uri);
            Bitmap r = BitmapFactory.decodeStream(in, null, o);
            in.close();
            return r;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- Сохранение ----------
    private void clearDir(File d) {
        File[] fs = d.listFiles();
        if (fs == null) return;
        for (File f : fs) f.delete();
    }

    private void writePng(Bitmap b, File f) throws Exception {
        FileOutputStream o = new FileOutputStream(f);
        try {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        } finally {
            o.close();
        }
    }

    private void save() {
        if (saving) return;
        saving = true;
        if (drawView.isPlaying()) togglePlay();
        drawView.setLocked(true);
        toast("Сохраняю…");

        final int fc = drawView.frameCount();
        final int lc = drawView.layerCount();
        final String vis = drawView.visString();

        new Thread(() -> {
            boolean ok = true;
            try {
                File out = new File(getFilesDir(), "out");
                File proj = new File(getFilesDir(), "proj");
                out.mkdirs();
                proj.mkdirs();
                clearDir(out);
                clearDir(proj);
                for (int f = 0; f < fc; f++) {
                    Bitmap comp = drawView.compositeFrame(f);
                    writePng(comp, new File(out, "frame_" + f + ".png"));
                    comp.recycle();
                    for (int l = 0; l < lc; l++) {
                        writePng(drawView.getLayerBitmap(f, l),
                                new File(proj, "f" + f + "_l" + l + ".png"));
                    }
                }
            } catch (Exception e) {
                ok = false;
            }
            final boolean fok = ok;
            runOnUiThread(() -> {
                saving = false;
                drawView.setLocked(false);
                if (fok) {
                    cfg.edit()
                            .putBoolean("custom", true)
                            .putInt("framecount", fc)
                            .putLong("imgver", System.currentTimeMillis())
                            .apply();
                    getSharedPreferences("proj", MODE_PRIVATE).edit()
                            .putInt("frames", fc)
                            .putInt("layers", lc)
                            .putString("vis", vis)
                            .apply();
                    toast("Прицел сохранён");
                    finish();
                } else {
                    toast("Ошибка сохранения");
                }
            });
        }).start();
    }

    @Override
    public void onBackPressed() {
        new AlertDialog.Builder(this)
                .setMessage("Выйти без сохранения?")
                .setPositiveButton("Выйти", (d, w) -> finish())
                .setNegativeButton("Остаться", null)
                .show();
    }
}

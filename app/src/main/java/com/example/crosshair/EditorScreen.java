package com.example.crosshair;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;

class EditorScreen extends ScrollView {
    private final MainActivity a;
    private final DrawView dv;
    private FrameLayout holder;
    private TextView info;
    private LinearLayout toolBox, placeBox;
    private IconView brushBtn, eraserBtn, colorBtn, gridBtn, guideBtn;
    private SeekBar placeSeek;
    private int color = 0xFFFF0000;
    private int brushSize = 16;
    private boolean eraser = false;

    EditorScreen(MainActivity a) {
        super(a);
        this.a = a;
        this.dv = a.drawView;
        build();
    }

    private void toast(String s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }

    private void build() {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 10);
        root.setPadding(pad, pad, pad, pad);
        addView(root);

        // ----- верхняя панель -----
        LinearLayout top = new LinearLayout(a);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setBackground(Ui.rounded(a, Ui.PANEL, 12));

        IconView undo = new IconView(a, IconView.UNDO);
        undo.setOnClickListener(v -> dv.undo());
        gridBtn = new IconView(a, IconView.GRID);
        gridBtn.setOnClickListener(v -> cycleGrid());
        IconView layers = new IconView(a, IconView.LAYERS);
        layers.setOnClickListener(v -> showLayers());
        IconView img = new IconView(a, IconView.IMAGE);
        img.setOnClickListener(v -> a.pickImage());
        guideBtn = new IconView(a, IconView.CROSSHAIR);
        guideBtn.setActive(true);
        guideBtn.setOnClickListener(v -> {
            dv.setShowGuide(!dv.isShowGuide());
            guideBtn.setActive(dv.isShowGuide());
        });
        IconView[] icons = {undo, gridBtn, layers, img, guideBtn};
        for (IconView iv : icons) {
            top.addView(iv, new LinearLayout.LayoutParams(0, Ui.dp(a, 48), 1f));
        }
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        info = new TextView(a);
        info.setTextColor(Ui.MUTED);
        info.setTextSize(12);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        root.addView(info, new LinearLayout.LayoutParams(-1, -2));

        // ----- холст -----
        holder = new FrameLayout(a);
        root.addView(holder, new LinearLayout.LayoutParams(-1, -2));

        // ----- инструменты -----
        toolBox = new LinearLayout(a);
        toolBox.setOrientation(LinearLayout.VERTICAL);
        Ui.seek(a, toolBox, "Размер кисти (в режиме сетки — 1 клеточка)", 1, 80, brushSize,
                v -> {
                    brushSize = v;
                    dv.setSize(v);
                });

        LinearLayout tools = new LinearLayout(a);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.setBackground(Ui.rounded(a, Ui.PANEL, 12));
        brushBtn = new IconView(a, IconView.PENCIL);
        brushBtn.setOnClickListener(v -> {
            eraser = false;
            dv.setEraser(false);
            updateTools();
        });
        eraserBtn = new IconView(a, IconView.ERASER);
        eraserBtn.setOnClickListener(v -> {
            eraser = true;
            dv.setEraser(true);
            updateTools();
        });
        colorBtn = new IconView(a, IconView.COLOR);
        colorBtn.setOnClickListener(v -> showColor());
        Button clear = Ui.button(a, "Очистить слой", Ui.NORM, v -> dv.clearLayer());
        tools.addView(brushBtn, new LinearLayout.LayoutParams(0, Ui.dp(a, 56), 1f));
        tools.addView(eraserBtn, new LinearLayout.LayoutParams(0, Ui.dp(a, 56), 1f));
        tools.addView(colorBtn, new LinearLayout.LayoutParams(0, Ui.dp(a, 56), 1f));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1.6f);
        cl.setMargins(Ui.dp(a, 4), 0, Ui.dp(a, 8), 0);
        tools.addView(clear, cl);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = Ui.dp(a, 8);
        toolBox.addView(tools, tlp);
        root.addView(toolBox, new LinearLayout.LayoutParams(-1, -2));

        // ----- панель вставки картинки -----
        placeBox = new LinearLayout(a);
        placeBox.setOrientation(LinearLayout.VERTICAL);
        placeBox.setVisibility(View.GONE);
        placeBox.addView(Ui.label(a, "Тяни картинку пальцем по холсту"));
        placeSeek = Ui.seek(a, placeBox, "Размер картинки (% холста)", 5, 150, 50,
                v -> dv.setPlacementScale(v / 100f));
        placeBox.addView(Ui.row(a,
                Ui.button(a, "Готово — на новый слой", Ui.ACCENT, v -> {
                    dv.commitPlacement();
                    endPlacement();
                }),
                Ui.button(a, "Отмена", Ui.NORM, v -> {
                    dv.cancelPlacement();
                    endPlacement();
                })));
        root.addView(placeBox, new LinearLayout.LayoutParams(-1, -2));
    }

    void onShow() {
        ViewParent p = dv.getParent();
        if (p instanceof ViewGroup) ((ViewGroup) p).removeView(dv);
        holder.removeAllViews();
        holder.addView(dv, new FrameLayout.LayoutParams(-1, -2));
        dv.setPreviewMode(false);
        dv.setColor(color);
        dv.setEraser(eraser);
        dv.setSize(brushSize);
        dv.setOnChange(this::refresh);
        refresh();
        updateTools();
        guideBtn.setActive(dv.isShowGuide());
    }

    void onHide() {
        if (dv.isPlacing()) {
            dv.cancelPlacement();
            endPlacement();
        }
    }

    private void refresh() {
        String grid = dv.getGrid() > 0 ? "  ·  сетка " + dv.getGrid() + "×" + dv.getGrid() : "";
        info.setText("Кадр " + (dv.getCurFrame() + 1) + " из " + dv.frameCount()
                + "  ·  Слой " + (dv.getCurLayer() + 1) + " из " + dv.layerCount() + grid);
        gridBtn.setActive(dv.getGrid() > 0);
    }

    private void updateTools() {
        brushBtn.setActive(!eraser);
        eraserBtn.setActive(eraser);
        colorBtn.setDotColor(color);
    }

    private void cycleGrid() {
        int[] opts = {0, 16, 32, 64};
        int cur = dv.getGrid();
        int next = 0;
        for (int i = 0; i < opts.length; i++) {
            if (opts[i] == cur) next = opts[(i + 1) % opts.length];
        }
        dv.setGrid(next);
        refresh();
    }

    private void endPlacement() {
        placeBox.setVisibility(View.GONE);
        toolBox.setVisibility(View.VISIBLE);
    }

    // ----- слои -----
    private void showLayers() {
        final LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), 0);
        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            box.removeAllViews();
            int topIdx = dv.layerCount() - 1;
            for (int l = topIdx; l >= 0; l--) {
                final int li = l;
                Button vis = Ui.button(a, dv.isLayerVisible(l) ? "Виден" : "Скрыт", Ui.NORM, v -> {
                    dv.toggleLayer(li);
                    rebuild[0].run();
                });
                Button pick = Ui.button(a, "Слой " + (l + 1) + (l == topIdx ? " (сверху)" : ""),
                        l == dv.getCurLayer() ? Ui.ACCENT : Ui.NORM, v -> {
                            dv.selectLayer(li);
                            rebuild[0].run();
                        });
                LinearLayout r = new LinearLayout(a);
                r.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, -2, 1f);
                LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, -2, 2f);
                p1.setMargins(Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3));
                p2.setMargins(Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3));
                r.addView(vis, p1);
                r.addView(pick, p2);
                box.addView(r);
            }
            box.addView(Ui.row(a,
                    Ui.button(a, "+ Слой", Ui.NORM, v -> {
                        if (!dv.addLayer()) toast("Максимум слоёв: " + DrawView.MAX_LAYERS);
                        rebuild[0].run();
                    }),
                    Ui.button(a, "Удалить", Ui.DANGER, v -> {
                        if (!dv.deleteLayer()) toast("Нельзя удалить единственный слой");
                        rebuild[0].run();
                    })));
            box.addView(Ui.row(a,
                    Ui.button(a, "Выше", Ui.NORM, v -> {
                        dv.moveLayer(1);
                        rebuild[0].run();
                    }),
                    Ui.button(a, "Ниже", Ui.NORM, v -> {
                        dv.moveLayer(-1);
                        rebuild[0].run();
                    })));
        };
        rebuild[0].run();
        new AlertDialog.Builder(a).setTitle("Слои").setView(box)
                .setPositiveButton("Готово", null).show();
    }

    // ----- цвет -----
    private void showColor() {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), 0);

        final View swatch = new View(a);
        swatch.setBackground(Ui.rounded(a, color, 8));
        box.addView(swatch, new LinearLayout.LayoutParams(-1, Ui.dp(a, 32)));

        final ColorWheelView wheel = new ColorWheelView(a);
        wheel.setColor(color);
        wheel.setListener(col -> {
            color = col;
            eraser = false;
            dv.setColor(col);
            dv.setEraser(false);
            swatch.setBackground(Ui.rounded(a, col, 8));
            updateTools();
        });
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(Ui.dp(a, 240), Ui.dp(a, 240));
        wl.gravity = Gravity.CENTER_HORIZONTAL;
        wl.topMargin = Ui.dp(a, 8);
        box.addView(wheel, wl);

        box.addView(Ui.label(a, "Яркость"));
        SeekBar br = new SeekBar(a);
        br.setMax(100);
        br.setProgress(Math.round(wheel.getBrightness() * 100f));
        br.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                if (u) wheel.setBrightness(p / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(br);

        new AlertDialog.Builder(a).setTitle("Цвет").setView(box)
                .setPositiveButton("Готово", null).show();
    }

    // ----- картинка -----
    void onImagePicked(Uri uri) {
        Bitmap bm = decodeScaled(uri, 1024);
        if (bm == null) {
            toast("Не удалось открыть картинку");
            return;
        }
        dv.beginPlacement(bm);
        placeSeek.setProgress(45);
        toolBox.setVisibility(View.GONE);
        placeBox.setVisibility(View.VISIBLE);
    }

    private Bitmap decodeScaled(Uri uri, int max) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = a.getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            in.close();
            int s = 1;
            while (o.outWidth / s > max * 2 || o.outHeight / s > max * 2) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            in = a.getContentResolver().openInputStream(uri);
            Bitmap r = BitmapFactory.decodeStream(in, null, o);
            in.close();
            return r;
        } catch (Exception e) {
            return null;
        }
    }
}

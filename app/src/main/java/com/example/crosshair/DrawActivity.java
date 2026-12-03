package com.example.crosshair;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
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
    private DrawView drawView;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private Button btn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout row(Button... bs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (Button b : bs) r.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);

        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        sv.addView(root);

        TextView hint = new TextView(this);
        hint.setText("Центр прицела — пересечение линий-направляющих. "
                + "Направляющие видны только здесь, на экране их не будет.");
        hint.setPadding(0, 0, 0, dp(8));
        root.addView(hint);

        drawView = new DrawView(this);
        root.addView(drawView, new LinearLayout.LayoutParams(-1, -2));

        // Продолжаем прошлый рисунок, если он есть
        File f = new File(getFilesDir(), "custom.png");
        if (f.exists()) {
            Bitmap old = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (old != null) drawView.loadBitmap(old);
        }

        // Инструменты
        root.addView(row(
                btn("Кисть", v -> drawView.setEraser(false)),
                btn("Ластик", v -> drawView.setEraser(true)),
                btn("Отменить", v -> drawView.undo()),
                btn("Очистить", v -> drawView.clearAll())));
        root.addView(row(
                btn("Направляющие вкл/выкл",
                        v -> drawView.setShowGuide(!drawView.isShowGuide())),
                btn("Вставить картинку", v -> pickImage())));

        // Размер кисти
        TextView st = new TextView(this);
        st.setPadding(0, dp(12), 0, 0);
        st.setText("Размер кисти: 16");
        root.addView(st);
        SeekBar ss = new SeekBar(this);
        ss.setMax(79);
        ss.setProgress(15);
        ss.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean u) {
                drawView.setSize(p + 1);
                st.setText("Размер кисти: " + (p + 1));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        root.addView(ss);
        drawView.setSize(16);

        // Цветовой круг
        TextView ct = new TextView(this);
        ct.setPadding(0, dp(12), 0, 0);
        ct.setText("Цвет (тяни по кругу):");
        root.addView(ct);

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

        TextView bt = new TextView(this);
        bt.setText("Яркость");
        root.addView(bt);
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

        // Сохранить
        Button save = btn("Сохранить как прицел", v -> save());
        save.setTextSize(14);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = dp(16);
        root.addView(save, sl);

        setContentView(sv);
    }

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
                drawView.insertImage(bm);
            } else {
                Toast.makeText(this, "Не удалось открыть картинку", Toast.LENGTH_LONG).show();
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

    private void save() {
        try {
            File f = new File(getFilesDir(), "custom.png");
            FileOutputStream out = new FileOutputStream(f);
            drawView.getBitmap().compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            getSharedPreferences("cfg", MODE_PRIVATE).edit()
                    .putBoolean("custom", true)
                    .putLong("imgver", System.currentTimeMillis())
                    .apply();
            Toast.makeText(this, "Прицел сохранён", Toast.LENGTH_SHORT).show();
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка сохранения", Toast.LENGTH_LONG).show();
        }
    }
}

package com.example.crosshair;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Arrays;
import java.util.Properties;

class LibraryScreen extends ScrollView {
    private final MainActivity a;
    private final LinearLayout root;

    LibraryScreen(MainActivity a) {
        super(a);
        this.a = a;
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 16);
        root.setPadding(pad, pad, pad, pad);
        addView(root);
    }

    void onShow() {
        rebuild();
    }

    private void toast(String s) {
        Toast.makeText(a, s, Toast.LENGTH_SHORT).show();
    }

    private int countItems() {
        File[] d = ProjectStore.libDir(a).listFiles(f -> f.isDirectory());
        return d == null ? 0 : d.length;
    }

    private void rebuild() {
        root.removeAllViews();

        TextView title = new TextView(a);
        title.setText("Мои прицелы");
        title.setTextColor(Ui.TEXT);
        title.setTextSize(20);
        root.addView(title);

        root.addView(Ui.row(a,
                Ui.button(a, "Сохранить текущий", Ui.ACCENT, v -> promptSave()),
                Ui.button(a, "Новый пустой", Ui.NORM, v -> confirmReset(true)),
                Ui.button(a, "Стандартный", Ui.NORM, v -> confirmReset(false))));

        File[] dirs = ProjectStore.libDir(a).listFiles(f -> f.isDirectory());
        if (dirs == null || dirs.length == 0) {
            TextView empty = Ui.label(a, "Здесь появятся твои прицелы и анимации. "
                    + "Нарисуй прицел и нажми «Сохранить текущий».");
            empty.setPadding(0, Ui.dp(a, 24), 0, 0);
            root.addView(empty);
            return;
        }
        Arrays.sort(dirs, (x, y) -> y.getName().compareTo(x.getName()));
        for (File d : dirs) addCard(d);
    }

    private void addCard(final File d) {
        Properties p = ProjectStore.readMeta(d);
        if (p == null) return;
        final String name = p.getProperty("name", "Без названия");
        int fc = ProjectStore.parseInt(p, "frames", 1);
        int lc = ProjectStore.parseInt(p, "layers", 1);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.rounded(a, Ui.PANEL, 14));
        int pd = Ui.dp(a, 12);
        card.setPadding(pd, pd, pd, pd);

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        ImageView iv = new ImageView(a);
        iv.setBackground(Ui.rounded(a, 0xFF2B2B2B, 10));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap tb = BitmapFactory.decodeFile(new File(d, "thumb.png").getAbsolutePath());
        if (tb != null) iv.setImageBitmap(tb);
        head.addView(iv, new LinearLayout.LayoutParams(Ui.dp(a, 72), Ui.dp(a, 72)));

        LinearLayout txt = new LinearLayout(a);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setPadding(Ui.dp(a, 12), 0, 0, 0);
        TextView nm = new TextView(a);
        nm.setText(name);
        nm.setTextColor(Ui.TEXT);
        nm.setTextSize(16);
        TextView inf = new TextView(a);
        inf.setText("Кадров: " + fc + "  ·  слоёв: " + lc + (fc > 1 ? "  ·  анимация" : ""));
        inf.setTextColor(Ui.MUTED);
        inf.setTextSize(12);
        txt.addView(nm);
        txt.addView(inf);
        head.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(head);

        card.addView(Ui.row(a,
                Ui.button(a, "Использовать", Ui.ACCENT, v -> askLoad(d, false)),
                Ui.button(a, "Изменить", Ui.NORM, v -> askLoad(d, true)),
                Ui.button(a, "Удалить", Ui.DANGER, v -> askDelete(d, name))));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(a, 10);
        root.addView(card, lp);
    }

    private void askLoad(final File d, final boolean edit) {
        new AlertDialog.Builder(a)
                .setMessage("Текущий рисунок будет заменён. Если он нужен, сначала сохрани его в избранное.")
                .setPositiveButton(edit ? "Изменить" : "Использовать", (dlg, which) -> doLoad(d, edit))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void doLoad(File d, boolean edit) {
        if (!ProjectStore.loadInto(a.drawView, d)) {
            toast("Не удалось открыть");
            return;
        }
        Properties p = ProjectStore.readMeta(d);
        if (p != null) {
            a.cfg.edit()
                    .putInt("fps", ProjectStore.parseInt(p, "fps", 8))
                    .putString("curlib", d.getName())
                    .apply();
        }
        a.drawView.markModified();
        a.saveWork();
        if (edit) a.showTab(2); else toast("Прицел выбран");
    }

    private void askDelete(final File d, String name) {
        new AlertDialog.Builder(a)
                .setMessage("Удалить «" + name + "» из избранного?")
                .setPositiveButton("Удалить", (dlg, which) -> {
                    ProjectStore.deleteRecursive(d);
                    if (d.getName().equals(a.cfg.getString("curlib", ""))) {
                        a.cfg.edit().putString("curlib", "").apply();
                    }
                    rebuild();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void confirmReset(final boolean blank) {
        new AlertDialog.Builder(a)
                .setMessage("Текущий рисунок будет заменён. Если он нужен, сначала сохрани его в избранное.")
                .setPositiveButton("Да", (dlg, which) -> {
                    if (blank) a.drawView.resetToBlank(); else a.drawView.resetToDefault();
                    a.cfg.edit().putString("curlib", "").apply();
                    a.saveWork();
                    toast(blank ? "Пустой холст готов" : "Стандартный прицел");
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void promptSave() {
        final EditText et = new EditText(a);
        et.setSingleLine(true);
        et.setTextColor(Color.WHITE);
        final String curId = a.cfg.getString("curlib", "");
        Properties cur = curId.isEmpty() ? null
                : ProjectStore.readMeta(new File(ProjectStore.libDir(a), curId));
        et.setText(cur != null ? cur.getProperty("name", "Прицел")
                : "Прицел " + (countItems() + 1));
        LinearLayout box = new LinearLayout(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));

        AlertDialog.Builder b = new AlertDialog.Builder(a)
                .setTitle("Название прицела")
                .setView(box)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить новый", (dlg, which) ->
                        save(et.getText().toString(), String.valueOf(System.currentTimeMillis())));
        if (cur != null) {
            b.setNeutralButton("Обновить", (dlg, which) -> save(et.getText().toString(), curId));
        }
        b.show();
    }

    private void save(String name, String id) {
        final String nm = name.trim().isEmpty() ? "Без названия" : name.trim();
        final ProjectStore.Snapshot s = ProjectStore.snapshot(a.drawView, true);
        final int fps = a.cfg.getInt("fps", 8);
        final File dir = new File(ProjectStore.libDir(a), id);
        a.cfg.edit().putString("curlib", id).apply();
        a.io.execute(() -> {
            try {
                dir.mkdirs();
                ProjectStore.clearDir(dir);
                ProjectStore.writeLib(dir, s, nm, fps);
            } catch (Exception e) {
                // не получилось сохранить — список просто не обновится
            } finally {
                s.recycle();
            }
            a.runOnUiThread(this::rebuild);
        });
        toast("Сохранено в избранное");
    }
}

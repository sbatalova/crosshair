package com.example.crosshair;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    static final int REQ_IMAGE = 11;

    SharedPreferences cfg;
    DrawView drawView;
    final ExecutorService io = Executors.newSingleThreadExecutor();

    private HomeScreen home;
    private LibraryScreen library;
    private EditorScreen editor;
    private AnimScreen anim;
    private final IconView[] tabIcons = new IconView[4];
    private int curTab = -1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cfg = getSharedPreferences("cfg", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }

        // Общий рисунок для всех вкладок
        drawView = new DrawView(this);
        File work = ProjectStore.workDir(this);
        if (!ProjectStore.loadInto(drawView, work)) {
            drawView.resetToDefault();
        }
        if (!new File(ProjectStore.outDir(this), "frame_0.png").exists()) {
            drawView.markModified();
        }
        saveWork();

        // Экран: сверху содержимое вкладки, снизу панель из четырёх вкладок
        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(Ui.BG);

        FrameLayout content = new FrameLayout(this);
        rootLayout.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        View divider = new View(this);
        divider.setBackgroundColor(0xFF3A3A44);
        rootLayout.addView(divider, new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Ui.PANEL);
        int[] types = {IconView.CROSSHAIR, IconView.HEART, IconView.PENCIL, IconView.PLAYPAUSE};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            IconView iv = new IconView(this, types[i]);
            iv.setOnClickListener(v -> showTab(idx));
            tabIcons[i] = iv;
            nav.addView(iv, new LinearLayout.LayoutParams(0, Ui.dp(this, 58), 1f));
        }
        rootLayout.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(rootLayout);

        home = new HomeScreen(this);
        library = new LibraryScreen(this);
        editor = new EditorScreen(this);
        anim = new AnimScreen(this);
        View[] screens = {home, library, editor, anim};
        for (View s : screens) {
            s.setVisibility(View.GONE);
            content.addView(s, new FrameLayout.LayoutParams(-1, -1));
        }
        showTab(0);
    }

    void showTab(int t) {
        if (t == curTab) return;
        if (curTab == 2) editor.onHide();
        if (curTab == 3) anim.onHide();
        if (curTab == 2 || curTab == 3) saveWork();
        curTab = t;
        View[] screens = {home, library, editor, anim};
        for (int i = 0; i < 4; i++) {
            screens[i].setVisibility(i == t ? View.VISIBLE : View.GONE);
            tabIcons[i].setActive(i == t);
        }
        switch (t) {
            case 0: home.onShow(); break;
            case 1: library.onShow(); break;
            case 2: editor.onShow(); break;
            default: anim.onShow(); break;
        }
    }

    /** Сохраняет рисунок и обновляет прицел на экране, если были изменения. */
    void saveWork() {
        if (!drawView.consumeModified()) return;
        final ProjectStore.Snapshot s = ProjectStore.snapshot(drawView, false);
        final int fps = cfg.getInt("fps", 8);
        io.execute(() -> {
            boolean ok = true;
            try {
                ProjectStore.writeWork(MainActivity.this, s, fps);
            } catch (Exception e) {
                ok = false;
            } finally {
                s.recycle();
            }
            if (ok) {
                final int fc = s.frames;
                runOnUiThread(() -> cfg.edit()
                        .putInt("framecount", fc)
                        .putLong("imgver", System.currentTimeMillis())
                        .apply());
            }
        });
    }

    void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(Intent.createChooser(i, "Выбери картинку"), REQ_IMAGE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMAGE && res == RESULT_OK && data != null && data.getData() != null) {
            editor.onImagePicked(data.getData());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (curTab == 0) home.updateToggle();
    }

    @Override
    protected void onPause() {
        saveWork();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (curTab > 0) showTab(0); else super.onBackPressed();
    }
}

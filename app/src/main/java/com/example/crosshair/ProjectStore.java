package com.example.crosshair;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

final class ProjectStore {
    private ProjectStore() {}

    static class Snapshot {
        int frames, layers;
        String vis;
        Bitmap[][] layerBmps;
        Bitmap[] comps;
        Bitmap thumb;

        void recycle() {
            if (layerBmps != null) {
                for (Bitmap[] fr : layerBmps) for (Bitmap b : fr) if (b != null) b.recycle();
            }
            if (comps != null) for (Bitmap b : comps) if (b != null) b.recycle();
            if (thumb != null) thumb.recycle();
        }
    }

    static File workDir(Context c) { return new File(c.getFilesDir(), "proj"); }
    static File outDir(Context c) { return new File(c.getFilesDir(), "out"); }
    static File libDir(Context c) { return new File(c.getFilesDir(), "lib"); }

    static int parseInt(Properties p, String key, int def) {
        try {
            return Integer.parseInt(p.getProperty(key, String.valueOf(def)));
        } catch (Exception e) {
            return def;
        }
    }

    /** Копирует всё нужное из DrawView (вызывать в главном потоке). */
    static Snapshot snapshot(DrawView dv, boolean withThumb) {
        Snapshot s = new Snapshot();
        s.frames = dv.frameCount();
        s.layers = dv.layerCount();
        s.vis = dv.visString();
        s.layerBmps = new Bitmap[s.frames][s.layers];
        s.comps = new Bitmap[s.frames];
        for (int f = 0; f < s.frames; f++) {
            s.comps[f] = dv.compositeFrame(f);
            for (int l = 0; l < s.layers; l++) {
                s.layerBmps[f][l] = dv.getLayerBitmap(f, l).copy(Bitmap.Config.ARGB_8888, false);
            }
        }
        if (withThumb) s.thumb = Bitmap.createScaledBitmap(s.comps[0], 160, 160, true);
        return s;
    }

    static void clearDir(File d) {
        File[] fs = d.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) clearDir(f);
            f.delete();
        }
    }

    static void deleteRecursive(File d) {
        clearDir(d);
        d.delete();
    }

    static void writePng(Bitmap b, File f) throws Exception {
        FileOutputStream o = new FileOutputStream(f);
        try {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        } finally {
            o.close();
        }
    }

    private static void writeLayers(File dir, Snapshot s, int fps, String name) throws Exception {
        for (int f = 0; f < s.frames; f++) {
            for (int l = 0; l < s.layers; l++) {
                writePng(s.layerBmps[f][l], new File(dir, "f" + f + "_l" + l + ".png"));
            }
        }
        Properties p = new Properties();
        p.setProperty("frames", String.valueOf(s.frames));
        p.setProperty("layers", String.valueOf(s.layers));
        p.setProperty("vis", s.vis);
        p.setProperty("fps", String.valueOf(fps));
        if (name != null) p.setProperty("name", name);
        FileOutputStream o = new FileOutputStream(new File(dir, "meta.properties"));
        try {
            p.store(o, null);
        } finally {
            o.close();
        }
    }

    /** Рабочий проект + готовые кадры для оверлея. */
    static void writeWork(Context c, Snapshot s, int fps) throws Exception {
        File proj = workDir(c), out = outDir(c);
        proj.mkdirs();
        out.mkdirs();
        clearDir(proj);
        clearDir(out);
        writeLayers(proj, s, fps, null);
        for (int f = 0; f < s.frames; f++) {
            writePng(s.comps[f], new File(out, "frame_" + f + ".png"));
        }
    }

    /** Сохранение в «Избранное». */
    static void writeLib(File dir, Snapshot s, String name, int fps) throws Exception {
        writeLayers(dir, s, fps, name);
        if (s.thumb != null) writePng(s.thumb, new File(dir, "thumb.png"));
    }

    static Properties readMeta(File dir) {
        File m = new File(dir, "meta.properties");
        if (!m.exists()) return null;
        try {
            FileInputStream in = new FileInputStream(m);
            try {
                Properties p = new Properties();
                p.load(in);
                return p;
            } finally {
                in.close();
            }
        } catch (Exception e) {
            return null;
        }
    }

    static boolean loadInto(DrawView dv, File dir) {
        Properties p = readMeta(dir);
        if (p == null) return false;
        dv.initProject(parseInt(p, "frames", 1), parseInt(p, "layers", 1),
                p.getProperty("vis", ""));
        for (int f = 0; f < dv.frameCount(); f++) {
            for (int l = 0; l < dv.layerCount(); l++) {
                File file = new File(dir, "f" + f + "_l" + l + ".png");
                if (!file.exists()) continue;
                Bitmap b = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (b != null) {
                    dv.setLayerBitmap(f, l, b);
                    b.recycle();
                }
            }
        }
        return true;
    }
}

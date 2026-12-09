package com.arzaroth.lumen;

import android.content.res.AssetManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The themes Lumen can wear: the built-in ones, Space first and the default, then the packs shipped in
 * the app, then the packs found in its own storage (`Android/data/com.arzaroth.lumen/files/themes`,
 * pushed there with adb), which never go through the APK.
 */
final class Themes {
    /** This fork offers Space, then its packs (Napoleon, and the wedding photo on the TV); Fireworks and the volcanoes stay out of the list. */
    private static final List<Theme> BUILT_IN = Collections.singletonList(SpaceTheme.SPACE);
    private static volatile List<Theme> all = BUILT_IN;
    private static boolean discovered;

    private Themes() {
    }

    /** Adds the packs in the app's assets, then those in its storage, one folder each under `themes/`; only the first call looks. */
    static synchronized void discover(android.content.Context context) {
        if (discovered) return;
        discovered = true;
        List<Theme> found = new ArrayList<>(BUILT_IN);
        assets(context.getAssets(), found);
        java.io.File[] dirs = stored(context.getExternalFilesDir(null));
        java.util.Arrays.sort(dirs);
        for (java.io.File dir : dirs) {
            try {
                add(found, Pack.read(name -> new java.io.FileInputStream(new java.io.File(dir, name))));
            } catch (IOException | org.json.JSONException e) {
                android.util.Log.w("Lumen", "skipping stored theme " + dir.getName() + ": " + e.getMessage());
            }
        }
        all = Collections.unmodifiableList(found);
    }

    /** The folders under `themes/` in the app's storage, none when it has no storage. */
    static java.io.File[] stored(java.io.File files) {
        java.io.File[] dirs = files == null ? null : new java.io.File(files, "themes").listFiles(java.io.File::isDirectory);
        return dirs != null ? dirs : new java.io.File[0];
    }

    private static void add(List<Theme> found, Pack pack) {
        if (byId(found, pack.id) == null) found.add(new PackTheme(pack));
    }

    private static void assets(AssetManager assets, List<Theme> found) {
        try {
            String[] entries = assets.list("themes");
            java.util.Set<String> folders = new java.util.LinkedHashSet<>();
            for (String e : entries != null ? entries : new String[0]) folders.add(e.contains("/") ? e.substring(0, e.indexOf('/')) : e);
            for (String folder : folders) {
                try {
                    add(found, Pack.read(name -> assets.open("themes/" + folder + "/" + name)));
                } catch (IOException | org.json.JSONException e) {
                    android.util.Log.w("Lumen", "skipping theme pack " + folder + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            android.util.Log.w("Lumen", "no theme packs: " + e.getMessage());
        }
    }

    static List<Theme> all() {
        return all;
    }

    /** The theme with `id`, or the default one when there is none. */
    static Theme byId(String id) {
        Theme t = byId(all, id);
        return t != null ? t : BUILT_IN.get(0);
    }

    private static Theme byId(List<Theme> themes, String id) {
        for (Theme t : themes) if (t.id().equals(id)) return t;
        return null;
    }
}

package com.arzaroth.lumen;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

import java.util.List;

/** The Settings menu: the TV's own settings, or Lumen's, applied as they change. */
final class LumenSettings {
    interface Host {
        void applySettings();

        void resetOrder();

        void openSystemSettings();

        void playIntro();

        /** The update moved on: the screen follows it. */
        void showUpdate(Updater.State state, String latest, int progress);

        Menu menu();
    }

    private static final String DOOT = "org.doot.android", DOOT_ACTION = "org.doot.android.DOOT", DOOTS_OFF = "doots_off";

    private final Context context;
    private final Host host;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Updater updater;
    private Menu.Page advanced;

    LumenSettings(Context context, Host host, SharedPreferences prefs) {
        this.context = context;
        this.host = host;
        this.prefs = prefs;
        updater = new Updater(context, this::refresh);
    }

    Menu.Page root() {
        return new Menu.Page(s(R.string.settings), 400)
                .add(Menu.Row.action(s(R.string.system_settings), host::openSystemSettings))
                .add(Menu.Row.sub(s(R.string.lumen_settings), this::lumen));
    }

    private Menu.Page lumen() {
        return new Menu.Page(s(R.string.lumen_settings), 520)
                .add(themeChoice())
                .add(Menu.Row.sub(s(R.string.backdrop), this::backdrop))
                .add(Menu.Row.sub(s(R.string.home_screen), this::home))
                .add(Menu.Row.sub(s(R.string.remote), this::remote))
                .add(Menu.Row.sub(s(R.string.boot_intro), this::intro))
                .add(Menu.Row.sub(s(R.string.advanced_settings), this::openAdvanced));
    }

    /** The theme Lumen wears, kept by id so themes added later never shift the choice. */
    private Menu.Row themeChoice() {
        List<Theme> themes = Themes.all();
        String[] names = new String[themes.size()];
        int current = 0;
        String chosen = Themes.byId(prefs.getString(Prefs.THEME, "")).id();
        for (int i = 0; i < names.length; i++) {
            names[i] = themes.get(i).name(context);
            if (themes.get(i).id().equals(chosen)) current = i;
        }
        return Menu.Row.choice(s(R.string.theme), names, current, v -> {
            prefs.edit().putString(Prefs.THEME, themes.get(v).id()).apply();
            host.applySettings();
        });
    }

    /** What every theme shares, then the current theme's own settings. */
    private Menu.Page backdrop() {
        Menu.Page page = new Menu.Page(s(R.string.backdrop), 640)
                .add(choice(R.string.animations, Prefs.PACE, 0, R.string.animations_lively, R.string.animations_calm, R.string.animations_off))
                .add(choice(R.string.motion, Prefs.STILL, 0, R.string.motion_moving, R.string.motion_still))
                .add(choice(R.string.parallax, Prefs.PARALLAX, 0, R.string.on, R.string.off))
                .add(choice(R.string.weather, Prefs.WEATHER, 0, R.string.off, R.string.on));
        for (Option o : Themes.byId(prefs.getString(Prefs.THEME, "")).options()) page.add(choice(o.label, o.key, o.fallback, o.values));
        return page;
    }

    private Menu.Page home() {
        return new Menu.Page(s(R.string.home_screen), 640)
                .add(choice(R.string.logo, Prefs.LOGO, 0, R.string.logo_voxels, R.string.logo_flat))
                .add(choice(R.string.greeting, Prefs.GREETING, 0, R.string.on, R.string.off))
                .add(choice(R.string.clock, Prefs.CLOCK, 0, R.string.clock_system, R.string.clock_24, R.string.clock_12))
                .add(choice(R.string.order, Prefs.ORDER, 0, R.string.order_manual, R.string.order_most_used))
                .add(Menu.Row.action(s(R.string.reset_tile_order), this::askReset));
    }

    private Menu.Page remote() {
        return new Menu.Page(s(R.string.remote), 640)
                .add(choice(R.string.remote_buttons, Prefs.KEYS, Prefs.KEYS_DEFAULT, R.string.keys_home, R.string.off, R.string.keys_everywhere))
                .add(choice(R.string.youtube_button, Prefs.YOUTUBE, Prefs.YOUTUBE_DEFAULT, R.string.youtube, R.string.smarttube, R.string.tf1));
    }

    private Menu.Page intro() {
        return new Menu.Page(s(R.string.boot_intro), 520)
                .add(choice(R.string.boot_intro, Prefs.INTRO, 0, R.string.on, R.string.off))
                .add(Menu.Row.action(s(R.string.play_intro), host::playIntro));
    }

    /** Opening Advanced settings asks GitHub again, unless an update is already under way. */
    private Menu.Page openAdvanced() {
        if (!updater.busy()) updater.check();
        return advanced();
    }

    private Menu.Page advanced() {
        advanced = new Menu.Page(s(R.string.advanced_settings), 520)
                .add(Menu.Row.sub(s(R.string.seasonal_events), this::seasonal))
                .add(updateRow())
                .add(Menu.Row.note("Lumen " + Updater.installed(context)));
        return advanced;
    }

    private Menu.Row updateRow() {
        String latest = updater.latest();
        switch (updater.state()) {
            case CURRENT:
                return Menu.Row.action(s(R.string.update_current), updater::check);
            case AVAILABLE:
                return Menu.Row.action(context.getString(R.string.update_available, latest), updater::update);
            case BLOCKED:
                return Menu.Row.action(s(R.string.update_blocked), updater::update);
            case DOWNLOADING:
                return Menu.Row.action(context.getString(R.string.update_downloading, latest, updater.progress()), () -> { });
            case INSTALLING:
            case CONFIRMING:
                return Menu.Row.action(context.getString(R.string.update_installing, latest), () -> { });
            case FAILED:
                return Menu.Row.action(s(R.string.update_failed), updater::check);
            default:
                return Menu.Row.action(s(R.string.update_checking), () -> { });
        }
    }

    private void refresh() {
        host.showUpdate(updater.state(), updater.latest(), updater.progress());
        Menu menu = host.menu();
        if (advanced != null && menu.showing(advanced)) menu.swap(advanced());
    }

    private Menu.Page seasonal() {
        return new Menu.Page(s(R.string.seasonal_events), 480).add(Menu.Row.sub(s(R.string.spooky_doot), this::spooky));
    }

    private Menu.Page spooky() {
        Menu.Page page = new Menu.Page(s(R.string.spooky_doot), 560);
        try {
            context.getPackageManager().getPackageInfo(DOOT, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return page.add(Menu.Row.note(s(R.string.doot_missing)));
        }
        if (context.checkSelfPermission(Manifest.permission.DUMP) != PackageManager.PERMISSION_GRANTED) {
            return page.add(Menu.Row.note(s(R.string.doot_blocked)));
        }
        if (prefs.getBoolean(DOOTS_OFF, false)) {
            return page.add(Menu.Row.action(s(R.string.doots_enable), this::enableDoots));
        }
        return page.add(Menu.Row.action(s(R.string.doots_disable), this::askDisable));
    }

    /**
     * Two questions before the crypt goes quiet. The second swaps its buttons and opens with the
     * cursor where "Disable" just was, now on "Cancel".
     */
    private void askDisable() {
        Menu menu = host.menu();
        menu.push(Menu.Page.ask(s(R.string.spooky_doot), s(R.string.doots_ask),
                s(R.string.cancel), menu::pop, s(R.string.disable), () -> menu.replace(Menu.Page.ask(s(R.string.doots_sure_title),
                        s(R.string.doots_sure), s(R.string.disable), this::disableDoots, s(R.string.cancel), menu::pop, 1)), 0));
    }

    private void disableDoots() {
        doot("--once", "--ignore-season");
        main.postDelayed(() -> doot("--snooze", "36500d"), 8000);
        prefs.edit().putBoolean(DOOTS_OFF, true).apply();
        Menu menu = host.menu();
        menu.pop();
        menu.replace(spooky());
    }

    private void enableDoots() {
        doot("--resume");
        prefs.edit().putBoolean(DOOTS_OFF, false).apply();
        host.menu().replace(spooky());
    }

    private void doot(String... args) {
        context.sendBroadcast(new Intent(DOOT_ACTION).setPackage(DOOT).putExtra("args", args));
    }

    private String s(int id) {
        return context.getString(id);
    }

    /** A choice kept as an int under `key`; label and values are string resources. */
    private Menu.Row choice(int label, String key, int fallback, int... values) {
        String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++) names[i] = s(values[i]);
        return Menu.Row.choice(s(label), names, prefs.getInt(key, fallback), v -> {
            prefs.edit().putInt(key, v).apply();
            host.applySettings();
        });
    }

    private void askReset() {
        Menu menu = host.menu();
        menu.push(Menu.Page.ask(s(R.string.reset_tile_order), s(R.string.reset_ask),
                s(R.string.cancel), menu::pop, s(R.string.reset), () -> {
                    host.resetOrder();
                    menu.pop();
                }, 0));
    }
}

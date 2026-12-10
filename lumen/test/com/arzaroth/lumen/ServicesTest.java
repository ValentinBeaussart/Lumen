package com.arzaroth.lumen;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ServicesTest {
    private Application app;

    @Before
    public void setUp() {
        app = (Application) Robo.context();
        app.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @After
    public void tearDown() {
        Wall.clock = System::currentTimeMillis;
    }

    private static KeyEvent down(int code) {
        return new KeyEvent(KeyEvent.ACTION_DOWN, code);
    }

    private Intent started() {
        return shadowOf(app).getNextStartedActivity();
    }

    @Test
    public void keysFollowHomeAndTheSettings() {
        LumenKeys keys = org.mockito.Mockito.spy(Robolectric.setupService(LumenKeys.class));
        AccessibilityServiceInfo[] info = {new AccessibilityServiceInfo()};
        org.mockito.Mockito.doAnswer(a -> info[0]).when(keys).getServiceInfo();
        org.mockito.Mockito.doAnswer(a -> {
            info[0] = a.getArgument(0);
            return null;
        }).when(keys).setServiceInfo(org.mockito.ArgumentMatchers.any());
        app.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().putInt(Prefs.KEYS, Prefs.KEYS_HOME).commit();
        LumenKeys.setHomeInFront(true);
        Robo.call(keys, "onServiceConnected");
        LumenKeys.setHomeInFront(true);
        assertTrue((keys.getServiceInfo().flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0);
        LumenKeys.setHomeInFront(false);
        assertEquals(0, keys.getServiceInfo().flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS);
        app.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().putInt(Prefs.KEYS, Prefs.KEYS_EVERYWHERE).commit();
        LumenKeys.setHomeInFront(false);
        assertTrue((keys.getServiceInfo().flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0);
        app.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().putInt(Prefs.KEYS, Prefs.KEYS_OFF).commit();
        LumenKeys.setHomeInFront(true);
        assertEquals(0, keys.getServiceInfo().flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS);
        keys.onAccessibilityEvent(null);
        keys.onInterrupt();
        keys.onUnbind(new Intent());
        LumenKeys.setHomeInFront(true);
    }

    @Test
    public void keysBringHomeBackRightAfterAnUpdate() {
        android.content.SharedPreferences prefs = app.getSharedPreferences("lumen", android.content.Context.MODE_PRIVATE);
        Wall.clock = () -> 1_000_000_000L;
        LumenKeys keys = Robolectric.setupService(LumenKeys.class);
        Robo.call(keys, "onServiceConnected");
        assertNull(started());
        prefs.edit().putLong(Prefs.RELAUNCH, 1_000_000_000L - 60_000).commit();
        Robo.call(keys, "onServiceConnected");
        assertEquals(LumenActivity.class.getName(), started().getComponent().getClassName());
        assertFalse(prefs.contains(Prefs.RELAUNCH));
        prefs.edit().putLong(Prefs.RELAUNCH, 1_000_000_000L - 3_600_000).commit();
        Robo.call(keys, "onServiceConnected");
        assertNull(started());
        assertFalse(prefs.contains(Prefs.RELAUNCH));
    }

    @Test
    public void keysWithoutServiceInfoDoNothing() {
        LumenKeys keys = Robolectric.setupService(LumenKeys.class);
        Robo.call(keys, "onServiceConnected");
        LumenKeys.setHomeInFront(true);
        assertNull(keys.getServiceInfo());
    }

    @Test
    public void remoteButtonsOpenInputsAndApps() {
        LumenKeys keys = Robolectric.setupService(LumenKeys.class);
        app.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().putInt(Prefs.YOUTUBE, 0).commit();
        assertTrue(Robo.<Boolean>call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_TV_INPUT)));
        assertEquals(LumenActivity.ACTION_INPUTS, started().getAction());
        assertTrue(Robo.<Boolean>call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_3)));
        assertEquals("market://details?id=com.google.android.youtube.tv", started().getDataString());
        app.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().putInt(Prefs.YOUTUBE, 1).commit();
        Robo.call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_3));
        assertEquals("market://details?id=" + LumenKeys.SMARTTUBE, started().getDataString());
        app.getSharedPreferences("lumen", Context.MODE_PRIVATE).edit().putInt(Prefs.YOUTUBE, 2).commit();
        Robo.call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_3));
        assertEquals("market://details?id=" + LumenKeys.TF1, started().getDataString());
        Robo.call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_4));
        assertNotNull(started());
        android.content.Intent netflix = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage("com.netflix.ninja");
        shadowOf(app.getPackageManager()).addResolveInfoForIntent(netflix, AppsTest.leanback("com.netflix.ninja", "Netflix"));
        Robo.call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_4));
        assertNotNull(started());
        assertTrue(Habits.scores(app.getSharedPreferences("lumen", Context.MODE_PRIVATE)).containsKey("com.netflix.ninja"));
        Robo.call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_6));
        assertNotNull(started());
        assertTrue(Robo.<Boolean>call(keys, "onKeyEvent", new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_4)));
        assertNull(started());
        assertFalse(Robo.<Boolean>call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_DPAD_UP)));
        shadowOf(app).checkActivities(true);
        Robo.call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_6));
    }

    @Test
    public void installedAppsOpenDirectly() {
        AppsTest.install("com.netflix.ninja");
        android.content.pm.PackageManager pm = app.getPackageManager();
        Intent leanback = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage("com.netflix.ninja");
        shadowOf(pm).addResolveInfoForIntent(leanback, AppsTest.leanback("com.netflix.ninja", "Netflix"));
        LumenKeys keys = Robolectric.setupService(LumenKeys.class);
        Robo.call(keys, "onKeyEvent", down(KeyEvent.KEYCODE_BUTTON_4));
        assertEquals("com.netflix.ninja", started().getComponent().getPackageName());
    }

    @Test
    public void theDreamShowsItsClock() throws Exception {
        LumenDream dream = Robolectric.setupService(LumenDream.class);
        Class<?> phone = Class.forName("com.android.internal.policy.PhoneWindow");
        Window window = (Window) phone.getConstructor(Context.class).newInstance(dream);
        android.view.WindowManager wm = (android.view.WindowManager) dream.getSystemService(Context.WINDOW_SERVICE);
        window.setWindowManager(wm, null, null);
        wm.addView(window.getDecorView(), window.getAttributes());
        Robo.set(dream, "mWindow", window);
        dream.onAttachedToWindow();
        assertNotNull(window.getDecorView());
    }

    @Test
    public void theClockFaceTakesTheThemesCalmLight() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Class<?> face = Class.forName("com.arzaroth.lumen.LumenDream$ClockFace");
        View view = (View) face.getDeclaredConstructor(Context.class).newInstance(activity);
        assertEquals(Palette.SPACE.calm, (int) Robo.get(Robo.get(view, "clock"), "accent"));
    }

    @Test
    public void theClockFaceMovesEveryMinute() throws Exception {
        long[] now = {1_793_000_000_000L};
        Wall.clock = () -> now[0];
        Class<?> face = Class.forName("com.arzaroth.lumen.LumenDream$ClockFace");
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        View view = (View) face.getDeclaredConstructor(Context.class).newInstance(activity);
        activity.setContentView(view);
        Robo.idle(2000);
        for (int i = 0; i < 3; i++) {
            now[0] += 61_000;
            Robo.idle(61_000);
            Robo.idle(3000);
        }
        assertFalse(((View) Robo.get(view, "holder")).hasOverlappingRendering());
        ((android.view.ViewGroup) view.getParent()).removeView(view);
        Robo.idle(100);
        assertFalse(view.isAttachedToWindow());
    }

    @Test
    public void overAPictureTheDreamDriftsAndKeepsItsClockAtTheThemesSpots() throws Exception {
        long[] now = {1_793_000_000_000L};
        Wall.clock = () -> now[0];
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        java.io.File dir = new java.io.File(activity.getExternalFilesDir(null), "themes/dreamy");
        assertTrue(dir.mkdirs());
        java.nio.file.Files.write(new java.io.File(dir, "theme.json").toPath(), ("{\"id\":\"dreamy\",\"image\":\"dreamy.png\","
                + "\"layers\":[{\"type\":\"hearts\",\"rate\":50}],\"dream\":{\"clock\":[[0.8,0.2],[0.8,0.8]]}}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        android.graphics.Bitmap picture = android.graphics.Bitmap.createBitmap(64, 36, android.graphics.Bitmap.Config.ARGB_8888);
        picture.eraseColor(0xFF6080C0);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, "dreamy.png"))) {
            picture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
        }
        java.lang.reflect.Field discovered = Themes.class.getDeclaredField("discovered"), all = Themes.class.getDeclaredField("all");
        discovered.setAccessible(true);
        all.setAccessible(true);
        Object themes = all.get(null);
        boolean wasDiscovered = discovered.getBoolean(null);
        android.content.SharedPreferences prefs = activity.getSharedPreferences("lumen", Context.MODE_PRIVATE);
        try {
            discovered.setBoolean(null, false);
            prefs.edit().putString(Prefs.THEME, "dreamy").commit();
            Class<?> face = Class.forName("com.arzaroth.lumen.LumenDream$ClockFace");
            View view = (View) face.getDeclaredConstructor(Context.class).newInstance(activity);
            activity.setContentView(view);
            Robo.idle(2000);
            View scenery = Robo.get(view, "scenery");
            assertTrue((boolean) Robo.get(scenery, "picture"));
            Object backdrop = Robo.get(scenery, "backdrop");
            for (int i = 0; i < 300 && Robo.get(backdrop, "scene") == null; i++) Thread.sleep(10);
            assertNotNull(Robo.get(backdrop, "scene"));
            android.graphics.Canvas canvas = Robo.canvas(480, 270);
            for (int i = 0; i < 60; i++) {
                Robo.idle(33);
                scenery.draw(canvas);
            }
            assertTrue((float) Robo.get(scenery, "t") > 1.5f);
            View holder = Robo.get(view, "holder");
            for (int minute = 0; minute < 3; minute++) {
                assertTrue(holder.getTranslationX() + holder.getWidth() / 2f > view.getWidth() * 0.6f);
                now[0] += 61_000;
                Robo.idle(61_000);
                Robo.idle(3000);
            }
            ((android.view.ViewGroup) view.getParent()).removeView(view);
            Robo.idle(100);
            assertFalse((boolean) Robo.get(scenery, "running"));
        } finally {
            prefs.edit().remove(Prefs.THEME).commit();
            all.set(null, themes);
            discovered.setBoolean(null, wasDiscovered);
        }
    }

    @Test
    public void overTheSpaceSkyTheDreamDrawsTheSkyAndTheClockWandersTheMiddle() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Class<?> face = Class.forName("com.arzaroth.lumen.LumenDream$ClockFace");
        View view = (View) face.getDeclaredConstructor(Context.class).newInstance(activity);
        activity.setContentView(view);
        Robo.idle(2000);
        View scenery = Robo.get(view, "scenery");
        assertFalse((boolean) Robo.get(scenery, "picture"));
        assertNull(Robo.get(view, "spots"));
        android.graphics.Canvas canvas = Robo.canvas(480, 270);
        for (int i = 0; i < 10; i++) {
            Robo.idle(33);
            scenery.draw(canvas);
        }
        assertTrue((float) Robo.get(scenery, "t") > 0.2f);
    }
}

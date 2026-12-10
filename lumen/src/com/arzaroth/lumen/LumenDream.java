package com.arzaroth.lumen;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.service.dreams.DreamService;
import android.text.format.DateFormat;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

public final class LumenDream extends DreamService {
    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        setContentView(new ClockFace(this));
    }

    /**
     * Lumen's clock over the theme's backdrop. Each minute the clock plays its change where it stands,
     * then fades out and comes back somewhere else, against burn-in: anywhere around the middle, or
     * at one of the theme's clock spots (a picture's corners) so it never covers the picture's subject.
     */
    private static final class ClockFace extends FrameLayout {
        private final Random random = new Random();
        private final Runnable tick = this::tick;
        private final Scenery scenery;
        private final LinearLayout holder;
        private final ClockView clock;
        private final DateView date;
        private final float[][] spots;
        private int spot = -1;

        ClockFace(Context c) {
            super(c);
            setBackgroundColor(0xFF000000);
            setClipChildren(false);
            DisplayMetrics dm = c.getResources().getDisplayMetrics();
            float h = Math.min(dm.widthPixels, dm.heightPixels);
            Themes.discover(c);
            SharedPreferences prefs = c.getSharedPreferences("lumen", Context.MODE_PRIVATE);
            Theme theme = Themes.byId(prefs.getString(Prefs.THEME, ""));
            spots = theme.clockSpots();
            scenery = new Scenery(c, theme, prefs, Math.max(dm.widthPixels, dm.heightPixels) / 1920f);
            addView(scenery, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            float size = spots != null ? 0.15f : 0.22f;
            clock = new ClockView(c, h * size, false);
            Palette light = theme.palette();
            clock.setPalette(light);
            clock.setAccent(light.calm);
            date = new DateView(c, h * 0.032f, 400, 0x80FFFFFF, 0.08f, true);
            date.setAccent(light.calm);
            holder = new LinearLayout(c) {
                @Override
                public boolean hasOverlappingRendering() {
                    return false;
                }
            };
            holder.setOrientation(LinearLayout.VERTICAL);
            holder.setGravity(Gravity.CENTER_HORIZONTAL);
            holder.setClipChildren(false);
            holder.addView(clock);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = -Math.round(clock.inset() * 0.8f + date.inset());
            holder.addView(date, dlp);
            holder.setAlpha(0f);
            addView(holder, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            clock.setFormat(DateFormat.is24HourFormat(getContext()));
            clock.setRunning(true);
            date.setRunning(true);
            scenery.setRunning(true);
            post(this::place);
            schedule();
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(tick);
            clock.setRunning(false);
            date.setRunning(false);
            scenery.setRunning(false);
            super.onDetachedFromWindow();
        }

        private void schedule() {
            long now = Wall.millis();
            postDelayed(tick, 60_000 - now % 60_000 + 2500);
        }

        private void tick() {
            holder.animate().alpha(0f).setDuration(1200).withEndAction(this::place).start();
            schedule();
        }

        private void place() {
            date.setText(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"),
                    Calendar.getInstance()));
            float fx, fy;
            if (spots != null && spots.length > 0) {
                int next = random.nextInt(spots.length);
                if (next == spot && spots.length > 1) next = (next + 1) % spots.length;
                spot = next;
                float[] at = spots[spot];
                fx = (at.length > 0 ? at[0] : 0.5f) + (random.nextFloat() - 0.5f) * 0.04f;
                fy = (at.length > 1 ? at[1] : 0.5f) + (random.nextFloat() - 0.5f) * 0.04f;
            } else {
                fx = 0.3f + random.nextFloat() * 0.4f;
                fy = 0.35f + random.nextFloat() * 0.3f;
            }
            if (holder.getWidth() == 0) holder.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            float w = getWidth(), h = getHeight(), hw = Math.max(holder.getWidth(), holder.getMeasuredWidth());
            float hh = Math.max(holder.getHeight(), holder.getMeasuredHeight());
            holder.setTranslationX(Math.max(w * 0.03f, Math.min(w * 0.97f - hw, w * fx - hw / 2f)));
            holder.setTranslationY(Math.max(h * 0.04f, Math.min(h * 0.96f - hh, h * fy - hh / 2f)));
            holder.animate().alpha(1f).setDuration(1600).start();
        }
    }

    /**
     * The theme's backdrop, alive as on Home but with no logo. Over a picture it also drifts and
     * zooms very slowly (each motion on its own long period), so nothing stays put on the panel.
     */
    static final class Scenery extends View {
        private static final float TAU = 6.2832f;
        private final Backdrop backdrop;
        private final boolean picture;
        private boolean running;
        private long last;
        private float t;

        Scenery(Context c, Theme theme, SharedPreferences prefs, float scale) {
            super(c);
            backdrop = theme.backdrop(c, scale);
            picture = backdrop instanceof PictureBackdrop;
            backdrop.setStill(prefs.getInt(Prefs.STILL, 0) == 1);
            for (Option o : theme.options()) backdrop.setOption(o.key, prefs.getInt(o.key, o.fallback));
            Palette p = theme.palette();
            backdrop.setLook(backdrop.look(new int[] {p.hot, p.warm, p.glow, p.calm, p.glow, p.calm}, p.calm, new Random()), false);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            backdrop.layout(new RectF(w * 0.36f, h * 0.18f, w * 0.94f, h * 0.7f), w, h);
        }

        void setRunning(boolean run) {
            running = run;
            last = SystemClock.uptimeMillis();
            if (run) postInvalidateOnAnimation();
        }

        @Override
        protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            float dt = Math.min(0.05f, Math.max(0f, (now - last) / 1000f));
            last = now;
            t += dt;
            backdrop.setParallax((float) Math.sin(t * TAU / 97f), 0.5f + 0.5f * (float) Math.sin(t * TAU / 131f));
            backdrop.update(dt);
            c.save();
            if (picture) {
                float zoom = 1.04f + 0.05f * (0.5f + 0.5f * (float) Math.sin(t * TAU / 73f));
                float fx = 0.5f + 0.35f * (float) Math.sin(t * TAU / 89f), fy = 0.5f + 0.3f * (float) Math.cos(t * TAU / 113f);
                c.scale(zoom, zoom, getWidth() * fx, getHeight() * fy);
            }
            backdrop.drawBack(c);
            c.restore();
            if (running) postInvalidateOnAnimation();
        }
    }
}

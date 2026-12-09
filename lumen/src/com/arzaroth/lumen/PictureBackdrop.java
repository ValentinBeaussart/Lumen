package com.arzaroth.lumen;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Random;

/**
 * A pack's picture behind the logo, brought to life by its layers: `glow` makes whatever burns in
 * the picture flicker, `stars` makes its stars twinkle, `sparks` throws sparks from a point. The
 * picture covers the screen with a margin for the parallax, a point of it pinned to a point of the
 * screen; past its bottom edge its last row carries on.
 *
 * Everything is worked out once per screen off the UI thread; per frame it is one picture, the
 * glow over the part that burns, and one mesh of quads.
 */
final class PictureBackdrop implements Backdrop {
    private final Quads dotQuads;
    static final class Look implements Backdrop.Look {
        final float vigor;

        Look(float vigor) {
            this.vigor = vigor;
        }
    }

    /** What the pack becomes on one screen. */
    private static final class Scene {
        final Bitmap picture, glow;
        final float k, left, top, glowX, glowY;
        final float[] starX, starY, starB, starPhase;
        Pack.Painting painting;
        float[][] flowX = new float[0][], flowY = new float[0][], flowAt = new float[0][];
        float[] flowHeat = new float[0];
        /** The torches' paths on screen, and the distance along each at each of its points. */
        float[][] torchX = new float[0][], torchY = new float[0][], torchAt = new float[0][];

        Scene(Bitmap picture, Bitmap glow, float k, float left, float top, float glowX, float glowY, float[] starX, float[] starY,
                float[] starB, float[] starPhase) {
            this.picture = picture;
            this.glow = glow;
            this.k = k;
            this.left = left;
            this.top = top;
            this.glowX = glowX;
            this.glowY = glowY;
            this.starX = starX;
            this.starY = starY;
            this.starB = starB;
            this.starPhase = starPhase;
        }
    }

    private static final float FAR = 0.012f, FAR_Y = 0.012f;
    private static final int SPARKS = 400, SPRITE = 32, MAX_STARS = 400, PULSES = 400, TORCHES = 64, METEORS = 3;
    private static final int QUADS = SPARKS + MAX_STARS + PULSES + 2 * TORCHES + METEORS, HEARTS = 32, HEART = 64;
    /** How long one take of the smoke leads, rising and growing from its origin, and how long the next takes to fade in over it, in seconds. */
    private static final float SMOKE_T = 14f, SMOKE_OVERLAP = 3f;

    private final Pack pack;
    private final float s;
    private final Pack.Layer glowLayer, starLayer, sparkLayer, torchLayer, meteorLayer;
    /** Where the sparks come from: one point, or one of several picked at random for each spark. */
    private final float[][] sparkFrom;
    private final float[] mx = new float[METEORS], my = new float[METEORS], mvx = new float[METEORS], mvy = new float[METEORS];
    private final float[] mage = new float[METEORS], mlife = new float[METEORS];
    private float nextMeteor = 4f;
    private final Pack.Layer heartLayer;
    private final Quads heartQuads;
    private final Paint heartPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final float[] hx = new float[HEARTS], hy = new float[HEARTS], hage = new float[HEARTS], hlife = new float[HEARTS], hsize = new float[HEARTS];
    private final int[] hcolor = new int[HEARTS];
    private final float[] hverts = new float[HEARTS * 8], htexs = new float[HEARTS * 8];
    private final int[] hcolors = new int[HEARTS * 4];
    private float nextHeart = 1f;
    private final Random rnd = new Random();
    private final float[] px = new float[SPARKS], py = new float[SPARKS], vx = new float[SPARKS], vy = new float[SPARKS];
    private final float[] age = new float[SPARKS], life = new float[SPARKS], size = new float[SPARKS];
    private final float[] verts = new float[QUADS * 8], texs = new float[QUADS * 8];
    private final int[] colors = new int[QUADS * 4];
    private final short[] indices = new short[QUADS * 6];
    private final int[] sparkColors;
    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), glowPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint dot = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix(), smokeMatrix = new Matrix();
    private final Paint smokePaint = new Paint(Paint.FILTER_BITMAP_FLAG), overPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Precipitation precipitation;
    private volatile Scene scene;
    private Scene shaderFor;
    private volatile boolean baking;
    private Look look = new Look(1f);
    private int width, height, next;
    private float clock, introT = -1f, shown = 1f, warp, nextSpark, flash, clouds, cloudsTarget, par, parTarget, parY, parYTarget;
    private boolean still;

    PictureBackdrop(Pack pack, float scale) {
        this.pack = pack;
        s = scale;
        precipitation = new Precipitation(scale);
        glowLayer = layer("glow");
        starLayer = layer("stars");
        sparkLayer = layer("sparks");
        torchLayer = layer("torches");
        meteorLayer = layer("meteors");
        heartLayer = layer("hearts");
        Bitmap heart = heartSprite();
        heartQuads = new Quads(heart);
        heartPaint.setShader(new BitmapShader(heart, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        for (int q = 0; q < HEARTS; q++) {
            int t = q * 8;
            htexs[t + 2] = HEART;
            htexs[t + 4] = HEART;
            htexs[t + 5] = HEART;
            htexs[t + 7] = HEART;
        }
        float[][] from = sparkLayer != null ? sparkLayer.points("from") : null;
        java.util.List<float[]> sources = new java.util.ArrayList<>();
        for (float[] f : from != null ? from : new float[0][]) if (f.length >= 2) sources.add(f);
        sparkFrom = sources.isEmpty() ? new float[][] {{0.5f, 0.5f}} : sources.toArray(new float[0][]);
        sparkColors = sparkLayer != null ? sparkLayer.colors("colors", 0xFFFFA040) : new int[] {0xFFFFA040};
        PorterDuffXfermode add = new PorterDuffXfermode(PorterDuff.Mode.ADD);
        glowPaint.setXfermode(add);
        overPaint.setXfermode(add);
        Bitmap sprite = Bitmap.createBitmap(SPRITE, SPRITE, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(SPRITE / 2f, SPRITE / 2f, SPRITE / 2f,
                new int[] {0xFFFFFFFF, 0xB0FFFFFF, 0x20FFFFFF, 0x00FFFFFF}, new float[] {0f, 0.15f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        new Canvas(sprite).drawCircle(SPRITE / 2f, SPRITE / 2f, SPRITE / 2f, p);
        dotQuads = new Quads(sprite);
        dot.setShader(new BitmapShader(sprite, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        dot.setXfermode(add);
        for (int q = 0; q < QUADS; q++) {
            int t = q * 8, i = q * 6, v = q * 4;
            texs[t + 2] = SPRITE;
            texs[t + 4] = SPRITE;
            texs[t + 5] = SPRITE;
            texs[t + 7] = SPRITE;
            indices[i] = (short) v;
            indices[i + 1] = (short) (v + 1);
            indices[i + 2] = (short) (v + 2);
            indices[i + 3] = (short) v;
            indices[i + 4] = (short) (v + 2);
            indices[i + 5] = (short) (v + 3);
        }
    }

    /** A white heart filling a HEART-pixel square, tinted per quad. */
    private static Bitmap heartSprite() {
        Bitmap b = Bitmap.createBitmap(HEART, HEART, Bitmap.Config.ARGB_8888);
        android.graphics.Path heart = new android.graphics.Path();
        heart.moveTo(32f, 58f);
        heart.cubicTo(10f, 42f, 2f, 30f, 4f, 19f);
        heart.cubicTo(6f, 8f, 16f, 3f, 24f, 5f);
        heart.cubicTo(28f, 6f, 31f, 9f, 32f, 13f);
        heart.cubicTo(33f, 9f, 36f, 6f, 40f, 5f);
        heart.cubicTo(48f, 3f, 58f, 8f, 60f, 19f);
        heart.cubicTo(62f, 30f, 54f, 42f, 32f, 58f);
        heart.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        new Canvas(b).drawPath(heart, p);
        return b;
    }

    private Pack.Layer layer(String type) {
        for (Pack.Layer l : pack.layers) if (l.type.equals(type)) return l;
        return null;
    }

    @Override
    public Look look(int[] sparks, int accent, Random random) {
        return new Look(0.75f + random.nextFloat() * 0.5f);
    }

    @Override
    public void setLook(Backdrop.Look incoming, boolean animate) {
        look = (Look) incoming;
    }

    // ------------------------------------------------------------------ the scene

    @Override
    public void layout(RectF area, int w, int h) {
        if (w == width && h == height) return;
        width = w;
        height = h;
        if (baking) return;
        baking = true;
        new Thread(() -> {
            scene = bake(w, h);
            baking = false;
        }, "lumen-picture").start();
    }

    /** The pack on a `w` by `h` screen: the picture placed, what burns in it, and where its stars are. */
    private Scene bake(int w, int h) {
        float mx = w * FAR + 2, my = h * FAR_Y + 2;
        Bitmap image;
        Pack.Painting painting = null;
        if (pack.painter != null) {
            painting = pack.painter.paint(Math.round(w + 2 * mx), Math.round(h + 2 * my));
            image = painting.picture;
        } else {
            try (InputStream in = pack.files.open(pack.image)) {
                image = BitmapFactory.decodeStream(in);
            } catch (IOException e) {
                image = null;
            }
        }
        if (image == null) return null;
        int iw = image.getWidth(), ih = image.getHeight();
        float ax = pack.to[0] * w, ay = pack.to[1] * h, fx = pack.from[0], fy = pack.from[1];
        float k = (w + 2 * mx) / iw;
        if (fx > 0) k = Math.max(k, (ax + mx) / (fx * iw));
        if (fx < 1) k = Math.max(k, (w - ax + mx) / ((1 - fx) * iw));
        if (fy > 0) k = Math.max(k, (ay + my) / (fy * ih));
        float left = ax - fx * iw * k, top = ay - fy * ih * k;
        int[] pixels = new int[iw * ih];
        image.getPixels(pixels, 0, iw, 0, 0, iw, ih);

        Bitmap glow = null;
        float glowX = 0, glowY = 0;
        if (glowLayer != null) {
            int x0 = iw, y0 = ih, x1 = -1, y1 = -1;
            float[] weight = new float[iw * ih];
            for (int i = 0; i < pixels.length; i++) {
                int c = pixels[i];
                float r = Color.red(c) / 255f, g = Color.green(c) / 255f, b = Color.blue(c) / 255f;
                float wgt = Noise.smooth(0.18f, 0.5f, r - Math.max(g * 0.85f, b)) * Noise.smooth(0.3f, 0.8f, r);
                if (wgt > 0.02f) {
                    weight[i] = wgt;
                    int x = i % iw, y = i / iw;
                    x0 = Math.min(x0, x);
                    y0 = Math.min(y0, y);
                    x1 = Math.max(x1, x);
                    y1 = Math.max(y1, y);
                }
            }
            if (x1 >= x0) {
                int gw = x1 - x0 + 1, gh = y1 - y0 + 1;
                int[] out = new int[gw * gh];
                for (int y = 0; y < gh; y++) {
                    for (int x = 0; x < gw; x++) {
                        int i = (y + y0) * iw + x + x0;
                        out[y * gw + x] = Apps.withAlpha(pixels[i], Math.round(255 * weight[i]));
                    }
                }
                glow = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888);
                glow.setPixels(out, 0, gw, 0, 0, gw, gh);
                glowX = x0;
                glowY = y0;
            }
        }

        float[] sx = new float[0], sy = new float[0], sb = new float[0], phase = new float[0];
        if (starLayer != null) {
            int rows = Math.min(ih - 1, Math.round(starLayer.num("above", 0.6f) * ih));
            int want = Math.min(MAX_STARS, Math.max(0, Math.round(starLayer.num("count", 120))));
            float[] found = new float[iw * 3];
            int n = 0;
            for (int y = 1; y < rows; y++) {
                for (int x = 1; x < iw - 1; x++) {
                    float l = lum(pixels[y * iw + x]);
                    if (l < 0.2f || chroma(pixels[y * iw + x]) > 0.25f) continue;
                    boolean peak = true;
                    for (int dy = -1; dy <= 1 && peak; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if ((dx != 0 || dy != 0) && lum(pixels[(y + dy) * iw + x + dx]) > l - 0.05f) {
                                peak = false;
                                break;
                            }
                        }
                    }
                    if (!peak) continue;
                    if (n * 3 + 3 > found.length) found = Arrays.copyOf(found, found.length * 2);
                    found[n * 3] = x;
                    found[n * 3 + 1] = y;
                    found[n * 3 + 2] = l;
                    n++;
                }
            }
            Integer[] order = new Integer[n];
            for (int i = 0; i < n; i++) order[i] = i;
            final float[] f = found;
            Arrays.sort(order, (a, b) -> Float.compare(f[b * 3 + 2], f[a * 3 + 2]));
            Bitmap veil = painting != null && painting.smoke != null ? painting.smoke[0] : null;
            int[] keep = new int[n];
            int m = 0;
            for (int i = 0; i < n && m < want; i++) {
                int o = order[i];
                if (veil != null) {
                    int vx = Math.round((found[o * 3] - painting.smokeX) / painting.smokeScale);
                    int vy = Math.round((found[o * 3 + 1] - painting.smokeY) / painting.smokeScale);
                    if (vx >= 0 && vy >= 0 && vx < veil.getWidth() && vy < veil.getHeight() && Color.alpha(veil.getPixel(vx, vy)) > 20) continue;
                }
                keep[m++] = o;
            }
            sx = new float[m];
            sy = new float[m];
            sb = new float[m];
            phase = new float[m];
            Random r = new Random(7);
            for (int i = 0; i < m; i++) {
                int o = keep[i];
                sx[i] = left + (found[o * 3] + 0.5f) * k;
                sy[i] = top + (found[o * 3 + 1] + 0.5f) * k;
                sb[i] = found[o * 3 + 2];
                phase[i] = r.nextFloat() * 100f;
            }
        }
        Scene scene = new Scene(image, glow, k, left, top, glowX, glowY, sx, sy, sb, phase);
        scene.painting = painting;
        if (painting != null && !painting.flows.isEmpty()) {
            int f = painting.flows.size();
            scene.flowX = new float[f][];
            scene.flowY = new float[f][];
            scene.flowAt = new float[f][];
            scene.flowHeat = new float[f];
            for (int i = 0; i < f; i++) {
                float[] flow = painting.flows.get(i);
                int pts = (flow.length - 1) / 2;
                scene.flowHeat[i] = flow[0];
                scene.flowX[i] = new float[pts];
                scene.flowY[i] = new float[pts];
                scene.flowAt[i] = new float[pts];
                for (int q = 0; q < pts; q++) {
                    scene.flowX[i][q] = left + flow[1 + 2 * q] * k;
                    scene.flowY[i][q] = top + flow[2 + 2 * q] * k;
                    if (q > 0) scene.flowAt[i][q] = scene.flowAt[i][q - 1]
                            + (float) Math.hypot(scene.flowX[i][q] - scene.flowX[i][q - 1], scene.flowY[i][q] - scene.flowY[i][q - 1]);
                }
            }
        }
        float[][] paths = torchLayer != null ? torchLayer.points("paths") : null;
        if (paths != null) {
            java.util.List<float[]> walks = new java.util.ArrayList<>();
            for (float[] p : paths) if (p.length >= 4) walks.add(p);
            int f = walks.size();
            scene.torchX = new float[f][];
            scene.torchY = new float[f][];
            scene.torchAt = new float[f][];
            for (int i = 0; i < f; i++) {
                float[] p = walks.get(i);
                int pts = p.length / 2;
                scene.torchX[i] = new float[pts];
                scene.torchY[i] = new float[pts];
                scene.torchAt[i] = new float[pts];
                for (int q = 0; q < pts; q++) {
                    scene.torchX[i][q] = left + p[2 * q] * iw * k;
                    scene.torchY[i][q] = top + p[2 * q + 1] * ih * k;
                    if (q > 0) scene.torchAt[i][q] = scene.torchAt[i][q - 1]
                            + (float) Math.hypot(scene.torchX[i][q] - scene.torchX[i][q - 1], scene.torchY[i][q] - scene.torchY[i][q - 1]);
                }
            }
        }
        return scene;
    }

    private static float lum(int c) {
        return (Color.red(c) + Color.green(c) + Color.blue(c)) / 765f;
    }

    private static float chroma(int c) {
        int hi = Math.max(Color.red(c), Math.max(Color.green(c), Color.blue(c))), lo = Math.min(Color.red(c), Math.min(Color.green(c), Color.blue(c)));
        return (hi - lo) / 255f;
    }

    // ------------------------------------------------------------------ what happens

    @Override
    public void intro() {
        introT = 0f;
        shown = 0f;
    }

    @Override
    public void setParallax(float x, float y) {
        parTarget = Math.max(-1f, Math.min(1f, x));
        parYTarget = Math.max(0f, Math.min(1f, y));
    }

    @Override
    public void setWarp(float w) {
        warp = w;
    }

    @Override
    public void setWeather(float clouds, float rain, float snow) {
        cloudsTarget = clouds;
        precipitation.setTarget(rain, snow);
    }

    @Override
    public void setStill(boolean still) {
        this.still = still;
    }

    @Override
    public void storm(float seconds) {
        Scene sc = scene;
        if (sc == null || sparkLayer == null) return;
        flash = 1f;
        for (int i = 0; i < 90; i++) spark(sc, 1.6f);
    }

    /** One spark from the layer's source, thrown `force` times as hard as usual. */
    private void spark(Scene sc, float force) {
        float[] from = sparkFrom[sparkFrom.length > 1 ? rnd.nextInt(sparkFrom.length) : 0], speed = sparkLayer.pair("speed", 0.08f, 0.2f);
        float[] angle = sparkLayer.pair("angle", -120f, -60f), span = sparkLayer.pair("life", 1f, 2f), sz = sparkLayer.pair("size", 1f, 2f);
        float ih = sc.picture.getHeight() * sc.k, iw = sc.picture.getWidth() * sc.k;
        float a = (float) Math.toRadians(angle[0] + rnd.nextFloat() * (angle[1] - angle[0]));
        float v = (speed[0] + rnd.nextFloat() * (speed[1] - speed[0])) * ih * force;
        int i = next;
        next = (next + 1) % SPARKS;
        px[i] = sc.left + (from[0] + (rnd.nextFloat() - 0.5f) * sparkLayer.num("width", 0.02f)) * iw;
        py[i] = sc.top + from[1] * ih;
        vx[i] = (float) Math.cos(a) * v;
        vy[i] = (float) Math.sin(a) * v;
        age[i] = 0f;
        life[i] = span[0] + rnd.nextFloat() * (span[1] - span[0]);
        size[i] = (sz[0] + rnd.nextFloat() * (sz[1] - sz[0])) * s * 1.5f;
    }

    /** A heart popping up somewhere in the layer's `area` (fractions of the screen), in a free slot. */
    private void heart() {
        int i = 0;
        while (i < HEARTS && hage[i] < hlife[i]) i++;
        if (i == HEARTS) return;
        float[][] area = heartLayer.points("area");
        float[] a = area != null && area[0].length >= 4 ? area[0] : new float[] {0f, 0f, 1f, 1f};
        float[] size = heartLayer.pair("size", 14f, 30f), span = heartLayer.pair("life", 1.8f, 3.2f);
        int[] palette = heartLayer.colors("colors", 0xFFFF5A8A);
        hx[i] = width * (a[0] + rnd.nextFloat() * (a[2] - a[0]));
        hy[i] = height * (a[1] + rnd.nextFloat() * (a[3] - a[1]));
        hsize[i] = (size[0] + rnd.nextFloat() * (size[1] - size[0])) * s * 1.5f;
        hlife[i] = span[0] + rnd.nextFloat() * (span[1] - span[0]);
        hage[i] = 0f;
        hcolor[i] = palette[rnd.nextInt(palette.length)];
    }

    /** A shooting star across the sky, in a free slot: high on the screen, falling left or right. */
    private void meteor() {
        int i = 0;
        while (i < METEORS && mage[i] < mlife[i]) i++;
        if (i == METEORS) return;
        float[] speed = meteorLayer.pair("speed", 0.5f, 0.9f), angle = meteorLayer.pair("angle", 15f, 35f);
        float v = (speed[0] + rnd.nextFloat() * (speed[1] - speed[0])) * width;
        float a = (float) Math.toRadians(angle[0] + rnd.nextFloat() * (angle[1] - angle[0]));
        mvx[i] = (rnd.nextBoolean() ? 1 : -1) * (float) Math.cos(a) * v;
        mvy[i] = (float) Math.sin(a) * v;
        mx[i] = width * (0.15f + 0.7f * rnd.nextFloat());
        my[i] = height * meteorLayer.num("above", 0.45f) * (0.1f + 0.5f * rnd.nextFloat());
        mage[i] = 0f;
        mlife[i] = 0.5f + 0.5f * rnd.nextFloat();
    }

    @Override
    public boolean moving() {
        if (introT >= 0f || !still || warp > 0f || flash > 0f || precipitation.moving() || clouds != cloudsTarget
                || par != parTarget || parY != parYTarget) return true;
        for (int i = 0; i < SPARKS; i++) if (age[i] < life[i]) return true;
        for (int i = 0; i < HEARTS; i++) if (hage[i] < hlife[i]) return true;
        for (int i = 0; i < METEORS; i++) if (mage[i] < mlife[i]) return true;
        return false;
    }

    @Override
    public void update(float dt) {
        clock += dt;
        float glide = 1f - (float) Math.exp(-dt * 3.5f);
        par += (parTarget - par) * glide;
        if (Math.abs(parTarget - par) < 0.0005f) par = parTarget;
        parY += (parYTarget - parY) * glide;
        if (Math.abs(parYTarget - parY) < 0.0005f) parY = parYTarget;
        clouds = Precipitation.toward(clouds, cloudsTarget, dt / 4f);
        precipitation.update(dt, width, height);
        if (introT >= 0f) {
            introT += dt;
            shown = Noise.smooth(0f, 1.6f, introT);
            if (introT >= 1.6f) {
                introT = -1f;
                shown = 1f;
                storm(0f);
            }
        }
        flash = Math.max(0f, flash - dt * 1.2f);
        Scene sc = scene;
        if (sc != null && sparkLayer != null && !still && introT < 0f) {
            nextSpark -= dt;
            while (nextSpark <= 0f) {
                nextSpark += 1f / Math.max(0.1f, sparkLayer.num("rate", 20f) * look.vigor);
                spark(sc, 1f);
            }
        }
        if (meteorLayer != null && !still && introT < 0f) {
            nextMeteor -= dt;
            if (nextMeteor <= 0f) {
                float[] every = meteorLayer.pair("every", 8f, 20f);
                nextMeteor = every[0] + rnd.nextFloat() * (every[1] - every[0]);
                meteor();
            }
        }
        if (heartLayer != null && !still && introT < 0f) {
            nextHeart -= dt;
            while (nextHeart <= 0f) {
                nextHeart += 1f / Math.max(0.05f, heartLayer.num("rate", 1.2f));
                heart();
            }
        }
        float rise = heartLayer != null ? heartLayer.num("rise", 0.03f) * height : 0f;
        for (int i = 0; i < HEARTS; i++) {
            if (hage[i] >= hlife[i]) continue;
            hage[i] += dt;
            hy[i] -= rise * dt;
        }
        for (int i = 0; i < METEORS; i++) {
            if (mage[i] >= mlife[i]) continue;
            mage[i] += dt;
            mx[i] += mvx[i] * dt;
            my[i] += mvy[i] * dt;
        }
        float g = sparkLayer != null && sc != null ? sparkLayer.num("gravity", 0.1f) * sc.picture.getHeight() * sc.k : 0f;
        float cx = width / 2f, cy = height / 2f;
        for (int i = 0; i < SPARKS; i++) {
            if (age[i] >= life[i]) continue;
            age[i] += dt;
            vy[i] += g * dt;
            vx[i] += (float) Math.sin(clock * 1.7f + i) * 12f * s * dt;
            if (warp > 0f) {
                float dx = px[i] - cx, dy = py[i] - cy, d = (float) Math.sqrt(dx * dx + dy * dy) + 1f;
                vx[i] += dx / d * warp * 1400 * s * dt;
                vy[i] += dy / d * warp * 1400 * s * dt;
            }
            px[i] += vx[i] * dt;
            py[i] += vy[i] * dt;
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void drawBack(Canvas c) {
        c.drawColor(0xFF000000);
        Scene sc = scene;
        if (sc == null) return;
        float fade = shown * (1f - 0.7f * warp) * (1f - 0.3f * clouds);
        float ox = -(float) Math.floor(par * width * FAR), oy = -(float) Math.floor(parY * height * FAR_Y);
        if (shaderFor != sc) {
            picture.setShader(new BitmapShader(sc.picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            shaderFor = sc;
        }
        matrix.setScale(sc.k, sc.k);
        matrix.postTranslate(sc.left + ox, sc.top + oy);
        picture.getShader().setLocalMatrix(matrix);
        picture.setAlpha(Math.round(255 * fade));
        c.drawRect(0, 0, width, height, picture);
        if (sc.glow != null) {
            float period = Math.max(0.2f, glowLayer.num("period", 2.5f)), depth = glowLayer.num("depth", 0.4f);
            float flicker = 0.35f + 0.65f * Noise.fbm(clock / period, 3.3f, 17, 3);
            matrix.setScale(sc.k, sc.k);
            matrix.postTranslate(sc.left + sc.glowX * sc.k + ox, sc.top + sc.glowY * sc.k + oy);
            glowPaint.setAlpha(Math.round(255 * Math.min(1f, (depth * flicker + 0.6f * flash) * fade)));
            c.drawBitmap(sc.glow, matrix, glowPaint);
        }
        drawSmoke(c, sc, ox, oy, fade);
        Pack.Painting pt = sc.painting;
        if (pt != null && pt.over != null) {
            matrix.setScale(sc.k, sc.k);
            matrix.postTranslate(sc.left + pt.overX * sc.k + ox, sc.top + pt.overY * sc.k + oy);
            float flicker = 0.8f + 0.2f * Noise.fbm(clock * 1.7f, 9.1f, 29, 2);
            overPaint.setAlpha(Math.round(255 * fade * Math.min(1f, flicker + 0.4f * flash)));
            c.drawBitmap(pt.over, matrix, overPaint);
        }
        int q = drawFlows(sc, ox, oy, fade);
        if (!still) {
            for (int i = 0; i < sc.starX.length; i++) {
                float tw = (float) Math.sin(clock * (0.6f + (sc.starPhase[i] % 1.3f)) + sc.starPhase[i]);
                if (tw <= 0.2f) continue;
                float a = (tw - 0.2f) / 0.8f;
                a = a * a * a * sc.starB[i] * fade;
                float r = (1.4f + 2.2f * sc.starB[i]) * s * 1.5f;
                quad(q, sc.starX[i] - r + ox, sc.starY[i] + oy, sc.starX[i] + r + ox, sc.starY[i] + oy, r);
                tint(q++, Apps.withAlpha(0xFFE8EEFF, Math.round(230 * a)));
            }
        }
        for (int i = 0; i < SPARKS; i++) {
            if (age[i] >= life[i]) continue;
            float u = age[i] / life[i], x = px[i] + ox, y = py[i] + oy, r = size[i];
            quad(q, x - vx[i] * 0.05f, y - vy[i] * 0.05f, x, y, r * (1f - 0.5f * u));
            tint(q++, Apps.withAlpha(ramp(u), Math.round(255 * (1f - u * u) * fade)));
        }
        q = drawTorches(sc, q, ox, oy, fade);
        for (int i = 0; i < METEORS; i++) {
            if (mage[i] >= mlife[i]) continue;
            float u = mage[i] / mlife[i], a = (float) Math.sin(Math.PI * u), tail = meteorLayer.num("length", 0.12f) * width / Math.max(1f, Math.abs(mvx[i]) + Math.abs(mvy[i]));
            float hx = mx[i] + ox, hy = my[i] + oy;
            quad(q, hx - mvx[i] * tail, hy - mvy[i] * tail, hx, hy, meteorLayer.num("size", 2f) * s * 1.5f);
            int o = q++ * 4, head = Apps.withAlpha(0xFFF4F7FF, Math.round(255 * a * fade));
            colors[o] = 0;
            colors[o + 1] = head;
            colors[o + 2] = head;
            colors[o + 3] = 0;
        }
        if (q > 0) dotQuads.draw(c, q, verts, texs, colors, indices, dot);
        drawHearts(c, ox, oy, fade);
        precipitation.draw(c, shown);
    }

    /**
     * The painter's smoke: the two takes of the cloud in turn, each rising and growing from the
     * origin for SMOKE_T seconds. The next fades in over it for the last SMOKE_OVERLAP of that time,
     * and only then does the old one thin away; the rest of the time a single take is drawn.
     */
    private void drawSmoke(Canvas c, Scene sc, float ox, float oy, float fade) {
        Pack.Painting pt = sc.painting;
        if (pt == null || pt.smoke == null || pt.smoke.length < 2) return;
        float phase = still ? 0.5f : clock / SMOKE_T, x = SMOKE_OVERLAP / SMOKE_T;
        int take = (int) Math.floor(phase);
        float f = phase - take;
        if (f < x) smoke(c, sc, pt.smoke[(take + 1) & 1], 1f + f, 1f - Noise.smooth(0.6f * x, x, f), ox, oy, fade);
        smoke(c, sc, pt.smoke[take & 1], f, Math.min(1f, f / x), ox, oy, fade);
    }

    /** One take of the smoke, `age` takes old (it lives a little over one), at `alpha`. */
    private void smoke(Canvas c, Scene sc, Bitmap take, float age, float alpha, float ox, float oy, float fade) {
        if (alpha * fade < 0.004f) return;
        Pack.Painting pt = sc.painting;
        float vx = sc.left + pt.originX * sc.k + ox, vy = sc.top + pt.originY * sc.k + oy;
        float life = age / (1f + SMOKE_OVERLAP / SMOKE_T), grow = 0.95f + 0.09f * life;
        smokeMatrix.setScale(sc.k * pt.smokeScale, sc.k * pt.smokeScale);
        smokeMatrix.postTranslate(sc.left + pt.smokeX * sc.k + ox, sc.top + pt.smokeY * sc.k + oy);
        smokeMatrix.postScale(grow, grow, vx, vy);
        smokeMatrix.postTranslate(0, -life * height * 0.02f);
        smokePaint.setAlpha(Math.round(255 * fade * alpha));
        c.drawBitmap(take, smokeMatrix, smokePaint);
    }

    /** Molten lava running down the painter's flows: glowing beads, cooling from yellow to red as they go. Returns the quads used. */
    private int drawFlows(Scene sc, float ox, float oy, float fade) {
        int q = 0;
        if (still) return q;
        for (int f = 0; f < sc.flowX.length && q < PULSES; f++) {
            float[] xs = sc.flowX[f], ys = sc.flowY[f], at = sc.flowAt[f];
            float len = at[at.length - 1];
            if (len < 1f) continue;
            float heat = sc.flowHeat[f], speed = (18f + 22f * heat) * s, gap = 34f * s;
            int beads = Math.max(2, (int) (len / gap));
            for (int b = 0; b < beads && q < PULSES; b++) {
                float d = (b * gap + clock * speed + f * 13.7f) % len, tail = Math.max(0f, d - 9f * s);
                float u = d / len, warm = heat * (1f - 0.7f * u);
                float flicker = 0.7f + 0.3f * (float) Math.sin(clock * 5f + b * 1.9f + f);
                float hx = along(xs, at, d), hy = along(ys, at, d), tx = along(xs, at, tail), ty = along(ys, at, tail);
                quad(q, tx + ox, ty + oy, hx + ox, hy + oy, (1.6f + 2.4f * warm) * s);
                tint(q++, Apps.withAlpha(Apps.mix(0xFFFFE6A0, 0xFFFF4010, Math.min(1f, u * 1.3f)), Math.round(210 * warm * flicker * fade)));
            }
        }
        return q;
    }

    /**
     * The torches: `count` lights to a path, each walking it to the end and back at `speed` (of the
     * picture's width per second), a dim halo around a bright flame that flickers.
     */
    private int drawTorches(Scene sc, int q, float ox, float oy, float fade) {
        if (still || torchLayer == null) return q;
        int count = Math.max(1, Math.round(torchLayer.num("count", 2f))), color = torchLayer.colors("colors", 0xFFFFB347)[0];
        float speed = torchLayer.num("speed", 0.006f) * sc.picture.getWidth() * sc.k, r = torchLayer.num("size", 2f) * s * 1.5f;
        for (int f = 0; f < sc.torchX.length; f++) {
            float[] at = sc.torchAt[f];
            float len = at[at.length - 1];
            if (len < 1f) continue;
            for (int t = 0; t < count && q < QUADS - METEORS - 1; t++) {
                float d = (clock * speed + (t / (float) count + f * 0.37f) * 2f * len) % (2f * len);
                if (d > len) d = 2f * len - d;
                float x = along(sc.torchX[f], at, d) + ox, y = along(sc.torchY[f], at, d) + oy;
                float flicker = 0.75f + 0.25f * (float) Math.sin(clock * 7f + t * 1.3f + f * 2.1f);
                quad(q, x - 3f * r, y, x + 3f * r, y, 3f * r);
                tint(q++, Apps.withAlpha(color, Math.round(70 * flicker * fade)));
                quad(q, x - r, y, x + r, y, r);
                tint(q++, Apps.withAlpha(color, Math.round(245 * flicker * fade)));
            }
        }
        return q;
    }

    /**
     * The hearts: each pops up past its size and settles in its first quarter second, sways as it
     * rises, and fades over the last third of its life.
     */
    private void drawHearts(Canvas c, float ox, float oy, float fade) {
        if (heartLayer == null) return;
        int q = 0;
        for (int i = 0; i < HEARTS; i++) {
            if (hage[i] >= hlife[i]) continue;
            float t = hage[i], u = t / hlife[i];
            float pop = t < 0.25f ? (float) Math.sin(t / 0.25f * Math.PI * 0.75f) / (float) Math.sin(Math.PI * 0.75f) : 1f;
            float h = hsize[i] * pop, x = hx[i] + ox + (float) Math.sin(t * 2.2f + i) * 6f * s, y = hy[i] + oy;
            int o = q * 8;
            hverts[o] = x - h;
            hverts[o + 1] = y - h;
            hverts[o + 2] = x + h;
            hverts[o + 3] = y - h;
            hverts[o + 4] = x + h;
            hverts[o + 5] = y + h;
            hverts[o + 6] = x - h;
            hverts[o + 7] = y + h;
            int col = Apps.withAlpha(hcolor[i], Math.round(235 * Math.min(1f, (1f - u) * 3f) * fade));
            for (int v = 0; v < 4; v++) hcolors[q * 4 + v] = col;
            q++;
        }
        heartQuads.draw(c, q, hverts, htexs, hcolors, indices, heartPaint);
    }

    /** The coordinate `vs` reaches at distance `d` along a path whose points are at distances `at`. */
    private static float along(float[] vs, float[] at, float d) {
        int lo = 0, hi = at.length - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (at[mid] <= d) lo = mid;
            else hi = mid;
        }
        float span = at[hi] - at[lo], t = span > 0f ? (d - at[lo]) / span : 0f;
        return vs[lo] + (vs[hi] - vs[lo]) * Math.max(0f, Math.min(1f, t));
    }

    /** The sparks' colour at `u` of their life, through the layer's colours. */
    private int ramp(float u) {
        int n = sparkColors.length;
        if (n == 1) return sparkColors[0];
        float f = Math.max(0f, Math.min(1f, u)) * (n - 1);
        int k = Math.min(n - 2, (int) f);
        return Apps.mix(sparkColors[k], sparkColors[k + 1], f - k);
    }

    private void quad(int q, float x0, float y0, float x1, float y1, float h) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
        float ux = len < 0.001f ? 1 : dx / len, uy = len < 0.001f ? 0 : dy / len;
        float ex = ux * h, ey = uy * h;
        int o = q * 8;
        verts[o] = x0 - ex - uy * h;
        verts[o + 1] = y0 - ey + ux * h;
        verts[o + 2] = x1 + ex - uy * h;
        verts[o + 3] = y1 + ey + ux * h;
        verts[o + 4] = x1 + ex + uy * h;
        verts[o + 5] = y1 + ey - ux * h;
        verts[o + 6] = x0 - ex + uy * h;
        verts[o + 7] = y0 - ey - ux * h;
    }

    private void tint(int q, int color) {
        int o = q * 4;
        colors[o] = color;
        colors[o + 1] = color;
        colors[o + 2] = color;
        colors[o + 3] = color;
    }
}

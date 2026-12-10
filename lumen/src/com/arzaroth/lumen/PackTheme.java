package com.arzaroth.lumen;

/** A theme read from a pack: its picture brought to life by `PictureBackdrop`. */
final class PackTheme implements Theme {
    /** The screensaver's clock over a picture: in the corners, off the subject in the middle. */
    static final float[][] CORNERS = {{0.18f, 0.2f}, {0.82f, 0.2f}, {0.82f, 0.8f}, {0.18f, 0.8f}};
    private final Pack pack;

    PackTheme(Pack pack) {
        this.pack = pack;
    }

    @Override
    public String id() {
        return pack.id;
    }

    @Override
    public String name(android.content.Context context) {
        return pack.name(context.getResources().getConfiguration().getLocales().get(0));
    }

    @Override
    public Backdrop backdrop(android.content.Context context, float scale) {
        return new PictureBackdrop(pack, scale);
    }

    @Override
    public Palette palette() {
        return pack.palette;
    }

    @Override
    public int choreography() {
        return "romance".equals(pack.logo) ? Stage.ROMANCE : "fireworks".equals(pack.logo) ? Stage.FIREWORKS : Stage.COSMOS;
    }

    @Override
    public float[][] clockSpots() {
        return pack.clock != null ? pack.clock : CORNERS;
    }
}

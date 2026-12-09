package com.arzaroth.lumen;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ThemesTest {
    @Test
    public void spaceIsTheFirstAndTheDefault() {
        assertFalse(Themes.all().isEmpty());
        assertEquals("space", Themes.all().get(0).id());
        assertEquals("Space", Themes.byId("space").name(Robo.context()));
        assertEquals("space", Themes.byId("no such theme").id());
        assertEquals("space", Themes.byId(null).id());
        assertTrue(Themes.byId("space").backdrop(Robo.context(), 0.5f) instanceof Cosmos);
        assertEquals(Palette.SPACE, Themes.byId("space").palette());
    }

    @Test
    public void theNapoleonPackIsFoundInTheAssetsOnce() {
        Themes.discover(Robo.context());
        Theme napoleon = Themes.byId("napoleon");
        assertEquals("Napoleon", napoleon.name(Robo.context()));
        assertTrue(napoleon instanceof PackTheme);
        assertTrue(napoleon.backdrop(Robo.context(), 0.5f) instanceof PictureBackdrop);
        assertEquals("space", Themes.byId("fireworks").id());
        assertEquals("space", Themes.byId("volcano").id());
        int count = Themes.all().size();
        Themes.discover(Robo.context());
        assertEquals(count, Themes.all().size());
        assertEquals("space", Themes.all().get(0).id());
    }

    @Test
    public void packsInTheAppsStorageAreFoundToo() throws Exception {
        android.content.Context c = Robo.context();
        java.io.File themes = new java.io.File(c.getExternalFilesDir(null), "themes");
        java.io.File lava = new java.io.File(themes, "lava"), broken = new java.io.File(themes, "broken");
        assertTrue(lava.mkdirs() && broken.mkdirs());
        java.nio.file.Files.write(new java.io.File(lava, "theme.json").toPath(),
                "{\"id\":\"stored-lava\",\"name\":\"Lava\",\"names\":{\"fr\":\"Lave\"},\"image\":\"lava.png\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        java.nio.file.Files.write(new java.io.File(broken, "theme.json").toPath(), "not json".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertTrue(new java.io.File(themes, "not a folder").createNewFile());
        java.lang.reflect.Field discovered = Themes.class.getDeclaredField("discovered");
        discovered.setAccessible(true);
        discovered.setBoolean(null, false);
        Themes.discover(c);
        Theme t = Themes.byId("stored-lava");
        assertTrue(t instanceof PackTheme);
        assertEquals("Lava", t.name(c));
        assertTrue(Themes.byId("napoleon") instanceof PackTheme);
        assertEquals(0, Themes.stored(null).length);
        assertEquals(0, Themes.stored(new java.io.File(c.getCacheDir(), "nothing here")).length);
    }
}

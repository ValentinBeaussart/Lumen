package com.arzaroth.lumen;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "fr")
public class LanguagesTest implements LumenSettings.Host {
    private Context c;
    private Menu menu;

    @Override
    public void applySettings() {
    }

    @Override
    public void resetOrder() {
    }

    @Override
    public void openSystemSettings() {
    }

    @Override
    public void playIntro() {
    }

    @Override
    public void showUpdate(Updater.State state, String latest, int progress) {
    }

    @Override
    public Menu menu() {
        return menu;
    }

    @Before
    public void setUp() {
        c = Robo.context();
        menu = new Menu(c, 1f);
        Updater.releases = "http://127.0.0.1:9/latest";
    }

    @Test
    public void lumenSettingsSpeakFrench() {
        Menu.Page root = new LumenSettings(c, this, c.getSharedPreferences("lumen", Context.MODE_PRIVATE)).root();
        assertEquals("Paramètres", root.title);
        assertEquals("Paramètres système", root.rows.get(0).label);
        Menu.Page lumen = root.rows.get(1).sub.get();
        assertEquals("Paramètres de Lumen", lumen.title);
        assertEquals("Thème", lumen.rows.get(0).label);
        assertEquals("Espace", lumen.rows.get(0).values[0]);
        Menu.Page backdrop = lumen.rows.get(1).sub.get();
        assertEquals("Arrière-plan", backdrop.title);
        assertEquals("Vives", backdrop.rows.get(0).values[0]);
        assertEquals("Étoiles filantes", backdrop.rows.get(4).label);
    }

    @Test
    public void lateAtNightTheGreetingIsBonsoir() {
        assertEquals("Bonsoir", c.getString(R.string.good_night));
        assertEquals("Bonsoir", c.getString(R.string.good_evening));
    }

    @Test
    public void themeNamesSpeakFrench() {
        assertEquals("Espace", SpaceTheme.SPACE.name(c));
        assertEquals("Feux d'artifice", SpaceTheme.FIREWORKS.name(c));
        assertEquals("Volcan (dessiné)", DrawnVolcano.THEME.name(c));
        Themes.discover(c);
        assertEquals("Napoléon", Themes.byId("napoleon").name(c));
    }

    @Test
    public void inputsAndTheMenuSpeakFrench() {
        assertEquals("Entrées", Inputs.page(c, i -> { }).title);
        assertEquals("Aucune entrée trouvée", Inputs.page(c, i -> { }).rows.get(0).label);
        assertEquals("Mettre à jour vers 9.0.0", c.getString(R.string.update_available, "9.0.0"));
        assertEquals("Téléchargement de 9.0.0… 42 %", c.getString(R.string.update_downloading, "9.0.0", 42));
    }
}

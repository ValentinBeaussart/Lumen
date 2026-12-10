# Themes

A theme is the whole look of Lumen: what is drawn behind the logo, how the logo dances, the light
every effect is made of, and the settings that belong to it. Lumen settings › Theme picks one; it is
kept by id (`theme` in the preferences).

## The interfaces

- `Theme`: an id, a name in the TV's language (`name(context)`), `backdrop(context, scale)`, and four defaults: `palette()` (Space's),
  `choreography()` (`Stage.COSMOS`, meteors and starbursts, `Stage.FIREWORKS`, rockets and
  shells, or `Stage.ROMANCE`, rings, heartbeats, petals and a big heart, which picks the logo's
  entrances, holds and exits), `options()` (none) and `clockSpots()` (where the screensaver may put
  its clock; null, anywhere around the middle).
- `Option`: one of a theme's own settings, a row of choices kept as an int under its own key; its
  label and values are string resources, so they are translated
  ([../features/languages.md](../features/languages.md)).
  Lumen settings › Backdrop lists what every theme shares (Animations, Motion, Parallax, Weather),
  then the current theme's options; `applySettings` sends each to the backdrop.
- `Backdrop`: what the stage draws behind the logo. Required: `look` (one app's look from its logo's
  colours, built off the UI thread), `setLook`, `layout`, `update`, `drawBack`, `moving`. Optional,
  with no-op defaults: `intro`, `setParallax`, `setWarp` (the hyperspace exit), `setWeather`,
  `setStill`, `storm`, and `setOption` for the theme's own settings. Nothing in it belongs to one
  theme.
- `Palette`: the light of every effect besides each app's own colours: the first two colours of the
  logo's sparks (`hot`, `warm`), the clock's flying digits (`dust`), the update's dust, glow and
  scrim (`motes`, `glow`, `scrim`), and the screensaver's accent (`calm`). The stage passes it to the
  mosaic builder with the backdrop; `applySettings` hands it to the clock and the update; the
  screensaver reads the theme from the preferences.
- `Themes`: the registry. The built-in themes come first, Space being the default; `discover`
  adds every pack found under `assets/themes/` (called once at start, and by the screensaver).
  `byId` falls back to Space, so a pack that disappears never leaves Home bare.
- `Stage.setTheme` swaps the backdrop and the choreography, drops every cached app look (they belong
  to the old backdrop) and shows the current app again; `LumenActivity.applySettings` then sends
  every setting to it.

## Themes so far

| Theme | Kind | Backdrop | Options | Palette |
|---|---|---|---|---|
| Space | built in | `Cosmos` ([cosmos.md](cosmos.md)) | Meteors, Sky rotation, Nebula, Real sky | `Palette.SPACE` |
| Fireworks | built in | `Cosmos`, with the fireworks choreography | as Space | `Palette.SPACE` |
| Volcano (drawn) | painted pack (`DrawnVolcano`) | `PictureBackdrop`, picture by `VolcanoPainter` | none | embers |
| Volcano | pack (`assets/themes/volcano`) | `PictureBackdrop` | none | embers |
| Napoleon | pack (`assets/themes/napoleon`), this fork | `PictureBackdrop` | none | golden embers |

This fork offers only Space, Napoleon and the packs stored on the TV (`Themes.BUILT_IN` holds Space
alone, and the Volcano pack is gone from the assets); Fireworks and Volcano (drawn) stay in the code,
out of the list, and a preference naming them falls back to Space.

Space and Fireworks are one class, `SpaceTheme`, in two instances. Space's options keep their old
preference keys; `Cosmos.setOption` maps them, and finds the real sky itself (where home is through
`Place`, the catalogue from `stars.bin`). `Prefs.migrate` turned the old Sky › Backdrop choice into
the Fireworks theme or the Motion setting.

## Packs

A pack is a folder: a picture and a `theme.json`. `Pack` reads it, `PackTheme` wears it, and
`PictureBackdrop` draws any pack: the picture covers the screen with a margin for the parallax, a
point of it pinned to a point of the screen (past its bottom edge its last row carries on), and the
layers bring it to life.

```json
{
  "id": "volcano",
  "name": "Volcano",
  "names": {"fr": "Volcan"},
  "image": "night.jpg",
  "logo": "cosmos",
  "dream": {"clock": [[0.8, 0.2], [0.8, 0.78]]},
  "anchor": {"image": [0.296, 0.693], "screen": [0.30, 0.52]},
  "palette": {"hot": "#FFF1C2", "warm": "#FF9A3C", "dust": ["#FFE6C0", "#FF8A3D"],
              "motes": ["#FFF1C2", "#FF8A3D"], "glow": "#FF7A2A", "scrim": "#0C0504", "calm": "#FFB27A"},
  "layers": [
    {"type": "glow", "period": 2.4, "depth": 0.45},
    {"type": "stars", "above": 0.7, "count": 140},
    {"type": "sparks", "from": [0.296, 0.688], "width": 0.025, "rate": 22, "speed": [0.08, 0.2],
     "angle": [-118, -62], "gravity": 0.1, "life": [1.0, 2.4], "size": [1.0, 2.2],
     "colors": ["#FFF0B0", "#FFA040", "#FF4A10"]}
  ]
}
```

- `name` is shown in Lumen settings; `names` gives it in other languages, by language code, and a
  language it does not list falls back to `name`.
- `logo` picks the logo's choreography over the pack: `cosmos` (the default), `fireworks` or
  `romance` ([../features/logo.md](../features/logo.md)).
- `dream.clock` lists where the screensaver may put its clock (`[x, y]`, fractions of the screen),
  one picked at random each minute; without it, a pack's clock goes to the four corners
  (`PackTheme.CORNERS`), off the picture's subject ([../features/screensaver.md](../features/screensaver.md)).
- Positions are fractions of the picture's width and height (`anchor.image`, `from`) or of the
  screen's (`anchor.screen`). Speeds and gravity are fractions of the picture's height per second.
- `glow`: whatever burns in the picture (warm, bright pixels, found automatically) flickers; `depth`
  is how much it brightens, `period` how slowly it wavers. Eruptions flash it.
- `stars`: the picture's stars (small bright grey points above `above`), the `count` brightest,
  twinkle.
- `sparks`: thrown from `from` in a fan between the `angle`s (degrees, -90 straight up), cooling
  through `colors`; `rate` per second, scaled by each app's vigour. Eruptions throw a burst. `from` can also be a list of
  points, `[[x, y], ...]`: each spark leaves from one of them, picked at random (the bivouac's fires).
- `torches`: `count` lights to each of the `paths` (`[x0, y0, x1, y1, ...]`, fractions of the
  picture), walking it to the end and back at `speed` (of the picture's width per second), a dim
  halo around a flickering flame of `size`, in the first of `colors`.
- `meteors`: a shooting star every `every` seconds (a range), starting in the top `above` of the
  screen, crossing it at `speed` (of the screen's width per second, a range) and `angle` degrees
  below the horizontal (a range), left or right, with a tail `length` (of the screen's width) and
  `size`. At most three at once.
- `hearts`: hearts popping up at `rate` per second anywhere in `area` (`[x0, y0, x1, y1]`, fractions
  of the screen, all of it by default): each grows past its `size` and settles in a quarter second,
  sways as it rises at `rise` (of the screen's height per second) and fades over the last third of
  its `life`, in one of `colors`. A white heart sprite of its own, tinted per quad; at most 32.
- `palette` and every layer are optional; a missing colour falls back to Space's.

Packs ship inside the APK (`assets/themes/<folder>`), or sit in the app's own storage,
`Android/data/com.arzaroth.lumen/files/themes/<folder>`, where `Themes.discover` finds them after the
APK's (`Themes.stored`). A stored pack never goes through the APK or the repository, which suits a
private photo. Push one with adb, one file at a time (pushing the folder fails on Android 14):

```sh
adb shell mkdir -p /sdcard/Android/data/com.arzaroth.lumen/files/themes/<folder>
adb shell chmod 2775 /sdcard/Android/data/com.arzaroth.lumen/files/themes /sdcard/Android/data/com.arzaroth.lumen/files/themes/<folder>
adb push theme.json <picture> /sdcard/Android/data/com.arzaroth.lumen/files/themes/<folder>/
adb shell am force-stop com.arzaroth.lumen   # Lumen looks again at its next start
adb shell settings put secure enabled_accessibility_services com.arzaroth.lumen/.LumenKeys
```

Folders made by adb belong to the shell with mode 2770, which Lumen cannot open on a Chromecast with
Google TV (it could on the emulator): the `chmod` lets it in. A force stop also turns `LumenKeys` off (Android drops a force-stopped app's accessibility
services), hence the last line; an update does not.

Keep a stored picture near the screen's size (about 2048 x 1152): it is decoded whole and read pixel
by pixel for the glow and the stars.

### Painted packs

A pack can paint its picture in code instead of shipping it: `Pack.painted(json, painter)`. The
painter gets the screen's size (with the parallax margins) once per screen, off the UI thread, and
returns a `Pack.Painting`: the picture, and optionally what moves on it.

- `smoke`: two takes of a cloud (here two plumes from different seeds), with where they sit, their
  scale against the picture (they can be stored at half resolution) and the `origin` they rise
  from. `PictureBackdrop` shows one take at a time, rising and growing over 14 s, and fades the
  next in over it for 3 s; the old one thins only once covered, so the swap never shows, and most
  frames draw a single take. Stars found under the smoke do not twinkle.
- `over`: drawn on top of the smoke, added and flickering (the vent's fire column).
- `flows`: paths lava runs down, a heat then points; beads of molten lava travel each, cooling from
  yellow to red.

`VolcanoPainter` paints the drawn volcano that way: the sky, stars, horizon mist and lit ash; the
cone shaded from a relief of ravines; rivers traced downhill into the ravines, forking; and the
plume as a density field of puffs budding smaller puffs, its surface lit by the vent from below.
The picture takes about two seconds to paint at 1080p on a desktop. On the TV the drawn volcano
costs what the photographic one does (11.9 ms of GPU median against 11.8).

## Where it is going

1. The interfaces, with Space on them unchanged. (Done.)
2. Every other surface themed through `Palette`. (Done.)
3. Each theme its own settings and choreography; nothing theme-specific left in `Backdrop` or in
   Lumen settings. (Done.)
4. Packs: a picture and a JSON file on `PictureBackdrop`. (Done, shipped in the assets or read from
   the app's storage.) Next: more layer types (drifting mist, moving clouds).
5. Code plugins: a theme from a separate APK, behind an explicit switch, since its code runs inside
   Home. Then a theme store.

Every theme must fit the GPU budget ([gpu-budget.md](gpu-budget.md)).

A first procedural volcano (an eruption at dusk after Anak Krakatau) was dropped: realism out of
noise and strokes never got past looking cheap; it is in git history (`Volcano.java`, removed after
`1b66561`). The Volcano pack took the photographic route; Volcano (drawn) came back to code with a
method per part (a lit density field for the smoke, a relief for the cone, traced rivers).

## Sources

- `lumen/src/com/arzaroth/lumen/Theme.java`, `Option.java`, `Backdrop.java`, `Palette.java`, `Themes.java`, `SpaceTheme.java`, `Pack.java`, `PackTheme.java`, `PictureBackdrop.java`, `Precipitation.java`, `Noise.java`, `Prefs.java` (`migrate`), `Stage.java` (`setTheme`, `setOption`), `LumenSettings.java` (`themeChoice`, `backdrop`)
- `lumen/src/com/arzaroth/lumen/VolcanoPainter.java`, `DrawnVolcano.java`
- `lumen/assets/themes/volcano/`
- `lumen/test/com/arzaroth/lumen/ThemesTest.java`, `PackTest.java`, `PictureBackdropTest.java`, `VolcanoPainterTest.java`, `StageTest.java` (`Plain`)

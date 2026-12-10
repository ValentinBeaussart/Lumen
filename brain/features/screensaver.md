# Screensaver

**Lumen Clock**, a `DreamService`: the living clock over the current theme's backdrop,
non-interactive. `install.sh` makes it the screensaver.

- `Scenery` draws the theme's backdrop as on Home, without the logo: the Space sky, or a pack's
  picture with its layers (Notre mariage's hearts, Napoléon's embers). It gets the theme's own
  settings and a look made from the theme's palette, and drifts its parallax slowly. Over a picture
  it also zooms very slowly (4 to 9%, around a point that wanders), each motion on its own long
  period, so nothing stays put on the panel.
- The clock plays each change where it stands, then fades out each minute and comes back somewhere
  else, against burn-in: around the middle over the sky, or at one of the theme's `clockSpots` over a
  picture (a pack's `dream.clock`, the four corners by default), smaller there, never the same spot
  twice in a row and kept on screen.
- The theme's calm colour lights the clock and the date.

## Sources

- `lumen/src/com/arzaroth/lumen/LumenDream.java`, `ClockView.java`, `Theme.java` (`clockSpots`), `PackTheme.java`
- `lumen/test/com/arzaroth/lumen/ServicesTest.java`

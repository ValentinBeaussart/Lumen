# Stage

The empty middle of Home: the focused app's banner becomes a logo of lit voxels that cycles through
an entrance, a hold and an exit, never the same kind twice in a row.

## Mosaics

`setScene` builds (or takes from the cache) a `Mosaic` on a background handler: the banner is cut
into cells kept by **coverage** (enough foreground pixels) and coloured by those pixels alone, so
thin wordmarks stay whole; up to `CAP` (4000) cells, shuffled so caps thin evenly. A mosaic also
carries the spark palette and the app's `Backdrop.Look`, built by the theme's backdrop. `apply` hands it to the cycle; `adopt` takes it
at the next entrance. A mosaic is stamped with the theme `era` it was built under (`setTheme` counts
them): a build still running when the theme changes lands in the cache after `setTheme` cleared it,
and its look belongs to the old backdrop, so a mosaic of another era is built again rather than
handed to the new backdrop (a picture theme over Space crashed Lumen at a TV's start).

## The floor and the art

`adopt` lifts each logo so its lowest cell sits on the bottom of the logo box: every logo stands on
the same floor (`floorY = logo.bottom + floorGap`), with a fixed-width horizon line and the
reflection below. `art` is the bounds of the cells actually lit; every effect centre (explosions,
vortex, the core light, the 3D projection, the print beam) uses `art`, never the box.

## The cycle

- Entrances `E_*`: converge, rain, print, warp, spiral, depth, sweep. Holds `H_*`: shimmer, pulse,
  ripple, show (fireworks only), storm, flag, spin. Exits `X_*`: detonate, vortex, dust, melt,
  glitch, launch (fireworks only), hyperspace, zoom, shatter. Lists per style and pace
  (`COSMOS_*`, `FIREWORK_*`, `ROMANCE_*`, `CALM_*`, `QUICK_EXITS` for app switches). The romance
  style adds `E_RINGS`, `H_HEARTBEAT`, `H_PETALS` and `X_HEART`, listed more than once so they come
  up more often; only the fireworks style launches rockets during a hold.
- Switching apps mid-cycle speeds the current exit up (`speed`) or starts a quick one. When the
  activity passes a way to find the focused tile's banner (`setScene(app, animate, banner)`), it is
  asked only when the entrance starts, since the rows may have scrolled since; the entrance is then
  `E_TILE`: each cell starts white-hot at its spot on the banner (`source`, minus the floor `lift`)
  and glides up on an arc into place.
- Entrances ease with `settle` (exponential, no overshoot). Converge restarts any hidden or faded
  cell from a ring around the logo.
- `ghost` hands the old logo's visible cells to fading ghosts, thinned to `GHOST_CAP` (1200).

## Effects

`emit`/`spark` add sparks (life, drag, gravity, colour, tail, width, flags); `ring` adds
shockwaves; `flash` and `chroma` (colour fringe) are short-lived globals. Spark colours index the
light palette, then the logo's own cells, then `CHARM_COLORS` (roses from `ROSE`, golds from
`GOLD`). `pr` tints a cell towards those (gold on the rings, rose elsewhere) and fades on its own,
like `pw`'s white flash.

Charms are the romance style's little hearts and rose petals (`charm`, at most `CHARMS`, 96): two
sprites (`PictureBackdrop.heartSprite`, `petalSprite`) drawn over the logo with plain blending,
since sparks add light and a bright picture washes them out. `charms` moves them: hearts drift up,
petals fall swaying and tumbling; a petal aiming for a cell (`LANDING`) steers onto it, `RESTING`
rides it, then `BLOWN` away. Rays (`RAY` flag) barely
brake and dim below `RAY_FADE` so they never hang in the air.

## Drawing

`onDraw` updates, then draws `Cosmos.drawBack`, the reflection (quality 2), the horizon line,
lights, glow quads and the voxel core. `buildMeshes` fills the vertex arrays: voxels as faces turned
to the camera, a glow halo on one cell in three (one in two while entering), sparks as segments.
`adapt` drops the reflection, then the glow, then draws the voxels as flat squares (a third of the
quads), each after 90 slow frames. The level it reaches is saved (`Prefs.QUALITY`) with the APK's
install time, so the next start begins there and only an update tries the full look again. Every quad mesh goes through `Quads`
(see [gpu-budget.md](gpu-budget.md) for Android 8 and 9).

## Sources

- `lumen/src/com/arzaroth/lumen/Stage.java`
- `lumen/test/com/arzaroth/lumen/StageTest.java`

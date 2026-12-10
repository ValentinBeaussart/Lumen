# Logo

The focused app's banner rebuilt as lit 3D voxels in the middle of Home, standing on a floor with a
reflection. Each cycle plays an entrance, a hold and an exit picked at random, never the same kind
twice in a row; switching apps tears the logo down with a quick exit and brings the next one in.

- After an app switch, the new logo first materialises out of its tile's banner and flies up into
  place. Its later cycles pick freely.
- Entrances: converge, rain, print, warp, spiral, depth, sweep. Entrances glide into place and never
  overshoot; converge comes in from around the logo, never back from where an exit left the cubes.
- Holds: shimmer, pulse, ripple, meteor storm, flag, spin (fireworks style: firework show).
- Exits: detonate, vortex (supernova), dust, melt, glitch, hyperspace, zoom, shatter (fireworks
  style: launch).
- The romance style (a pack's `"logo": "romance"`, Notre mariage) keeps the gentler kinds (no glitch
  or hyperspace, no rockets) and plays its own ones more often:
  - Entrance, wedding rings: the cells ride two golden interlaced rings turning opposite ways, then
    glide off to their places, taking back their own colours.
  - Hold, heartbeat: the logo beats twice a beat (lub-dub); each beat it blushes rose, a rosy light
    and a heart-shaped wave of sparks spread from it, and two little hearts float up.
  - Hold, petals: rose petals tumble down past the logo; some land on a cell, rest there riding the
    logo, and are blown away when their rest ends or the logo leaves.
  - Exit, the big heart: the cells gather into a big rose heart (a third on its outline), it beats
    once, then bursts into little hearts.
- Settings: Animations (lively, calm, off) and Logo (3D voxels or flat). Calm uses a gentler subset.
  A TV too slow for lit cubes falls back to flat squares on its own (`adapt` in `Stage`),
  and stays flat on later starts until Lumen is updated.
- Explosion rays keep flying as they fade; the leftover cubes of an interrupted exit fade on their own.
- Hyperspace jumps to light speed: the bright stars streak and fly out past the edges, then the sky
  fades back in.

The machinery is in [../architecture/stage.md](../architecture/stage.md).

## Sources

- `lumen/src/com/arzaroth/lumen/Stage.java`

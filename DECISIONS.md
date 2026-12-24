# Decisions

Everything the design left open, and every place where the mod differs from it. **Differs** marks the second kind.

## Platform
- Minecraft 26.4.1, Loader 0.20.1, Loom 1.20.2, Gradle 9.9.4, Fabric API 0.170.1: the current stable versions.
- Author is `CHANGE_ME` in `fabric.mod.json` and `LICENSE`, because `git config user.name` was empty.
- **Differs:** game rules are `living_seasons:wildfires`, `living_seasons:roof_collapse`, `living_seasons:body_temperature` and `living_seasons:avalanches`. The game only allows lower-case names with a namespace.

## Calendar and climate
- The calendar counts ticks. Setting the clock back counts as waiting for the next day, so the date never runs backwards.
- `/weather` still works. The mod only decides how often weather changes on its own.
- Cold: taigas, snowy biomes, high peaks, ice caves. Hot: desert, savanna, badlands. Tropical: jungles, mangrove. Ocean: oceans, beaches, stony shore, mushroom fields. Everything else is temperate.

## Body temperature
- 37 to 34 takes 300 seconds on a Mid Winter day, 188 at night or in a blizzard. 37 to 40 takes 480 seconds in the plains sun. Recovery takes 60.
- In mild biomes the cold stops at 34.6 before Mid Winter, so Early Winter slows but never kills.
- Rain makes it feel 5 degrees cooler, which also helps in summer.
- "Held torch" means torches only, not lanterns.

## Autumn
- Dark oak makes brown piles, cherry and red poplar red ones, birch, jungle and yellow poplar yellow ones, all others orange.
- Piles placed by a player do not drift or rot, but walking still pushes them.
- Leaves under snow come back in spring, one layer lower, and rot then. If a plant grew under the pile, the plant comes back instead.
- Mushrooms grow while it rains and for one day after.

## Winter
- Snow uses vanilla layers stacked on each other. Snowfall and settling are balanced to 8 to 12 layers on plains.
- Grass and flowers under snow are remembered and come back.
- No snow lies on lake ice, so the ice stays visible and its stages readable.
- Paths are worn by players only. Animals would trample every pasture flat.
- Snow switched off melts within a few days even in frost.
- A roof block is supported if a column of solid blocks reaches the ground within the distance, walking along the roof. Logs count as building material, not as ground.
- Collapsed roof blocks fall as falling blocks.
- Ice only gets thicker where no open water touches it, so its edge is always thin.
- Tinted glass is not a greenhouse roof, because it blocks light.
- Sugar cane, cocoa and berry bushes are seasonal too.

## Spring
- Meltwater collects only in hollows that hold it. Otherwise it soaks away.
- Rivers rise with a separate thin water layer block, which makes the rise fully reversible.
- Oak, birch, cherry and azalea can blossom.
- Wild flowers placed by the mod wither at the end of summer.

## Summer
- Only water left by melted snow evaporates. Natural ponds stay, because the mod cannot tell them from water a player placed.
- Fires are capped at 160 per 32 by 32 blocks. More fires keep burning but do not spread.
- The soil bonus applies to every plant bone meal works on.

## Items
- An item that is switched off cannot be crafted and does nothing, but stays in the world.
- Sounds are built from vanilla sounds by reference. No audio files are shipped.

## Settings
- Settings for "chunks per frame" and "most particles" belong to the player although they are listed under Performance.
- Extreme values are allowed up to limits that were tested not to crash.

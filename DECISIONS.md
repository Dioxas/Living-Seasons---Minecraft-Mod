# Decisions

Everything the design left open, and every place where the mod differs from it. **Differs** marks the second kind.

## Platform
- Minecraft 26.4.1, Loader 0.20.1, Loom 1.20.2, Gradle 9.9.4, Fabric API 0.170.1: the current stable versions.
- Author is `Dioxas` in `fabric.mod.json` and `LICENSE`. `git config user.name` was empty, so the name was given by the author.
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
- Snow lands in the lowest place among its neighbours and leaves from the highest, but only on ground of the same height. Flat land looks smooth, while slopes, drifts and avalanches keep their shape. The setting "Even snow" switches it off.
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
- **Differs:** only water left by melted snow evaporates. Natural ponds stay, because the mod cannot tell them from water a player placed.
- Fires are capped at 160 per 32 by 32 blocks. More fires keep burning but do not spread.
- The soil bonus applies to every plant bone meal works on.

## Items
- An item that is switched off cannot be crafted and does nothing, but stays in the world.
- Sounds are built from vanilla sounds by reference. No audio files are shipped.

## Look and sound
- Leaves are drawn by a wrapper around the vanilla leaf models, so resource packs keep their textures. Colour changes in 32 steps.
- Trees blossom in areas of 11 by 11 blocks, so a whole crown has one colour. White blossom has a texture of its own.
- The worn Straw Hat is a 3D item model on the head. The game draws it there without extra code.
- Footprints are flat particles that fade, not blocks. Snow layers cannot hold a print.
- Heat haze is a particle effect. Breath and haze are the only textures with soft transparency besides ice and overlays.
- Client pictures show snowfall instead of rain through a small hook, because the client asks for rain in its own method.

## Performance
- Measured on 441 chunks of steep forest: 0.1 to 1.3 ms on average through the year. One player in a normal blizzard costs about 1.5 ms.
- **Differs:** the first large avalanche of a session can take one tick of 10 to 12 ms, a little over the target of 10. Snowfall at ten times the normal speed in a blizzard averages 2.1 ms.
- Snow slides move up to 160 layers per tick. With 96, slides on large mountains came minutes late.
- A new world starts in Early Spring with the snow of the winter before it, which then melts.

## Settings
- **Differs:** some numbers are still constants in the code. These are the basic rates at "speed 1" (snowfall, settling, melting, ice, leaves, mud, flowers, mushrooms, icicles, body temperature), which a speed setting multiplies, and the exact shape of some yearly curves, such as when flowers, mushrooms, mud and high rivers begin and end.
- **Differs:** `/seasons config set` takes values without spaces, because all values are single words or numbers.
- Your own display settings are saved per installation in `config/living_seasons-client.json`.
- Presets hold world settings only, never display settings.
- The world creation screen shows the wildfire switch and the settings button on the "More" tab.
- Settings for "chunks per frame" and "most particles" belong to the player although they are listed under Performance.
- Extreme values are allowed up to limits that were tested not to crash.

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
- **Asked for by the author:** milder cold, such as in Early Winter, takes a degree in two minutes. Before it could take more than four.
- In mild biomes the cold stops at 34.6 before Mid Winter, so Early Winter slows but never kills.
- Rain makes it feel 5 degrees cooler, which also helps in summer.
- "Held torch" means torches only, not lanterns.

## Autumn
- **Differs, asked for by the author after play-testing:** leaves fall as whole blocks and the same blocks grow back in spring. The design wanted see-through leaf blocks that stay. The mod remembers every fallen block in its chunk.
- Leaves only grow back where the trunk still stands and the place is free. Leaves placed by players fall and return too, without needing a trunk; "Placed leaves fall too" switches that off.
- One block of leaves makes five layers. Each layer lands up to seven blocks away, on the thinnest of four places, so leaves cover the ground of a forest instead of lying in heaps under the trunks. Wind takes the top off a heap first. Trees start to shed at the end of Early Autumn and are bare by the middle of Late Autumn. In winter only part of the leaves is still on the ground.
- Trees that nobody visited since last winter drop their leaves again in autumn, so there are no bare chunks beside full ones.
- Vines and pale hanging moss that held on to fallen leaves come down and return with them.
- **Differs, asked for by the author:** walking opens a clear path. All leaves go to both sides, or to the far side if somebody walks along the edge of a block. For ten minutes no leaves settle on the path. The design left one layer.
- Dark oak makes brown piles, cherry and red poplar red ones, birch, jungle and yellow poplar yellow ones, all others orange.
- Piles placed by a player do not drift or rot, but walking still pushes them.
- Leaves under snow come back in spring, one layer lower, and rot then. If a plant grew under the pile, the plant comes back instead.
- Mushrooms grow while it rains and for one day after, but not on logs, where they would take the place of returning leaves.

## Winter
- Lakes freeze several times faster than at first, about ten blocks from the shore per day of frost. The thickness at one place follows from the days of frost and the distance to the shore, measured across chunk borders, so ice has no straight edges where chunks meet. The distance is stretched a little here and there, so the edge winds. Ice thaws in the opposite order, the middle first.
- Snow uses vanilla layers stacked on each other. Snowfall and settling are balanced to 8 to 12 layers on plains.
- Grass and flowers under snow are remembered and come back.
- **Differs, asked for by the author:** snow slides in lumps. A column holds 12 loose layers; with the 13th, eight fall at once and five stay. The design moved one layer at a time and let columns with only four loose layers slide.
- **Differs, asked for by the author:** if a lump sets off the next column and the ground leads downhill, the whole slope comes down. The snow comes loose up to 24 blocks around, runs down to the foot, leaves about a layer behind and settles as a slope of less than three layers per block. Steps in the slope up to two blocks wide do not stop it. Treetops never start one.
- Land that is new or was away for long gets 3 to 12 layers on steep ground, different from slope to slope, otherwise every mountain would come down at once when somebody arrives.
- Climates blend into each other over about 15 blocks, for snow, ice and everything else on the ground, and the border winds a little. Biomes are stored in cells of four blocks, whose square outline showed before. Beaches take the climate of the land around them, so water beside a beach freezes like any other.
- Snow lands in the lowest place among its neighbours and leaves from the highest, but only on ground of the same height. Flat land looks smooth, while slopes, drifts and avalanches keep their shape. The setting "Even snow" switches it off.
- No snow lies on lake ice, so the ice stays visible and its stages readable.
- Paths are worn by players only. Animals would trample every pasture flat.
- Snow switched off melts within a few days even in frost.
- A roof block is supported if a column of solid blocks reaches the ground within the distance, walking along the roof. Logs count as building material, not as ground.
- Collapsed roof blocks fall as falling blocks.
- Next to water that stays open the ice gets thinner over a few blocks. A hole somebody made closes slowly. Seagrass that reaches the surface freezes over and comes back in spring.
- Tinted glass is not a greenhouse roof, because it blocks light.
- Sugar cane, cocoa and berry bushes are seasonal too.

## Spring
- Meltwater collects in hollows. On level ground it leaves shallow puddles with a rim of mud. Where a puddle forms is fixed for each place. Puddles are a thin block of the mod, not water, so they never flow.
- **Differs, asked for by the author:** mud is the vanilla mud block, not a block of the mod. The mod remembers what it was, so only its own mud dries. Soggy Ground in worlds from before becomes mud.
- Rivers rise with a separate thin water layer block, which makes the rise fully reversible.
- Oak, birch, cherry and azalea can blossom.
- Wild flowers placed by the mod wither at the end of summer.

## Summer
- **Differs, asked for by the author:** dry grass is a block. It starts in patches in Late Spring and covers up to 70 % of open grass within the first days of summer; from there it creeps a little further. Rain and autumn turn it green again. Only dry grass burns; green grass never does. Fire on dry grass has its turn three times as often as other fire and goes out soon after the ground below is burned, so the front keeps moving instead of reaching the limit of fires per area.
- **Differs:** only water left by melted snow evaporates. Natural ponds stay, because the mod cannot tell them from water a player placed.
- Fires are capped at 160 per 32 by 32 blocks. More fires keep burning but do not spread.
- The soil bonus applies to every plant bone meal works on.

## Calendar screen
- It names the biome, sums up its climate, and crosses out the seasons that do nothing there. A season counts if it changes the land for good: deserts only have summer, jungles have no winter.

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
- Measured on 441 chunks of steep forest with the limit per second lifted and ten times the usual turns: under 0.4 ms per tick on average from late spring to early winter, 1 to 2.3 ms in deep winter and thaw, about half of it avalanches. One player on a snowy mountain in a blizzard costs about 0.5 ms. Flying over new land in winter takes about 8.5 ms per tick, because every chunk is finished before it is shown; none of 541 chunks turned white afterwards.
- What made the game stutter was not the server but the client, which redraws every chunk section that changes. So each chunk now changes in one go, nearest chunks most often, and at most 60 chunks change per real second at any tick rate. At tick rate 10,000 in snowfall the worst frame went from 116 ms to between 19 and 60 ms over several runs, and frames over 50 ms from 18 to at most 2 (`gradlew runFrames`, render distance 16).
- A chunk visited less often gets everything it missed at once, so nothing happens more slowly because of this.
- A chunk is only sent to players once it shows today's snow, trees and ice, the same way the game waits for its light. Before, new land appeared bare and turned white afterwards. While players wait, the time limit per tick is stretched to 2.5 times its value, and the nearest chunks come first.
- After the date is changed by command, chunks follow at the same rate, nearest first. The whole view takes up to a minute.
- A chunk's turn and a change of date stop when their time is up and go on in the next tick.
- **Differs:** a few single ticks take 10 to 22 ms, over the target of 10, mostly while land loads or right after a date is set. Snowfall at ten times the normal speed in a blizzard averages 3.6 ms.
- Up to 160 lumps of snow move per tick, and only as many as fit into the time limit. In an avalanche a column moves at most once per tick, so the snow can be seen running down.
- A new world starts in Early Spring with the snow of the winter before it, which then melts.

## Settings
- **Differs:** some numbers are still constants in the code. These are the basic rates at "speed 1" (snowfall, settling, melting, ice, leaves, mud, flowers, mushrooms, icicles, body temperature), which a speed setting multiplies, and the exact shape of some yearly curves, such as when flowers, mushrooms, mud and high rivers begin and end.
- **Differs:** `/seasons config set` takes values without spaces, because all values are single words or numbers.
- Your own display settings are saved per installation in `config/living_seasons-client.json`.
- Presets hold world settings only, never display settings.
- The world creation screen shows the wildfire switch and the settings button on the "More" tab.
- Settings for "chunks per frame" and "most particles" belong to the player although they are listed under Performance.
- Extreme values are allowed up to limits that were tested not to crash.

# Build "Living Seasons", a complete Minecraft mod

You are building a finished, optimized, publishable Fabric mod from an empty folder. Everything you need is in this document. Do not ask me questions. When something is not covered, choose the option closest to "realistic, but still feels like Minecraft", write it in `DECISIONS.md` with one line of reasoning, and continue.

Rules labelled **[DESIGN]** are my design: the mod must behave exactly like that out of the box. Rules labelled **[DEFAULT]** are sensible starting values I have not tested, which you may adjust while balancing if you record it in `DECISIONS.md`.

**Both kinds are configurable by the player.** Full customization is one of the main selling points of this mod: "play how you want". Every number, chance, distance, duration, buff, debuff and mechanic in this document is the default value of a setting, not a hardcoded constant. Section 12 defines how. Read it before writing any gameplay code. **The one exception is crafting recipes: they are fixed.** Build them exactly as written in section 9, including the ones labelled [DEFAULT], and offer no setting to change them.

---

## 1. How to work

1. First save this document as `SPEC.md`, then create `CLAUDE.md` (build commands, architecture, conventions), `PROGRESS.md` (checklist of every feature below) and `DECISIONS.md`. If the session is interrupted or context is compacted, re-read those four files and resume.
2. Use git. Commit at the end of every phase in section 13, with the build passing.
3. Never leave stubs, TODOs, placeholder textures or features that are registered but do nothing.
4. Your knowledge of the modding API is probably older than the current game. Before writing code against a class, check it in the decompiled sources, Fabric docs, or the Fabric blog post for the target version. Do not guess signatures.
5. If something is technically impossible as described, build the closest working version and record the difference in `DECISIONS.md`.
6. Be honest in the final report: separate what you tested from what you could not test (for example, how it looks in a real client).

### No questions, no waiting

I will not be at the computer. A question means the work stops, so this rule applies from start to finish:

- Never ask me anything, in text or with a question tool. Do not present a plan for approval, offer options, or ask whether to continue. Do not end a turn between phases.
- Everything unclear is yours to decide. Pick the best option, record it in `DECISIONS.md`, and keep going.
- **Missing tools:** if Java 25, Gradle or anything else is not installed, get it yourself. Prefer the Gradle wrapper, Gradle toolchains or a copy inside the project's `.tools/` folder (ignored by git), so no administrator password is needed.
- **Something fails:** read the error, check the sources, and try a different approach. After three failed approaches, build the simplest version that works, record it, and move on.
- **Something cannot be tested here** (for example, no display for the client): test what you can, add it to the "not verified" list in the final report, and continue. Do not ask me to test it.
- **Local dedicated server test:** set `eula=true` in the test run folder only. Never include that file in the release.
- **Safety stays on:** work only inside this project folder, apart from normal tool caches. Do not delete or change my other files, publish, upload, push to a remote, or spend money. If a step needs any of that, skip it and list it in the final report.
- The only time you stop is when section 16 is met, or when nothing further can be done without me. In that case, finish everything else first.

## 2. Target platform

- **Minecraft Java Edition**, latest stable release that has a stable Fabric API. In December 2026 this is the 26.4 line. Check when you run and use whatever is current.
- **Loader:** Fabric, with Fabric API as the only required dependency. Mod Menu support is optional and must not be required.
- **Name:** Living Seasons. **Mod ID:** `living_seasons`. **Licence:** MIT. **Author:** take it from `git config user.name`; if empty, use `CHANGE_ME` and list it in the final report.
- Works in single player and on dedicated servers. All gameplay logic is server-authoritative; clients receive state and render. Client classes must never load on a dedicated server.
- Seasons affect **the Overworld only**. In the Nether and End, body temperature drifts back to 37 °C.

Facts to verify, then rely on:

- Since 26.1 the game is unobfuscated: use the `net.fabricmc.fabric-loom` plugin with no `mappings` line, and Java 25. Yarn is no longer supported.
- For 26.4, Fabric recommends Loom 1.19 and Gradle 9.8.0, with Loader 0.20.1. Read https://fabricmc.net/2026/12/08/264.html before starting. It covers new client registries, command argument types, data-driven block sounds, fluids and GUI rendering.
- **Commands in 26.4:** Brigadier argument types still compile in some places but crash on world load. Use the Minecraft equivalents and `PermissionProviderCheck`.
- **Vulkan is the default renderer in 26.4.** No raw OpenGL calls. Prefer textured overlays and standard render pipelines over custom shaders.
- Headless client tests may need the system property `renderpearl.vulkan.allowcpudevice`, because the Vulkan backend skips CPU devices.

### Overlap with vanilla (important)

Recent versions already contain things close to this mod. Do not duplicate or break them:

| Vanilla feature | What to do |
|---|---|
| Brittle ice (26.4, ice caves) | Leave untouched. My lake ice is a separate set of blocks with different rules. Never name mine "brittle ice". |
| Icicles (26.4) | They grow in darkness and break off in light, so they do not suit sunny roof edges. Make my own `roof_icicle` block, with a model that references the vanilla icicle texture. |
| Freezing effect (26.4) | **[DESIGN]** My cold system is a custom body temperature, not a vanilla effect. While the vanilla effect is active, body temperature also falls 1.5x faster **[DEFAULT]**. |
| Leaf litter | Leave untouched. My leaf pile is a different, stackable block. |
| Dappled forest, poplar leaves (26.3) | Already autumn-coloured all year. Skip the tint, but let them drop leaves, go bare and regrow. |
| Falling leaf particles, firefly particles | Reuse where they fit. |

---

## 3. Calendar and time

- **[DESIGN]** 18 in-game days per season, 72 per year. A day stays 24,000 ticks (20 real minutes), so a full year is exactly 24 hours of play.
- **[DESIGN]** Each season has three stages of 6 days: **Early, Mid, Late**. Mid is the peak. Early and Late are the blend with the neighbouring season, so every change is gradual and nothing flips suddenly.
- Season length is configurable (minimum 3 days, multiples of 3).
- **[DEFAULT]** New worlds start on day 1 of Early Spring.
- Store the calendar in saved world data. It must handle sleeping, `/time` changes and disabled daylight cycle without jumping backwards.
- Derive one continuous value, `yearProgress` (0.0 to 1.0), and have every system read smooth curves from it instead of using `if (season == WINTER)` checks.
- **[DESIGN]** Day length changes: sunset gets earlier through autumn, shortest days in Mid Winter, longest in Mid Summer. Keep the 24,000-tick cycle and remap the sun angle with one function shared by server and client, so mob spawning, beds, crops and the sky all agree. **[DEFAULT]** Daylight share: about 58% in Mid Summer, 50% at Mid Spring and Mid Autumn, 40% in Mid Winter.

### Stage overview

| Stage | What happens |
|---|---|
| Early Spring | Snowfall fades, temperature rises, snow melts and drains, lake ice thaws, remaining leaf piles rot away, first buds |
| Mid Spring | Leaves fill in, blossom, flowers spread, showers, baby animals, mud, full rivers |
| Late Spring | Full canopy, petals fall, thunderstorms |
| Early Summer | Rain gets rare, days lengthen, flowers peak |
| Mid Summer | Peak heat, dry yellow grass, drought, wildfire risk, heat haze, fireflies |
| Late Summer | Heat eases, leaves on mountaintops start to turn |
| Early Autumn | Colour spreads downhill until every tree has turned. Early harvest boost |
| Mid Autumn | Leaves fall, piles build and drift, rain and fog |
| Late Autumn | Trees are bare, first snow, air gets colder |
| Early Winter | Snow builds up, cold becomes a survival problem, thin ice at lake edges |
| Mid Winter | Deep snow, avalanches, blizzards, lakes freeze solid |
| Late Winter | Still cold, snowfall slowly weakens |

### Climate groups **[DEFAULT]**

Use biome tags so modpacks can change them.

| Group | Biomes | Behaviour |
|---|---|---|
| Temperate | plains, forests, swamps, meadows, cherry grove | Every system in full |
| Cold | taigas, snowy biomes, high mountains | Longer and harsher winter, mild summer. Permanently snowy biomes keep their snow all year |
| Hot | desert, savanna, badlands | No snow or ice. Heat hits hardest. Winter days are safe, winter nights are cold |
| Tropical | jungles, mangrove | No snow. Rainier and drier periods instead. **[DESIGN]** Jungle trees do change colour, drop their leaves and regrow like other trees. Mangroves stay green |
| Ocean | oceans, beaches | Cooler summers, milder winters, no surface ice except in vanilla frozen oceans |

**[DESIGN]** Deserts are hotter, mountains and oceans are cooler. Altitude lowers the temperature smoothly.

---

## 4. Shared systems

Build these first. Several features depend on them.

### 4.1 Wind **[DESIGN]**

- One global wind with a direction and strength that shifts slowly and randomly, with gusts.
- Each location has an **exposure** value from 0 to 1. Plains, ocean and peaks are high. A dense forest or jungle is close to 0 because the trees block it.
- Calculate exposure from obstacles upwind, on a coarse grid (for example 4x4 columns), cache it, and recalculate only when blocks there change or the direction changes enough.
- Wind moves leaf piles, falling leaves, petals and blowing snow. Material piles up against the side of an obstacle that faces the wind.

### 4.2 Enclosed room detection **[DESIGN]**

- Capped flood fill from the player (**[DEFAULT]** 4,096 air blocks maximum; larger counts as outside).
- **Seals the room:** full blocks, glass, glass panes, **doors and trapdoors whether open or closed**.
- **Leaks:** real holes, fences, fence gates, iron bars and other blocks with visible gaps. Slabs and stairs seal only if they actually close the gap.
- Cache the result per room, share it between players in the same room, and invalidate it only when a relevant block inside or on its boundary changes. Never recompute every tick.
- Shared by body temperature, heater, cooler and greenhouses.

### 4.3 Body temperature **[DESIGN]**

Normal is 37.0 °C. The value is saved per player, synced to that player's client, and reset on respawn. Creative and spectator players are not affected. Mobs are not affected.

**Cold effects**, increasing smoothly:

| Temperature | Effect |
|---|---|
| 36.0 and above | None |
| below 36.0 | Slower mining, faster hunger |
| below 35.5 | Also slower walking |
| below 35.0 | Also slower attacks and less damage dealt |
| 34.0 and below | Also periodic damage |
| 33.5 and below | Cannot move, rapid damage until death |

**Heat effects:**

| Temperature | Effect |
|---|---|
| up to 38.0 | None |
| above 38.0 | Slower walking and mining, faster hunger (there is no thirst bar) |
| above 38.5 | Tunnel vision: screen edges darken from time to time |
| above 39.0 | Also nausea wobble and a grainy, slightly blurred view |
| 40.0 and above | Also periodic damage |
| 40.5 and above | Player collapses: cannot move, rapid damage until death |

- Heat visuals come in **waves, like dizzy spells**, not constantly. Respect the vanilla distortion accessibility slider and add a client option to disable them.
- Use attribute modifiers for the slowdowns, not vanilla potion effects, and always remove them cleanly.
- Add custom death messages for freezing and heat stroke.

**Heat sources in the cold:**

- A source counts within **10 blocks**, or anywhere inside the same enclosed room.
- Outdoors: **one source** holds the player at 36.0. **Two or more** bring them back to 37.0.
- In an enclosed room, **one source is enough** to keep the whole room at 37.0. Players must not need to spam torches.
- A **held torch** (main hand or off hand) counts as one source. A torch elsewhere in the inventory does nothing.
- **Clothing and armour give no protection from cold.** That includes leather.
- **Too many sources overheat the player.** **[DEFAULT]** Torches, lanterns and candles together count as at most 2 sources, so a well-lit house never overheats. Fire, campfires, lava, lit furnaces and running heaters each count as 1. From 6 sources upward the target temperature rises above 37 by 0.5 per extra source.
- Define sources in a block tag.
- An enclosed room with no heat source still gets cold, at half speed.

**Keeping cool in summer:** shade, water, night and being indoors pull the temperature back towards 37.0. Long exposure to direct sun raises it. The items in section 9 help. In hot biomes in Mid Summer, a room without a cooler only holds 38.3 **[DEFAULT]**.

**Model [DEFAULT]:** calculate a target temperature from stage, climate, altitude, time of day, weather, shade, water, room and sources, once per second. Move body temperature towards it. Tune so that:

- Unprotected in a temperate biome in Mid Winter by day, 37.0 to 34.0 takes about 5 minutes. At night or in a blizzard, about 3 minutes.
- Early Winter causes slowdowns but does not kill in temperate biomes.
- Full sun at midday in Mid Summer reaches 40.0 in about 8 minutes in plains and about 4 in a desert.
- Warming up or cooling down with proper protection takes about 1 minute.
- More than 16 blocks below the surface with no sky access counts as neutral, so mining is always safe.

### 4.4 Seasonal block tracking

Per chunk, store how much snow, ice, meltwater, scorched ground and leaf pile **the mod itself** placed. Only those amounts may melt, thaw, slide or disappear. Snow, ice and water placed by players or by world generation must never be removed.

---

## 5. Autumn **[DESIGN]**

**Leaf colour**

- Change colour with a **tint, never by swapping leaf blocks**.
- It starts at mountaintops in Late Summer and moves down with altitude. Falling starts **only after all trees have turned**.
- Colours by tree **[DEFAULT]**: oak orange, dark oak red-brown, birch yellow, cherry pink-red, jungle golden yellow, others orange.
- **[DESIGN]** **Spruce is evergreen:** it stays green and never goes bare. **Jungle trees are not evergreen:** they change colour, drop leaves into piles, go bare and regrow in spring. **[DEFAULT]** Mangrove also stays green. Use a tag for evergreens.
- The tint must work on leaf textures that vanilla does not tint.

**Falling leaves and bare trees**

- Leaves fall as particles that follow the wind. The canopy thins out until trees are bare.
- Leaf blocks stay in the world. Going bare is visual: full leaves, then sparse leaves, then bare twigs, chosen by season, altitude and a stable per-position random value so it happens leaf by leaf. Collision and drops do not change.

**Leaf piles** (new block, `leaf_pile`)

- **16 layers**, each 1 pixel high, in four colour types matching the source tree: orange, red, yellow, brown.
- **Smooth diagonal surface:** each block stores only its height. When rendering, every top corner averages the heights of the blocks touching that corner, so piles look like slopes and drifts, not stairs. Handle neighbouring walls, steps and full blocks without gaps or z-fighting.
- The outline shape can stay stepped. Movement through it works as described next.
- **Walking** feels like a gentle powder snow: you sink slowly and move a bit slower. **No damage and no freezing.**
- Walking **pushes leaves aside**: every few steps one layer moves from the block you walk on to the next one in your direction, leaving a light trail. Leaf particles kick up at the same time. Rate-limit it per entity.
- **Wind drift:** piles constantly lose layers downwind and build up against obstacles. **While it rains, piles do not move. The moment rain stops, they move again, with no drying time.**
- Shovels collect layers. Hoes and shears work too. Piles burn easily and can be composted.
- **[DEFAULT]** Snow falling on a pile removes one leaf layer per snowfall, then settles normally. Whatever is left rots away in Early Spring.

**The rest of autumn**

- More rain, plus morning fog in valleys and near rivers.
- Sunset gets earlier.
- Crops grow slower overall, but pumpkins and melons get a boost, and berry bushes give one last large harvest.
- Fewer baby animals. Bees stay in the hive more.
- Mushrooms appear on forest floors after rain, with a density cap.
- Fire spreads less than normal.

---

## 6. Winter **[DESIGN]**

**Snow depth**

- Snow accumulates in layers with **no maximum height**. When a block reaches 8 layers, the next layer starts a new block above. Use vanilla snow layers so compatibility is good.
- **[DEFAULT]** Tune snowfall so temperate plains average 8 to 12 layers in Mid Winter and mountains considerably more.
- **Paths:** walking wears snow down and creates a path that grows with use. Footprints are visible and **fill back in while it snows**.

**Avalanches**

- For each snow column, compare the height of its surface, in layers, with its **8 neighbours**. If a neighbour is **13 or more layers lower**, one layer slides onto it. Repeat, so slides chain down a slope.
- **[DEFAULT]** A column needs at least 4 loose layers before it can slide, so cliffs and steps in the terrain keep a thin cover.
- Process slides through a queue with a strict limit per tick. A large mountain must never freeze the server. Small slides look quiet; large chains get a rumble, a snow cloud and a slight push on entities.
- **A player buried by an avalanche** loses body temperature quickly (**[DEFAULT]** 4x) and **can dig themselves out**.
- **A thrown snowball has a 10% chance to add one snow layer where it lands**, which can trigger an avalanche.

**Roof collapse**

- **[DEFAULT]** A roof block collapses when it carries **24 or more snow layers** (three full blocks) and is **4 or more blocks from any support** (a wall or pillar with solid blocks down to the ground). **Stone-type roofs hold twice as much (48 layers).** Wood, glass and other materials use the normal limit.
- Show warnings first: creaking sounds and dust below, at least 10 seconds before.
- Applies only to building materials (use tags) above open space. Natural terrain never collapses.
- Game rule `roofCollapse`, on by default.

**Lake ice**

Lakes, ponds and rivers freeze **from the edge towards the centre**. Water more than 32 blocks from shore does not freeze **[DEFAULT]**.

| Stage | Behaviour |
|---|---|
| 1. Thin Ice | Cracks as soon as a player or mob steps on it and breaks after **2 seconds**, with sound and visible cracks |
| 2. Lake Ice | One player or mob can cross. If **two or more players or mobs are on it within 5 blocks of each other**, it cracks and breaks after 2 seconds |
| 3. Deep freeze | Vanilla ice. Always safe |

Ice advances one stage at a time and thaws in reverse in Early Spring. Broken ice turns back into the original water. Frozen water must keep its fluid state, and must never destroy waterlogged blocks or player-built farms inside enclosed rooms.

**The rest of winter**

- **Blizzards:** strong wind, low visibility, faster cooling, snowdrifts on the side of obstacles facing the wind.
- **Roof icicles:** grow under exposed roof edges, up to 3 long, and can fall and hurt whoever is below. They drop in the thaw.
- **Breath clouds** in cold air.
- **Crops do not grow outdoors.** They need a **greenhouse: an enclosed room, a heat source, and a roof made of glass** above the crops. A wooden roof does not count.
- Rabbits and foxes get white coats (visual only, returns in spring). Fewer animals breed.
- **Hibernation:** use an entity tag. Vanilla has no suitable bear, and polar bears stay active, so do not add a new mob. Turtles and frogs go dormant and bees stay in the hive.
- Fire barely spreads.

---

## 7. Spring **[DESIGN]**

**Snowmelt**

- Snow melts slowly, layer by layer. One layer equals **1/8 of a water source**, so 8 layers draining to the same place create **exactly one water source block**.
- Each patch looks for a **drain spot within 16 blocks**: a lower, open, contained hollow, or existing water with room. Nearby melting layers **reuse the same cached spot**. When it fills up, clear the cache and search again.
- Water appears **only at the drain spot**, never along the way. Roads and buildings must not flood. Never drain into enclosed rooms, farmland, paths or rails, or where the source would flow out over the surroundings.
- **[DEFAULT]** If there is no valid spot, the ground absorbs the water.

**Life returns**

- Leaves regrow gradually, **from the valleys up to the mountains**: light green buds, then sparse leaves, then full colour.
- Some trees blossom in pink or white. Petals drift on the wind when it ends.
- Flowers spread naturally on grass, with a density cap per area.
- Rain showers come and go. Thunderstorms arrive in Late Spring.
- **Baby boom:** animals breed more easily and more babies spawn.
- Crops grow faster, and seeds planted in spring get an extra bonus.
- **Mud:** in low spots, rain and meltwater turn grass and dirt into Soggy Ground, which slows you slightly and dries back to the original block.
- More bees, more honey, more pollination.
- **Rivers rise** by at most one block inside their own banks, then return to normal. Track it so it is fully reversible.

---

## 8. Summer **[DESIGN]**

- Rain becomes rare and days are long, so there is less time for hostile mobs.
- Blossom falls and flowers peak, then dry out. Grass shifts to yellow, strongest in plains and savannas.
- Heat stroke is active (section 4.3).
- **Drought:** after a long time without rain, small ponds slowly shrink, starting with water created by snowmelt. Farmland dries out unless water is close. Never remove water placed by players.
- **Heat haze:** a subtle shimmer over sand and stone. If a shader is not robust on the current renderer, use a particle effect.
- **Fireflies** at night near water.

**Wildfires**

- Fire spread by season **[DEFAULT]**: winter 0.1x, autumn 0.4x, spring 1x, summer 4x.
- In summer, **dry grass blocks burn**, and tall grass, bushes and leaf piles catch very quickly. Lightning or a careless flint and steel can start a fire that becomes almost impossible to control.
- Manage the fire front as a queue with a cap on active fires per area. It must feel out of control to the player without hurting the server.
- A burned grass block **does not disappear**. It becomes **Scorched Grass**, which slowly returns to grass. **Plants on it grow faster for a while** (**[DEFAULT]** 1.5x for one season), including after tilling.
- Game rule `wildfires`, on by default. It must be selectable **on the world creation screen** (a direct toggle, as well as in the game rules list) and changeable later with `/gamerule`. When off, fire behaves as in vanilla.

---

## 9. New blocks and items

### Recipes

| Item | Recipe | Function |
|---|---|---|
| **Cooler** (block) | **[DESIGN]** Top and bottom rows: iron blocks. Middle row: 3 ice | Cools the whole enclosed room to 37.0. Refreezes Freezing Bags |
| **Heater** (block) | **[DESIGN]** Top and bottom rows: iron blocks. Middle row: netherrack, flint and steel, netherrack | Counts as a heat source. One heats a whole room |
| **Freezing Bag** | **[DEFAULT]** Top: string in the middle. Middle: leather, ice, leather. Bottom: leather in the middle | **[DESIGN]** Keeps you cool for **one full day**, then must be refrozen in a Cooler. **Works only while held, in the main hand or off hand, exactly like the torch in winter.** Elsewhere in the inventory it does nothing |
| **Straw Hat** | **[DEFAULT]** 5 wheat in the helmet shape | Head slot. You heat up half as fast in the sun. No armour points |
| **Water Flask** | **[DEFAULT]** Glass bottle + leather, shapeless | 4 sips, each lowers temperature by 0.5 °C, never below 37.0. Refill at any water |
| **Season Calendar** | **[DEFAULT]** 6 paper + 2 string + 1 red dye | Opens the calendar screen |

- The six iron blocks are intentional. These are late-game machines.
- **Cooler and Heater need a constant redstone signal**, such as a lever. They start after 2 seconds of continuous power, so a **button pulse does nothing**. They stop when power is lost.
- A plain water bottle also cools, by 0.25 °C.
- Store the time a Freezing Bag expires instead of updating the item every tick, and show remaining time as a bar. To refreeze: right-click a running Cooler with the bag, wait 60 seconds, take it out.
- All recipes appear in the recipe book. Add a creative tab, loot tables, tags, block sounds and English and European Portuguese translations.

### HUD and calendar

- **Thermometer:** small HUD element with body temperature, coloured by danger, that pulses near dangerous values. Position, scale and °C/°F configurable.
- **Calendar screen:** current stage ("Mid Winter"), day of the season, what is happening in the world, buffs, debuffs, time to the next stage, and time to the next season. Read values from the live config, not hardcoded text. The player can otherwise tell the season just by looking outside.
- Command `/seasons` to get and set stage and day, and to change wind and body temperature for testing. Operators only, except reading.

---

## 10. Textures and models

These must look **like official Minecraft textures, and good ones**. Rules:

- **16x16 PNG**, except where noted. Hard pixels, no blur, no anti-aliasing, no gradients, no semi-transparency except on ice and overlays.
- 4 to 7 colours per texture. Shift hue in shadows and highlights instead of only changing brightness. Light comes from the top left.
- **Place pixels deliberately** in clusters that describe the material. No random noise. Block faces must tile without visible seams.
- Create them with a Python script using explicit pixel maps and named palettes, saved in `tools/textures/` so I can edit and regenerate them.
- **Review every texture:** render a contact sheet at 16x, plus a 3x3 tiled preview of blocks, open the image and look at it. Fix anything muddy, noisy or hard to read at real size. Do at least two full passes.
- **Never copy Mojang texture files into the mod.** Reference vanilla textures by ID when you want to reuse them.

### Blocks

| Texture | Look | Palette |
|---|---|---|
| `leaf_pile_orange` (+ `_red`, `_yellow`, `_brown`), 2 variants each | Overlapping small leaves in different directions, each 3 to 4 pixels with a clear light edge, dark gaps between them. Reads as loose leaves, not dirt | Orange `#5C2A0E #8F4314 #C2621B #E08A2C #F2B24A`. Red `#4A1512 #7A231A #A93A22 #CC5B33`. Yellow `#6B4A12 #A37A1C #D1A72C #EBCB55`. Brown `#33200F #54371B #77512B #9A7142` |
| `thin_ice` | Very transparent, pale, a few long white scratches, watery | `#BFE3F2 #DDF3FA #FFFFFF`, alpha about 45% |
| `lake_ice` | Cloudier and bluer than thin ice, trapped bubbles, one or two inner fractures | `#7FB4DB #9CC9E8 #C4E3F4 #F0FAFF`, alpha about 75% |
| `ice_crack_1` to `ice_crack_3` | Overlays: cracks spreading from the centre to the edges | `#FFFFFF #A9D3EA` |
| `scorched_grass_top` | Charcoal ground, burned grass stubble, a few grey ash flecks, 3 or 4 dull ember pixels | `#1B1715 #2B2421 #40352F #6E655E #8C3B1A` |
| `scorched_grass_side` | Vanilla dirt with an irregular burned fringe on top | Same, over the vanilla dirt texture as a separate layer |
| `soggy_ground_top`, `_side` | Dark wet earth, flattened grass blades, small highlights suggesting water | `#2E241B #45362A #5C4A38 #56683A #8FA3A8` |
| `cooler_front`, `_front_on` (animated), `_side`, `_top` | Iron casing with rivets, matching the vanilla iron block. Horizontal vent with frost at the corners. On: blue light behind the vent, frost shimmer, 4 frames | Iron `#7F7F7F #A8A8A8 #D8D8D8 #F0F0F0`, cold `#4A9BD1 #8FD3F2 #E6F8FF` |
| `heater_front`, `_front_on` (animated), `_side`, `_top` | Same casing, so the two are clearly a pair. Netherrack glowing behind a grille. On: orange coils flickering, 4 frames, light level 9 | Iron as above, hot `#5A1A14 #A8321C #E8651E #FFB53D` |
| Leaf overlays: `leaves_sparse`, `leaves_twigs`, `leaves_buds`, `leaves_blossom` | Cutout textures. Twigs: thin crossing branches, mostly empty. Buds: twigs with 2-pixel light green dots. Blossom: clusters of 5-pixel flowers. Greyscale where tinted | Twigs `#3E2D1E #5D4630 #7C6143`. Buds `#8CC152 #B9E07A`. Pink `#E79ABF #F7C6DC #FFF0F6`. White `#D9DCE6 #F5F6FA` |

### Items, HUD and particles

| Texture | Look | Palette |
|---|---|---|
| `straw_hat` (item and worn layer) | Wide brim, woven zigzag, red band. The worn model has a real brim that extends beyond the head | `#8A6A1F #B8922F #DDBB50 #F3DC86`, band `#A3302A` |
| `water_flask`, `water_flask_empty` | Rounded leather flask with stitching, cork and a small strap. Full one shows a blue glint at the neck | `#4A2C17 #6F4526 #9A653A #C48A56`, water `#3F76E4 #7FA8F5` |
| `freezing_bag`, `freezing_bag_thawed` | Small tied pouch. Frozen: blue tint, frost crystals, a wisp of cold. Thawed: plain, limp, wet | Leather as above, frost `#6FB7E0 #B5E2F5 #FFFFFF` |
| `season_calendar`, 4 variants | Hanging paper calendar with string and red header. The picture changes with the season: flower, sun, leaf, snowflake | Paper `#D9CDB0 #F2E9D0`, header `#B3342B` |
| Thermometer HUD | Vertical glass tube with a bulb, readable at GUI scale 2, fill rises with temperature | Blue `#3FA0E8`, green `#5BBF4A`, orange `#F0932B`, red `#D93A2B` |
| Calendar screen | Parchment panel in the vanilla GUI style, one small illustrated header per season | Vanilla GUI greys and paper colours |
| Frost, tunnel vision and grain overlays | Full-screen, subtle, centre always clear | White-blue; black; grey |
| Particles: leaves (4 colours), petal, breath, blowing snow, ash | 8x8 or smaller, 2 to 4 frames, slight rotation | Match the blocks |
| `icon.png`, 512x512 | One pixel-art tree split into four quarters, one per season. No Minecraft logo, no text | Mod palettes |

The roof icicle uses the vanilla icicle texture by reference. Leaf piles, ice, Cooler and Heater use proper block models as their inventory icons.

---

## 11. Performance rules

Performance is a feature. Snow, leaves, water and fire all touch many blocks.

1. **Never scan whole chunks every tick.** Use random column sampling, queues and events.
2. One central scheduler with a **time budget per tick** (**[DEFAULT]** 3 ms total, shared between systems). Work that does not fit waits.
3. Only process loaded, ticking chunks. When a chunk loads after a long time, **catch up in one step** with a calculated result, not by simulating missed days.
4. Batch block changes per chunk section, and avoid neighbour updates and lighting updates where they are not needed.
5. Change leaf tint in small steps (about 32 per transition). Rebuild chunk meshes gradually, nearest first, with a limit per frame. No visible stutter.
6. Rooms, wind exposure and drain spots are cached and invalidated by events.
7. No allocation in hot loops: reuse mutable positions and primitive collections.
8. Sync small data only: season state every few seconds or on change, body temperature only when it changes visibly.
9. Particles respect the vanilla particle setting and have a hard cap.
10. **Targets:** below 2 ms average added server tick time with one player at default render distance, and no single tick above 10 ms caused by this mod, including during a large avalanche, a melt or a wildfire. Add a debug command that prints time per system, and use it to measure.

## 12. Settings and compatibility

### 12.1 Everything is a setting **[DESIGN]**

- **One settings registry is the single source of truth.** Each setting has an ID, category, type, default, allowed range, unit, translated name, translated plain-language description, and whether it belongs to the world or to the client. The config file, settings screen, commands, network sync, reset buttons and documentation are all generated from it. Never define a default in two places.
- Gameplay code reads values only through the registry. No gameplay number may be hardcoded. Cache values where they are read often, and refresh the cache when a setting changes.
- **Every mechanic has its own on/off switch**, and every value inside it has its own setting. Turning a mechanic off returns that part of the game to vanilla behaviour and leaves the others working.
- **Changes apply immediately**, without restarting the world. If a setting truly cannot, say so on the screen.
- Turning things off in an existing world must be safe. For example, with snow accumulation off, snow already placed by the mod melts normally, and frozen lakes return to water.
- Ranges should be generous so people can play in extreme ways, but must block values that crash or corrupt a world. Show a warning on values that can hurt performance.

### 12.2 What must be configurable

This list is the minimum. If a mechanic exists in this document, it needs settings even if I forgot to list it here.

| Category | Settings |
|---|---|
| Calendar | Season length, starting season, freeze the current season forever, enable or skip each season, day length changes on/off and strength for each season |
| Climate | Behaviour and temperature offset of each climate group, altitude effect, rain, storm and snow frequency for each season |
| Body temperature | On/off for the whole system, and separately for cold and heat. Heating and cooling speed, normal temperature, every threshold, underground protection |
| Cold and heat effects | **Every debuff separately**: on/off, the temperature where it starts, and its strength. Covers mining, walking, attack speed, attack damage, hunger, periodic damage, being unable to move, death, tunnel vision, nausea and grain |
| Heat sources | Radius, sources needed, held torch on/off, room heating on/off, limit for torches, overheating on/off and its threshold, armour protection from cold (off by default) |
| Rooms | Maximum size, whether open doors and open trapdoors seal, whether fences leak |
| Wind | On/off, strength, how often it changes, effect of forests |
| Leaves | Colour change, bare trees, falling leaves, piles, maximum pile height (1 to 16), drift, stop in rain, player trail, sinking, slowdown, evergreen behaviour |
| Snow | Accumulation, speed, maximum height (unlimited by default), paths, footprints, melting speed |
| Avalanches | On/off, layer difference (13), minimum loose layers, slide speed, burying, cooling when buried, snowball chance (10%) |
| Roof collapse | On/off, layer limit, distance from support, multiplier for each material, warning time |
| Ice | Freezing on/off and speed, each stage on/off, breaking time, number of entities, radius, maximum distance from shore |
| Blizzards and icicles | On/off, frequency, strength, visibility, icicle length and damage |
| Crops | Growth multiplier for **each season**, whether crops grow outdoors in winter, whether a greenhouse is needed, whether it needs a glass roof, whether it needs heat, pumpkin, melon and berry bonuses, spring planting bonus |
| Animals | Breeding and spawn multiplier for each season, white coats, hibernation, bee behaviour |
| Snowmelt and rivers | Meltwater on/off, layers per water source (8), search distance (16), river rise, mud on/off and slowdown |
| Spring life | Regrowth, blossom, flower spread and density, mushrooms |
| Fire and drought | Fire spread multiplier for each season, wildfires on/off, dry grass burning, maximum active fires, scorched grass, soil bonus and duration, drought, farmland drying |
| Items and machines | Each item on/off, cooling amounts, flask sips, freezing bag duration and whether it must be held (on by default), refreeze time, redstone required on/off, start delay, machine range |
| Client | Thermometer on/off, position, scale and unit, every visual effect and its intensity, particle amount, sound volume, fog |
| Performance | Time budget per tick, queue limits, chunks updated per frame |

**[DESIGN]** Crafting recipes are not configurable. The settings screen, files and commands must not offer any way to change ingredients, shapes or results. Switching an item off only stops it from being crafted and from having an effect. It stays registered, so existing worlds do not break.

### 12.3 Settings screen **[DESIGN]**

- An in-game screen in the vanilla style, built without a required library. Open it from the pause menu, a key binding, Mod Menu if installed, and **the world creation screen**, so everything can be chosen before the world exists.
- Categories on one side, settings on the other, and a **search box**. Each setting shows its name, a clear description, its current value and its default. Use switches, sliders with typed input, and lists as appropriate.
- **Reset to default** at three levels: **each setting** has its own reset button, active only when the value was changed; **each category** has one; and one **resets everything**, after a confirmation.
- Changed settings are clearly marked, with a filter to show only those.
- A mechanic that is off greys out its sub-settings.
- **Presets:** *Living Seasons* (the default design), *Cozy* (all the visuals, no temperature damage, avalanches, roof collapse or wildfires), *Hardcore* (faster and harsher), and *Visual only*. Players can save, rename, export and import their own presets as files to share.
- The screen must work well at every GUI scale, with keyboard navigation and narration.

### 12.4 Worlds, servers and commands

- Gameplay settings are saved **per world**. A separate "defaults for new worlds" set can be edited from the main menu. Client settings are saved per installation.
- On servers, the server's gameplay settings always apply and are synced to clients. Operators can edit them live from the same screen, with the server checking permission and range on every change. Other players see them as read-only. Each player keeps control of their own client settings.
- Commands: `/seasons config get <setting>`, `set <setting> <value>`, `reset <setting>`, `reset <category>`, `reset all`, `preset <name>`, with suggestions.
- Game rules `wildfires`, `roofCollapse`, `bodyTemperature` and `avalanches` are **the same values** as the matching settings, never a second copy. Changing one changes the other.
- Files are readable JSON. Missing entries use the default, invalid entries are corrected with a log message, and unknown entries are kept. Include a version number and migrate old files. Never crash on a broken file.
- The calendar screen describes the world using current settings. If winter crops are enabled, it must not claim that crops stop growing.

### 12.5 Compatibility

- Prefer Fabric API events. Use small, targeted mixins only when there is no event, and give each a comment explaining why.
- Use tags for leaves, heat sources, roof materials, evergreens and climates so other mods can join in.
- Must work alongside Sodium and Iris if versions exist for the target release. Declare a conflict with other full season mods such as Serene Seasons and Fabric Seasons, using `breaks` or `conflicts` as appropriate.
- Adding the mod to an existing world must be safe. Removing it must not corrupt the world.

## 13. Phases

1. Project setup, documents, empty mod that builds and boots on client and server
2. Settings registry, files, sync and commands first, then calendar and day length. Every later phase registers its settings as it goes
3. Wind, room detection, scheduler, block tracking
4. Body temperature, HUD, effects
5. Autumn: tint, bare trees, leaf piles with smooth rendering, drift
6. Winter: snow, avalanches, roofs, ice, greenhouse, blizzards
7. Spring: melt, regrowth, animals, mud, rivers
8. Summer: heat, drought, wildfires
9. Items, machines, recipes, calendar screen, full settings screen with presets and reset
10. All textures, models, particles, sounds, reviewed visually
11. Profiling and optimization
12. Full test pass, code cleanup, publishing files

## 14. Testing

Write unit tests for the pure logic and Fabric game tests for behaviour. At minimum:

- Calendar: stage boundaries, year rollover, sleeping, save and reload
- Snow: a neighbour 12 layers lower is stable, 13 lower slides. A large pile settles and the queue empties
- Melt: 8 layers create exactly 1 source at the drain spot and no water anywhere else
- Leaf piles: movement stops in rain and resumes on the first dry tick. Total layers are conserved
- Ice: all three stages, with one and with two entities
- Rooms: open door and open trapdoor seal; fence and missing block leak
- Temperature: 0, 1 and 2 sources outdoors, 1 source indoors, held torch, torch only in inventory
- Freezing Bag: cools in the main hand and in the off hand, does nothing elsewhere in the inventory, and stops after one full day
- Trees: spruce stays green all year; jungle trees turn, go bare and regrow
- Machines: a lever starts them, a button does not
- Greenhouse: glass roof works, wooden roof does not
- Roof: 23 layers hold and 24 collapse at distance 4. Stone holds until 48
- Wildfires off means vanilla fire behaviour
- Settings: every registered setting is actually read by gameplay or client code, has a name and description in both languages, saves, reloads and syncs. Changing it changes behaviour
- Reset: single, category and full reset restore the exact defaults
- Every on/off switch: the mechanic stops, the rest still works, and it can be switched back on in the same world
- All presets load, and extreme allowed values do not crash
- Game rules and matching settings never disagree
- A player without permission cannot change server settings, even with a modified client
- Dedicated server starts with no client class errors
- Player-placed snow, ice and water survive a full year

Then run one simulated year at high speed on a test world and check for errors, runaway blocks, memory growth and tick time.

## 15. Publishing on CurseForge

- Clean release jar from `./gradlew build`, named `living-seasons-<mod version>+<minecraft version>.jar`, starting at 1.0.0.
- Complete `fabric.mod.json`: name, description, authors, licence, icon, environment, entrypoints and exact dependencies.
- A `publishing/` folder containing: the 512x512 logo, a one-sentence summary, a full project description (what each season does, items and recipes, game rules, config, FAQ), a changelog, suggested categories, and a list of screenshots I should take.
- **Lead the description with customization as a headline feature**: play how you want, every mechanic can be tuned or switched off, everything resets to default with one click. Include the presets, a screenshot slot for the settings screen, and a full settings reference generated from the registry (`SETTINGS.md`).
- Follow CurseForge moderation rules: project name is only "Living Seasons", with no loader, version or "Minecraft" in it. The description must explain clearly what the mod does. All art must be original.
- Do not upload anything. I will publish it myself.
- Add `README.md`, `LICENSE` and `CHANGELOG.md`.

## 16. Definition of done

- `./gradlew build` and all tests pass from a clean checkout.
- Client and dedicated server start with no errors or warnings caused by this mod.
- Every gameplay value in this document can be changed in game and reset to default. Search the code for hardcoded gameplay numbers and move any you find into the registry.
- Every item in `PROGRESS.md` is complete, every texture was reviewed, and measured performance is reported against the targets.
- The final report contains: what was built, where the jar is, test and performance results, what could not be verified, everything in `DECISIONS.md` that differs from this document, and a 10-minute checklist for me to try the mod in game.

Start now with phase 1 and continue through phase 12 without stopping, asking or waiting for confirmation.

# Settings

Every value of Living Seasons, generated from the mod's own registry. Change them on the settings screen, with
`/seasons config set <id> <value>`, or in the files. Settings marked *player* belong to you and not to the world.

## Calendar

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Season length | Days in each season. Always a multiple of three, because every season has three stages. | 18 days | 3 days to 360 days | `calendar.season_length` |
| Starting season *(new worlds)* | The season a new world begins in. | Spring | Spring, Summer, Autumn, Winter | `calendar.start_season` |
| Stop the calendar | The date stands still, so the current season lasts forever. | Off | On, Off | `calendar.freeze_season` |
| Season happens: Spring | Switched off, the calendar skips this season. | On | On, Off | `calendar.season_enabled.spring` |
| Season happens: Summer | Switched off, the calendar skips this season. | On | On, Off | `calendar.season_enabled.summer` |
| Season happens: Autumn | Switched off, the calendar skips this season. | On | On, Off | `calendar.season_enabled.autumn` |
| Season happens: Winter | Switched off, the calendar skips this season. | On | On, Off | `calendar.season_enabled.winter` |
| Changing day length | Days get longer in summer and shorter in winter. A full day always lasts 20 minutes. | On | On, Off | `calendar.day_length` |
| Daylight: Spring | Share of the day with the sun up, in the middle of the season. | 50% | 10% to 90% | `calendar.daylight.spring` |
| Daylight: Summer | Share of the day with the sun up, in the middle of the season. | 58% | 10% to 90% | `calendar.daylight.summer` |
| Daylight: Autumn | Share of the day with the sun up, in the middle of the season. | 50% | 10% to 90% | `calendar.daylight.autumn` |
| Daylight: Winter | Share of the day with the sun up, in the middle of the season. | 40% | 10% to 90% | `calendar.daylight.winter` |

## Climate

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Behaves like: Temperate | Which climate these biomes follow. It decides whether snow falls and lakes freeze. | Temperate biomes | Temperate biomes, Cold biomes, Hot biomes, Tropical biomes, Oceans and beaches | `climate.behaviour.temperate` |
| Behaves like: Cold | Which climate these biomes follow. It decides whether snow falls and lakes freeze. | Cold biomes | Temperate biomes, Cold biomes, Hot biomes, Tropical biomes, Oceans and beaches | `climate.behaviour.cold` |
| Behaves like: Hot | Which climate these biomes follow. It decides whether snow falls and lakes freeze. | Hot biomes | Temperate biomes, Cold biomes, Hot biomes, Tropical biomes, Oceans and beaches | `climate.behaviour.hot` |
| Behaves like: Tropical | Which climate these biomes follow. It decides whether snow falls and lakes freeze. | Tropical biomes | Temperate biomes, Cold biomes, Hot biomes, Tropical biomes, Oceans and beaches | `climate.behaviour.tropical` |
| Behaves like: Oceans | Which climate these biomes follow. It decides whether snow falls and lakes freeze. | Oceans and beaches | Temperate biomes, Cold biomes, Hot biomes, Tropical biomes, Oceans and beaches | `climate.behaviour.ocean` |
| Temperature difference: Temperate | How much warmer or colder these biomes are than plains. | 0 °C | -60 °C to 60 °C | `climate.offset.temperate` |
| Temperature difference: Cold | How much warmer or colder these biomes are than plains. | -8 °C | -60 °C to 60 °C | `climate.offset.cold` |
| Temperature difference: Hot | How much warmer or colder these biomes are than plains. | 15 °C | -60 °C to 60 °C | `climate.offset.hot` |
| Temperature difference: Tropical | How much warmer or colder these biomes are than plains. | 6 °C | -60 °C to 60 °C | `climate.offset.tropical` |
| Temperature difference: Oceans | How much warmer or colder these biomes are than plains. | 0 °C | -60 °C to 60 °C | `climate.offset.ocean` |
| Strength of the seasons: Temperate | How much the temperature changes over the year. At 0% it stays the same. | 100% | 0% to 200% | `climate.season_strength.temperate` |
| Strength of the seasons: Cold | How much the temperature changes over the year. At 0% it stays the same. | 100% | 0% to 200% | `climate.season_strength.cold` |
| Strength of the seasons: Hot | How much the temperature changes over the year. At 0% it stays the same. | 100% | 0% to 200% | `climate.season_strength.hot` |
| Strength of the seasons: Tropical | How much the temperature changes over the year. At 0% it stays the same. | 30% | 0% to 200% | `climate.season_strength.tropical` |
| Strength of the seasons: Oceans | How much the temperature changes over the year. At 0% it stays the same. | 70% | 0% to 200% | `climate.season_strength.ocean` |
| Air temperature: Spring | Daytime temperature in plains, in the middle of the season. | 13 °C | -60 °C to 80 °C | `climate.air_temperature.spring` |
| Air temperature: Summer | Daytime temperature in plains, in the middle of the season. | 29 °C | -60 °C to 80 °C | `climate.air_temperature.summer` |
| Air temperature: Autumn | Daytime temperature in plains, in the middle of the season. | 11 °C | -60 °C to 80 °C | `climate.air_temperature.autumn` |
| Air temperature: Winter | Daytime temperature in plains, in the middle of the season. | -9 °C | -60 °C to 80 °C | `climate.air_temperature.winter` |
| Colder at height | Mountains are colder than valleys. | On | On, Off | `climate.altitude` |
| Cooling with height | How much colder it gets for every 100 blocks above the sea. | 9 °C per 100 blocks | 0 °C per 100 blocks to 60 °C per 100 blocks | `climate.altitude_drop` |
| Cooling at night | How much colder nights are than days. | 9 °C | 0 °C to 60 °C | `climate.night_drop` |
| Snow line | Below this air temperature it snows instead of raining, and outdoor crops stop growing. | 3 °C | -60 °C to 60 °C | `climate.snow_below` |
| Seasonal weather | How often it rains, storms or snows depends on the season. Off means vanilla weather. | On | On, Off | `climate.weather` |
| Rain and snow: Spring | Share of the time with rain or snow. | 32% | 0% to 100% | `climate.rain.spring` |
| Rain and snow: Summer | Share of the time with rain or snow. | 7% | 0% to 100% | `climate.rain.summer` |
| Rain and snow: Autumn | Share of the time with rain or snow. | 42% | 0% to 100% | `climate.rain.autumn` |
| Rain and snow: Winter | Share of the time with rain or snow. | 45% | 0% to 100% | `climate.rain.winter` |
| Length of rain | How long rain or snowfall lasts on average. | 7.5 minutes | 0.5 minutes to 120 minutes | `climate.rain_length` |
| Thunderstorms: Spring | Chance that a rain shower becomes a thunderstorm. | 22% | 0% to 100% | `climate.thunder.spring` |
| Thunderstorms: Summer | Chance that a rain shower becomes a thunderstorm. | 30% | 0% to 100% | `climate.thunder.summer` |
| Thunderstorms: Autumn | Chance that a rain shower becomes a thunderstorm. | 8% | 0% to 100% | `climate.thunder.autumn` |
| Thunderstorms: Winter | Chance that a rain shower becomes a thunderstorm. | 1% | 0% to 100% | `climate.thunder.winter` |
| Snowfall: Spring | How heavily it snows when it is cold enough. | 0.5× | 0× to 10× | `climate.snowfall.spring` |
| Snowfall: Summer | How heavily it snows when it is cold enough. | 0× | 0× to 10× | `climate.snowfall.summer` |
| Snowfall: Autumn | How heavily it snows when it is cold enough. | 0.6× | 0× to 10× | `climate.snowfall.autumn` |
| Snowfall: Winter | How heavily it snows when it is cold enough. | 1× | 0× to 10× | `climate.snowfall.winter` |

## Body temperature

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Body temperature | You can get too cold or too hot. Also the game rule living_seasons:body_temperature. | On | On, Off | `body.enabled` |
| Cold | Cold air lowers your body temperature. | On | On, Off | `body.cold` |
| Heat | Hot sun raises your body temperature. | On | On, Off | `body.heat` |
| Normal temperature | The body temperature you return to when you are comfortable. | 37 °C | 36 °C to 38 °C | `body.normal` |
| Cooling speed | How quickly you get cold. | 1× | 0× to 20× | `body.cooling_speed` |
| Heating speed | How quickly you get hot. | 1× | 0× to 20× | `body.heating_speed` |
| Recovery speed | How quickly you return to normal once you are safe. | 1× | 0.05× to 20× | `body.recovery_speed` |
| Coldest comfortable air | Colder air than this starts to cool you down. | 5 °C | -60 °C to 60 °C | `body.comfort_low` |
| Hottest comfortable air | Hotter air than this starts to heat you up. | 27 °C | -60 °C to 100 °C | `body.comfort_high` |
| Cold nights | How much faster you cool down at night. | 1.6× | 1× to 10× | `body.night_cooling` |
| Cold blizzards | How much faster you cool down in a blizzard. | 1.6× | 1× to 10× | `body.blizzard_cooling` |
| Freezing effect | How much faster you cool down under the vanilla freezing effect. | 1.5× | 1× to 10× | `body.freezing_effect` |
| Unheated rooms | How fast you cool down in a room without heat, compared to outdoors. | 0.5× | 0× to 1× | `body.room_cooling` |
| Shade | How much cooler it feels out of the sun. | 12 °C | 0 °C to 60 °C | `body.shade_relief` |
| Water | How much cooler it feels while you are in water. | 25 °C | 0 °C to 100 °C | `body.water_relief` |
| Hot rooms | The body temperature that rooms in hot biomes hold in summer without a cooler. | 38.3 °C | 37 °C to 42 °C | `body.hot_room` |
| Rain | How much cooler it feels while you stand in the rain. | 5 °C | 0 °C to 60 °C | `body.rain_chill` |
| Mild cold limit | Before Mid Winter, cold in mild biomes never takes you below this. It slows you but does not kill. | 34.6 °C | 25 °C to 37 °C | `body.mild_season_limit` |
| Safe underground | Deep below the surface it is neither hot nor cold. | On | On, Off | `body.underground` |
| Safe depth | How far below the surface you have to be. | 16 blocks | 1 blocks to 128 blocks | `body.underground_depth` |

## Effects of cold and heat

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Cold: slow mining | You mine more slowly. | On | On, Off | `effects.cold_mining` |
| Cold: slow mining: starts at | Body temperature where this begins. | 36 °C | 30 °C to 45 °C | `effects.cold_mining.from` |
| Cold: slow mining: strength | How much slower at its worst. | 40% | 0% to 100% | `effects.cold_mining.strength` |
| Cold: hunger | You get hungry faster. | On | On, Off | `effects.cold_hunger` |
| Cold: hunger: starts at | Body temperature where this begins. | 36 °C | 30 °C to 45 °C | `effects.cold_hunger.from` |
| Cold: hunger: strength | Extra exhaustion per second. | 0.05 exhaustion | 0 exhaustion to 5 exhaustion | `effects.cold_hunger.strength` |
| Cold: slow walking | You walk more slowly. | On | On, Off | `effects.cold_walking` |
| Cold: slow walking: starts at | Body temperature where this begins. | 35.5 °C | 30 °C to 45 °C | `effects.cold_walking.from` |
| Cold: slow walking: strength | How much slower at its worst. | 30% | 0% to 100% | `effects.cold_walking.strength` |
| Cold: slow attacks | Your attacks take longer to recharge. | On | On, Off | `effects.cold_attack_speed` |
| Cold: slow attacks: starts at | Body temperature where this begins. | 35 °C | 30 °C to 45 °C | `effects.cold_attack_speed.from` |
| Cold: slow attacks: strength | How much slower at its worst. | 35% | 0% to 100% | `effects.cold_attack_speed.strength` |
| Cold: weak attacks | Your attacks deal less damage. | On | On, Off | `effects.cold_attack_damage` |
| Cold: weak attacks: starts at | Body temperature where this begins. | 35 °C | 30 °C to 45 °C | `effects.cold_attack_damage.from` |
| Cold: weak attacks: strength | How much weaker at its worst. | 35% | 0% to 100% | `effects.cold_attack_damage.strength` |
| Cold: damage | You lose health from time to time. | On | On, Off | `effects.cold_damage` |
| Cold: damage: starts at | Body temperature where this begins. | 34 °C | 30 °C to 45 °C | `effects.cold_damage.from` |
| Cold: damage: strength | Health lost each time. 2 is one heart. | 1 health | 0 health to 40 health | `effects.cold_damage.strength` |
| Cold: frozen stiff | You can no longer move. | On | On, Off | `effects.cold_immobile` |
| Cold: frozen stiff: starts at | Body temperature where this begins. | 33.5 °C | 30 °C to 45 °C | `effects.cold_immobile.from` |
| Cold: frozen stiff: strength | How much slower. 100% means you cannot move at all. | 100% | 0% to 100% | `effects.cold_immobile.strength` |
| Cold: freezing to death | You lose health quickly until you die or warm up. | On | On, Off | `effects.cold_death` |
| Cold: freezing to death: starts at | Body temperature where this begins. | 33.5 °C | 30 °C to 45 °C | `effects.cold_death.from` |
| Cold: freezing to death: strength | Health lost each time. 2 is one heart. | 4 health | 0 health to 40 health | `effects.cold_death.strength` |
| Heat: slow walking | You walk more slowly. | On | On, Off | `effects.heat_walking` |
| Heat: slow walking: starts at | Body temperature where this begins. | 38 °C | 30 °C to 45 °C | `effects.heat_walking.from` |
| Heat: slow walking: strength | How much slower at its worst. | 25% | 0% to 100% | `effects.heat_walking.strength` |
| Heat: slow mining | You mine more slowly. | On | On, Off | `effects.heat_mining` |
| Heat: slow mining: starts at | Body temperature where this begins. | 38 °C | 30 °C to 45 °C | `effects.heat_mining.from` |
| Heat: slow mining: strength | How much slower at its worst. | 35% | 0% to 100% | `effects.heat_mining.strength` |
| Heat: hunger | You get hungry faster. | On | On, Off | `effects.heat_hunger` |
| Heat: hunger: starts at | Body temperature where this begins. | 38 °C | 30 °C to 45 °C | `effects.heat_hunger.from` |
| Heat: hunger: strength | Extra exhaustion per second. | 0.06 exhaustion | 0 exhaustion to 5 exhaustion | `effects.heat_hunger.strength` |
| Heat: tunnel vision | The edges of the screen darken from time to time. | On | On, Off | `effects.heat_tunnel` |
| Heat: tunnel vision: starts at | Body temperature where this begins. | 38.5 °C | 30 °C to 45 °C | `effects.heat_tunnel.from` |
| Heat: tunnel vision: strength | How dark it gets. | 100% | 0% to 100% | `effects.heat_tunnel.strength` |
| Heat: dizziness | The view wobbles in waves. | On | On, Off | `effects.heat_nausea` |
| Heat: dizziness: starts at | Body temperature where this begins. | 39 °C | 30 °C to 45 °C | `effects.heat_nausea.from` |
| Heat: dizziness: strength | How strong the wobble is. | 60% | 0% to 100% | `effects.heat_nausea.strength` |
| Heat: grainy view | The view becomes grainy in waves. | On | On, Off | `effects.heat_grain` |
| Heat: grainy view: starts at | Body temperature where this begins. | 39 °C | 30 °C to 45 °C | `effects.heat_grain.from` |
| Heat: grainy view: strength | How visible the grain is. | 100% | 0% to 100% | `effects.heat_grain.strength` |
| Heat: damage | You lose health from time to time. | On | On, Off | `effects.heat_damage` |
| Heat: damage: starts at | Body temperature where this begins. | 40 °C | 30 °C to 45 °C | `effects.heat_damage.from` |
| Heat: damage: strength | Health lost each time. 2 is one heart. | 1 health | 0 health to 40 health | `effects.heat_damage.strength` |
| Heat: collapse | You can no longer move. | On | On, Off | `effects.heat_immobile` |
| Heat: collapse: starts at | Body temperature where this begins. | 40.5 °C | 30 °C to 45 °C | `effects.heat_immobile.from` |
| Heat: collapse: strength | How much slower. 100% means you cannot move at all. | 100% | 0% to 100% | `effects.heat_immobile.strength` |
| Heat: heat stroke | You lose health quickly until you die or cool down. | On | On, Off | `effects.heat_death` |
| Heat: heat stroke: starts at | Body temperature where this begins. | 40.5 °C | 30 °C to 45 °C | `effects.heat_death.from` |
| Heat: heat stroke: strength | Health lost each time. 2 is one heart. | 4 health | 0 health to 40 health | `effects.heat_death.strength` |
| Time between damage | Seconds between two hits of cold or heat damage. | 4 seconds | 0.5 seconds to 60 seconds | `effects.damage_interval` |
| Time between deadly damage | Seconds between two hits once you are freezing to death or have heat stroke. | 1 seconds | 0.5 seconds to 60 seconds | `effects.death_interval` |

## Heat sources

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Heat source range | How close a torch, campfire or other heat source has to be. | 10 blocks | 1 blocks to 24 blocks | `heat.radius` |
| Heat sources needed outdoors | This many sources bring you back to your normal temperature. | 2 sources | 1 sources to 32 sources | `heat.sources_needed` |
| Warmth of too few sources | The body temperature you keep with at least one source, but fewer than needed. | 36 °C | 33 °C to 37 °C | `heat.one_source` |
| Held torch | A torch in either hand counts as a heat source. | On | On, Off | `heat.held_torch` |
| Room heating | Heat sources warm the whole enclosed room they are in. | On | On, Off | `heat.room` |
| Heat sources needed in a room | This many sources keep an enclosed room warm. | 1 sources | 1 sources to 32 sources | `heat.room_sources_needed` |
| Limit for small flames | Torches, lanterns and candles together count as at most this many sources. | 2 sources | 0 sources to 64 sources | `heat.small_limit` |
| Overheating | Too many heat sources make you hot. | On | On, Off | `heat.overheating` |
| Overheating starts at | From this many sources on, it gets too hot. | 6 sources | 2 sources to 64 sources | `heat.overheat_from` |
| Overheating per source | How much hotter every further source makes you. | 0.5 °C | 0 °C to 5 °C | `heat.overheat_step` |
| Armour keeps you warm | Every piece of armour slows down cooling. Off by default. | Off | On, Off | `heat.armour_protection` |
| Warmth per armour piece | How much slower you cool down for each piece you wear. | 15% | 0% to 25% | `heat.armour_piece` |

## Rooms

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Rooms | The mod recognises enclosed rooms. Heaters, coolers and greenhouses need this. | On | On, Off | `rooms.enabled` |
| Largest room | Rooms with more air blocks than this count as outdoors. | 4096 blocks | 8 blocks to 32768 blocks | `rooms.max_size` |
| Open doors seal | A room stays closed while its doors are open. | On | On, Off | `rooms.open_doors_seal` |
| Open trapdoors seal | A room stays closed while its trapdoors are open. | On | On, Off | `rooms.open_trapdoors_seal` |
| Fences leak | Fences, gates and bars in a wall let the outside air in. | On | On, Off | `rooms.fences_leak` |

## Wind

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Wind | Wind moves leaves, petals and snow. | On | On, Off | `wind.enabled` |
| Wind strength | How hard the wind blows. | 1× | 0× to 5× | `wind.strength` |
| Wind changes every | About how often the wind turns or changes strength. | 8 minutes | 0.5 minutes to 240 minutes | `wind.change` |
| Gusts | How strong single gusts are. | 1× | 0× to 5× | `wind.gusts` |
| Shelter in forests | How much trees block the wind. 0 lets it blow through. | 1× | 0× to 1× | `wind.forest_shelter` |

## Leaves

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Autumn colours | Leaves change colour before they fall. | On | On, Off | `leaves.colour` |
| Bare trees | Leaf blocks fall off the trees in autumn and grow back in spring. | On | On, Off | `leaves.bare` |
| Placed leaves fall too | Leaves placed by players also fall in autumn and come back in spring. | On | On, Off | `leaves.placed_fall` |
| Falling leaves | Leaves drift through the air in autumn. | On | On, Off | `leaves.falling` |
| Evergreens stay green | Spruce and mangrove keep their leaves all year. | On | On, Off | `leaves.evergreens` |
| Mountaintop height | Blocks above the sea at which trees count as growing on a mountaintop. | 90 blocks | 10 blocks to 300 blocks | `leaves.mountain_height` |
| Colours start | When the first leaves turn. 0 is the start of Early Spring, each stage adds 1. | Stage 5 | Stage 0 to Stage 12 | `leaves.turn_from` |
| Colours complete | When every tree has turned. Leaves only start to fall after this. | Stage 6.5 | Stage 0 to Stage 12 | `leaves.turn_until` |
| Trees bare by | When the last leaf has fallen. | Stage 8.5 | Stage 0 to Stage 12 | `leaves.fall_until` |
| Buds start | When the first buds open in the valleys. | Stage 0.3 | Stage 0 to Stage 12 | `leaves.regrow_from` |
| Leaves full by | When the last mountaintop is green again. | Stage 2.4 | Stage 0 to Stage 12 | `leaves.regrow_until` |
| Leaf piles | Fallen leaves collect in piles on the ground. | On | On, Off | `leaves.piles` |
| Highest pile | How many layers one block of leaves can have. | 16 layers | 1 layers to 16 layers | `leaves.pile_height` |
| Falling rate | How quickly piles build up under trees. | 1× | 0× to 20× | `leaves.pile_rate` |
| How far leaves fly | How many blocks from their branch falling leaves can land. | 7 blocks | 0 blocks to 16 blocks | `leaves.spread` |
| Wind moves piles | Piles drift with the wind and gather at obstacles. | On | On, Off | `leaves.drift` |
| Drift speed | How quickly the wind carries piles along. | 1× | 0× to 20× | `leaves.drift_speed` |
| Rain stops the drift | Wet piles stay where they are until the rain ends. | On | On, Off | `leaves.rain_stops_drift` |
| Clear paths | Walking through leaves pushes them to both sides and opens a path. | On | On, Off | `leaves.trail` |
| Time between pushes | How long it takes until the same player or mob pushes leaves again. | 1 ticks | 1 ticks to 200 ticks | `leaves.trail_interval` |
| Leaves per push | How many layers are pushed aside at once. | 16 layers | 1 layers to 16 layers | `leaves.trail_layers` |
| Paths stay clear | How long no new leaves settle where somebody has walked. | 600 seconds | 0 seconds to 7200 seconds | `leaves.trail_stays` |
| Sinking into leaves | You sink slowly into deep piles. It never hurts. | On | On, Off | `leaves.sinking` |
| Slowdown in leaves | How much slower you are inside a pile. | 25% | 0% to 90% | `leaves.slowdown` |
| Snow buries piles | Snow settles on top of leaf piles and crushes them slowly. | On | On, Off | `leaves.snow_buries` |
| Rotting speed | How quickly the last piles disappear in spring. | 1× | 0× to 20× | `leaves.rot_speed` |

## Snow

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Snow builds up | Snow gets deeper as it falls. Off, fallen snow melts and vanilla snow remains. | On | On, Off | `snow.accumulation` |
| Even snow | Snow on flat ground lies smoothly. Off, neighbouring blocks can differ a lot. | On | On, Off | `snow.even` |
| Build-up speed | How quickly snow gets deeper. | 1× | 0× to 50× | `snow.speed` |
| Deepest snow | The most layers snow can reach by falling. 8 layers are one block, 0 means no limit. | No limit | No limit to 2000 layers | `snow.max_layers` |
| Settling | How quickly deep snow sinks together. Higher values keep it lower. | 1× | 0× to 20× | `snow.settling` |
| Snow paths | Walking the same way wears a path into the snow. | On | On, Off | `snow.paths` |
| Steps per layer | How many steps wear away one layer. | 12 steps | 1 steps to 200 steps | `snow.path_steps` |
| Footprints | Steps leave prints that fill up again when it snows. | On | On, Off | `snow.footprints` |
| Snow melts | Seasonal snow melts when it gets warm. | On | On, Off | `snow.melting` |
| Melting speed | How quickly snow melts. | 1× | 0.05× to 50× | `snow.melt_speed` |

## Avalanches

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Avalanches | Steep snow slides down. Also the game rule living_seasons:avalanches. | On | On, Off | `avalanches.enabled` |
| Steepness that slides | Snow slides when a neighbour is this many layers lower. | 13 layers | 2 layers to 256 layers | `avalanches.difference` |
| Loose snow needed | A column with fewer layers than this does not slide, so cliffs keep a thin cover. | 13 layers | 1 layers to 256 layers | `avalanches.min_loose` |
| Layers per slide | How many layers fall at once. A column of 13 layers drops to 5. | 8 layers | 1 layers to 64 layers | `avalanches.amount` |
| Slide speed | The most lumps of snow that can move in one tick. | 160 per tick | 1 per tick to 2048 per tick | `avalanches.speed` |
| Whole slopes come down | When one slide sets off the next, all the snow around runs down to the foot of the slope. | On | On, Off | `avalanches.flow` |
| Avalanche size | How far from its start an avalanche tears snow loose. | 24 blocks | 2 blocks to 64 blocks | `avalanches.radius` |
| Snow left on the slope | How many layers stay where an avalanche has passed. | 1 layers | 0 layers to 64 layers | `avalanches.keep` |
| Slope of the debris | The snow settles at the bottom once neighbours differ by less than this. Lower values spread it wider. | 3 layers | 2 layers to 32 layers | `avalanches.slope` |
| Large avalanche | From this many slides at once there is rumbling, a snow cloud and a push. | 40 layers | 1 layers to 10000 layers | `avalanches.large_from` |
| Push | How hard large avalanches push you. | 0.18× | 0× to 2× | `avalanches.push` |
| Burying | Avalanches can bury players. You can always dig yourself out. | On | On, Off | `avalanches.burying` |
| Cooling when buried | How much faster you get cold while you are buried. | 4× | 1× to 40× | `avalanches.buried_cooling` |
| Snowballs add snow | A snowball can leave a layer of snow where it lands. | On | On, Off | `avalanches.snowball` |
| Snowball chance | How often a snowball leaves a layer. | 10% | 0% to 100% | `avalanches.snowball_chance` |

## Roof collapse

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Roof collapse | Too much snow breaks wide roofs. Also the game rule living_seasons:roof_collapse. | On | On, Off | `roofs.enabled` |
| Snow a roof can carry | A roof block gives way from this many layers. 8 layers are one block. | 24 layers | 1 layers to 1000 layers | `roofs.layers` |
| Distance to a support | Only roof blocks at least this far from a wall or pillar can collapse. | 4 blocks | 1 blocks to 12 blocks | `roofs.support_distance` |
| Wooden roofs | How much more snow wood carries. | 1× | 0.1× to 100× | `roofs.wood` |
| Glass roofs | How much more snow glass carries. | 1× | 0.1× to 100× | `roofs.glass` |
| Stone roofs | How much more snow stone and brick carry. | 2× | 0.1× to 100× | `roofs.stone` |
| Other roofs | How much more snow other building materials carry. | 1× | 0.1× to 100× | `roofs.other` |
| Falling roof damage | Damage per block of height when a roof falls on somebody. | 1 health | 0 health to 40 health | `roofs.falling_damage` |
| Most roof damage | The most damage one falling roof block can do. | 40 health | 0 health to 200 health | `roofs.max_damage` |
| Warning time | How long a roof creaks before it breaks. | 12 seconds | 0 seconds to 600 seconds | `roofs.warning` |

## Lake ice

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Lakes freeze | Lakes, ponds and rivers freeze from the shore. Off, frozen lakes turn back into water. | On | On, Off | `ice.enabled` |
| Freezing speed | How quickly ice grows and thaws. | 1× | 0.05× to 50× | `ice.speed` |
| Thin ice | The first stage, which breaks under anybody. | On | On, Off | `ice.thin` |
| Lake ice | The second stage, which only breaks when several stand close together. | On | On, Off | `ice.lake` |
| Deep freeze | The last stage, which is always safe. | On | On, Off | `ice.deep` |
| Ice breaks | Thin ice and lake ice can crack and break. | On | On, Off | `ice.breaking` |
| Time until it breaks | Seconds between the first crack and the hole. | 2 seconds | 0.25 seconds to 60 seconds | `ice.break_time` |
| Breaks thin ice | How many players or mobs it takes to break thin ice. | 1 players or mobs | 1 players or mobs to 64 players or mobs | `ice.thin_entities` |
| Breaks lake ice | How many players or mobs it takes to break lake ice. | 2 players or mobs | 1 players or mobs to 64 players or mobs | `ice.lake_entities` |
| Counting distance | How close together they have to stand. | 5 blocks | 1 blocks to 16 blocks | `ice.radius` |
| Lakes freeze below | Daytime air temperature under which ice grows. | 0 °C | -60 °C to 60 °C | `ice.freeze_below` |
| Ice thaws above | Daytime air temperature over which ice melts. | 2 °C | -60 °C to 60 °C | `ice.thaw_above` |
| Farthest ice from the shore | Water farther out than this stays open. | 32 blocks | 1 blocks to 64 blocks | `ice.shore_distance` |

## Blizzards and icicles

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Blizzards | Winter storms with strong wind and little visibility. | On | On, Off | `blizzards.enabled` |
| Blizzard chance | How often snowfall in winter turns into a blizzard. | 30% | 0% to 100% | `blizzards.chance` |
| Blizzard wind | How strong the wind gets in a blizzard. | 1× | 0.1× to 5× | `blizzards.strength` |
| Visibility | How far you can see in a blizzard. | 28 blocks | 4 blocks to 256 blocks | `blizzards.visibility` |
| Snowdrifts | Blizzards pile snow up in front of obstacles. | On | On, Off | `blizzards.drifts` |
| Icicles on roofs | Icicles grow under the edges of roofs. | On | On, Off | `icicles.enabled` |
| Icicle growth | How quickly icicles grow. | 1× | 0× to 50× | `icicles.speed` |
| Longest icicle | How many blocks long an icicle can get. | 3 blocks | 1 blocks to 3 blocks | `icicles.length` |
| Falling icicles | Icicles come loose, most of all in the thaw. Off, they just melt. | On | On, Off | `icicles.falling` |
| Loose icicles | Chance per day that an icicle falls in frost. | 25% | 0% to 100% | `icicles.fall_chance` |
| Most icicle damage | The most damage one falling icicle can do. | 40 health | 0 health to 200 health | `icicles.max_damage` |
| Icicle damage | Damage of an icicle that hits somebody. | 3 health | 0 health to 40 health | `icicles.damage` |

## Crops

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Seasonal crops | How fast crops grow depends on the season. | On | On, Off | `crops.enabled` |
| Crop growth: Spring | How fast crops grow, compared to vanilla. | 1.5× | 0× to 20× | `crops.growth.spring` |
| Crop growth: Summer | How fast crops grow, compared to vanilla. | 1× | 0× to 20× | `crops.growth.summer` |
| Crop growth: Autumn | How fast crops grow, compared to vanilla. | 0.6× | 0× to 20× | `crops.growth.autumn` |
| Crop growth: Winter | How fast crops grow, compared to vanilla. | 0.6× | 0× to 20× | `crops.growth.winter` |
| Crops grow in the cold | Crops keep growing outdoors when it is cold enough for snow. | Off | On, Off | `crops.winter_outdoors` |
| Greenhouses | Crops grow in the cold inside a greenhouse. | On | On, Off | `crops.greenhouse` |
| Greenhouses need glass | The block above the crops must be glass. | On | On, Off | `crops.greenhouse_glass` |
| Greenhouses need heat | There must be a heat source in the room. | On | On, Off | `crops.greenhouse_heat` |
| Greenhouse growth | How fast crops grow in a greenhouse, compared to vanilla. | 1× | 0× to 20× | `crops.greenhouse_growth` |
| Early harvest | Extra growth for all crops in Early Autumn. | 1.4× | 1× to 20× | `crops.early_harvest` |
| Pumpkin season | Extra growth for pumpkins in autumn. | 2.5× | 1× to 20× | `crops.pumpkin_bonus` |
| Melon season | Extra growth for melons in autumn. | 2.5× | 1× to 20× | `crops.melon_bonus` |
| Berry season | Extra growth for berry bushes in autumn. | 3× | 1× to 20× | `crops.berry_bonus` |
| Planted in spring | Extra growth for crops that were planted in spring. | 1.25× | 1× to 20× | `crops.spring_planting` |

## Animals

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Seasonal animals | Animals react to the seasons. | On | On, Off | `animals.enabled` |
| Breeding: Spring | How soon animals can breed again, compared to vanilla. 0 stops breeding. | 2× | 0× to 20× | `animals.breeding.spring` |
| Breeding: Summer | How soon animals can breed again, compared to vanilla. 0 stops breeding. | 1× | 0× to 20× | `animals.breeding.summer` |
| Breeding: Autumn | How soon animals can breed again, compared to vanilla. 0 stops breeding. | 0.6× | 0× to 20× | `animals.breeding.autumn` |
| Breeding: Winter | How soon animals can breed again, compared to vanilla. 0 stops breeding. | 0.3× | 0× to 20× | `animals.breeding.winter` |
| Animal spawns: Spring | How often wild animals appear, compared to vanilla. | 2× | 0× to 20× | `animals.spawns.spring` |
| Animal spawns: Summer | How often wild animals appear, compared to vanilla. | 1× | 0× to 20× | `animals.spawns.summer` |
| Animal spawns: Autumn | How often wild animals appear, compared to vanilla. | 0.7× | 0× to 20× | `animals.spawns.autumn` |
| Animal spawns: Winter | How often wild animals appear, compared to vanilla. | 0.4× | 0× to 20× | `animals.spawns.winter` |
| Spring babies | Chance that a wild animal is born with young in spring. | 35% | 0% to 100% | `animals.spring_babies` |
| White winter coats | Rabbits and foxes turn white in winter. | On | On, Off | `animals.white_coats` |
| Hibernation | Turtles and frogs sleep through the winter. | On | On, Off | `animals.hibernation` |
| Seasonal bees | Bees stay home in the cold and are busier in spring. | On | On, Off | `animals.bees` |
| Spring honey | How much faster hives fill in spring. | 1.5× | 1× to 5× | `animals.spring_honey` |

## Snowmelt and rivers

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Meltwater | Melting snow collects as water in hollows. | On | On, Off | `meltwater.enabled` |
| Layers per water block | How many melted layers make one water source. | 8 layers | 1 layers to 1000 layers | `meltwater.layers_per_source` |
| Drain distance | How far meltwater looks for a hollow. Without one it soaks into the ground. | 16 blocks | 1 blocks to 32 blocks | `meltwater.search_distance` |
| Puddles | Melting snow leaves shallow puddles on level ground. | On | On, Off | `meltwater.puddles` |
| Ground under puddles | How much of the ground is covered once the snow has melted. | 22% | 0% to 100% | `meltwater.puddle_share` |
| Puddles dry | How quickly puddles disappear. Heat speeds it up. | 1× | 0.05× to 20× | `meltwater.puddle_drying` |
| Rivers rise | Rivers rise by one block in spring, within their banks. | On | On, Off | `rivers.rise` |
| River rise | How far rivers rise. Eight layers are one block. | 7 layers | 1 layers to 7 layers | `rivers.height` |
| River speed | How quickly rivers rise and fall. | 1× | 0.05× to 20× | `rivers.speed` |
| Mud | Rain and meltwater turn low ground to mud, which dries back to what it was. | On | On, Off | `mud.enabled` |
| Mud spreads | How much ground turns to mud, and how quickly. | 1× | 0× to 20× | `mud.spread` |
| Drying speed | How quickly mud dries. | 1× | 0.05× to 20× | `mud.drying` |

## Flowers and regrowth

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Gradual regrowth | Leaves come back bit by bit, from the valleys upwards. Off, they return all at once. | On | On, Off | `life.regrowth` |
| Blossom | Some trees flower in spring. | On | On, Off | `life.blossom` |
| Blossoming trees | How many of the trees that can blossom do so. | 30% | 0% to 100% | `life.blossom_chance` |
| Flowers spread | Wild flowers spread over grass in spring and wither after summer. | On | On, Off | `life.flowers` |
| Flower speed | How quickly flowers spread. | 1× | 0× to 50× | `life.flower_speed` |
| Flower density | The most flowers in an area of 9 by 9 blocks. | 6 per area | 1 per area to 64 per area | `life.flower_density` |
| Autumn mushrooms | Mushrooms come up under trees after rain in autumn. | On | On, Off | `life.mushrooms` |
| Mushroom speed | How quickly mushrooms appear. | 1× | 0× to 50× | `life.mushroom_speed` |
| Mushroom density | The most mushrooms in an area of 9 by 9 blocks. | 3 per area | 1 per area to 64 per area | `life.mushroom_density` |

## Fire and drought

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Wildfires | Fire depends on the season and can race over dry grass. Off means vanilla fire. Also the game rule living_seasons:wildfires. | On | On, Off | `fire.wildfires` |
| Fire spread: Spring | How fast fire spreads, compared to vanilla. | 1× | 0× to 20× | `fire.spread.spring` |
| Fire spread: Summer | How fast fire spreads, compared to vanilla. | 4× | 0× to 20× | `fire.spread.summer` |
| Fire spread: Autumn | How fast fire spreads, compared to vanilla. | 0.4× | 0× to 20× | `fire.spread.autumn` |
| Fire spread: Winter | How fast fire spreads, compared to vanilla. | 0.1× | 0× to 20× | `fire.spread.winter` |
| Dry grass burns | Fire races over dry grass. Green grass never burns. | On | On, Off | `fire.dry_grass` |
| Grass starts to dry | Grass can burn once fire spreads this many times faster than usual. | 1.5× | 0× to 20× | `fire.dry_from` |
| Grass is fully dry | At this fire spread grass burns most easily. | 4× | 0× to 20× | `fire.dry_full` |
| Fire over grass | Chance that a fire sets dry grass beside it alight. | 75% | 0% to 100% | `fire.grass_chance` |
| Speed over grass | How much faster than other fire a fire on dry grass moves on and burns out. | 3× | 1× to 10× | `fire.grass_speed` |
| Ground burns | Chance that burning grass turns into scorched grass. | 60% | 0% to 100% | `fire.scorch_chance` |
| Fires per area | The most fires that keep spreading in an area of 32 by 32 blocks. | 160 per area | 1 per area to 4096 per area | `fire.max_active` |
| Scorched grass | Burned grass blocks turn into scorched grass and recover later. | On | On, Off | `fire.scorched_grass` |
| Growth on burned ground | How much faster plants grow on ground that burned. | 1.5× | 1× to 20× | `fire.soil_bonus` |
| Fertile for | How long burned ground stays fertile. | 18 days | 0.1 days to 360 days | `fire.soil_days` |
| Grass returns after | About how long scorched grass needs to turn green. | 9 days | 0.1 days to 360 days | `fire.recovery_days` |
| Drought | Long dry spells in warm weather dry out the land. | On | On, Off | `drought.enabled` |
| Grass dries out | Patches of grass turn into dry grass in summer and spread slowly. | On | On, Off | `drought.dry_grass` |
| Dry ground in summer | How much of the open grass is dry at the end of summer. | 70% | 0% to 100% | `drought.dry_grass_share` |
| Drying of grass | How quickly grass dries and turns green again. | 1× | 0.05× to 20× | `drought.dry_grass_speed` |
| Warm enough for a drought | Daytime air temperature over which dry days count. | 20 °C | -60 °C to 60 °C | `drought.warm_from` |
| Drought starts after | Days without rain until a drought begins. | 3 days | 0.1 days to 100 days | `drought.days` |
| Ponds dry up | Water left by melted snow slowly disappears. Your own water never does. | On | On, Off | `drought.ponds` |
| Farmland dries out | Farmland needs water closer by during a drought. | On | On, Off | `drought.farmland` |
| Water distance in a drought | How close water has to be to keep farmland moist in a drought. Usually it is 4. | 2 blocks | 0 blocks to 4 blocks | `drought.farmland_water` |

## Items and machines

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Cooler | Coolers can be crafted and work. | On | On, Off | `items.cooler` |
| Heater | Heaters can be crafted and work. | On | On, Off | `items.heater` |
| Machines need redstone | Coolers and heaters run only with a constant signal. Off, they always run. | On | On, Off | `items.machine_redstone` |
| Start delay | How long a machine needs power before it starts. This is why buttons do not work. | 2 seconds | 0 seconds to 60 seconds | `items.machine_delay` |
| Cooler range | How far a cooler reaches inside its room. | 64 blocks | 1 blocks to 128 blocks | `items.machine_range` |
| Freezing Bag | The bag can be crafted and keeps you cool. | On | On, Off | `items.freezing_bag` |
| Bag stays frozen | How long a bag works before it has to be frozen again. | 1 days | 0.01 days to 100 days | `items.bag_days` |
| Bag must be held | The bag works only in your main hand or off hand. Off, it works anywhere in the inventory. | On | On, Off | `items.bag_held` |
| Freezing time | How long a cooler needs to freeze a bag. | 60 seconds | 1 seconds to 3600 seconds | `items.bag_refreeze` |
| Straw Hat | The hat can be crafted and protects from the sun. | On | On, Off | `items.straw_hat` |
| Heating with a hat | How fast you heat up in the sun with a straw hat on. | 0.5× | 0× to 1× | `items.hat_heating` |
| Water Flask | The flask can be crafted and cools you. | On | On, Off | `items.water_flask` |
| Sips per flask | How often you can drink before refilling. | 4 sips | 1 sips to 64 sips | `items.flask_sips` |
| Cooling per sip | How much one sip lowers your temperature. | 0.5 °C | 0 °C to 5 °C | `items.flask_cooling` |
| Cooling per water bottle | How much a plain water bottle lowers your temperature. | 0.25 °C | 0 °C to 5 °C | `items.bottle_cooling` |
| Season Calendar | The calendar can be crafted and opened. | On | On, Off | `items.season_calendar` |

## Display and sound

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Thermometer *(player)* | Shows your body temperature on the screen. | On | On, Off | `client.thermometer` |
| Thermometer corner *(player)* | The corner of the screen it sits in. | Bottom right | Top left, Top right, Bottom left, Bottom right | `client.thermometer_anchor` |
| Distance from the side *(player)* | Space between the thermometer and the side of the screen. | 8 pixels | 0 pixels to 1000 pixels | `client.thermometer_x` |
| Distance from top or bottom *(player)* | Space between the thermometer and the top or bottom of the screen. | 8 pixels | 0 pixels to 1000 pixels | `client.thermometer_y` |
| Thermometer size *(player)* | How large the thermometer is. | 1× | 0.5× to 4× | `client.thermometer_scale` |
| Temperature unit *(player)* | Used for the thermometer, the calendar and this screen. | Celsius | Celsius, Fahrenheit | `client.temperature_unit` |
| Frost on the screen *(player)* | How visible the frost at the edges is when you are cold. | 100% | 0% to 100% | `client.frost_overlay` |
| Heat effects on the screen *(player)* | Tunnel vision, dizziness and grain when you are hot. | On | On, Off | `client.heat_visuals` |
| Strength of heat effects *(player)* | How strong they are. The vanilla distortion setting also applies. | 100% | 0% to 100% | `client.heat_visuals_strength` |
| Grass colours *(player)* | How much grass changes its colour with the seasons. | 100% | 0% to 100% | `client.grass_tint` |
| Breath clouds *(player)* | Your breath is visible in cold air. | On | On, Off | `client.breath` |
| Heat haze *(player)* | The air shimmers over hot sand and stone. | On | On, Off | `client.heat_haze` |
| Fireflies *(player)* | Fireflies glow near water on summer nights. | On | On, Off | `client.fireflies` |
| Petals *(player)* | Blossom petals drift on the wind. | On | On, Off | `client.petals` |
| Blowing snow *(player)* | Wind blows snow across the ground. | On | On, Off | `client.blowing_snow` |
| Particle amount *(player)* | How many particles the seasons create. The vanilla particle setting also applies. | 100% | 0% to 400% | `client.particle_amount` |
| Season volume *(player)* | Volume of wind, blizzards and heartbeat. | 100% | 0% to 100% | `client.sound_volume` |
| Season fog *(player)* | How thick morning fog and blizzard fog are. | 100% | 0% to 100% | `client.fog` |

## Performance

| Setting | What it does | Default | Allowed | ID |
|---|---|---|---|---|
| Time per tick | The most time the mod may use per server tick. Work that does not fit waits. | 3 ms | 0.25 ms to 40 ms | `performance.tick_budget` |
| Longest queue | The most waiting steps in one queue, such as sliding snow. | 65536 steps | 1024 steps to 1048576 steps | `performance.queue_limit` |
| Surface updates | How often each area is brought up to date. It does not change how fast things happen. | 1× | 0.1× to 10× | `performance.column_samples` |
| Areas per second | The most chunks that change per real second, at any tick rate. Lower it if the game stutters while it snows. | 60 chunks | 1 chunks to 1000 chunks | `performance.chunks_per_second` |
| Catch up | Areas you left for a long time are brought up to date when you return. | On | On, Off | `performance.catch_up` |
| Leaf updates per frame *(player)* | How many chunk sections may be redrawn per frame when leaves change. | 2 sections | 1 sections to 64 sections | `performance.chunks_per_frame` |
| Most particles *(player)* | The most particles of this mod at the same time. | 600 particles | 0 particles to 8000 particles | `performance.particle_cap` |

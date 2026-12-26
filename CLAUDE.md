# Living Seasons

Fabric mod for Minecraft 26.4. `SPEC.md` is the design, `PROGRESS.md` the state of the work, `DECISIONS.md` every choice the design left open.

## Commands

Java 25 is required. A copy may sit in `.tools/jdk` (not in git); set `JAVA_HOME` to it.

| Command | What it does |
|---|---|
| `./gradlew build` | Release jar in `build/libs`, unit tests and server game tests |
| `./gradlew test` | Unit tests only |
| `./gradlew runGameTest` | Game tests on a real server |
| `./gradlew runClientGameTest` | Starts the client, opens a world and takes screenshots. `-Pparts=body` runs one part, `-Pwith=sodium,iris,modmenu` adds other mods |
| `./gradlew runMeasure` | Times every system on a dedicated server (eula in `build/run/measure`) |
| `./gradlew runFrames` | Measures frame times of the real client, also at tick rate 10000. Run it alone |
| `./gradlew test -PupdateDocs` | Writes `SETTINGS.md` from the registry |
| `./gradlew runClient` / `runServer` | Play |
| `python tools/lang/generate_lang.py` | Language files from `tools/lang/*.txt` |
| `python tools/data/generate_data.py` | Tags, recipes, loot, models, sounds |
| `python tools/textures/generate_textures.py` | All textures and the contact sheets |

## Architecture

- `settings/`: one registry (`Settings`) holds every number. Files, screen, commands, sync and `SETTINGS.md` come from it. `Settings.ACTIVE` holds the values in force. Game rules are a view of four of them (`WorldSettings`).
- `season/`: `Calendar` counts ticks, `SeasonState` saves them, `SeasonView` is the snapshot everybody reads (`SERVER` and `CLIENT` are separate objects). Systems read `Curves`, never `if (winter)`.
- `world/`: `WorldSystems` is the scheduler hook, `Work` the shared time budget, `Turns` gives each chunk its turn (limited per real second, because every changed chunk is redrawn by the client), `Columns` everything on the surface in one turn, `Canopy` falling and returning leaves, `CatchUp` sets a chunk to a date, `Surroundings` the shore and the climates around a chunk, across its borders, `Slides` lumps and avalanches, `Tracked` what the mod placed in a chunk, `Edits` the only way the mod changes blocks.
- `body/`: `BodyModel` is pure arithmetic, `Body` connects it to players.
- `mixin/`: small hooks where Fabric API has no event. Each says why it exists.
- `src/client`: rendering, HUD, screens. Never referenced from `src/main`.

## Conventions

- No gameplay number outside `Settings`. A new setting needs a line in `tools/lang/settings.txt`.
- Only blocks in `Tracked` may be melted, moved or removed.
- Nothing allocates in per-tick loops; mutable positions are reused on the server thread.
- Generated resources are never edited by hand. Change the generator.

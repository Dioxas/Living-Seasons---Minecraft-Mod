"""Generates the mod's data and asset JSON: tags, recipes, loot tables, block states, models, item models and sounds.

Run from the project root:  python tools/data/generate_data.py
With --check it also verifies every vanilla name against unpacked game data (default .tools/mc/res).
"""
import json
import os
import shutil
import sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "src", "main", "resources")
MOD = "living_seasons"
GAME = os.path.join(ROOT, ".tools", "mc", "res")
COLOURS = ["orange", "red", "yellow", "brown"]
DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown",
        "green", "red", "black"]
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "pale_oak", "crimson", "warped", "mangrove", "bamboo", "cherry", "poplar"]


def write(path, data):
    full = os.path.join(OUT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


def mc(names):
    """Adds the minecraft namespace to names that have none."""
    result = []
    for name in names:
        if isinstance(name, dict) or ":" in name:
            result.append(name)
        elif name.startswith("#"):
            result.append("#minecraft:" + name[1:])
        else:
            result.append("minecraft:" + name)
    return result


def mine(*names):
    return [f"{MOD}:{n}" for n in names]


def optional(name):
    return {"id": name, "required": False}


def tag(kind, name, values, namespace=MOD):
    write(f"data/{namespace}/tags/{kind}/{name}.json", {"values": mc(values)})


def block_names():
    with open(os.path.join(os.path.dirname(__file__), "vanilla_shapes.txt"), encoding="utf-8") as f:
        return f.read().split()


# ---------------------------------------------------------------- tags

def tags():
    piles = mine(*[f"leaf_pile_{c}" for c in COLOURS])
    glass = ["glass"] + [f"{d}_stained_glass" for d in DYES]
    panes = ["glass_pane"] + [f"{d}_stained_glass_pane" for d in DYES]
    torches = ["torch", "wall_torch", "soul_torch", "soul_wall_torch", "copper_torch", "copper_wall_torch"]

    tag("block", "small_heat_sources", torches + ["#lanterns", "#candles", "#candle_cakes", "jack_o_lantern"])
    tag("block", "heat_sources", [f"#{MOD}:small_heat_sources", "fire", "soul_fire", "#campfires", "lava", "lava_cauldron", "magma_block",
                                  "furnace", "blast_furnace", "smoker"] + mine("heater"))
    tag("item", "held_heat_sources", ["torch", "soul_torch", "copper_torch"])
    tag("item", "collects_leaves", ["#shovels", "#hoes", "shears"])

    tag("block", "evergreen_leaves", ["spruce_leaves", "mangrove_leaves"])
    tag("block", "always_autumn_leaves", ["red_poplar_leaves", "orange_poplar_leaves", "yellow_poplar_leaves"])
    tag("block", "blossoming_leaves", ["oak_leaves", "birch_leaves", "cherry_leaves", "azalea_leaves", "flowering_azalea_leaves"])
    tag("block", "drops_red_piles", ["cherry_leaves", "red_poplar_leaves"])
    tag("block", "drops_yellow_piles", ["birch_leaves", "jungle_leaves", "yellow_poplar_leaves"])
    tag("block", "drops_brown_piles", ["dark_oak_leaves"])

    shapes = block_names()
    wood_shapes = [f"{w}_{s}" for w in WOODS for s in ("slab", "stairs")] + ["bamboo_mosaic_slab", "bamboo_mosaic_stairs", "petrified_oak_slab"]
    wool = [n for n in shapes if "_wool_" in n]
    metal = [n for n in shapes if "copper" in n]
    snow = [n for n in shapes if n.startswith(("snow_", "packed_ice"))]
    stone = [n for n in shapes if n not in wood_shapes + wool + metal + snow]
    tag("block", "roofs/wood", ["#planks", "#wooden_slabs", "#wooden_stairs", "#wooden_trapdoors", "bamboo_mosaic"])
    tag("block", "roofs/glass", glass + panes + ["tinted_glass"])
    tag("block", "roofs/stone", ["#stone_bricks", "cobblestone", "mossy_cobblestone", "smooth_stone", "bricks", "mud_bricks", "polished_granite",
        "polished_diorite", "polished_andesite", "cobbled_deepslate", "polished_deepslate", "deepslate_bricks", "deepslate_tiles",
        "chiseled_deepslate", "cracked_deepslate_bricks", "cracked_deepslate_tiles", "polished_tuff", "chiseled_tuff", "tuff_bricks",
        "chiseled_tuff_bricks", "polished_blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks",
        "chiseled_polished_blackstone", "nether_bricks", "red_nether_bricks", "chiseled_nether_bricks", "cracked_nether_bricks",
        "cut_sandstone", "chiseled_sandstone", "smooth_sandstone", "cut_red_sandstone", "chiseled_red_sandstone", "smooth_red_sandstone",
        "prismarine_bricks", "dark_prismarine", "quartz_block", "quartz_bricks", "quartz_pillar", "chiseled_quartz_block", "smooth_quartz",
        "purpur_block", "purpur_pillar", "end_stone_bricks", "resin_bricks", "chiseled_resin_bricks", "polished_calcite",
        "polished_calcite_bricks", "polished_cinnabar", "cinnabar_bricks", "chiseled_cinnabar", "polished_sulfur", "sulfur_bricks",
        "chiseled_sulfur", "#concrete", "#terracotta", "#glazed_terracotta"] + stone)
    tag("block", "roofs/other", ["#wool", "#copper", "hay_block", "iron_block", "gold_block", "cut_copper", "exposed_cut_copper",
        "weathered_cut_copper", "oxidized_cut_copper", "waxed_cut_copper", "waxed_exposed_cut_copper", "waxed_weathered_cut_copper",
        "waxed_oxidized_cut_copper", "snow_bricks", "packed_ice_bricks", "iron_trapdoor"] + wool + metal + snow)
    tag("block", "greenhouse_roofs", glass + panes + [optional("#c:glass_blocks/cheap"), optional("#c:glass_panes")])
    tag("block", "seals_rooms", panes + [optional("#c:glass_panes")])
    tag("block", "leaks_rooms", ["#fences", "#fence_gates", "#bars", "#chains"])

    small = ["dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip",
             "oxeye_daisy", "cornflower", "lily_of_the_valley"]
    low = ["short_grass", "fern", "dead_bush", "bush", "red_shrub", "firefly_bush", "short_dry_grass", "tall_dry_grass", "leaf_litter", "wildflowers",
           "pink_petals", "brown_mushroom", "red_mushroom", "open_eyeblossom", "closed_eyeblossom"]
    tag("block", "spreading_flowers", small)
    tag("block", "snow_buries", small + low)
    tag("block", "dries_in_summer", [f"#{MOD}:spreading_flowers", "short_grass", "fern", "tall_grass", "large_fern", "dead_bush", "bush",
                                     "red_shrub", "firefly_bush", "short_dry_grass", "tall_dry_grass", "leaf_litter", "wildflowers",
                                     "sweet_berry_bush"] + piles)
    tag("block", "seasonal_crops", ["#crops", "sweet_berry_bush", "sugar_cane", "cocoa", optional("#c:crops")])
    tag("block", "fertile_soil", ["#dirt", "#grass_blocks", "farmland", "dirt_path", "#mud"] + mine("scorched_grass", "dry_grass"))
    tag("block", "gets_muddy", ["grass_block", "dirt", "coarse_dirt"])
    tag("block", "holds_puddles", ["grass_block", "dirt", "coarse_dirt", "rooted_dirt", "podzol", "mycelium", "gravel", "mud"]
        + mine("scorched_grass", "dry_grass"))
    tag("block", "falls_with_leaves", ["vine", "pale_hanging_moss"])
    tag("block", "keeps_dry", ["farmland", "dirt_path", "#rails", "#wool_carpets", "#slabs", "#stairs", "#planks", "#concrete", "#stone_bricks",
                               "redstone_wire", "cobblestone", "bricks"])
    tag("entity_type", "hibernates", ["turtle", "frog", "tadpole"])

    # Climate groups. Biomes in none of these are temperate.
    tag("worldgen/biome", "climate/cold", ["#is_taiga", "snowy_plains", "ice_spikes", "snowy_beach", "frozen_river", "grove", "snowy_slopes",
                                           "frozen_peaks", "jagged_peaks", "stony_peaks", "ice_caves"])
    tag("worldgen/biome", "climate/hot", ["desert", "#is_savanna", "#is_badlands", optional("#c:is_desert"), optional("#c:is_savanna"),
                                          optional("#c:is_badlands")])
    tag("worldgen/biome", "climate/tropical", ["#is_jungle", "mangrove_swamp", optional("#c:is_jungle")])
    tag("worldgen/biome", "climate/ocean", ["#is_ocean", "beach", "stony_shore", "mushroom_fields", optional("#c:is_ocean")])

    # Vanilla tags the new blocks belong to.
    solid = mine("thin_ice", "lake_ice", "scorched_grass", "dry_grass", "cooler", "heater")
    tag("block", "blocks_motion_no_leaves", solid, "minecraft")
    tag("block", "cannot_support_snow_layer", mine("thin_ice", "lake_ice"), "minecraft")
    tag("block", "substrate_overworld", mine("scorched_grass", "dry_grass"), "minecraft")
    tag("block", "turns_into_farmland", mine("scorched_grass", "dry_grass"), "minecraft")
    for name in ("animals_spawnable_on", "enderman_holdable", "foxes_spawnable_on", "frogs_spawnable_on", "parrots_spawnable_on", "rabbits_spawnable_on",
                 "wolves_spawnable_on", "grass_blocks", "moss_replaceable", "sniffer_diggable_block", "supports_big_dripleaf", "turns_into_dirt_path",
                 "valid_spawn"):
        tag("block", name, mine("dry_grass"), "minecraft")
    tag("block", "replaceable_by_trees", piles, "minecraft")
    tag("block", "mineable/pickaxe", mine("cooler", "heater", "roof_icicle", "thin_ice", "lake_ice"), "minecraft")
    tag("block", "mineable/shovel", piles + mine("scorched_grass", "dry_grass"), "minecraft")
    tag("block", "mineable/hoe", piles, "minecraft")
    tag("block", "needs_stone_tool", mine("cooler", "heater"), "minecraft")
    tag("item", "head_armor", mine("straw_hat"), "minecraft")
    for name in ("bypasses_armor", "no_knockback"):
        tag("damage_type", name, mine("freezing", "heat_stroke"), "minecraft")


# ---------------------------------------------------------------- recipes and loot

def recipe(name, category, unlock, body):
    recipe_id = f"{MOD}:{name}"
    write(f"data/{MOD}/recipe/{name}.json", {**body, "category": category, "result": {"id": recipe_id}})
    write(f"data/{MOD}/advancement/recipes/{name}.json", {
        "parent": "minecraft:recipes/root",
        "criteria": {
            "has_ingredient": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": f"minecraft:{unlock}"}]}},
            "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipes": recipe_id}},
        },
        "requirements": [["has_the_recipe", "has_ingredient"]],
        "rewards": {"recipes": [recipe_id]},
    })


def shaped(pattern, **key):
    return {"type": "minecraft:crafting_shaped", "pattern": pattern, "key": {k: f"minecraft:{v}" for k, v in key.items()}}


def recipes():
    recipe("cooler", "misc", "ice", shaped(["III", "CCC", "III"], I="iron_block", C="ice"))
    recipe("heater", "misc", "netherrack", shaped(["III", "NFN", "III"], I="iron_block", N="netherrack", F="flint_and_steel"))
    recipe("freezing_bag", "equipment", "ice", shaped([" S ", "LIL", " L "], S="string", L="leather", I="ice"))
    recipe("straw_hat", "equipment", "wheat", shaped(["WWW", "W W"], W="wheat"))
    recipe("water_flask", "equipment", "glass_bottle", {"type": "minecraft:crafting_shapeless", "ingredients": mc(["glass_bottle", "leather"])})
    recipe("season_calendar", "equipment", "paper", shaped(["SDS", "PPP", "PPP"], S="string", D="red_dye", P="paper"))


def loot(name, entry, condition=None):
    pool = {"rolls": 1, "entries": [entry]}
    if condition:
        pool["condition"] = condition
    write(f"data/{MOD}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [pool], "random_sequence": f"{MOD}:blocks/{name}"})


def loot_tables():
    survives = {"type": "minecraft:survives_explosion"}
    for colour in COLOURS:
        block = f"{MOD}:leaf_pile_{colour}"
        loot(f"leaf_pile_{colour}", {"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": block, "condition": {"type": "minecraft:match_block", "blocks": block, "state": {"layers": str(n)}},
             "modifier": {"type": "minecraft:set_count", "count": n}} for n in range(1, 17)]},
             {"type": "minecraft:match_tool", "predicate": {"items": f"#{MOD}:collects_leaves"}})
    loot("scorched_grass", {"type": "minecraft:item", "name": "minecraft:dirt"}, survives)
    loot("dry_grass", {"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "name": f"{MOD}:dry_grass", "condition": "minecraft:tool/can_silk_touch"},
        {"type": "minecraft:item", "name": "minecraft:dirt", "condition": survives}]})
    loot("roof_icicle", {"type": "minecraft:item", "name": "minecraft:icicle"}, "minecraft:tool/can_silk_touch")
    for name in ("cooler", "heater"):
        loot(name, {"type": "minecraft:item", "name": f"{MOD}:{name}",
                    "modifier": {"type": "minecraft:copy_components", "source": "block_entity", "include": ["minecraft:custom_name"]}}, survives)


def damage_types():
    for name, effects in (("freezing", "freezing"), ("heat_stroke", "burning")):
        write(f"data/{MOD}/damage_type/{name}.json",
              {"message_id": f"{MOD}.{name}", "scaling": "never", "exhaustion": 0.0, "effects": effects})


# ---------------------------------------------------------------- block states and models

def model(path, data):
    write(f"assets/{MOD}/models/{path}.json", data)


def state(name, data):
    write(f"assets/{MOD}/blockstates/{name}.json", data)


def item(name, definition):
    write(f"assets/{MOD}/items/{name}.json", {"model": definition})


def plain(path):
    return {"type": "minecraft:model", "model": f"{MOD}:{path}"}


def tex(name):
    return f"{MOD}:block/{name}"


def cube(low, high, texture, cull=True, faces="north south east west up down"):
    """A box whose texture is cut to the size of each face."""
    x0, y0, z0 = low
    x1, y1, z1 = high
    uv = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0],
          "west": [z0, 16 - y1, z1, 16 - y0], "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    result = {}
    for face in faces.split():
        result[face] = {"uv": [min(16, max(0, v)) for v in uv[face]], "texture": texture}
        if cull:
            result[face]["cullface"] = face
    return {"from": low, "to": high, "faces": result}


def blocks():
    for colour in COLOURS:
        name = f"leaf_pile_{colour}"
        for variant in ("", "_2"):
            model(f"block/{name}{variant}", {"parent": "minecraft:block/thin_block", "textures": {"all": tex(name + variant), "particle": tex(name + variant)},
                                             "elements": [cube([0, 0, 0], [16, 6, 16], "#all")]})
        state(name, {"variants": {"": [{"model": tex(name)}, {"model": tex(name + "_2")}]}})
        item(name, plain(f"block/{name}"))

    for name in ("thin_ice", "lake_ice"):
        model(f"block/{name}", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(name)}})
        state(name, {"multipart": [{"apply": {"model": tex(name)}}] + [
            {"when": {"cracks": str(n)}, "apply": {"model": tex(f"ice_crack_{n}")}} for n in (1, 2, 3)]})
    for n in (1, 2, 3):
        model(f"block/ice_crack_{n}", {"textures": {"all": tex(f"ice_crack_{n}"), "particle": tex("lake_ice")},
                                       "elements": [cube([-0.02, -0.02, -0.02], [16.02, 16.02, 16.02], "#all")]})


    for name in ("scorched_grass", "dry_grass"):
        sides = ("north", "south", "east", "west")
        model(f"block/{name}", {"parent": "minecraft:block/block", "textures": {
            "particle": "minecraft:block/dirt", "dirt": "minecraft:block/dirt", "top": tex(f"{name}_top"), "side": tex(f"{name}_side")},
            "elements": [
                {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                    "down": {"texture": "#dirt", "cullface": "down"}, "up": {"texture": "#top", "cullface": "up"},
                    **{f: {"texture": "#dirt", "cullface": f} for f in sides}}},
                {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": "#side", "cullface": f} for f in sides}}]})
    turned = lambda name: [{"model": tex(name), "y": y} if y else {"model": tex(name)} for y in (0, 90, 180, 270)]
    state("scorched_grass", {"variants": {"": turned("scorched_grass")}})
    state("dry_grass", {"variants": {"snowy=false": turned("dry_grass"), "snowy=true": {"model": "minecraft:block/grass_block_snow"}}})
    item("dry_grass", plain("block/dry_grass"))

    model("block/puddle", {"ambientocclusion": False, "textures": {"water": "minecraft:block/water_still", "particle": "minecraft:block/water_still"},
                           "elements": [{"from": [0, 0.8, 0], "to": [16, 0.8, 16], "faces": {
                               "up": {"uv": [0, 0, 16, 16], "texture": "#water", "tintindex": 0}}}]})
    state("puddle", {"variants": {"": {"model": tex("puddle")}}})

    model("block/river_swell", {"textures": {"particle": "minecraft:block/water_still"}})
    state("river_swell", {"variants": {"": {"model": tex("river_swell")}}})

    for part, texture in enumerate(("tip", "frustum", "base")):
        model(f"block/roof_icicle_{texture}", {"parent": "minecraft:block/template_icicle", "textures": {"cross": f"minecraft:block/icicle_{texture}"}})
    state("roof_icicle", {"variants": {f"part={part}": {"model": tex(f"roof_icicle_{texture}")} for part, texture in enumerate(("tip", "frustum", "base"))}})

    turn = {"north": 0, "east": 90, "south": 180, "west": 270}
    for name in ("cooler", "heater"):
        for suffix in ("", "_on"):
            model(f"block/{name}{suffix}", {"parent": "minecraft:block/orientable", "textures": {
                "front": tex(f"{name}_front{suffix}"), "side": tex(f"{name}_side"), "top": tex(f"{name}_top")}})
        state(name, {"variants": {f"facing={f},lit={str(lit).lower()}": {"model": tex(name + ("_on" if lit else "")), **({"y": y} if y else {})}
                                  for f, y in turn.items() for lit in (False, True)}})
        item(name, plain(f"block/{name}"))


def flat(name):
    model(f"item/{name}", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}"}})


def worn_hat():
    """The hat on a head, which fills 1.6 to 14.4 in every direction. The brim ends well above the eyes."""
    def box(low, high, side, top):
        faces = {f: {"uv": side, "texture": "#hat"} for f in ("north", "south", "east", "west")}
        faces |= {f: {"uv": top, "texture": "#hat"} for f in ("up", "down")}
        return {"from": low, "to": high, "faces": faces}

    model("item/straw_hat_worn", {"textures": {"hat": f"{MOD}:item/straw_hat_worn", "particle": f"{MOD}:item/straw_hat_worn"}, "elements": [
        box([-3.6, 11, -3.6], [19.6, 12, 19.6], [0, 0, 13, 0.5], [0, 0, 13, 13]),
        box([0.4, 12, 0.4], [15.6, 14, 15.6], [0, 14, 9, 16], [1, 1, 10, 10]),
        box([0.6, 14, 0.6], [15.4, 17, 15.4], [1, 1, 10, 3], [1, 1, 10, 10]),
        box([2.2, 17, 2.2], [13.8, 18.4, 13.8], [1, 3, 8, 4], [2, 2, 9, 9])]})


def items():
    seasons = ["spring", "summer", "autumn", "winter"]
    for name in ["straw_hat", "water_flask", "water_flask_empty", "freezing_bag", "freezing_bag_thawed"] + [f"season_calendar_{s}" for s in seasons]:
        flat(name)
    item("straw_hat", {"type": "minecraft:select", "property": "minecraft:display_context", "cases": [
        {"when": "head", "model": plain("item/straw_hat_worn")}], "fallback": plain("item/straw_hat")})
    worn_hat()
    item("water_flask", {"type": "minecraft:condition", "property": "minecraft:has_component", "component": f"{MOD}:sips",
                         "on_true": plain("item/water_flask"), "on_false": plain("item/water_flask_empty")})
    item("freezing_bag", {"type": "minecraft:condition", "property": f"{MOD}:frozen",
                          "on_true": plain("item/freezing_bag"), "on_false": plain("item/freezing_bag_thawed")})
    item("season_calendar", {"type": "minecraft:range_dispatch", "property": f"{MOD}:season", "fallback": plain("item/season_calendar_spring"),
                             "entries": [{"threshold": float(i), "model": plain(f"item/season_calendar_{s}")} for i, s in enumerate(seasons)]})


def sounds():
    def event(name, volume=1.0, pitch=1.0):
        return {"name": f"minecraft:{name}", "type": "event", "volume": volume, "pitch": pitch}

    table = {
        "avalanche": [event("entity.lightning_bolt.thunder", 0.5, 0.5), event("entity.ravager.step", 1.0, 0.5)],
        "roof_creak": [event("entity.creaking.sway", 1.0, 0.7), event("entity.creaking.twitch", 1.0, 0.7), event("block.wooden_door.open", 0.7, 0.5)],
        "roof_collapse": [event("entity.zombie.break_wooden_door", 0.8, 0.7)],
        "ice_crack": [event("block.brittle_ice.crack", 1.0, 0.9)],
        "ice_break": [event("block.glass.break", 1.0, 0.8)],
        "blizzard": [event("item.elytra.flying", 0.5, 0.6)],
        "heartbeat": [event("entity.warden.heartbeat", 0.8, 1.0)],
    }
    write(f"assets/{MOD}/sounds.json", {name: {"subtitle": f"subtitles.{MOD}.{name}", "sounds": entries} for name, entries in table.items()})


# ---------------------------------------------------------------- check against the game

def check():
    known = {
        "block": {n[:-5] for n in os.listdir(os.path.join(GAME, "assets/minecraft/blockstates"))},
        "item": {n[:-5] for n in os.listdir(os.path.join(GAME, "assets/minecraft/items"))},
        "worldgen/biome": {n[:-5] for n in os.listdir(os.path.join(GAME, "data/minecraft/worldgen/biome"))},
    }
    bad = []
    for base, _, files in os.walk(os.path.join(OUT, "data")):
        for name in files:
            path = os.path.join(base, name)
            relative = os.path.relpath(path, OUT).replace("\\", "/")
            if "/tags/" not in relative:
                continue
            kind = relative.split("/tags/")[1]
            kind = "worldgen/biome" if kind.startswith("worldgen/biome") else kind.split("/")[0]
            for value in json.load(open(path, encoding="utf-8"))["values"]:
                if isinstance(value, dict):
                    continue
                if value.startswith("#minecraft:"):
                    if not os.path.exists(os.path.join(GAME, "data/minecraft/tags", kind, value[11:] + ".json")):
                        bad.append(f"{relative}: {value}")
                elif value.startswith("minecraft:") and kind in known and value[10:] not in known[kind]:
                    bad.append(f"{relative}: {value}")
    print("\n".join(bad) or "All vanilla names exist.")
    return not bad


if __name__ == "__main__":
    for old in (f"data/{MOD}/tags", f"data/{MOD}/recipe", f"data/{MOD}/loot_table", f"data/{MOD}/advancement", "data/minecraft/tags",
                f"assets/{MOD}/models", f"assets/{MOD}/blockstates", f"assets/{MOD}/items"):
        shutil.rmtree(os.path.join(OUT, old), ignore_errors=True)
    tags()
    recipes()
    loot_tables()
    damage_types()
    blocks()
    items()
    sounds()
    if "--check" in sys.argv and not check():
        sys.exit(1)

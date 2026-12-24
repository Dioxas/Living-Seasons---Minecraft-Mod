"""Draws every texture of Living Seasons from explicit pixel maps and named palettes.

Run:  python tools/textures/generate_textures.py
Out:  src/main/resources/assets/living_seasons/textures, the icon, and contact sheets in build/contact-sheets.
Nothing here is copied from Minecraft. Vanilla textures are only referenced by id in the models.
"""
import json
import math
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/living_seasons"
OUT = ASSETS / "textures"
SHEETS = ROOT / "build/contact-sheets"
made = {}


def rgb(code, alpha=255):
    code = code.lstrip("#")
    return tuple(int(code[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def palette(text, alpha=255):
    return [rgb(c, alpha) for c in text.split()]


def save(path, image, meta=None):
    file = OUT / (path + ".png")
    file.parent.mkdir(parents=True, exist_ok=True)
    image.save(file, optimize=True)
    if meta:
        (OUT / (path + ".png.mcmeta")).write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8", newline="\n")
    made[path] = image
    return image


def canvas(w=16, h=16, colour=(0, 0, 0, 0)):
    return Image.new("RGBA", (w, h), colour)


def paint(rows, colours, image=None, at=(0, 0), wrap=False):
    """Draws a pixel map. Every character is a key of colours; anything else stays as it is."""
    if isinstance(rows, str):
        rows = [r for r in rows.split("\n") if r.strip()]
    image = image or canvas(max(map(len, rows)), len(rows))
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            if key in colours:
                px, py = at[0] + x, at[1] + y
                if wrap:
                    px, py = px % image.width, py % image.height
                if 0 <= px < image.width and 0 <= py < image.height:
                    image.putpixel((px, py), colours[key])
    return image


def keys(colours, names):
    return dict(zip(names, colours))


# ---------------------------------------------------------------- leaf piles

# Single leaves in different directions: 1 vein or shadow, 2 body, 3 lit half, 4 light edge.
LEAVES = [
    ["..34", ".332", "332.", "21.."],
    ["43..", "2433", ".223", "..12"],
    [".4..", "332.", "322.", ".1.."],
    [".443", "3322", ".21."],
    ["343.", ".332", "..21"],
    ["..4.", ".332", "1322", "..2."],
]
# x, y, leaf: laid from the bottom of the pile to the top.
PILE_A = [(0, 1, 2), (4, 0, 3), (8, 2, 0), (12, 0, 5), (2, 5, 4), (6, 4, 1), (11, 5, 3), (14, 6, 0), (0, 9, 0), (4, 8, 5), (8, 8, 2), (12, 10, 1),
          (2, 13, 3), (6, 12, 0), (10, 13, 4), (15, 13, 2), (9, 5, 5), (3, 2, 1), (13, 3, 4), (5, 14, 4), (0, 6, 5), (10, 10, 0)]
PILE_B = [(1, 0, 4), (6, 1, 5), (10, 0, 1), (14, 2, 3), (0, 4, 0), (4, 5, 2), (8, 4, 3), (12, 6, 5), (2, 8, 1), (7, 8, 4), (11, 9, 0), (15, 9, 2),
          (0, 12, 3), (4, 12, 5), (8, 12, 1), (13, 13, 0), (5, 3, 0), (10, 5, 2), (1, 10, 2), (6, 14, 3), (12, 3, 4), (9, 10, 5)]
LEAF_COLOURS = {
    "orange": palette("#5C2A0E #8F4314 #C2621B #E08A2C #F2B24A"),
    "red": palette("#4A1512 #7A231A #A93A22 #CC5B33"),
    "yellow": palette("#6B4A12 #A37A1C #D1A72C #EBCB55"),
    "brown": palette("#33200F #54371B #77512B #9A7142"),
}


def leaf_pile(colours, layout):
    image = canvas(colour=colours[0])
    light = colours[4] if len(colours) > 4 else colours[3]
    # A lower layer of leaves in shade, so only small gaps stay dark.
    for x, y, kind in layout:
        paint(LEAVES[(kind + 3) % 6], {"1": colours[0], "2": colours[1], "3": colours[1], "4": colours[1]}, image, (x + 6, y + 3), True)
    for number, (x, y, kind) in enumerate(layout):
        shape = LEAVES[kind]
        paint([row.translate(str.maketrans("1234", "ssss")) for row in shape], {"s": colours[0]}, image, (x + 1, y + 1), True)
        # Every third leaf lies deeper and is one tone darker, which keeps the pile from looking flat.
        deep = number % 3 == 0
        tones = {"1": colours[1], "2": colours[1] if deep else colours[2], "3": colours[2] if deep else colours[3], "4": colours[3] if deep else light}
        if len(colours) == 4:
            tones["1"] = colours[0] if deep else colours[1]
        paint(shape, tones, image, (x, y), True)
    return image


for name, colours in LEAF_COLOURS.items():
    save(f"block/leaf_pile_{name}", leaf_pile(colours, PILE_A))
    save(f"block/leaf_pile_{name}_2", leaf_pile(colours, PILE_B))

# ---------------------------------------------------------------- ice

THIN = """
................
..b.........aa..
.b.........a....
b.........a.....
.........c......
...a....c.......
..a....c........
.a..........b...
...........b....
....aa....b.....
...a............
..c...........a.
.c.......b...a..
c.......b...a...
.......b........
................
"""
save("block/thin_ice", paint(THIN, {"a": rgb("DDF3FA", 140), "b": rgb("DDF3FA", 130), "c": rgb("FFFFFF", 165)}, canvas(colour=rgb("BFE3F2", 112))))

LAKE = """
2222111222222222
2211111122223322
2111221112233332
2112332112222322
1122332211222221
1222222221112211
2222222222111112
2333222222211122
2233332224222222
2222333342222222
2222223432221122
1122224233221112
1112242222332111
2111222222233222
2221122233222222
2222111233222222
"""
BUBBLES = """
................
................
.........4......
................
...4............
..........4.....
................
................
.....4..........
............4...
...4............
................
.......4........
..............4.
................
.4..............
"""
lake = paint(LAKE, keys(palette("7FB4DB 9CC9E8 C4E3F4 F0FAFF", 192), "1234"))
save("block/lake_ice", paint(BUBBLES, {"4": rgb("F0FAFF", 205)}, lake))

CRACKS = [
    [[(8, 8), (6, 6), (6, 4)], [(8, 8), (11, 9), (12, 11)], [(8, 8), (7, 11)]],
    [[(8, 8), (6, 6), (6, 3), (4, 1)], [(8, 8), (11, 9), (13, 12), (13, 14)], [(8, 8), (7, 11), (4, 13)], [(8, 8), (11, 5), (13, 4)],
     [(6, 6), (3, 7), (2, 9)]],
    [[(8, 8), (6, 6), (6, 3), (4, 0)], [(8, 8), (11, 9), (13, 12), (13, 15)], [(8, 8), (7, 11), (4, 13), (3, 15)], [(8, 8), (11, 5), (15, 3)],
     [(6, 6), (3, 7), (0, 10)], [(11, 9), (15, 8)], [(6, 3), (9, 0)], [(7, 11), (9, 15)], [(3, 7), (0, 4)], [(4, 13), (0, 14)], [(13, 12), (15, 12)]],
]
for number, lines in enumerate(CRACKS, 1):
    image = canvas()
    draw = ImageDraw.Draw(image)
    for line in lines:
        draw.line([(x + 1, y) for x, y in line], fill=rgb("A9D3EA", 230))
    for line in lines:
        draw.line(line, fill=rgb("FFFFFF", 255))
    save(f"block/ice_crack_{number}", image)

# ---------------------------------------------------------------- ground

SCORCHED = """
1121111221112211
1221131121111121
2211131111211111
2111211113112411
1112211213112211
1411111213111112
1111221111122111
2113111111221131
2213112511111131
1213122111411231
1111111122111121
1121111221113111
1221141111113112
2211111131112122
1112111131511221
1112211121111211
"""
SCORCH = keys(palette("1B1715 2B2421 40352F 6E655E 8C3B1A"), "12345")
top = canvas(colour=SCORCH["2"])
paint(SCORCHED.replace("1", "a").replace("2", "b"), {"a": SCORCH["2"], "b": SCORCH["1"], "3": SCORCH["3"], "4": SCORCH["4"], "5": SCORCH["5"]}, top)
paint(["3", "3"], SCORCH, top, (12, 13))
paint(["34"], SCORCH, top, (6, 6))
paint(["5"], SCORCH, top, (3, 8))
save("block/scorched_grass_top", top)

FRINGE = """
2223222212232222
1222212322222132
2212222122322212
1122.2211222.121
.21...12.12...1.
.1.....1..1.....
"""
save("block/scorched_grass_side", paint(FRINGE, SCORCH, canvas()))

SOGGY = """
2233222211222332
2332211112222322
2222113312224222
1222133322244221
1122233222422211
2112222224422112
2211222242222133
3322224422211333
3322222222113322
2222115221122222
2221155522222442
2422115222224422
2442111222334222
2244222233332211
1224422233222111
1122222222222112
"""
SOG = keys(palette("2E241B 45362A 5C4A38 56683A 8FA3A8"), "12345")
top = paint(SOGGY, SOG)
paint(["55"], SOG, top, (13, 5))
paint(["5"], SOG, top, (3, 5))
save("block/soggy_ground_top", top)
SOGGY_SIDE = """
2242222422222422
2442224422242442
2222242222422222
1122222112222211
2211222221122222
2233222222233222
2333321122223322
2222211122222221
1222222222112211
1122233222111222
2222333322222222
2112222222223322
2111222211223332
2222222111222222
2332211222222112
2233222222221112
"""
side = paint(SOGGY_SIDE, SOG)
paint(["5", "5"], SOG, side, (4, 6))
paint(["5"], SOG, side, (11, 10))
save("block/soggy_ground_side", side)

# ---------------------------------------------------------------- machines

IRON = keys(palette("7F7F7F A8A8A8 D8D8D8 F0F0F0"), "1234")
CASING = """
4444444444444443
4333333333333332
4313333333333132
4333333333333332
4333333333333332
4333333333333332
4333333333333332
4333333333333332
4333333333333332
4333333333333332
4333333333333332
4333333333333332
4333333333333332
4313333333333132
4333333333333332
3222222222222221
"""


def casing():
    return paint(CASING, IRON)


side = casing()
# Two pressed ribs on the side, a round duct on top.
for y in (5, 9):
    paint(["2222222222", "4444444444"], IRON, side, (3, y))
save("block/cooler_side", side)
save("block/heater_side", side.copy())
DUCT = """
..222222..
.21111114.
2111111114
2112112114
2111111114
2111111114
2112112114
2111111114
.21111114.
..444444..
"""
DARK = keys(palette("3A3D42 55595F"), "ab")
for name, tint in (("cooler", "4A9BD1"), ("heater", "A8321C")):
    top = casing()
    paint(DUCT, {"2": IRON["1"], "4": IRON["4"], "1": DARK["a"]}, top, (3, 3))
    for x, y in ((6, 6), (9, 6), (6, 9), (9, 9)):
        paint(["xx"], {"x": rgb(tint)}, top, (x if x == 6 else 8, y))
    save(f"block/{name}_top", top)

COLD = keys(palette("4A9BD1 8FD3F2 E6F8FF"), "567")
HOT = keys(palette("5A1A14 A8321C E8651E FFB53D"), "5678")
FRAME = """
1111111111
1........2
1........2
1........2
1........2
1........2
1........2
1........2
1........2
2222222224
"""


def machine_front(fill):
    image = casing()
    paint(FRAME, IRON, image, (3, 3))
    paint(fill, {**IRON, **DARK, **COLD}, image, (4, 4))
    return image


VENT_OFF = ["aaaaaaaa", "33333333", "11111111", "aaaaaaaa", "33333333", "11111111", "aaaaaaaa", "33333333"]
cooler = machine_front(VENT_OFF)
FROST_CORNERS = [((2, 2), ["676", "76.", "6.."]), ((11, 2), ["676", ".67", "..6"]), ((2, 11), ["6..", "76.", "676"]), ((11, 11), ["..6", ".67", "676"])]
for at, rows in FROST_CORNERS:
    paint(rows, COLD, cooler, at)
save("block/cooler_front", cooler)

GLOW = [
    ["56555655", "33333333", "11111111", "55655565", "33333333", "11111111", "65556555", "33333333"],
    ["55655565", "33333333", "11111111", "56555655", "33333333", "11111111", "55565556", "33333333"],
    ["55566556", "33333333", "11111111", "65556555", "33333333", "11111111", "55655565", "33333333"],
    ["65556555", "33333333", "11111111", "55566556", "33333333", "11111111", "56555655", "33333333"],
]
SHIMMER = [[(3, 2), (13, 12)], [(12, 3), (2, 12)], [(2, 3), (11, 13)], [(13, 2), (4, 13)]]
strip = canvas(16, 64)
for number, rows in enumerate(GLOW):
    frame = machine_front(rows)
    for at, corner in FROST_CORNERS:
        paint(corner, COLD, frame, at)
    for x, y in SHIMMER[number]:
        frame.putpixel((x, y), rgb("FFFFFF"))
    strip.paste(frame, (0, number * 16))
save("block/cooler_front_on", strip, {"animation": {"frametime": 6}})

# The heater shows netherrack behind an upright grille.
ROCK = ["55655565", "56555655", "55556555", "65565556", "55655655", "55565555", "65555565", "56556555"]
heater = machine_front(["........"] * 8)
paint(ROCK, {"5": rgb("5A1A14"), "6": rgb("7A2A20")}, heater, (4, 4))
BARS = [".32..32."] * 8
paint(BARS, {"3": IRON["2"], "2": IRON["1"]}, heater, (4, 4))
save("block/heater_front", heater)
COILS = [
    ["66766676", "67877787", "77787778", "66766676", "67778777", "78777877", "66766676", "56656665"],
    ["66676667", "77877778", "78777877", "66676667", "77787778", "67877787", "66676667", "65665666"],
    ["76667666", "78777877", "67877787", "76667666", "77877778", "77787778", "76667666", "66566656"],
    ["67666766", "77787778", "77877778", "67666766", "78777877", "67778777", "67666766", "56665665"],
]
strip = canvas(16, 64)
for number, rows in enumerate(COILS):
    frame = machine_front(["........"] * 8)
    paint(rows, HOT, frame, (4, 4))
    paint(BARS, {"3": IRON["2"], "2": IRON["1"]}, frame, (4, 4))
    strip.paste(frame, (0, number * 16))
save("block/heater_front_on", strip, {"animation": {"frametime": 4, "frames": [0, 1, 2, 1, 3, 0, 2, 3]}})

# ---------------------------------------------------------------- leaves of the seasons

TWIG = keys(palette("3E2D1E 5D4630 7C6143"), "123")
TWIGS = """
.2..........3...
..2........3....
..23......3..2..
...2..3..2..2...
3..12.2.2..2....
.3..1222..12...3
..2..112.12...3.
...2..1122..23..
....2..12..2....
33..12.12.12....
..22.1221122....
....2.112...2...
.3...112.....23.
..2.12.2......23
...22...2.......
..2......3......
"""
twigs = paint(TWIGS, TWIG)
save("block/leaves_twigs", twigs)
buds = twigs.copy()
BUD = keys(palette("8CC152 B9E07A"), "ab")
for x, y in ((0, 0), (12, 0), (3, 2), (13, 2), (6, 3), (0, 4), (10, 5), (14, 5), (2, 7), (12, 7), (4, 9), (0, 9), (12, 11), (6, 12), (1, 12), (14, 13), (2, 15), (9, 14)):
    paint(["ba", "a."] if (x + y) % 2 else ["b.", "ab"], BUD, buds, (x, y), True)
save("block/leaves_buds", buds)
# Grey, because each kind of tree brings its own colour. Clusters with holes that show the twigs behind.
SPARSE = """
.34...........23
3433..34....2343
.232.2343...3432
..2...3322...21.
......221.......
34..............
232....34...343.
.2....2343.33432
......3332..232.
..34...22....2..
.3432...........
233322.....34...
.2221....23433..
..2...34..3322..
.....2343..21...
......232.......
"""
GREY = keys(palette("5E5E5E 7C7C7C 9E9E9E BCBCBC"), "1234")
save("block/leaves_sparse", paint(SPARSE, GREY))
FLOWER = [".b.", "bcb", ".b."]
FLOWERS = [(0, 1), (4, 0), (10, 1), (13, 4), (6, 4), (2, 6), (9, 7), (14, 9), (5, 9), (1, 11), (11, 12), (7, 13), (3, 14)]
for name, colours in (("leaves_blossom", palette("E79ABF F7C6DC FFF0F6")), ("leaves_blossom_white", palette("D9DCE6 F5F6FA F4DC8A"))):
    image = canvas()
    for number, (x, y) in enumerate(FLOWERS):
        paint([".a.", "aba", ".a."] if number % 3 == 2 else FLOWER, keys(colours, "abc"), image, (x, y), True)
        paint(["a"], keys(colours, "abc"), image, (x + 1, y + 2), True)
    save("block/" + name, image)

# ---------------------------------------------------------------- items

STRAW = keys(palette("8A6A1F B8922F DDBB50 F3DC86"), "1234") | {"r": rgb("A3302A"), "R": rgb("7C1F1F"), "o": rgb("5E4714")}
save("item/straw_hat", paint("""
................
................
.....oooooo.....
....o434343o....
...o43232323o...
...o34343432o...
...o23232321o...
...orrrrrrrRo...
..oorrrrrrRRoo..
.o434343434332o.
o43232323232321o
o32343434343212o
.oo2123212121oo.
...ooooooooooo..
................
................
""", STRAW))
# Texture of the worn hat: weave on the left, red band at the bottom right.
weave = canvas(32, 32)
for y in range(32):
    for x in range(32):
        zig = (x + (y if y % 4 < 2 else -y)) % 4
        weave.putpixel((x, y), STRAW["4321"[zig] if y % 2 == 0 else "3232"[zig]])
for x in range(32):
    for y in range(28, 32):
        weave.putpixel((x, y), STRAW["r" if y < 31 else "R"])
draw = ImageDraw.Draw(weave)
draw.rectangle((0, 0, 25, 25), outline=STRAW["1"])
save("item/straw_hat_worn", weave)

LEATHER = keys(palette("4A2C17 6F4526 9A653A C48A56"), "1234")
FLASK = """
................
......1cc1......
.....1kKK1......
..11..1ww1......
.1..1.1331......
.1...1144311....
..1.144333221...
...14433332221..
..1443s333s221..
..143333332221..
..143s3333s211..
..133333322211..
..1323s33s2211..
...1222222211...
....11111111....
................
"""
CORK = {"c": rgb("C9A46A"), "k": rgb("A98249"), "K": rgb("8A6838"), "s": LEATHER["1"]}
save("item/water_flask", paint(FLASK, {**LEATHER, **CORK, "w": rgb("3F76E4")}))
paint(["b"], {"b": rgb("7FA8F5")}, made["item/water_flask"], (7, 3))
paint(["ab", ".a"], {"a": rgb("3F76E4"), "b": rgb("7FA8F5")}, made["item/water_flask"], (7, 4))
save("item/water_flask", made["item/water_flask"])
save("item/water_flask_empty", paint(FLASK.replace("cc", "..").replace("1kKK1", ".1..1").replace("1ww1", "1221"), {**LEATHER, **CORK}))

BAG = """
................
.....1..1.......
....141141......
.....1331.......
....1rRRr1......
.....1221.......
....143221......
...14433221.....
..1443332221....
..1433332221....
.143333322211...
.143333222211...
.133332222211...
..1222222211....
...11111111.....
................
"""
ROPE = {"r": rgb("D8C08A"), "R": rgb("A98C55")}
ICE = keys(palette("3F7FB0 6FB7E0 9ED2EE B5E2F5 FFFFFF"), "12345")
frozen = paint(BAG, {"1": rgb("35566E"), "2": rgb("5C8DAE"), "3": rgb("6FB7E0"), "4": rgb("B5E2F5"), **ROPE})
paint(["5.5", ".5.", "5.5"], ICE, frozen, (3, 9))
paint([".5.", "545", ".5."], ICE, frozen, (7, 8))
paint(["5"], ICE, frozen, (6, 12))
paint(["4"], ICE, frozen, (9, 11))
paint(["..5", ".4.", "..4", ".5."], ICE, frozen, (12, 1))
paint(["5.", ".4"], ICE, frozen, (13, 6))
save("item/freezing_bag", frozen)
LIMP = """
................
................
................
....1...11......
...1411441......
....13331.......
...1rRRRr1......
....12221.......
...1433221......
..143332221.....
.14333322221....
1433333222211...
13332322232211..
12222222222221..
.111111111111...
..b....b...b....
"""
save("item/freezing_bag_thawed", paint(LIMP, {**LEATHER, **ROPE, "b": rgb("7FA8F5")}))

SHEET = """
.......s........
......s.s.......
.....s...s......
..hhhhhhhhhhhH..
..hwhhwhhwhhwH..
..HHHHHHHHHHHH..
..pppppppppppP..
..pppppppppppP..
..pppppppppppP..
..pppppppppppP..
..pppppppppppP..
..pppppppppppP..
..pppppppppppP..
..pppppppppqqP..
..PPPPPPPPPqP...
................
"""
PAPER = {"s": rgb("8A7355"), "h": rgb("B3342B"), "H": rgb("8A241F"), "w": rgb("F2E9D0"), "p": rgb("F2E9D0"), "P": rgb("D9CDB0"), "q": rgb("C4B48E")}
PICTURES = {
    "spring": ([".a.a.", "abbba", ".bcb.", "abbba", ".aga.", "..g.."], {"a": rgb("E79ABF"), "b": rgb("F7C6DC"), "c": rgb("EBCB55"), "g": rgb("5BA043")}),
    "summer": (["a..a..a", ".abbba.", ".bccba.", "abccbba", ".abbba.", "a..a..a"], {"a": rgb("F0932B"), "b": rgb("F5C33B"), "c": rgb("FBE68A")}),
    "autumn": (["....ab", "..abbc", ".abbcb", ".bbcba", ".bcbb.", "dcaa..", "d....."], {"a": rgb("C2621B"), "b": rgb("E08A2C"), "c": rgb("8F4314"), "d": rgb("5C2A0E")}),
    "winter": (["a..b..a", ".a.b.a.", "..aba..", "bbbcbbb", "..aba..", ".a.b.a.", "a..b..a"], {"a": rgb("6FB7E0"), "b": rgb("4A9BD1"), "c": rgb("2F6FA8")}),
}
for season, (rows, colours) in PICTURES.items():
    image = paint(SHEET, PAPER)
    save(f"item/season_calendar_{season}", paint(rows, colours, image, (8 - (len(rows[0]) + 1) // 2, 7)))

# ---------------------------------------------------------------- interface

GLASS = """
...ooooo...
..oggggGo..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
..og...Gotl
..og...Go..
.oog...Goo.
og.......Go
og.......Go
o.........o
o.........o
o.........o
oG.......Go
.oG.....Go.
..oo...oo..
....ooo....
"""
glass = paint(GLASS, {"o": rgb("26282E"), "g": rgb("F4FBFF", 200), "G": rgb("9FB4C2", 190), "t": rgb("26282E"), "l": rgb("26282E", 150)})
paint(["w", "w", "w", "w", "w"], {"w": rgb("FFFFFF", 150)}, glass, (4, 5))
paint(["ww", "w."], {"w": rgb("FFFFFF", 170)}, glass, (3, 24))
save("gui/thermometer", glass)

page = canvas(64, 64, rgb("F2E9D0"))
draw = ImageDraw.Draw(page)
draw.rectangle((0, 0, 63, 63), outline=rgb("26201A"))
draw.rectangle((1, 1, 62, 62), outline=rgb("FFFFFF"))
draw.line((2, 62, 62, 62), fill=rgb("8B7B5C"))
draw.line((62, 2, 62, 62), fill=rgb("8B7B5C"))
draw.rectangle((2, 2, 61, 61), outline=rgb("D9CDB0"))
draw.rectangle((3, 3, 60, 60), outline=rgb("C4B48E"))
draw.rectangle((4, 4, 59, 59), outline=rgb("E6DABB"))
for x, y, w in ((12, 14, 3), (40, 10, 2), (27, 30, 4), (50, 41, 3), (15, 48, 2), (36, 52, 3), (20, 22, 1), (47, 25, 1), (9, 36, 2), (33, 41, 1)):
    draw.line((x, y, x + w, y), fill=rgb("ECE1C4"))
save("gui/calendar", page)

save("gui/sprites/icon/seasons", paint("""
......ooo.......
....oopPpoggo...
...opPppPoGggo..
..opppPpogggGgo.
..opPppPoggGggo.
.oppPpppoGgggggo
.oPppPppogggGggo
.oooooooooooooo.
.orRrrRrow..w.wo
.oRrrRrrotwttw.o
..orRrrRo.tt.wo.
..orrRrrowt.tto.
...ooootTo.too..
......otTo......
.....ottTTo.....
.....ooooooo....
""", {"o": rgb("2E2018"), "p": rgb("E79ABF"), "P": rgb("F7C6DC"), "g": rgb("5BA043"), "G": rgb("8CC152"), "r": rgb("C2621B"), "R": rgb("E08A2C"),
      "w": rgb("F5F6FA"), "t": rgb("5D4630"), "T": rgb("7C6143"), ".": (0, 0, 0, 0)}))


save("gui/sprites/icon/reset", paint("""
...#........
..##........
.########...
###########.
.########.##
..##.....##.
...#......##
..........##
.#........##
.##......##.
..########..
...######...
""", {"#": rgb("FFFFFF")}))


def ridge(x, waves):
    return sum(a * math.sin(x / l + p) for a, l, p in waves)


def season_picture(season):
    """A small landscape, 236 by 40 pixels, in flat colours."""
    w, h = 236, 40
    skies = {"spring": "A9D8EE C4E6F2 DDF1F3", "summer": "6FB8E8 8FCBEE B4DDF2", "autumn": "E2B27C EBC797 F3DDB9", "winter": "8FA9C4 AEC3D6 CEDCE6"}
    far = {"spring": "8DBB86", "summer": "7FB36A", "autumn": "B98A50", "winter": "DCE7EF"}
    near = {"spring": "6FAE4B 5E9A3E", "summer": "8FAE45 7B983A", "autumn": "A38645 8C7038", "winter": "F3F7FA DDE8F0"}
    image = canvas(w, h, rgb(skies[season].split()[0]))
    draw = ImageDraw.Draw(image)
    bands = palette(skies[season])
    draw.rectangle((0, 10, w, h), fill=bands[1])
    draw.rectangle((0, 19, w, h), fill=bands[2])
    sun = {"spring": ("FFF3B0", 200, 9, 4), "summer": ("FFE98A", 196, 10, 6), "autumn": ("F8D38A", 206, 16, 5), "winter": ("F3F0E2", 204, 13, 4)}[season]
    draw.ellipse((sun[1] - sun[3], sun[2] - sun[3], sun[1] + sun[3], sun[2] + sun[3]), fill=rgb(sun[0]))
    for x, y, l in ((20, 7, 16), (26, 5, 9), (88, 11, 22), (95, 9, 10), (150, 6, 14), (154, 4, 7)):
        draw.rectangle((x, y, x + l, y + 1), fill=rgb("FFFFFF" if season != "autumn" else "F9E9CF"))
    for x in range(w):
        top = round(23 + ridge(x, ((4, 23, 1), (2.5, 9, 2))))
        draw.line((x, top, x, h), fill=rgb(far[season]))
        if season == "winter" or season != "winter" and top < 19:
            draw.line((x, top, x, top + 1), fill=rgb("FFFFFF" if season == "winter" else far[season]))
    tones = palette(near[season])
    for x in range(w):
        top = round(32 + ridge(x, ((2.2, 31, 0), (1, 11, 4))))
        draw.line((x, top, x, h), fill=tones[0])
        draw.line((x, top + 4 + (x // 3) % 2, x, h), fill=tones[1])
    crowns = {"spring": [palette("C77CA4 E79ABF F7C6DC"), palette("5E9A3E 7DBB4A A6D86A")], "summer": [palette("3F7A2E 559A3B 74B84C"), palette("467F2C 5E9F38 83BE4E")],
              "autumn": [palette("8F4314 C2621B E08A2C"), palette("A37A1C D1A72C EBCB55")], "winter": [None, None]}[season]
    crown = ["...2233...", ".22233332.", "2222333322", "1222222332", "1122222221", ".11122211.", "...1111..."]
    for number, x in enumerate((6, 33, 52, 84, 112, 129, 161, 183, 217)):
        ground = round(32 + ridge(x + 5, ((2.2, 31, 0), (1, 11, 4)))) + 1
        trunk = palette("4A3524 6B4E35")
        draw.rectangle((x + 4, ground - 6, x + 5, ground), fill=trunk[0])
        draw.line((x + 5, ground - 6, x + 5, ground), fill=trunk[1])
        if season == "winter":
            for line in (((4, -6), (1, -10)), ((5, -6), (8, -11)), ((4, -8), (4, -12)), ((2, -9), (0, -9)), ((7, -9), (9, -8))):
                draw.line([(x + a, ground + b) for a, b in line], fill=trunk[0])
            for a, b in ((1, -11), (8, -12), (4, -13), (0, -10), (9, -9)):
                draw.point((x + a, ground + b), fill=rgb("FFFFFF"))
        else:
            paint(crown, keys(crowns[number % 2], "123"), image, (x, ground - 12))
    specks = {"spring": "F7C6DC FFF0F6", "summer": "F5C33B FBE68A", "autumn": "C2621B E08A2C", "winter": "FFFFFF FFFFFF"}[season].split()
    for i in range(46 if season == "winter" else 30):
        x = (i * 53 + 11) % w
        y = (i * 17 + 5) % h if season in ("winter", "autumn") else 35 + (i * 7) % 5
        draw.point((x, y), fill=rgb(specks[i % 2]))
    draw.rectangle((0, h - 1, w, h - 1), fill=rgb("C4B48E"))
    return image


for season in ("spring", "summer", "autumn", "winter"):
    save(f"gui/calendar_{season}", season_picture(season))

# ---------------------------------------------------------------- full-screen overlays

frost = canvas(320, 180)
draw = ImageDraw.Draw(frost)


def edge_distance(x, y):
    return min(x, y, 319 - x, 179 - y)


for y in range(180):
    for x in range(320):
        d = edge_distance(x, y)
        reach = 9 + 4 * math.sin(x / 13 + y / 17) + 3 * math.sin(x / 5.3 - y / 7.1)
        if d < reach:
            step = int((1 - d / reach) * 4)
            frost.putpixel((x, y), rgb("CFE9F7", 40 + step * 38))


def crystal(x, y, angle, length, depth):
    """A fern of ice that grows inwards from the edge."""
    for i in range(int(length)):
        px, py = x + math.cos(angle) * i, y + math.sin(angle) * i
        fade = 1 - i / length
        if 0 <= px < 320 and 0 <= py < 180:
            old = frost.getpixel((int(px), int(py)))[3]
            frost.putpixel((int(px), int(py)), rgb("F2FBFF" if depth == 0 else "D8EEFA", max(old, int(70 + 150 * fade))))
        if depth < 2 and i % 5 == 3:
            for turn in (-1, 1):
                crystal(px, py, angle + turn * 1.05, (length - i) * 0.42, depth + 1)


for i in range(26):
    x = i * 320 / 26 + (i * 7) % 9
    crystal(x, 0, math.pi / 2 + ((i * 37) % 11 - 5) / 16, 14 + (i * 13) % 17, 0)
    crystal(319 - x, 179, -math.pi / 2 + ((i * 29) % 11 - 5) / 16, 14 + (i * 11) % 17, 0)
for i in range(14):
    y = i * 180 / 14 + (i * 5) % 7
    crystal(0, y, ((i * 23) % 11 - 5) / 16, 18 + (i * 13) % 19, 0)
    crystal(319, 179 - y, math.pi + ((i * 31) % 11 - 5) / 16, 18 + (i * 17) % 19, 0)
for number, (x, y, angle) in enumerate(((0, 0, 0.6), (319, 0, math.pi - 0.6), (0, 179, -0.6), (319, 179, math.pi + 0.6))):
    for spread in (-0.35, 0, 0.35):
        crystal(x, y, angle + spread, 48 - abs(spread) * 30, 0)
save("misc/frost", frost)

tunnel = canvas(256, 144)
for y in range(144):
    for x in range(256):
        r = math.hypot((x - 127.5) / 128, (y - 71.5) / 72)
        t = min(1, max(0, (r - 0.45) / 0.8))
        tunnel.putpixel((x, y), (8, 4, 4, int(235 * t * t * (3 - 2 * t))))
save("misc/tunnel_vision", tunnel)

grain = canvas(128, 128)
state = 20251
for y in range(128):
    for x in range(128):
        state = (state * 1103515245 + 12345) & 0x7FFFFFFF
        v = (state >> 16) & 255
        shade = 235 if v & 1 else 20
        grain.putpixel((x, y), (shade, shade, shade, 0 if v < 120 else (v - 100) // 2))
save("misc/grain", grain)

# ---------------------------------------------------------------- particles

LEAF_FRAMES = [["...34...", "..3332..", ".33322..", ".3222...", ".12.....", "1......."], [".34.....", ".3334...", "..23332.", "...2221.", "......1."],
               ["...4....", "..332...", ".33322..", "..322...", "...1....", "...1...."]]
particles = {}
for name, colours in LEAF_COLOURS.items():
    tones = {"1": colours[0], "2": colours[1], "3": colours[2], "4": colours[3]}
    for number, rows in enumerate(LEAF_FRAMES):
        save(f"particle/leaf_{name}_{number}", paint(rows, tones, canvas(8, 8), (0, 1)))
    particles[f"leaf_{name}"] = [f"leaf_{name}_{n}" for n in range(3)]
PETAL = keys(palette("E79ABF F7C6DC FFF0F6"), "123")
for number, rows in enumerate(([".23.", "2322", "122.", ".1.."], ["23..", "2332", ".121"], [".3..", "232.", "122.", ".12."])):
    save(f"particle/petal_{number}", paint(rows, PETAL, canvas(6, 6), (1, 1)))
WHITE = {"a": rgb("FFFFFF", 90), "b": rgb("FFFFFF", 150), "c": rgb("FFFFFF", 210)}
for number, rows in enumerate(([".aba...", "abccba.", "bccccba", "abccba.", ".abba.."], ["..aba..", ".bccba.", "abccccb", "abbccba", "..aba.."],
                               [".aa.aa.", "abbabba", "abccbba", ".abbba.", "..aa..."])):
    save(f"particle/breath_{number}", paint(rows, WHITE, canvas(8, 8), (0, 1)))
for number, rows in enumerate((["bc.", "cca", ".a."], [".c.", "cbc", ".c."], ["c"])):
    save(f"particle/blowing_snow_{number}", paint(rows, WHITE, canvas(4, 4), (1 if number == 2 else 0, 1 if number == 2 else 0)))
for number, rows in enumerate((["12.", "231", ".1."], ["21", "13"], ["2.", "12"])):
    save(f"particle/ash_{number}", paint(rows, keys(palette("2B2421 40352F 6E655E"), "123"), canvas(4, 4)))
for number in range(2):
    haze = canvas(16, 16)
    for y in range(16):
        for x in range(16):
            wave = math.sin((y + number * 4) * 1.1 + math.sin(x / 3)) * 0.5 + 0.5
            r = math.hypot(x - 7.5, y - 7.5) / 8
            if r < 1 and wave > 0.45:
                haze.putpixel((x, y), rgb("FFF6DC", int(150 * (1 - r) * wave) + 30))
    save(f"particle/haze_{number}", haze)
save("particle/footprint", paint([".oo.", "oooo", "oooo", "oooo", ".oo.", "....", ".oo.", ".oo."], {"o": rgb("7F95AD", 200)}, canvas(8, 8), (2, 0)))
particles |= {"petal": ["petal_0", "petal_1", "petal_2"], "breath": ["breath_0", "breath_1", "breath_2"], "ash": ["ash_0", "ash_1", "ash_2"],
              "blowing_snow": ["blowing_snow_0", "blowing_snow_1", "blowing_snow_2"], "haze": ["haze_0", "haze_1"], "footprint": ["footprint"]}
(ASSETS / "particles").mkdir(parents=True, exist_ok=True)
for name, sprites in particles.items():
    (ASSETS / "particles" / f"{name}.json").write_text(json.dumps({"textures": [f"living_seasons:{s}" for s in sprites]}, indent=2) + "\n", encoding="utf-8",
                                                       newline="\n")

# ---------------------------------------------------------------- icon


def icon():
    """One tree on a hill, 64 by 64 big pixels, with a season in every quarter."""
    image = canvas(64, 64)
    draw = ImageDraw.Draw(image)
    backs = [("CDE9F0", 0, 0), ("7CC4EC", 32, 0), ("F0CF9C", 0, 32), ("A9BFD3", 32, 32)]
    for colour, x, y in backs:
        draw.rectangle((x, y, x + 31, y + 31), fill=rgb(colour))
    for x in range(64):
        top = round(53 + 2 * math.sin(x / 10))
        left = x < 32
        draw.line((x, top, x, 63), fill=rgb("B98A3C" if left else "F3F7FA"))
        draw.line((x, top + 3, x, 63), fill=rgb("93692C" if left else "D3E1EC"))
    trunk = palette("3E2D1E 5D4630 7C6143")
    for y in range(26, 57):
        wide = 3 if y < 48 else 3 + (y - 48) // 2
        draw.line((32 - wide, y, 31 + wide, y), fill=trunk[1])
        draw.line((32 - wide, y, 32 - wide + 1, y), fill=trunk[2])
        draw.line((30 + wide, y, 31 + wide, y), fill=trunk[0])
    for line in (((33, 44), (44, 36), (52, 35)), ((33, 40), (41, 33)), ((44, 36), (48, 41), (54, 43)), ((33, 47), (42, 46), (47, 49)), ((40, 45), (45, 43))):
        draw.line(line, fill=trunk[0], width=2)
        draw.line([(x, y - 1) for x, y in line], fill=trunk[1])
    for x, y, l in ((43, 34, 5), (49, 33, 4), (49, 40, 3), (52, 41, 3), (39, 44, 4), (45, 47, 3), (37, 40, 3)):
        draw.line((x, y, x + l, y), fill=rgb("FFFFFF"))
    crowns = {
        (0, 0): (palette("B8608C E79ABF F7C6DC FFF0F6"), ((21, 21, 11), (13, 25, 7), (26, 12, 8), (28, 25, 8))),
        (1, 0): (palette("2F6A2A 4B9138 74B84C A6D86A"), ((42, 21, 11), (50, 25, 7), (37, 12, 8), (35, 25, 8))),
        (0, 1): (palette("7A3512 C2621B E08A2C F2B24A"), ((21, 38, 10), (12, 37, 7), (28, 37, 7), (17, 44, 5))),
    }
    for (qx, qy), (tones, blobs) in crowns.items():
        for y in range(64):
            for x in range(64):
                if x // 32 != qx or y // 32 != qy:
                    continue
                best = max((1 - math.hypot(x - bx, y - by) / r, bx, by, r) for bx, by, r in blobs)
                if best[0] <= 0:
                    continue
                light = ((best[1] - x) + (best[2] - y)) / best[3]
                clump = ((x // 3 + y // 3 * 2) % 5) / 9
                level = 0 if best[0] < 0.1 and light < 0.1 else 1 if light + clump < 0.1 else 2 if light + clump < 0.85 else 3
                image.putpixel((x, y), tones[level])
    for i in range(16):
        x, y = 34 + (i * 11) % 29, 33 + (i * 7) % 19
        if image.getpixel((x, y)) == rgb("A9BFD3"):
            image.putpixel((x, y), rgb("FFFFFF"))
    for x, y in ((6, 48), (12, 51), (24, 50), (9, 57), (20, 59), (3, 55), (27, 57)):
        draw.rectangle((x, y, x + 1, y), fill=rgb("E08A2C"))
    draw.ellipse((54, 4, 60, 10), fill=rgb("FFE98A"))
    for x, y in ((4, 6), (9, 13), (5, 28), (14, 5)):
        draw.rectangle((x, y, x + 1, y), fill=rgb("F7C6DC"))
    return image.resize((512, 512), Image.NEAREST)


ICON = icon()
ICON.save(ASSETS / "icon.png", optimize=True)

# ---------------------------------------------------------------- contact sheets


def sheet(name, paths, scale, columns, tiled=False, back=(92, 112, 84, 255)):
    cells = []
    for path in paths:
        image = made[path]
        if tiled:
            image = image.crop((0, 0, 16, 16))
            big = canvas(48, 48)
            for x in range(3):
                for y in range(3):
                    big.paste(image, (x * 16, y * 16))
            image = big
        cell = Image.new("RGBA", image.size, back)
        cell.alpha_composite(image)
        cells.append((path, cell.resize((cell.width * scale, cell.height * scale), Image.NEAREST)))
    w, h = max(c.width for _, c in cells) + 8, max(c.height for _, c in cells) + 20
    rows = -(-len(cells) // columns)
    out = Image.new("RGB", (w * columns, h * rows), (40, 40, 44))
    draw = ImageDraw.Draw(out)
    for i, (path, cell) in enumerate(cells):
        x, y = i % columns * w + 4, i // columns * h
        out.paste(cell.convert("RGB"), (x, y + 14))
        draw.text((x, y + 2), path.split("/")[-1], fill=(230, 230, 230))
    SHEETS.mkdir(parents=True, exist_ok=True)
    out.save(SHEETS / f"{name}.png")


blocks = [p for p in made if p.startswith("block/")]
flat = [p for p in blocks if made[p].height == 16]
sheet("blocks_1", flat[:12], 16, 4)
sheet("blocks_2", flat[12:], 16, 5)
sheet("blocks_animated", [p for p in blocks if made[p].height > 16], 8, 2)
sheet("blocks_tiled", [p for p in blocks if not p.endswith("_on")], 5, 6, True)
sheet("items", [p for p in made if p.startswith("item/")], 14, 4, back=(139, 139, 139, 255))
sheet("items_real_size", [p for p in made if p.startswith("item/")], 2, 11, back=(139, 139, 139, 255))
sheet("particles", [p for p in made if p.startswith("particle/")], 14, 7)
sheet("pictures", [p for p in made if p.startswith("gui/calendar_")], 4, 1)
sheet("gui", ["gui/thermometer", "gui/calendar", "gui/sprites/icon/seasons"], 10, 3)
sheet("overlays", ["misc/frost", "misc/tunnel_vision", "misc/grain"], 3, 2)
print(f"{len(made)} textures")

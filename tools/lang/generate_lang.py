"""Builds the language files from settings.txt and texts.txt.  Usage: python tools/lang/generate_lang.py"""
import json
from pathlib import Path

HERE = Path(__file__).parent
OUT = HERE.parents[1] / "src/main/resources/assets/living_seasons/lang"
SEASONS = {"spring": ("Spring", "primavera"), "summer": ("Summer", "verão"), "autumn": ("Autumn", "outono"), "winter": ("Winter", "inverno")}
CLIMATES = {"temperate": ("Temperate", "temperados"), "cold": ("Cold", "frios"), "hot": ("Hot", "quentes"),
            "tropical": ("Tropical", "tropicais"), "ocean": ("Oceans", "oceanos")}
FROM = ("%s: starts at", "Body temperature where this begins.", "%s: começa em", "Temperatura corporal a que isto começa.")
STRENGTH = ("%s: strength", "%s: força")


def rows(name):
    for number, line in enumerate((HERE / name).read_text(encoding="utf-8").splitlines(), 1):
        if line and not line.startswith("#"):
            yield number, line.split("|")


def build():
    english, portuguese = {}, {}

    def put(key, en, pt):
        assert key not in english, f"{key} is defined twice"
        english[key], portuguese[key] = en, pt

    def setting(id, en, en_text, pt, pt_text):
        put(f"living_seasons.setting.{id}", en, pt)
        put(f"living_seasons.setting.{id}.desc", en_text, pt_text)

    for number, row in rows("settings.txt"):
        kind, id = row[0].split(" ") if " " in row[0] else ("", row[0])
        assert len(row) == (7 if kind == "E" else 5), f"settings.txt line {number}: {len(row)} fields"
        en, en_text, pt, pt_text = row[1:5]
        if kind in ("S", "C"):
            for key, (name_en, name_pt) in (SEASONS if kind == "S" else CLIMATES).items():
                setting(f"{id}.{key}", f"{en}: {name_en}", en_text, f"{pt}: {name_pt}", pt_text)
            continue
        setting(id, en, en_text, pt, pt_text)
        if kind == "E":
            setting(f"{id}.from", FROM[0] % en, FROM[1], FROM[2] % pt, FROM[3])
            setting(f"{id}.strength", STRENGTH[0] % en, row[5], STRENGTH[1] % pt, row[6])
    for number, row in rows("texts.txt"):
        assert len(row) == 3, f"texts.txt line {number}: {len(row)} fields"
        assert row[1].count("%") == row[2].count("%"), f"texts.txt line {number}: placeholders differ"
        put(row[0].replace("~", "living_seasons."), row[1], row[2])
    return english, portuguese


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name, texts in zip(("en_us", "pt_pt"), build()):
        (OUT / f"{name}.json").write_text(json.dumps(texts, ensure_ascii=False, indent="\t") + "\n", encoding="utf-8", newline="\n")
        print(name, len(texts))

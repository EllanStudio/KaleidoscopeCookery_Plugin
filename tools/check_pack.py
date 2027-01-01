"""Validate the standalone CE source pack before archiving it in Actions."""
import json
from pathlib import Path
import re

import yaml

PACK = Path("Kaleidoscope/kaleidoscopecookery")
CONFIG = PACK / "configuration"
ASSETS = PACK / "resourcepack/assets/kaleidoscopecookery"
NAMESPACE = "kaleidoscopecookery:"


class Unique(yaml.SafeLoader):
    def construct_mapping(self, node, deep=False):
        keys = [key.value for key, value in node.value]
        if len(set(keys)) != len(keys):
            raise ValueError(f"Duplicate YAML key at {node.start_mark}")
        return super().construct_mapping(node, deep)


def check():
    documents = {}
    definitions = {}
    types = set()
    for path in sorted(PACK.rglob("*.yml")):
        text = path.read_text(encoding="utf-8-sig")
        doc = yaml.load(text, Loader=Unique)
        documents[path] = doc
        assert "kaleidoscopelib" not in text.lower(), path
        types.update(re.findall(r"type:\s*(kaleidoscopecookery:[a-z_]+)", text))
        for section in ("items", "furniture", "templates", "recipes"):
            for key in doc.get(section, {}):
                assert (section, key) not in definitions, (section, key, path)
                definitions[section, key] = path
    assert documents[PACK / "pack.yml"]["namespace"] == NAMESPACE[:-1]
    registrations = "\n".join(p.read_text() for p in Path("src/main/java/net/kaleidoscope/cookery/plugin").glob("*.java"))
    assert all(f'"{key}"' in registrations for key in types), types - set(re.findall('"([^"]+)"', registrations))
    assert {"kaleidoscopecookery:sickle_range_harvest", "kaleidoscopecookery:cooking_pot"} <= types
    assert not list(PACK.rglob("*.jar"))
    for key in ("recipe_binder", "red_lantern_string", "red_lantern_string_anchor", "kitchen_shelf",
                "hercules_ham_bat", "pan_seared_monster_meat", "sugar_syrup", "stockpot_lid"):
        assert ("items", NAMESPACE + key) in definitions, key
    for name, stages in {"hercules_ham_bat": 9, "pan_seared_monster_meat": 4}.items():
        for stage in range(stages):
            key = NAMESPACE + f"{name}_display_{stage}"
            args = documents[definitions["items", key]]["items"][key]["arguments"]
            assert (ASSETS / "models" / (args["path"].removeprefix(NAMESPACE) + ".json")).is_file(), key
    for path in PACK.rglob("*.json"):
        model = json.loads(path.read_text(encoding="utf-8-sig"))
        if ASSETS / "models" in path.parents:
            for texture in model.get("textures", {}).values():
                if texture.startswith(NAMESPACE):
                    target = ASSETS / "textures" / (texture.removeprefix(NAMESPACE) + ".png")
                    assert target.is_file(), (path, target)
    for path in PACK.rglob("*.png"):
        assert path.read_bytes().startswith(b"\x89PNG\r\n\x1a\n"), path
    languages = documents[CONFIG / "lang/winter_cookery.yml"]["lang#winter_cookery"]
    for language, translations in languages.items():
        assert translations.keys() == languages["en_us"].keys(), language
    for flavor in ("apple", "sweet_berry", "glow_berry", "chorus_fruit", "caterpillar"):
        for prefix in ("", "candied_"):
            key = NAMESPACE + prefix + flavor + "_skewer"
            assert documents[CONFIG / "fruit_skewers.yml"]["dish_carrier"][key] == "minecraft:stick"
    report = {ext: len(list(PACK.rglob("*." + ext))) for ext in ("yml", "json", "png", "ogg")}
    report["custom_types"] = sorted(types)
    report["winter_locales"] = sorted(languages)
    dest = Path("build/reports/compatibility/pack.json")
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps(report, indent=2))
    print("Standalone pack validated", report)


if __name__ == "__main__":
    check()

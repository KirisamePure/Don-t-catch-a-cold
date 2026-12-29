#!/usr/bin/env python3
"""Generates the textures and the JSON files that are the same for all sixteen umbrella colors.

Usage: python3 scripts/generate_assets.py (needs Pillow)
"""
import json
import random
from pathlib import Path

from PIL import Image

MOD = "dontcatchacold"
RESOURCES = Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = RESOURCES / "assets" / MOD
DATA = RESOURCES / "data" / MOD

# Name: (texture color of the vanilla dye, English name, Chinese name)
COLORS = {
    "white": (0xF9FFFE, "White", "白色"),
    "orange": (0xF9801D, "Orange", "橙色"),
    "magenta": (0xC74EBD, "Magenta", "品红色"),
    "light_blue": (0x3AB3DA, "Light Blue", "淡蓝色"),
    "yellow": (0xFED83D, "Yellow", "黄色"),
    "lime": (0x80C71F, "Lime", "黄绿色"),
    "pink": (0xF38BAA, "Pink", "粉红色"),
    "gray": (0x474F52, "Gray", "灰色"),
    "light_gray": (0x9D9D97, "Light Gray", "淡灰色"),
    "cyan": (0x169C9C, "Cyan", "青色"),
    "purple": (0x8932B8, "Purple", "紫色"),
    "blue": (0x3C44AA, "Blue", "蓝色"),
    "brown": (0x835432, "Brown", "棕色"),
    "green": (0x5E7C16, "Green", "绿色"),
    "red": (0xB02E26, "Red", "红色"),
    "black": (0x1D1D21, "Black", "黑色"),
}

# Digits are shades of the canopy, letters are parts of the handle
ICON = [
    "................",
    ".......m........",
    ".......m........",
    ".....55432......",
    "...554344321....",
    "..55434443211...",
    ".5544344433211..",
    ".5443444433221..",
    "554344444332211.",
    "54.3444m43.2211.",
    "5..34..m.3..21..",
    ".......n........",
    ".......w........",
    ".......w..w.....",
    ".......x..x.....",
    "........xx......",
]
CANOPY_SHADES = {"1": 150, "2": 178, "3": 200, "4": 230, "5": 255}
HANDLE_COLORS = {"m": (190, 196, 204), "n": (134, 140, 150), "w": (137, 103, 39), "x": (104, 78, 30)}


def write_json(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def write_image(path, image):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def icon_layers():
    canopy = Image.new("RGBA", (16, 16))
    handle = Image.new("RGBA", (16, 16))
    for y, row in enumerate(ICON):
        for x, char in enumerate(row):
            if char in CANOPY_SHADES:
                canopy.putpixel((x, y), (CANOPY_SHADES[char],) * 3 + (255,))
            elif char in HANDLE_COLORS:
                handle.putpixel((x, y), HANDLE_COLORS[char] + (255,))
    return canopy, handle


def mod_icon(canopy, handle):
    icon = Image.new("RGBA", (16, 16), (62, 84, 112, 255))
    rng = random.Random(4)
    for _ in range(14):
        x, y = rng.randrange(16), rng.randrange(15)
        for dy in range(2):
            icon.putpixel((x, y + dy), (126, 160, 200, 255))
    tinted = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            shade, _, _, alpha = canopy.getpixel((x, y))
            tinted.putpixel((x, y), (254 * shade // 255, 216 * shade // 255, 61 * shade // 255, alpha))
    icon.alpha_composite(tinted)
    icon.alpha_composite(handle)
    return icon.resize((128, 128), Image.NEAREST)


def model_texture():
    """The regions have to match the constants in UmbrellaRenderer."""
    rng = random.Random(7)
    image = Image.new("RGBA", (64, 32))
    for x in range(32):
        for y in range(32):
            shade = 236 + rng.randrange(-7, 8) + (4 if (x + y) % 2 else -4)
            if x in (0, 31):  # seams along the ribs
                shade -= 46
            elif x in (1, 30):
                shade -= 14
            if y in (29,):  # stitches of the hem
                shade -= 34 if x % 2 else 12
            elif y >= 30:
                shade -= 12
            if y < 2:  # cap
                shade -= 40
            image.putpixel((x, y), (shade,) * 3 + (255,))
    for y in range(32):
        for x in range(8):
            metal = [150, 176, 214, 232, 214, 190, 168, 146][x] + rng.randrange(-5, 6)
            image.putpixel((32 + x, y), (metal, metal + 3, metal + 8, 255))
            wood = [0.78, 0.9, 1.05, 1.1, 1.0, 0.95, 0.86, 0.76][x] * (0.9 if y % 5 == 0 else 1.0) + rng.uniform(-0.05, 0.05)
            image.putpixel((40 + x, y), tuple(int(c * wood) for c in (143, 108, 58)) + (255,))
    for x in range(8):
        for y in range(8):
            light = x in (1, 2) and y in (1, 2, 3)
            image.putpixel((48 + x, y), (255, 255, 255, 255) if light else (205, 222, 240, 215))
    return image


def main():
    canopy, handle = icon_layers()
    write_image(ASSETS / "textures/item/umbrella.png", canopy)
    write_image(ASSETS / "textures/item/umbrella_handle.png", handle)
    write_image(ASSETS / "textures/entity/umbrella.png", model_texture())
    write_image(ASSETS / "icon.png", mod_icon(canopy, handle))

    write_json(ASSETS / "models/item/umbrella.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": f"{MOD}:item/umbrella", "layer1": f"{MOD}:item/umbrella_handle"},
    })

    english = {"message.dontcatchacold.no_crawling_with_umbrella": "I shouldn't lie down while holding an umbrella"}
    chinese = {"message.dontcatchacold.no_crawling_with_umbrella": "我不应该在打伞的时候趴下"}

    for color, (rgb, english_name, chinese_name) in COLORS.items():
        name = f"{color}_umbrella"
        item = f"{MOD}:{name}"
        english[f"item.{MOD}.{name}"] = f"{english_name} Umbrella"
        chinese[f"item.{MOD}.{name}"] = f"{chinese_name}雨伞"

        write_json(ASSETS / f"items/{name}.json", {
            "model": {
                "type": "minecraft:select",
                "property": "minecraft:display_context",
                "cases": [{
                    "when": ["gui", "ground", "fixed", "on_shelf"],
                    "model": {
                        "type": "minecraft:model",
                        "model": f"{MOD}:item/umbrella",
                        "tints": [{"type": "minecraft:constant", "value": rgb}],
                    },
                }],
                "fallback": {"type": f"{MOD}:umbrella", "base": f"{MOD}:item/umbrella_in_hand", "color": rgb},
            },
        })

        write_json(DATA / f"recipe/{name}.json", {
            "type": "minecraft:crafting_shaped",
            "category": "equipment",
            "group": "umbrella",
            "pattern": ["WWW", " I ", " S "],
            "key": {"W": f"minecraft:{color}_wool", "I": "minecraft:iron_ingot", "S": "minecraft:stick"},
            "result": {"id": item, "count": 1},
        })
        write_json(DATA / f"recipe/dye_{name}.json", {
            "type": "minecraft:crafting_shapeless",
            "category": "equipment",
            "group": "umbrella_dye",
            "ingredients": [f"minecraft:{color}_dye", [f"{MOD}:{other}_umbrella" for other in COLORS if other != color]],
            "result": {"id": item, "count": 1},
        })

        for recipe, ingredient in ((name, f"{color}_wool"), (f"dye_{name}", f"{color}_dye")):
            write_json(DATA / f"advancement/recipes/tools/{recipe}.json", {
                "parent": "minecraft:recipes/root",
                "criteria": {
                    f"has_{ingredient}": {
                        "trigger": "minecraft:inventory_changed",
                        "conditions": {"items": [{"items": f"minecraft:{ingredient}"}]},
                    },
                    "has_the_recipe": {
                        "trigger": "minecraft:recipe_unlocked",
                        "conditions": {"recipe": f"{MOD}:{recipe}"},
                    },
                },
                "requirements": [["has_the_recipe", f"has_{ingredient}"]],
                "rewards": {"recipes": [f"{MOD}:{recipe}"]},
            })

    write_json(ASSETS / "lang/en_us.json", english)
    write_json(ASSETS / "lang/zh_cn.json", chinese)


if __name__ == "__main__":
    main()

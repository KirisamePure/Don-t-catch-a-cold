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


def rainbow_icon(canopy):
    """Vertical stripes that follow the panels."""
    stripes = [0xB02E26, 0xF9801D, 0xFED83D, 0x80C71F, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xF38BAA]
    image = canopy.copy()
    for x in range(16):
        for y in range(16):
            shade, _, _, alpha = canopy.getpixel((x, y))
            color = stripes[x // 2]
            image.putpixel((x, y), tuple((color >> shift & 255) * shade // 255 for shift in (16, 8, 0)) + (alpha,))
    return image


def transparent_icon(canopy):
    """Clear plastic with a visible outline."""
    image = canopy.copy()
    for x in range(16):
        for y in range(16):
            shade, _, _, alpha = canopy.getpixel((x, y))
            if alpha:
                neighbors = [(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)]
                edge = any(not (0 <= i < 16 and 0 <= j < 16) or not canopy.getpixel((i, j))[3] for i, j in neighbors)
                image.putpixel((x, y), (shade,) * 3 + (225 if edge else 95,))
    return image


def model_texture():
    """The regions have to match the constants in UmbrellaRenderer. Plain on purpose, the colors come from the model."""
    image = Image.new("RGBA", (32, 16))
    for x in range(16):
        for y in range(16):
            shade = 236 if y >= 14 else 255 if y < 5 else 247
            image.putpixel((x, y), (shade,) * 3 + (255,))
    for x in range(4):
        for y in range(4):
            image.putpixel((16 + x, y), (255, 255, 255, 255))
    for x in range(8):
        for y in range(8):
            light = x in (1, 2) and y in (1, 2, 3)
            image.putpixel((24 + x, y), (255, 255, 255, 255) if light else (205, 222, 240, 215))
    return image


def write_icon_model(name, texture):
    write_json(ASSETS / f"models/item/{name}.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": f"{MOD}:item/{texture}", "layer1": f"{MOD}:item/umbrella_handle"},
    })


def write_item(name, icon, rgb, style=None):
    icon_model = {"type": "minecraft:model", "model": f"{MOD}:item/{icon}"}
    if style != "rainbow":
        icon_model["tints"] = [{"type": "minecraft:constant", "value": rgb}]
    held_model = {"type": f"{MOD}:umbrella", "base": f"{MOD}:item/umbrella_in_hand", "color": rgb}
    if style:
        held_model["style"] = style
    write_json(ASSETS / f"items/{name}.json", {
        "model": {
            "type": "minecraft:select",
            "property": "minecraft:display_context",
            "cases": [{"when": ["gui", "ground", "fixed", "on_shelf"], "model": icon_model}],
            "fallback": held_model,
        },
    })


def write_shaped_recipe(name, canopy):
    write_json(DATA / f"recipe/{name}.json", {
        "type": "minecraft:crafting_shaped",
        "category": "equipment",
        "group": "umbrella",
        "pattern": ["WWW", " I ", " S "],
        "key": {"W": canopy, "I": "minecraft:iron_ingot", "S": "minecraft:stick"},
        "result": {"id": f"{MOD}:{name}", "count": 1},
    })


def write_shapeless_recipe(name, result, group, ingredients):
    write_json(DATA / f"recipe/{name}.json", {
        "type": "minecraft:crafting_shapeless",
        "category": "equipment",
        "group": group,
        "ingredients": ingredients,
        "result": {"id": result, "count": 1},
    })


def write_recipe_advancement(recipe, criterion, items):
    write_json(DATA / f"advancement/recipes/tools/{recipe}.json", {
        "parent": "minecraft:recipes/root",
        "criteria": {
            criterion: {
                "trigger": "minecraft:inventory_changed",
                "conditions": {"items": [{"items": items}]},
            },
            "has_the_recipe": {
                "trigger": "minecraft:recipe_unlocked",
                "conditions": {"recipe": f"{MOD}:{recipe}"},
            },
        },
        "requirements": [["has_the_recipe", criterion]],
        "rewards": {"recipes": [f"{MOD}:{recipe}"]},
    })


def main():
    canopy, handle = icon_layers()
    write_image(ASSETS / "textures/item/umbrella.png", canopy)
    write_image(ASSETS / "textures/item/umbrella_handle.png", handle)
    write_image(ASSETS / "textures/entity/umbrella.png", model_texture())
    write_image(ASSETS / "icon.png", mod_icon(canopy, handle))

    write_image(ASSETS / "textures/item/umbrella_transparent.png", transparent_icon(canopy))
    write_image(ASSETS / "textures/item/umbrella_rainbow.png", rainbow_icon(canopy))
    write_icon_model("umbrella", "umbrella")
    write_icon_model("umbrella_transparent", "umbrella_transparent")
    write_icon_model("umbrella_rainbow", "umbrella_rainbow")

    english = {
        "message.dontcatchacold.no_crawling_with_umbrella": "I shouldn't lie down while holding an umbrella",
        "options.dontcatchacold.title": "Don't Catch a Cold Options",
        "options.dontcatchacold.disable_lens_rain_in_creative": "No Raindrops in Creative Mode",
        "options.dontcatchacold.disable_lens_rain_in_creative.tooltip": "Rain does not leave drops on your lens or get into your eyes while you are in creative mode",
    }
    chinese = {
        "message.dontcatchacold.no_crawling_with_umbrella": "我不应该在打伞的时候趴下",
        "options.dontcatchacold.title": "Don't Catch a Cold 设置",
        "options.dontcatchacold.disable_lens_rain_in_creative": "创造模式下禁用镜头雨滴",
        "options.dontcatchacold.disable_lens_rain_in_creative.tooltip": "开启后，创造模式玩家的镜头不会沾上雨滴，眼睛也不会进水",
    }

    dyed_umbrellas = [f"{MOD}:{color}_umbrella" for color in COLORS]

    for color, (rgb, english_name, chinese_name) in COLORS.items():
        name = f"{color}_umbrella"
        item = f"{MOD}:{name}"
        english[f"item.{MOD}.{name}"] = f"{english_name} Umbrella"
        chinese[f"item.{MOD}.{name}"] = f"{chinese_name}雨伞"
        write_item(name, "umbrella", rgb)
        write_shaped_recipe(name, f"minecraft:{color}_wool")
        write_recipe_advancement(name, f"has_{color}_wool", f"minecraft:{color}_wool")
        write_shapeless_recipe(f"dye_{name}", item, "umbrella_dye",
                               [f"minecraft:{color}_dye", [other for other in dyed_umbrellas if other != item]])
        write_recipe_advancement(f"dye_{name}", f"has_{color}_dye", f"minecraft:{color}_dye")

    english[f"item.{MOD}.transparent_umbrella"] = "Transparent Umbrella"
    chinese[f"item.{MOD}.transparent_umbrella"] = "透明雨伞"
    write_item("transparent_umbrella", "umbrella_transparent", 0xE4F4FF, "transparent")
    write_shaped_recipe("transparent_umbrella", "minecraft:glass_pane")
    write_recipe_advancement("transparent_umbrella", "has_glass_pane", "minecraft:glass_pane")

    english[f"item.{MOD}.rainbow_umbrella"] = "Rainbow Umbrella"
    chinese[f"item.{MOD}.rainbow_umbrella"] = "彩虹雨伞"
    write_item("rainbow_umbrella", "umbrella_rainbow", 0xFFFFFF, "rainbow")
    write_shapeless_recipe("rainbow_umbrella", f"{MOD}:rainbow_umbrella", "umbrella",
                           [dyed_umbrellas] + [f"minecraft:{dye}_dye" for dye in ("red", "yellow", "green", "blue")])
    write_recipe_advancement("rainbow_umbrella", "has_umbrella", dyed_umbrellas)

    write_json(ASSETS / "lang/en_us.json", english)
    write_json(ASSETS / "lang/zh_cn.json", chinese)


if __name__ == "__main__":
    main()

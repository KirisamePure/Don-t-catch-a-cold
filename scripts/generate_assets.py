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
            # A streak of rain that fades out towards its upper end
            image.putpixel((24 + x, y), (255, 255, 255, 255 - y * 26))
    return image


METAL = f"{MOD}:block/umbrella_stand"
SIGN = f"{MOD}:block/umbrella_stand_sign"


def stand_textures():
    metal = Image.new("RGBA", (16, 16))
    rng = random.Random(7)
    for x in range(16):
        for y in range(16):
            shade = rng.choice((0, 0, 0, 3, 5, -3))
            metal.putpixel((x, y), (68 + shade, 71 + shade, 78 + shade, 255))

    # The sign goes over both halves: three umbrellas on the left and two lines of "text" on the right
    sign = Image.new("RGBA", (32, 32), (38, 40, 45, 255))
    umbrella = [".###.", "#####", "..#..", "..#..", ".##.."]
    for start in (2, 8):
        for y, row in enumerate(umbrella):
            for x, char in enumerate(row):
                if char == "#":
                    sign.putpixel((start + x, y + 1), (232, 236, 240, 255))
    for y, columns in ((2, "####.###.####"), (4, "###.#####.##.")):
        for x, char in enumerate(columns):
            if char == "#":
                sign.putpixel((17 + x, y), (232, 236, 240, 255))
    return metal, sign


def stand_half(left):
    """Boxes of one half as (from, to), for a stand that faces north. The outer side of the left half is at x = 16."""
    boxes = [
        ((0, 0, 0), (16, 1, 16)),
        # Posts at the outer side
        ((15, 1, 0), (16, 9, 1)),
        ((15, 1, 7), (16, 23, 8)),
        ((15, 1, 15), (16, 23, 16)),
        # Upper frame of the front row and of the back row
        ((0, 9, 0), (16, 10, 1)),
        ((15, 9, 1), (16, 10, 7)),
        ((0, 23, 7), (16, 24, 8)),
        ((0, 23, 15), (16, 24, 16)),
        ((15, 23, 8), (16, 24, 15)),
        ((0, 9, 15.25), (15, 10, 15.75)),
        # Grid between the umbrellas. The part at x = 0 is shared by both halves
        ((7.5, 9.25, 1), (8.5, 9.75, 7)),
        ((0, 9.25, 1), (0.5, 9.75, 7)),
        ((7.5, 23.25, 8), (8.5, 23.75, 15)),
        ((0, 23.25, 8), (0.5, 23.75, 15)),
        # Sign
        ((0, 16, 7.25), (15, 23, 7.75)),
    ]
    # Bars at the front
    boxes += [((x, 1, 0.25), (x + 0.5, 9, 0.75)) for x in (0.75, 2.75, 4.75, 6.75, 8.75, 10.75, 12.75)]
    if not left:
        boxes = [((16 - b[0], a[1], a[2]), (16 - a[0], b[1], b[2])) for a, b in boxes]
    return boxes


def stand_elements(left, offset=0):
    elements = []
    for start, end in stand_half(left):
        width, height, depth = (b - a for a, b in zip(start, end))
        sizes = {"north": (width, height), "south": (width, height), "east": (depth, height), "west": (depth, height),
                 "up": (width, depth), "down": (width, depth)}
        faces = {side: {"uv": [0, 0, *(min(length, 16) for length in size)], "texture": "#metal"} for side, size in sizes.items()}
        if height == 7 and depth == 0.5:
            # 32 pixels for both halves. The left edge of the texture is at the outer side of the left half
            u = 0.5 if left else 8
            faces["north"] = {"uv": [u, 0, u + 7.5, 3.5], "texture": "#sign"}
        if start[1] == 0:
            faces["down"]["cullface"] = "down"
        elements.append({
            "from": [start[0] + offset, start[1], start[2]],
            "to": [end[0] + offset, end[1], end[2]],
            "faces": faces,
        })
    return elements


def write_stand():
    metal, sign = stand_textures()
    write_image(ASSETS / "textures/block/umbrella_stand.png", metal)
    write_image(ASSETS / "textures/block/umbrella_stand_sign.png", sign)
    textures = {"metal": METAL, "sign": SIGN, "particle": METAL}

    for part in ("left", "right"):
        write_json(ASSETS / f"models/block/umbrella_stand_{part}.json", {
            "parent": "minecraft:block/block", "textures": textures, "elements": stand_elements(part == "left"),
        })

    # Both halves for the inventory
    write_json(ASSETS / "models/item/umbrella_stand.json", {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": stand_elements(True, 8) + stand_elements(False, -8),
        "display": {
            "gui": {"rotation": [25, 205, 0], "translation": [0, -1.5, 0], "scale": [0.42, 0.42, 0.42]},
            "ground": {"translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "fixed": {"rotation": [0, 180, 0], "scale": [0.45, 0.45, 0.45]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
            "firstperson_righthand": {"rotation": [0, 200, 0], "scale": [0.3, 0.3, 0.3]},
            "firstperson_lefthand": {"rotation": [0, 160, 0], "scale": [0.3, 0.3, 0.3]},
        },
    })
    write_json(ASSETS / "items/umbrella_stand.json", {
        "model": {"type": "minecraft:model", "model": f"{MOD}:item/umbrella_stand"},
    })

    variants = {}
    for facing, rotation in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for part in ("left", "right"):
            variant = {"model": f"{MOD}:block/umbrella_stand_{part}"}
            if rotation:
                variant["y"] = rotation
            variants[f"facing={facing},part={part}"] = variant
    write_json(ASSETS / "blockstates/umbrella_stand.json", {"variants": variants})

    # The umbrellas inside are dropped by the block entities
    write_json(DATA / "loot_table/blocks/umbrella_stand.json", {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "entries": [{"type": "minecraft:item", "name": f"{MOD}:umbrella_stand"}],
            "conditions": [
                {"condition": "minecraft:block_state_property", "block": f"{MOD}:umbrella_stand", "properties": {"part": "left"}},
                {"condition": "minecraft:survives_explosion"},
            ],
        }],
    })
    write_json(DATA.parent / "minecraft/tags/block/mineable/pickaxe.json", {"values": [f"{MOD}:umbrella_stand"]})
    write_json(DATA / "recipe/umbrella_stand.json", {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "pattern": ["B B", "BBB", "III"],
        "key": {"B": "minecraft:iron_bars", "I": "minecraft:iron_ingot"},
        "result": {"id": f"{MOD}:umbrella_stand", "count": 1},
    })
    write_recipe_advancement("umbrella_stand", "has_iron_bars", "minecraft:iron_bars")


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

    write_stand()
    english[f"block.{MOD}.umbrella_stand"] = "Umbrella Stand"
    chinese[f"block.{MOD}.umbrella_stand"] = "雨伞架"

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

import json, os, random
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
A = os.path.join(ROOT, "src/main/resources/assets/arcanum")
D = os.path.join(ROOT, "src/main/resources/data/arcanum")
MC = os.path.join(ROOT, "src/main/resources/data/minecraft")
random.seed(7)

def w(path, data, raw=False):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        if raw: f.write(data)
        else: json.dump(data, f, ensure_ascii=False, indent=2)

def png(path, img):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)

def clamp(v): return max(0, min(255, int(v)))

# ---------------- ТЕКСТУРЫ ----------------
STONE = (125, 125, 128)
def ore_tex(gem, n, glow):
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            d = random.randint(-14, 14)
            px[x, y] = (clamp(STONE[0]+d), clamp(STONE[1]+d), clamp(STONE[2]+d), 255)
    pts = []
    tries = 0
    while len(pts) < n and tries < 200:
        tries += 1
        x, y = random.randint(1, 13), random.randint(1, 13)
        if all(abs(x-a) + abs(y-b) > 3 for a, b in pts): pts.append((x, y))
    for (x, y) in pts:
        size = 1 if n >= 7 else 2
        for dx in range(size + 1):
            for dy in range(size + 1):
                if x+dx < 16 and y+dy < 16:
                    shade = 1.0 if (dx+dy) % 2 == 0 else 0.8
                    px[x+dx, y+dy] = tuple(clamp(c*shade) for c in gem) + (255,)
    return im

GEM_S, GEM_M, GEM_L = (168, 110, 255), (110, 170, 255), (255, 120, 220)
png(f"{A}/textures/block/magestone_ore_small.png", ore_tex(GEM_S, 5, 2))
png(f"{A}/textures/block/magestone_ore_medium.png", ore_tex(GEM_M, 8, 4))
png(f"{A}/textures/block/magestone_ore_large.png", ore_tex(GEM_L, 12, 7))

def gem_item(col, size):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    c = size // 2
    cx, cy = 8, 8
    r = {1: 3, 2: 4, 3: 6}[size]
    pts = [(cx, cy-r), (cx+r, cy), (cx, cy+r), (cx-r, cy)]
    dark = tuple(clamp(v*0.55) for v in col) + (255,)
    mid = tuple(col) + (255,)
    light = tuple(clamp(v*1.3+30) for v in col) + (255,)
    d.polygon(pts, fill=mid, outline=dark)
    d.polygon([(cx, cy-r), (cx-r, cy), (cx, cy)], fill=light)
    d.polygon([(cx, cy), (cx+r, cy), (cx, cy+r)], fill=dark)
    px = im.load()
    px[cx, cy-r+1] = (255, 255, 255, 255)
    return im
png(f"{A}/textures/item/small_magestone.png", gem_item(GEM_S, 1))
png(f"{A}/textures/item/medium_magestone.png", gem_item(GEM_M, 2))
png(f"{A}/textures/item/large_magestone.png", gem_item(GEM_L, 3))

TIERS = [
    ("wooden_staff", (150, 110, 60), "planks"),
    ("stone_staff", (130, 130, 135), "cobble"),
    ("iron_staff", (215, 215, 220), "iron_ingot"),
    ("golden_staff", (250, 210, 60), "gold_ingot"),
    ("diamond_staff", (90, 235, 225), "diamond"),
    ("netherite_staff", (70, 60, 72), "netherite_ingot"),
]
GEMCOL = [GEM_S, GEM_M, GEM_L]

def staff_tex(tier_col, gem_col, gsize):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    wood = (110, 75, 40, 255); wood2 = (140, 100, 55, 255)
    for i in range(2, 14):            # древко по диагонали снизу-слева вверх-вправо
        px[i, 15-i] = wood2
        if i+1 < 16: px[i+1, 15-i] = wood
    tc = tuple(tier_col) + (255,)
    td = tuple(clamp(v*0.65) for v in tier_col) + (255,)
    # оправа (рогатка) у верхнего конца
    for (x, y) in [(10, 6), (11, 5), (12, 4), (9, 5), (11, 7), (12, 6), (13, 5)]:
        px[x, y] = tc
    for (x, y) in [(10, 7), (12, 7), (11, 4)]:
        px[x, y] = td
    # камень в оправе
    g = tuple(gem_col) + (255,)
    gl = tuple(clamp(v*1.3+40) for v in gem_col) + (255,)
    gd = tuple(clamp(v*0.6) for v in gem_col) + (255,)
    s = gsize + 1
    ox, oy = 12 - s//2, 3 - s//2 + (1 if gsize == 3 else 0)
    if gsize == 3: oy = 0
    for dx in range(s):
        for dy in range(s):
            x, y = ox + dx, oy + dy
            if 0 <= x < 16 and 0 <= y < 16:
                px[x, y] = gl if (dx == 0 and dy == 0) else (gd if (dx == s-1 and dy == s-1) else g)
    return im

for ti, (name, col, _) in enumerate(TIERS):
    for gs in (1, 2, 3):
        suffix = "" if gs == 1 else f"_{gs}"
        png(f"{A}/textures/item/{name}{suffix}.png", staff_tex(col, GEMCOL[gs-1], gs))
        base = {"parent": "minecraft:item/handheld", "textures": {"layer0": f"arcanum:item/{name}{suffix}"}}
        if gs == 1:
            base["overrides"] = [
                {"predicate": {"arcanum:gem": 2}, "model": f"arcanum:item/{name}_2"},
                {"predicate": {"arcanum:gem": 3}, "model": f"arcanum:item/{name}_3"},
            ]
        w(f"{A}/models/item/{name}{suffix}.json", base)

for n in ("small_magestone", "medium_magestone", "large_magestone"):
    w(f"{A}/models/item/{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcanum:item/{n}"}})
for s in ("small", "medium", "large"):
    b = f"magestone_ore_{s}"
    w(f"{A}/blockstates/{b}.json", {"variants": {"": {"model": f"arcanum:block/{b}"}}})
    w(f"{A}/models/block/{b}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"arcanum:block/{b}"}})
    w(f"{A}/models/item/{b}.json", {"parent": f"arcanum:block/{b}"})
for e in ("stone_miner", "crystal_spider", "mine_wraith"):
    w(f"{A}/models/item/{e}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})

# --- текстуры мобов ---
def noise_fill(im, base, amp, box=None):
    px = im.load()
    W, H = im.size
    x0, y0, x1, y1 = box or (0, 0, W, H)
    for y in range(y0, y1):
        for x in range(x0, x1):
            d = random.randint(-amp, amp)
            a = px[x, y][3] if box is None else 255
            px[x, y] = (clamp(base[0]+d), clamp(base[1]+d), clamp(base[2]+d), 255)

# Каменный шахтёр (раскладка зомби 64x64). Область шлема (32..64, 0..16) — каска.
miner = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
noise_fill(miner, (112, 112, 118), 16, (0, 0, 32, 16))      # голова
noise_fill(miner, (95, 100, 108), 14, (16, 16, 40, 32))     # торс
noise_fill(miner, (112, 112, 118), 16, (0, 16, 16, 32))     # ноги
noise_fill(miner, (112, 112, 118), 16, (40, 16, 56, 32))    # руки
noise_fill(miner, (112, 112, 118), 16, (16, 48, 32, 64))
noise_fill(miner, (112, 112, 118), 16, (32, 48, 48, 64))
md = ImageDraw.Draw(miner)
# лицо (передняя грань головы: 8,8 .. 16,16)
md.rectangle([8, 8, 15, 15], fill=(120, 118, 124, 255))
md.rectangle([9, 11, 10, 12], fill=(255, 190, 60, 255)); md.rectangle([13, 11, 14, 12], fill=(255, 190, 60, 255))
md.rectangle([10, 14, 13, 14], fill=(40, 40, 46, 255))
# жилы руды на торсе
for (x, y) in [(21, 22), (22, 23), (25, 26), (26, 27), (23, 29)]:
    md.point((x, y), fill=(240, 160, 32, 255))
# каска (слой hat): верх и верхние 3 строки боковин жёлтые, фонарь на лбу
yel = (240, 190, 40, 255); yel_d = (190, 140, 20, 255)
md.rectangle([40, 0, 47, 7], fill=yel)                       # верх
for x0 in (32, 40, 48, 56):
    md.rectangle([x0, 8, x0+7, 10], fill=yel)
md.rectangle([43, 9, 44, 10], fill=(255, 250, 200, 255))     # лампа
md.rectangle([40, 10, 47, 10], fill=yel_d) if False else None
png(f"{A}/textures/entity/stone_miner.png", miner)

# Кристальный паук (раскладка паука 64x32)
sp = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
noise_fill(sp, (30, 105, 110), 22, (0, 0, 64, 32))
sd = ImageDraw.Draw(sp)
for _ in range(70):
    x, y = random.randint(0, 62), random.randint(0, 30)
    c = random.choice([(110, 255, 240, 255), (170, 255, 250, 255), (60, 190, 190, 255)])
    sd.rectangle([x, y, x+1, y+1], fill=c)
png(f"{A}/textures/entity/crystal_spider.png", sp)

# Призрак шахтёра: полупрозрачный синий силуэт (раскладка зомби)
wr = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = wr.load()
def wfill(box):
    for y in range(box[1], box[3]):
        for x in range(box[0], box[2]):
            t = y / 64.0
            d = random.randint(-10, 10)
            px[x, y] = (clamp(60+d+40*t), clamp(70+d), clamp(150+d+60*t), 170)
for b in [(0,0,32,16),(16,16,40,32),(0,16,16,32),(40,16,56,32),(16,48,32,64),(32,48,48,64)]:
    wfill(b)
wd = ImageDraw.Draw(wr)
wd.rectangle([8, 8, 15, 15], fill=(40, 45, 110, 200))
wd.rectangle([9, 11, 10, 12], fill=(124, 247, 255, 255)); wd.rectangle([13, 11, 14, 12], fill=(124, 247, 255, 255))
wd.rectangle([11, 14, 12, 14], fill=(10, 10, 40, 255))
png(f"{A}/textures/entity/mine_wraith.png", wr)

# иконка мода
icon = Image.new("RGBA", (128, 128), (20, 16, 40, 255))
idr = ImageDraw.Draw(icon)
idr.polygon([(64, 14), (110, 64), (64, 114), (18, 64)], fill=(150, 90, 255, 255), outline=(255, 255, 255, 255))
idr.polygon([(64, 14), (18, 64), (64, 64)], fill=(200, 160, 255, 255))
png(f"{A}/icon.png", icon)

# ---------------- ЯЗЫК ----------------
ru = {
 "itemGroup.arcanum.main": "Arcanum — Магия",
 "block.arcanum.magestone_ore_small": "Руда малого магокамня",
 "block.arcanum.magestone_ore_medium": "Руда среднего магокамня",
 "block.arcanum.magestone_ore_large": "Руда большого магокамня",
 "item.arcanum.small_magestone": "Малый магокамень",
 "item.arcanum.medium_magestone": "Средний магокамень",
 "item.arcanum.large_magestone": "Большой магокамень",
 "item.arcanum.wooden_staff": "Деревянный посох",
 "item.arcanum.stone_staff": "Каменный посох",
 "item.arcanum.iron_staff": "Железный посох",
 "item.arcanum.golden_staff": "Золотой посох",
 "item.arcanum.diamond_staff": "Алмазный посох",
 "item.arcanum.netherite_staff": "Незеритовый посох",
 "item.arcanum.stone_miner_spawn_egg": "Яйцо призыва каменного шахтёра",
 "item.arcanum.crystal_spider_spawn_egg": "Яйцо призыва кристального паука",
 "item.arcanum.mine_wraith_spawn_egg": "Яйцо призыва призрака шахтёра",
 "entity.arcanum.stone_miner": "Каменный шахтёр",
 "entity.arcanum.crystal_spider": "Кристальный паук",
 "entity.arcanum.mine_wraith": "Призрак шахтёра",
 "key.categories.arcanum": "Arcanum — Магия",
 "key.arcanum.menu": "Меню магии и навыков",
 "key.arcanum.cast1": "Заклинание — слот 1",
 "key.arcanum.cast2": "Заклинание — слот 2",
 "key.arcanum.cast3": "Заклинание — слот 3",
 "key.arcanum.cast4": "Заклинание — слот 4",
 "key.arcanum.cast5": "Заклинание — слот 5",
 "key.arcanum.cast6": "Заклинание — слот 6",
 "key.arcanum.cast7": "Заклинание — слот 7",
 "key.arcanum.cast8": "Заклинание — слот 8",
}
en = {
 "itemGroup.arcanum.main": "Arcanum — Magic",
 "block.arcanum.magestone_ore_small": "Small Magestone Ore",
 "block.arcanum.magestone_ore_medium": "Medium Magestone Ore",
 "block.arcanum.magestone_ore_large": "Large Magestone Ore",
 "item.arcanum.small_magestone": "Small Magestone",
 "item.arcanum.medium_magestone": "Medium Magestone",
 "item.arcanum.large_magestone": "Large Magestone",
 "item.arcanum.wooden_staff": "Wooden Staff",
 "item.arcanum.stone_staff": "Stone Staff",
 "item.arcanum.iron_staff": "Iron Staff",
 "item.arcanum.golden_staff": "Golden Staff",
 "item.arcanum.diamond_staff": "Diamond Staff",
 "item.arcanum.netherite_staff": "Netherite Staff",
 "item.arcanum.stone_miner_spawn_egg": "Stone Miner Spawn Egg",
 "item.arcanum.crystal_spider_spawn_egg": "Crystal Spider Spawn Egg",
 "item.arcanum.mine_wraith_spawn_egg": "Mine Wraith Spawn Egg",
 "entity.arcanum.stone_miner": "Stone Miner",
 "entity.arcanum.crystal_spider": "Crystal Spider",
 "entity.arcanum.mine_wraith": "Mine Wraith",
 "key.categories.arcanum": "Arcanum — Magic",
 "key.arcanum.menu": "Magic & Skills Menu",
 "key.arcanum.cast1": "Cast Spell — Slot 1",
 "key.arcanum.cast2": "Cast Spell — Slot 2",
 "key.arcanum.cast3": "Cast Spell — Slot 3",
 "key.arcanum.cast4": "Cast Spell — Slot 4",
 "key.arcanum.cast5": "Cast Spell — Slot 5",
 "key.arcanum.cast6": "Cast Spell — Slot 6",
 "key.arcanum.cast7": "Cast Spell — Slot 7",
 "key.arcanum.cast8": "Cast Spell — Slot 8",
}
w(f"{A}/lang/ru_ru.json", ru)
w(f"{A}/lang/en_us.json", en)

# ---------------- ДАННЫЕ ----------------
# лут блоков
GEMDROP = {"small": "small_magestone", "medium": "medium_magestone", "large": "large_magestone"}
for s, gem in GEMDROP.items():
    b = f"magestone_ore_{s}"
    w(f"{D}/loot_table/blocks/{b}.json", {
      "type": "minecraft:block",
      "pools": [{
        "rolls": 1.0,
        "entries": [{
          "type": "minecraft:alternatives",
          "children": [
            {"type": "minecraft:item", "name": f"arcanum:{b}",
             "conditions": [{"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]},
            {"type": "minecraft:item", "name": f"arcanum:{gem}",
             "functions": [{"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                           {"function": "minecraft:explosion_decay"}]}
          ]}]}],
      "random_sequence": f"arcanum:blocks/{b}"})

# лут мобов
def entity_loot(name, pools):
    w(f"{D}/loot_table/entities/{name}.json", {"type": "minecraft:entity", "pools": pools})
def pool(item, mn, mx, chance=None):
    p = {"rolls": 1.0, "entries": [{"type": "minecraft:item", "name": item,
         "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": mn, "max": mx}}]}]}
    if chance is not None:
        p["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
    return p
entity_loot("stone_miner", [pool("minecraft:coal", 0, 3), pool("minecraft:raw_iron", 0, 2), pool("arcanum:small_magestone", 1, 1, 0.35), pool("arcanum:medium_magestone", 1, 1, 0.06)])
entity_loot("crystal_spider", [pool("minecraft:string", 0, 2), pool("minecraft:amethyst_shard", 1, 3), pool("arcanum:small_magestone", 1, 1, 0.30), pool("arcanum:medium_magestone", 1, 1, 0.10)])
entity_loot("mine_wraith", [pool("minecraft:bone", 0, 2), pool("arcanum:medium_magestone", 1, 1, 0.25), pool("arcanum:large_magestone", 1, 1, 0.05)])

# инструменты для добычи
w(f"{MC}/tags/block/mineable/pickaxe.json", {"replace": False, "values": [f"arcanum:magestone_ore_{s}" for s in GEMDROP]})
w(f"{MC}/tags/block/needs_iron_tool.json", {"replace": False, "values": ["arcanum:magestone_ore_small"]})
w(f"{MC}/tags/block/needs_diamond_tool.json", {"replace": False, "values": ["arcanum:magestone_ore_medium", "arcanum:magestone_ore_large"]})

# генерация руды (малая ~ как золото, средняя и большая — заметно реже)
def targets(s):
    st = {"Name": f"arcanum:magestone_ore_{s}"}
    return [
      {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": st},
      {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}, "state": st}]
GEN = {
  "small":  dict(size=8, count=4,  rarity=None, lo=-64, hi=32),    # как золото: 4 жилы на чанк
  "medium": dict(size=5, count=1,  rarity=4,    lo=-56, hi=16),    # ~раз в 4 чанка
  "large":  dict(size=3, count=1,  rarity=12,   lo=-64, hi=0),     # ~раз в 12 чанков
}
for s, g in GEN.items():
    w(f"{D}/worldgen/configured_feature/ore_magestone_{s}.json",
      {"type": "minecraft:ore", "config": {"size": g["size"], "discard_chance_on_air_exposure": 0.0, "targets": targets(s)}})
    placement = []
    if g["rarity"]: placement.append({"type": "minecraft:rarity_filter", "chance": g["rarity"]})
    else: placement.append({"type": "minecraft:count", "count": g["count"]})
    placement += [{"type": "minecraft:in_square"},
                  {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid",
                    "min_inclusive": {"absolute": g["lo"]}, "max_inclusive": {"absolute": g["hi"]}}},
                  {"type": "minecraft:biome"}]
    w(f"{D}/worldgen/placed_feature/ore_magestone_{s}.json", {"feature": f"arcanum:ore_magestone_{s}", "placement": placement})

# рецепты посохов: [ X G ] / [ . S . ] / [ S . . ]
MAT = {
  "planks": {"tag": "minecraft:planks"},
  "cobble": {"tag": "minecraft:stone_crafting_materials"},
  "iron_ingot": {"item": "minecraft:iron_ingot"},
  "gold_ingot": {"item": "minecraft:gold_ingot"},
  "diamond": {"item": "minecraft:diamond"},
  "netherite_ingot": {"item": "minecraft:netherite_ingot"},
}
for (name, _, mat) in TIERS:
    for gs, gem in ((1, "small_magestone"), (2, "medium_magestone"), (3, "large_magestone")):
        w(f"{D}/recipe/{name}_gem{gs}.json", {
          "type": "minecraft:crafting_shaped",
          "category": "equipment",
          "pattern": [" XG", " S ", "S  "],
          "key": {"X": MAT[mat], "G": {"item": f"arcanum:{gem}"}, "S": {"item": "minecraft:stick"}},
          "result": {"id": f"arcanum:{name}", "count": 1, "components": {"arcanum:gem_size": gs}}})
print("assets ok")

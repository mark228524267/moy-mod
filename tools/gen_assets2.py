# Ассеты второй очереди: предметы, броня, мобы, жители, блоки переходов, рецепты, переводы.
import json, os, random
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
A = os.path.join(ROOT, "src/main/resources/assets/arcanum")
D = os.path.join(ROOT, "src/main/resources/data/arcanum")
random.seed(11)

def w(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(data, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
def png(path, im):
    os.makedirs(os.path.dirname(path), exist_ok=True); im.save(path)
def cl(v): return max(0, min(255, int(v)))
def sh(c, k): return tuple(cl(v * k) for v in c)

# ---------------- мечи ----------------
SW = {  # blade, guard, hilt
 "steel_sword": ((205, 210, 220), (120, 120, 130), (110, 75, 40)),
 "knight_sword": ((185, 195, 215), (230, 190, 60), (90, 60, 35)),
 "mithril_sword": ((110, 225, 240), (60, 150, 170), (70, 70, 90)),
 "moon_sword": ((205, 215, 255), (130, 140, 220), (50, 50, 90)),
 "royal_sword": ((70, 70, 85), (240, 200, 60), (150, 30, 40)),
}
for name, (bl, gd, hl) in SW.items():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); px = im.load()
    for i in range(3, 14):
        px[i, 15 - i] = bl + (255,)
        if i < 13: px[i + 1, 15 - i] = sh(bl, 0.75) + (255,)
        if i > 4 and i < 12: px[i, 14 - i + 0] = sh(bl, 1.15) + (255,) if 14 - i >= 0 else px[i, 15 - i]
    for k in range(-2, 3):  # гарда
        x, y = 4 + k, 11 + k
        if 0 <= x < 16 and 0 <= y < 16: px[x, y] = gd + (255,)
    for (x, y) in [(3, 12), (2, 13), (1, 14)]: px[x, y] = hl + (255,)
    px[1, 15] = gd + (255,)
    if name == "royal_sword": px[8, 7] = (255, 60, 60, 255)
    if name == "moon_sword": px[10, 4] = (255, 255, 255, 255)
    png(f"{A}/textures/item/{name}.png", im)
    w(f"{A}/models/item/{name}.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": f"arcanum:item/{name}"}})

# ---------------- броня ----------------
MASK = {
 "helmet": ["................", "................", "....########....", "...##########...", "..############..", "..############..", "..###......###..", "..###......###..", "..###......###..", "................", "................", "................", "................", "................", "................", "................"],
 "chestplate": ["................", "..###......###..", ".####......####.", ".#####....#####.", ".##############.", ".##############.", ".##############.", "..############..", "..############..", "..############..", "..############..", "..############..", "...##########...", "................", "................", "................"],
 "leggings": ["................", "..############..", "..############..", "..############..", "..####....####..", "..####....####..", "..####....####..", "..####....####..", "..####....####..", "..####....####..", "..###......###..", "................", "................", "................", "................", "................"],
 "boots": ["................", "................", "................", "................", "................", "..####....####..", "..####....####..", "..####....####..", "..####....####..", ".#####....#####.", ".#####....#####.", "................", "................", "................", "................", "................"],
}
SETC = {"steel": (170, 178, 190), "mithril": (90, 215, 230), "royal": (80, 40, 110)}
TRIM = {"steel": (110, 115, 125), "mithril": (40, 130, 150), "royal": (240, 200, 60)}
for sname, col in SETC.items():
    for piece, rows in MASK.items():
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); px = im.load()
        m = [[ch == "#" for ch in r] for r in rows]
        for y in range(16):
            for x in range(16):
                if not m[y][x]: continue
                edge = any(not (0 <= x+dx < 16 and 0 <= y+dy < 16 and m[y+dy][x+dx]) for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)))
                px[x, y] = (TRIM[sname] if edge else sh(col, 1.1 - 0.03 * y)) + (255,)
        png(f"{A}/textures/item/{sname}_{piece}.png", im)
        w(f"{A}/models/item/{sname}_{piece}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcanum:item/{sname}_{piece}"}})
    for layer in (1, 2):
        im = Image.new("RGBA", (64, 32), (0, 0, 0, 0)); px = im.load()
        for y in range(32):
            for x in range(64):
                n = random.randint(-10, 10)
                c = col if (x // 4 + y // 4) % 5 else TRIM[sname]
                px[x, y] = tuple(cl(v + n) for v in c) + (255,)
        png(f"{A}/textures/models/armor/{sname}_layer_{layer}.png", im)

# ---------------- расходники ----------------
def flask(col):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle([6, 2, 9, 4], fill=(150, 110, 70, 255))
    d.rectangle([7, 5, 8, 6], fill=(220, 230, 240, 255))
    d.ellipse([3, 6, 12, 14], fill=col + (255,), outline=sh(col, 0.5) + (255,))
    d.rectangle([5, 8, 6, 9], fill=(255, 255, 255, 200))
    return im
def pouch(col):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.ellipse([3, 5, 12, 14], fill=(120, 80, 40, 255), outline=(70, 45, 20, 255))
    d.rectangle([6, 3, 9, 5], fill=(120, 80, 40, 255), outline=(70, 45, 20, 255))
    d.line([5, 5, 10, 5], fill=col + (255,), width=1)
    d.ellipse([6, 8, 9, 11], fill=col + (255,), outline=sh(col, .6) + (255,))
    return im
for n, c in (("small", (90, 150, 255)), ("medium", (170, 100, 255)), ("large", (255, 110, 220))):
    png(f"{A}/textures/item/mana_elixir_{n}.png", flask(c))
    w(f"{A}/models/item/mana_elixir_{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcanum:item/mana_elixir_{n}"}})
for n, c in (("small", (205, 160, 60)), ("medium", (240, 200, 60)), ("large", (255, 235, 120))):
    png(f"{A}/textures/item/gold_pouch_{n}.png", pouch(c))
    w(f"{A}/models/item/gold_pouch_{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"arcanum:item/gold_pouch_{n}"}})
# значок карты
im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
d.rectangle([1, 2, 14, 13], fill=(226, 198, 143, 255), outline=(120, 80, 40, 255))
d.line([3, 5, 6, 4, 9, 7, 12, 6], fill=(92, 56, 26, 255)); d.line([4, 10, 8, 9, 11, 11], fill=(92, 56, 26, 255))
d.point((10, 5), fill=(160, 30, 30, 255))
png(f"{A}/textures/item/continent_map.png", im)
w(f"{A}/models/item/continent_map.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "arcanum:item/continent_map"}})
for n, g in (("small", "small_magestone"), ("medium", "medium_magestone"), ("large", "large_magestone")):
    w(f"{D}/recipe/mana_elixir_{n}.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": "minecraft:glass_bottle"}, {"item": f"arcanum:{g}"}], "result": {"id": f"arcanum:mana_elixir_{n}", "count": 1}})

# ---------------- блоки переходов ----------------
def portal_tex(c1, c2):
    im = Image.new("RGBA", (16, 16)); px = im.load()
    for y in range(16):
        for x in range(16):
            d = random.randint(-12, 12)
            px[x, y] = (cl(24 + d), cl(20 + d), cl(34 + d), 255)
    d = ImageDraw.Draw(im)
    for r in (6, 4, 2): d.ellipse([8 - r, 8 - r, 8 + r - 1, 8 + r - 1], outline=(c1 if r % 4 == 2 else c2) + (255,))
    d.rectangle([0, 0, 15, 15], outline=(50, 40, 70, 255))
    return im
for n, (a, b) in {"dungeon_gate": ((170, 80, 255), (90, 40, 160)), "dungeon_down": ((255, 140, 50), (180, 60, 20)), "dungeon_up": ((90, 200, 255), (40, 100, 180))}.items():
    png(f"{A}/textures/block/{n}.png", portal_tex(a, b))
    w(f"{A}/blockstates/{n}.json", {"variants": {"": {"model": f"arcanum:block/{n}"}}})
    w(f"{A}/models/block/{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"arcanum:block/{n}"}})
    w(f"{A}/models/item/{n}.json", {"parent": f"arcanum:block/{n}"})
    w(f"{D}/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [], "random_sequence": f"arcanum:blocks/{n}"})

# ---------------- гуманоиды: мобы и жители ----------------
def humanoid(name, skin, hair, shirt, pants, eyes, accent=None, hat=None, mouth=(60, 30, 30), lower_face=None, trim=None, friendly=False):
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); px = im.load()
    def box(x1, y1, x2, y2, c, amp=10):
        for y in range(y1, y2):
            for x in range(x1, x2):
                n = random.randint(-amp, amp); px[x, y] = (cl(c[0]+n), cl(c[1]+n), cl(c[2]+n), 255)
    box(0, 0, 32, 16, skin)
    if hair: 
        box(8, 0, 16, 8, hair); box(8, 8, 16, 10, hair); box(0, 8, 8, 10, hair); box(16, 8, 24, 10, hair); box(24, 8, 32, 14, hair)
    box(16, 16, 40, 32, shirt)
    if trim: box(16, 30, 40, 32, trim); box(16, 16, 28, 17, trim)
    box(0, 16, 16, 32, pants); box(16, 48, 32, 64, pants)
    box(40, 16, 56, 32, shirt); box(32, 48, 48, 64, shirt)
    box(40, 26, 56, 32, skin); box(32, 58, 48, 64, skin)
    d = ImageDraw.Draw(im)
    if friendly:
        # дружелюбное лицо: белки глаз со зрачками, брови, нос, улыбка и румянец
        dk = hair if hair else (60, 45, 35)
        d.rectangle([9, 11, 10, 11], fill=(250, 250, 250, 255)); d.point((10, 11), fill=(40, 90, 140, 255)); d.point((9, 11), fill=(250, 250, 250, 255))
        d.rectangle([13, 11, 14, 11], fill=(250, 250, 250, 255)); d.point((13, 11), fill=(40, 90, 140, 255))
        d.point((10, 11), fill=(40, 90, 140, 255)); d.point((13, 11), fill=(40, 90, 140, 255))
        d.rectangle([9, 10, 10, 10], fill=sh(dk, 0.8) + (255,)); d.rectangle([13, 10, 14, 10], fill=sh(dk, 0.8) + (255,))
        d.point((11, 12), fill=sh(skin, 0.82) + (255,)); d.point((12, 12), fill=sh(skin, 0.82) + (255,))
        d.point((9, 13), fill=(235, 150, 140, 255)); d.point((14, 13), fill=(235, 150, 140, 255))
        d.point((10, 14), fill=(150, 70, 70, 255)); d.point((13, 14), fill=(150, 70, 70, 255)); d.rectangle([11, 14, 12, 14], fill=(170, 80, 80, 255))
    else:
        d.rectangle([9, 11, 10, 12], fill=eyes + (255,)); d.rectangle([13, 11, 14, 12], fill=eyes + (255,))
        d.rectangle([10, 14, 13, 14], fill=mouth + (255,))
    if lower_face: d.rectangle([8, 13, 15, 15], fill=lower_face + (255,))
    if accent: d.rectangle([2, 2, 3, 3], fill=accent + (255,))
    if hat:
        col, kind = hat
        if kind == "helmet":
            d.rectangle([40, 0, 47, 7], fill=col + (255,))
            for x0 in (32, 40, 48, 56): d.rectangle([x0, 8, x0 + 7, 10], fill=col + (255,))
            d.rectangle([43, 11, 44, 13], fill=sh(col, .7) + (255,))
        elif kind == "hood":
            d.rectangle([40, 0, 47, 7], fill=col + (255,))
            for x0 in (32, 40, 48, 56): d.rectangle([x0, 8, x0 + 7, 12], fill=col + (255,))
        elif kind == "crown":
            d.rectangle([40, 0, 47, 7], fill=col + (255,))
            for x0 in (32, 40, 48, 56):
                d.rectangle([x0, 8, x0 + 7, 8], fill=col + (255,))
                for k in (0, 2, 4, 6): d.point((x0 + k, 9), fill=col + (255,))
        elif kind == "cap":
            d.rectangle([40, 0, 47, 7], fill=col + (255,))
            for x0 in (32, 40, 48, 56): d.rectangle([x0, 8, x0 + 7, 9], fill=col + (255,))
    png(f"{A}/textures/entity/{name}.png", im)

humanoid("goblin", (95, 155, 60), (70, 110, 45), (115, 85, 45), (75, 55, 32), (255, 220, 40))
humanoid("bandit", (205, 160, 120), (50, 35, 25), (115, 45, 45), (50, 50, 62), (30, 30, 30), lower_face=(35, 35, 40), hat=((60, 45, 35), "cap"))
humanoid("orc", (82, 112, 62), (20, 20, 20), (105, 72, 45), (60, 50, 40), (230, 40, 40), mouth=(235, 235, 220))
humanoid("ghoul", (150, 152, 130), None, (85, 85, 72), (60, 60, 54), (210, 60, 60), mouth=(40, 20, 20))
humanoid("skeleton_knight", (215, 215, 205), None, (115, 115, 130), (90, 90, 105), (60, 130, 255), hat=((125, 125, 140), "helmet"), trim=(70, 70, 85))
humanoid("cultist", (190, 160, 150), None, (75, 32, 105), (52, 22, 78), (200, 130, 255), hat=((58, 24, 88), "hood"), trim=(190, 140, 40))
humanoid("dark_knight", (22, 22, 28), None, (38, 38, 48), (30, 30, 40), (255, 60, 40), hat=((32, 32, 42), "helmet"), trim=(150, 30, 30), mouth=(22, 22, 28))
humanoid("golem_guardian", (125, 130, 135), None, (118, 123, 128), (100, 105, 110), (60, 210, 230), trim=(70, 75, 80), mouth=(70, 75, 80))
humanoid("boss", (205, 205, 195), None, (115, 22, 42), (80, 18, 30), (255, 150, 30), hat=((225, 185, 55), "crown"), trim=(225, 185, 55), mouth=(60, 30, 30))
humanoid("citizen", (215, 172, 132), (92, 62, 36), (150, 112, 72), (82, 62, 46), (50, 35, 25), friendly=True)
humanoid("smith", (200, 155, 115), (40, 30, 25), (95, 95, 102), (62, 52, 46), (50, 35, 25), trim=(110, 75, 45), lower_face=(55, 40, 30), friendly=True)
humanoid("merchant", (210, 165, 125), (110, 80, 45), (62, 122, 72), (70, 55, 42), (50, 35, 25), trim=(225, 185, 55), hat=((105, 70, 40), "cap"), friendly=True)
humanoid("king", (215, 170, 130), (170, 170, 170), (150, 28, 38), (110, 20, 30), (40, 60, 120), trim=(240, 240, 240), hat=((235, 195, 60), "crown"), lower_face=(200, 200, 200), friendly=True)
humanoid("guard", (205, 160, 120), None, (140, 146, 156), (72, 78, 90), (40, 40, 40), hat=((150, 156, 168), "helmet"), trim=(90, 95, 105), friendly=True)

# ---------------- модели яиц, лут, язык ----------------
MOBS = ["goblin", "bandit", "orc", "ghoul", "skeleton_knight", "cultist", "dark_knight", "golem_guardian"]
for m in MOBS:
    w(f"{A}/models/item/{m}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
def pool(item, mn, mx, chance=None):
    p = {"rolls": 1.0, "entries": [{"type": "minecraft:item", "name": item, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": mn, "max": mx}}]}]}
    if chance is not None: p["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
    return p
LOOT = {"goblin": [pool("minecraft:stick", 0, 2), pool("minecraft:emerald", 1, 1, 0.1), pool("arcanum:small_magestone", 1, 1, 0.15)],
        "bandit": [pool("minecraft:leather", 0, 2), pool("minecraft:iron_nugget", 1, 5), pool("arcanum:small_magestone", 1, 1, 0.2)],
        "orc": [pool("minecraft:rotten_flesh", 0, 2), pool("minecraft:iron_ingot", 0, 2), pool("arcanum:small_magestone", 1, 1, 0.3), pool("arcanum:medium_magestone", 1, 1, 0.05)],
        "ghoul": [pool("minecraft:rotten_flesh", 1, 3), pool("minecraft:bone", 0, 2), pool("arcanum:small_magestone", 1, 1, 0.2)],
        "skeleton_knight": [pool("minecraft:bone", 1, 3), pool("minecraft:iron_ingot", 0, 1), pool("arcanum:medium_magestone", 1, 1, 0.1)],
        "cultist": [pool("minecraft:paper", 0, 2), pool("arcanum:medium_magestone", 1, 1, 0.2), pool("arcanum:mana_elixir_small", 1, 1, 0.15)],
        "dark_knight": [pool("minecraft:iron_ingot", 1, 3), pool("minecraft:gold_ingot", 0, 2), pool("arcanum:medium_magestone", 1, 1, 0.3), pool("arcanum:large_magestone", 1, 1, 0.04)],
        "golem_guardian": [pool("minecraft:iron_ingot", 2, 6), pool("minecraft:diamond", 0, 2), pool("arcanum:large_magestone", 1, 1, 0.15)],
        "dungeon_boss": [pool("minecraft:diamond", 1, 3), pool("arcanum:large_magestone", 1, 1, 0.5), pool("arcanum:gold_pouch_medium", 1, 2)]}
for k, v in LOOT.items():
    w(f"{D}/loot_table/entities/{k}.json", {"type": "minecraft:entity", "pools": v})

def merge(path, extra):
    d = json.load(open(path, encoding="utf-8")); d.update(extra); w(path, d)
names_ru = {
 "item.arcanum.mana_elixir_small": "Малый эликсир маны", "item.arcanum.mana_elixir_medium": "Средний эликсир маны", "item.arcanum.mana_elixir_large": "Большой эликсир маны",
 "item.arcanum.gold_pouch_small": "Малый кошелёк", "item.arcanum.gold_pouch_medium": "Кошелёк", "item.arcanum.gold_pouch_large": "Тугой кошелёк",
 "item.arcanum.continent_map": "Карта материка",
 "item.arcanum.steel_sword": "Стальной меч", "item.arcanum.knight_sword": "Рыцарский меч", "item.arcanum.mithril_sword": "Клинок мифрила",
 "item.arcanum.moon_sword": "Лунный клинок", "item.arcanum.royal_sword": "Королевский меч",
 "block.arcanum.dungeon_gate": "Врата подземелья", "block.arcanum.dungeon_down": "Спуск вниз", "block.arcanum.dungeon_up": "Подъём наверх",
 "generator.arcanum.continent": "Arcanum: Материк",
 "entity.arcanum.goblin": "Гоблин", "entity.arcanum.bandit": "Разбойник", "entity.arcanum.orc": "Орк", "entity.arcanum.ghoul": "Гуль",
 "entity.arcanum.skeleton_knight": "Скелет-рыцарь", "entity.arcanum.cultist": "Культист", "entity.arcanum.dark_knight": "Тёмный рыцарь",
 "entity.arcanum.golem_guardian": "Страж-голем", "entity.arcanum.dungeon_boss": "Страж этажа",
 "entity.arcanum.citizen": "Горожанин", "entity.arcanum.smith": "Кузнец", "entity.arcanum.merchant": "Торговец", "entity.arcanum.king": "Король", "entity.arcanum.guard": "Стражник"}
names_en = {
 "item.arcanum.mana_elixir_small": "Small Mana Elixir", "item.arcanum.mana_elixir_medium": "Medium Mana Elixir", "item.arcanum.mana_elixir_large": "Large Mana Elixir",
 "item.arcanum.gold_pouch_small": "Small Gold Pouch", "item.arcanum.gold_pouch_medium": "Gold Pouch", "item.arcanum.gold_pouch_large": "Heavy Gold Pouch",
 "item.arcanum.continent_map": "Continent Map",
 "item.arcanum.steel_sword": "Steel Sword", "item.arcanum.knight_sword": "Knight's Sword", "item.arcanum.mithril_sword": "Mithril Blade",
 "item.arcanum.moon_sword": "Moonblade", "item.arcanum.royal_sword": "Royal Sword",
 "block.arcanum.dungeon_gate": "Dungeon Gate", "block.arcanum.dungeon_down": "Stairs Down", "block.arcanum.dungeon_up": "Stairs Up",
 "generator.arcanum.continent": "Arcanum: Continent",
 "entity.arcanum.goblin": "Goblin", "entity.arcanum.bandit": "Bandit", "entity.arcanum.orc": "Orc", "entity.arcanum.ghoul": "Ghoul",
 "entity.arcanum.skeleton_knight": "Skeleton Knight", "entity.arcanum.cultist": "Cultist", "entity.arcanum.dark_knight": "Dark Knight",
 "entity.arcanum.golem_guardian": "Guardian Golem", "entity.arcanum.dungeon_boss": "Floor Guardian",
 "entity.arcanum.citizen": "Citizen", "entity.arcanum.smith": "Blacksmith", "entity.arcanum.merchant": "Merchant", "entity.arcanum.king": "King", "entity.arcanum.guard": "Guard"}
ru_set = {"steel": "Стальной", "mithril": "Мифриловый", "royal": "Королевский"}
en_set = {"steel": "Steel", "mithril": "Mithril", "royal": "Royal"}
pieces_ru = {"helmet": "шлем", "chestplate": "нагрудник", "leggings": "поножи", "boots": "ботинки"}
pieces_en = {"helmet": "Helmet", "chestplate": "Chestplate", "leggings": "Leggings", "boots": "Boots"}
for s in SETC:
    for p in MASK:
        names_ru[f"item.arcanum.{s}_{p}"] = f"{ru_set[s]} {pieces_ru[p]}" if p != "leggings" and p != "boots" else (f"{ru_set[s][:-2]}ые {pieces_ru[p]}")
        names_en[f"item.arcanum.{s}_{p}"] = f"{en_set[s]} {pieces_en[p]}"
for m in MOBS:
    names_ru[f"item.arcanum.{m}_spawn_egg"] = "Яйцо призыва: " + names_ru[f"entity.arcanum.{m}"].lower()
    names_en[f"item.arcanum.{m}_spawn_egg"] = names_en[f"entity.arcanum.{m}"] + " Spawn Egg"
merge(f"{A}/lang/ru_ru.json", names_ru); merge(f"{A}/lang/en_us.json", names_en)
print("assets2 ok")

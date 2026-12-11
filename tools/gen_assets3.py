# Текстуры мобов (в стиле Minecraft), руды, лут, рецепты, яйца и названия новых мобов. Запуск: python3 tools/gen_assets3.py
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
A = os.path.join(ROOT, "src/main/resources/assets/arcanum")
D = os.path.join(ROOT, "src/main/resources/data/arcanum")
random.seed(42)

def w(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: json.dump(data, f, ensure_ascii=False, indent=2)
def cl(v): return max(0, min(255, int(v)))
def rect(im, x1, y1, x2, y2, col, amp=10):
    px = im.load()
    for y in range(max(0, y1), min(im.height, y2)):
        for x in range(max(0, x1), min(im.width, x2)):
            n = random.randint(-amp, amp)
            px[x, y] = (cl(col[0]+n), cl(col[1]+n), cl(col[2]+n), col[3] if len(col) > 3 else 255)
def dots(im, x1, y1, x2, y2, col, n):
    px = im.load()
    for _ in range(n): px[random.randint(x1, x2-1), random.randint(y1, y2-1)] = col + (255,)
def put(im, pts, col):
    px = im.load()
    for (x, y) in pts:
        if 0 <= x < im.width and 0 <= y < im.height: px[x, y] = col + (255,) if len(col) == 3 else col

# ---------- биped 64x64 ----------
def biped(skin, cloth=None, armor=None, detail=None, face=None):
    im = Image.new("RGBA", (64, 64), skin + (255,))
    rect(im, 0, 0, 64, 64, skin, 12)
    if cloth:   # набедренная повязка / штаны
        rect(im, 16, 28, 40, 32, cloth, 8); rect(im, 0, 24, 16, 32, cloth, 8); rect(im, 16, 56, 32, 64, cloth, 8)
        rect(im, 20, 20, 28, 32, skin, 12) if False else None
    if armor:   # доспех на груди, плечах и голенях
        rect(im, 16, 16, 40, 28, armor, 8); rect(im, 40, 16, 56, 20, armor, 8); rect(im, 32, 48, 48, 52, armor, 8)
        rect(im, 0, 16, 16, 24, armor, 8); rect(im, 16, 48, 32, 56, armor, 8)
    if detail: detail(im)
    if face: face(im)
    return im

def save(name, im): im.save(f"{A}/textures/entity/{name}.png")

def goblin_face(im):
    put(im, [(9,11),(10,11),(13,11),(14,11)], (255,220,40)); put(im, [(10,11),(13,11)], (20,10,0))
    put(im, [(11,12),(12,12),(11,13),(12,13)], (170,110,60)); rect(im, 9, 14, 15, 15, (240,230,200), 4); put(im, [(10,14),(13,14)], (30,20,10))
save("goblin", biped((92,140,52), cloth=(110,70,40), face=goblin_face))

def orc_face(im):
    put(im, [(9,10),(10,10),(13,10),(14,10)], (255,200,40)); put(im, [(9,10),(14,10)], (120,0,0))
    rect(im, 9, 14, 15, 16, (60,70,40), 4); put(im, [(9,13),(14,13),(10,14),(13,14)], (240,240,220))
save("orc", biped((78,112,58), cloth=(70,50,34), armor=(95,95,100), detail=lambda im: dots(im, 16, 16, 40, 28, (140,50,40), 14), face=orc_face))

def cyc_face(im):
    rect(im, 9, 10, 15, 14, (245,245,235), 3); rect(im, 11, 11, 13, 13, (190,40,30), 3); put(im, [(11,11),(12,12)], (10,0,0))
    rect(im, 9, 14, 15, 16, (60,30,28), 3); put(im, [(9,14),(10,14),(13,14),(14,14)], (225,215,190))
def cyc_detail(im):
    for y in (21, 24): rect(im, 20, y, 28, y+1, (110,60,55), 6)
    rect(im, 16, 28, 40, 32, (70,66,80), 8); rect(im, 0, 24, 16, 28, (70,66,80), 6)
    rect(im, 40, 28, 56, 30, (110,110,115), 6)
save("cyclops", biped((156,122,104), detail=cyc_detail, face=cyc_face))

def mino_face(im):
    rect(im, 8, 8, 16, 11, (70,44,28), 5); put(im, [(8,8),(15,8),(8,9),(15,9),(8,10),(15,10)], (232,224,196))
    put(im, [(9,11),(10,11),(13,11),(14,11)], (220,40,30)); rect(im, 10, 13, 14, 16, (150,112,84), 5); put(im, [(11,14),(12,14)], (30,15,10))
def mino_detail(im):
    rect(im, 16, 16, 40, 28, (62,42,30), 6); rect(im, 40, 16, 56, 20, (62,42,30), 6)
    rect(im, 24, 16, 26, 28, (140,110,60), 4); rect(im, 16, 28, 40, 32, (90,60,36), 6)
save("minotaur", biped((84,54,34), detail=mino_detail, face=mino_face))

def hyd_face(im):
    put(im, [(9,10),(10,10),(13,10),(14,10)], (255,150,30)); rect(im, 9, 14, 15, 16, (30,30,20), 3); put(im, [(10,14),(12,14),(14,14)], (240,240,200))
def hyd_detail(im):
    px = im.load()
    for y in range(0, 64):
        for x in range(0, 64):
            if (x // 2 + y // 2) % 2 == 0 and px[x, y][3] == 255: px[x, y] = tuple(cl(c*0.8) for c in px[x, y][:3]) + (255,)
    rect(im, 20, 20, 28, 32, (196,112,36), 8)
save("hydra", biped((52,66,42), detail=hyd_detail, face=hyd_face))

def sk_face(im):
    rect(im, 9, 10, 11, 12, (20,20,24), 2); rect(im, 13, 10, 15, 12, (20,20,24), 2); put(im, [(10,11),(14,11)], (150,20,20))
    rect(im, 10, 14, 14, 15, (30,30,34), 2); put(im, [(11,14),(13,14)], (225,225,215))
def sk_detail(im):
    for y in range(18, 28, 2): rect(im, 20, y, 28, y+1, (50,50,56), 4)
    rect(im, 22, 16, 23, 28, (60,60,66), 3)
    for part in ((40,16,56,32),(0,16,16,32),(32,48,48,64),(16,48,32,64)):
        for x in range(part[0]+1, part[2], 4): rect(im, x, part[1]+4, x+1, part[3], (80,80,86), 4)
save("skeleton_knight", biped((222,220,208), detail=sk_detail, face=sk_face))

def dk_face(im):
    rect(im, 8, 8, 16, 16, (38,34,56), 5); rect(im, 9, 11, 15, 12, (230,30,30), 3); put(im, [(8,9),(15,9),(8,10),(15,10)], (60,56,84))
def dk_detail(im):
    rect(im, 16, 16, 40, 32, (46,40,68), 6); rect(im, 40, 16, 56, 32, (46,40,68), 6); rect(im, 32, 48, 48, 64, (46,40,68), 6)
    rect(im, 0, 16, 16, 32, (36,32,54), 6); rect(im, 16, 48, 32, 64, (36,32,54), 6)
    rect(im, 22, 18, 26, 22, (200,30,30), 4); rect(im, 16, 31, 40, 32, (150,24,24), 4)
    rect(im, 40, 16, 56, 18, (90,84,120), 4); rect(im, 32, 48, 48, 50, (90,84,120), 4)
save("dark_knight", biped((38,34,58), detail=dk_detail, face=dk_face))

def golem_face(im):
    rect(im, 9, 10, 15, 12, (30,36,30), 3); put(im, [(10,11),(13,11)], (90,255,120)); rect(im, 10, 14, 14, 15, (40,44,40), 3)
def golem_detail(im):
    for _ in range(60):
        x, y = random.randint(0, 61), random.randint(0, 61); rect(im, x, y, x+random.randint(1,3), y+random.randint(1,3), (92,132,52), 10)
    for _ in range(40):
        x, y = random.randint(0, 60), random.randint(0, 62); rect(im, x, y, x+random.randint(2,5), y+1, (70,72,70), 4)
save("golem_guardian", biped((124,128,124), detail=golem_detail, face=golem_face))

# ---------- четвероногий (Pig UV 64x32) ----------
hh = Image.new("RGBA", (64, 32), (36,26,26,255)); rect(hh, 0, 0, 64, 32, (38,28,28), 10)
for _ in range(70):
    x, y = random.randint(0, 61), random.randint(0, 30); rect(hh, x, y, x+random.randint(1,4), y+1, (255,random.randint(90,160),24), 6)
rect(hh, 8, 8, 16, 16, (34,24,24), 6); put(hh, [(9,10),(10,10),(13,10),(14,10)], (255,190,40)); rect(hh, 17, 17, 21, 20, (70,40,30), 4)
put(hh, [(18,18),(20,18)], (255,120,20)); rect(hh, 9, 14, 15, 15, (255,110,20), 4)
save("hellhound", hh)

# ---------- паук-тарантул (64x32) ----------
t = Image.new("RGBA", (64, 32), (74,50,32,255)); rect(t, 0, 0, 64, 32, (74,50,32), 14)
for _ in range(120):
    x, y = random.randint(0, 62), random.randint(0, 30); rect(t, x, y, x+random.randint(1,3), y+1, (120,86,50), 8)
for _ in range(60):
    x, y = random.randint(0, 62), random.randint(0, 30); rect(t, x, y, x+random.randint(1,3), y+1, (36,24,16), 6)
for (x, y) in ((41,13),(42,13),(45,13),(46,13),(43,14),(44,14),(41,15),(46,15)): put(t, [(x,y)], (8,8,8))
put(t, [(43,13),(44,13)], (190,30,20)); rect(t, 40, 17, 48, 18, (30,20,14), 3)
save("tarantula", t)

# ---------- слайм (64x32) ----------
s = Image.new("RGBA", (64, 32), (0,0,0,0))
rect(s, 0, 0, 32, 16, (112,190,255,175), 14); rect(s, 0, 16, 24, 28, (54,118,214,255), 10)
rect(s, 32, 0, 40, 12, (20,40,90,255), 2)
for _ in range(25): put(s, [(random.randint(0, 31), random.randint(0, 15))], (200,235,255,200))
save("gel_slime", s)

# ---------- руда магокамня ----------
STONE = (122, 122, 128)
def shard(px, x, y, h, wd, col):
    # граненый кристалл: светлая левая грань, тёмная правая, блик сверху
    for i in range(h):
        half = wd if i >= h // 3 else max(0, wd * i // max(1, h // 3))
        for dx in range(-half, half + 1):
            xx, yy = x + dx, y + i
            if 0 <= xx < 16 and 0 <= yy < 16:
                k = 1.25 if dx < 0 else 0.7 if dx > 0 else 1.0
                px[xx, yy] = tuple(cl(c * k) for c in col) + (255,)
    if 0 <= y < 16 and 0 <= x < 16: px[x, y] = (255, 255, 255, 255)
def ore(col, shards, glow):
    im = Image.new("RGBA", (16, 16)); px = im.load()
    for y in range(16):
        for x in range(16):
            d = random.randint(-12, 12) + (6 if (x * 7 + y * 3) % 11 == 0 else 0) - (8 if (x + y * 5) % 13 == 0 else 0)
            px[x, y] = (cl(STONE[0]+d), cl(STONE[1]+d), cl(STONE[2]+d), 255)
    for (x, y, h, wd) in shards:
        for yy in range(max(0, y-2), min(16, y+h+2)):
            for xx in range(max(0, x-wd-2), min(16, x+wd+3)):
                r, g, b, _ = px[xx, yy]
                px[xx, yy] = (cl(r+col[0]*glow), cl(g+col[1]*glow), cl(b+col[2]*glow), 255)
    for (x, y, h, wd) in shards: shard(px, x, y, h, wd, col)
    return im
G = {"small": ((168,110,255), [(4,4,6,1),(11,8,5,1)], 0.10),
     "medium": ((90,170,255), [(4,3,7,1),(10,6,7,1),(7,10,5,1)], 0.14),
     "large": ((255,100,215), [(4,2,8,2),(11,4,8,1),(7,8,7,2),(12,11,4,1)], 0.18)}
for k, (c, sh, gl) in G.items(): ore(c, sh, gl).save(f"{A}/textures/block/magestone_ore_{k}.png")

# ---------- яйца, лут, имена ----------
NEW = {"cyclops": ("Циклоп", "Cyclops"), "minotaur": ("Минотавр", "Minotaur"), "hellhound": ("Адская гончая", "Hellhound"),
       "hydra": ("Гидра", "Hydra"), "tarantula": ("Тарантул", "Tarantula"), "gel_slime": ("Гелевый слайм", "Gel Slime")}
EGGS = ["cyclops", "minotaur", "hellhound", "hydra", "tarantula", "gel_slime"]
for n in EGGS: w(f"{A}/models/item/{n}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
for lang, idx, egg in (("ru_ru", 0, "Яйцо призыва: "), ("en_us", 1, "Spawn ")):
    p = f"{A}/lang/{lang}.json"; d = json.load(open(p, encoding="utf-8"))
    for n, nm in NEW.items():
        d[f"entity.arcanum.{n}"] = nm[idx]; d[f"item.arcanum.{n}_spawn_egg"] = egg + nm[idx].lower() if idx == 0 else egg + nm[idx]
    d["advancements.arcanum.hint"] = d.get("advancements.arcanum.hint", "")
    d.pop("advancements.arcanum.hint")
    json.dump(d, open(p, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
def pool(item, mn, mx, chance=None):
    p = {"rolls": 1.0, "entries": [{"type": "minecraft:item", "name": item,
         "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": mn, "max": mx}}]}]}
    if chance is not None: p["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
    return p
LOOT = {"cyclops": [pool("minecraft:leather", 2, 5), pool("minecraft:bone", 1, 4), pool("arcanum:medium_magestone", 1, 2, 0.5), pool("arcanum:large_magestone", 1, 1, 0.12)],
        "minotaur": [pool("minecraft:leather", 1, 3), pool("minecraft:iron_ingot", 0, 2), pool("arcanum:medium_magestone", 1, 1, 0.4)],
        "hellhound": [pool("minecraft:coal", 0, 2), pool("minecraft:blaze_powder", 0, 2), pool("arcanum:small_magestone", 1, 1, 0.3)],
        "hydra": [pool("minecraft:gold_ingot", 2, 6), pool("arcanum:large_magestone", 1, 2, 0.6), pool("arcanum:gold_pouch_medium", 1, 1, 0.5)],
        "tarantula": [pool("minecraft:string", 1, 4), pool("minecraft:spider_eye", 0, 2), pool("arcanum:small_magestone", 1, 1, 0.3)],
        "gel_slime": [pool("minecraft:slime_ball", 0, 3), pool("arcanum:small_magestone", 1, 1, 0.2)]}
for n, ps in LOOT.items(): w(f"{D}/loot_table/entities/{n}.json", {"type": "minecraft:entity", "pools": ps})

# ---------- рецепты мечей и брони ----------
def ing(i): return {"item": i}
def shaped(name, pattern, key, result, cat="equipment"):
    w(f"{D}/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": cat, "pattern": pattern,
        "key": {k: ing(v) for k, v in key.items()}, "result": {"id": result, "count": 1}})
S = "minecraft:stick"
shaped("steel_sword", [" X ", " X ", " S "], {"X": "minecraft:iron_ingot", "S": S}, "arcanum:steel_sword")
shaped("knight_sword", [" X ", "XGX", " S "], {"X": "minecraft:iron_ingot", "G": "arcanum:small_magestone", "S": S}, "arcanum:knight_sword")
shaped("mithril_sword", [" X ", "XGX", " S "], {"X": "minecraft:diamond", "G": "arcanum:medium_magestone", "S": S}, "arcanum:mithril_sword")
shaped("moon_sword", [" X ", "XGX", " S "], {"X": "minecraft:diamond", "G": "arcanum:large_magestone", "S": S}, "arcanum:moon_sword")
shaped("royal_sword", [" X ", "XGX", " S "], {"X": "minecraft:netherite_ingot", "G": "arcanum:large_magestone", "S": S}, "arcanum:royal_sword")
SETS = {"steel": ("minecraft:iron_ingot", None), "mithril": ("minecraft:diamond", "arcanum:medium_magestone"), "royal": ("minecraft:netherite_ingot", "arcanum:large_magestone")}
SHAPES = {"helmet": ["XXX", "X X"], "chestplate": ["X X", "XXX", "XXX"], "leggings": ["XXX", "X X", "X X"], "boots": ["X X", "X X"]}
for st, (mat, gem) in SETS.items():
    for piece, pat in SHAPES.items():
        pat = list(pat); key = {"X": mat}
        if gem and piece == "chestplate": pat[0] = "XGX"; key["G"] = gem
        shaped(f"{st}_{piece}", pat, key, f"arcanum:{st}_{piece}")
for n, mid, item in (("gold_pouch_small", "minecraft:gold_nugget", None), ):
    pass
w(f"{D}/recipe/gold_pouch_small.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["NNN", "NLN", "NNN"],
   "key": {"N": ing("minecraft:gold_nugget"), "L": ing("minecraft:leather")}, "result": {"id": "arcanum:gold_pouch_small", "count": 1}})
w(f"{D}/recipe/gold_pouch_medium.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["III", "IPI", "III"],
   "key": {"I": ing("minecraft:gold_ingot"), "P": ing("arcanum:gold_pouch_small")}, "result": {"id": "arcanum:gold_pouch_medium", "count": 1}})
w(f"{D}/recipe/continent_map.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
   "ingredients": [ing("minecraft:paper"), ing("minecraft:compass")], "result": {"id": "arcanum:continent_map", "count": 1}})
w(f"{D}/recipe/dungeon_gate_note.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
   "ingredients": [ing("minecraft:paper"), ing("arcanum:small_magestone")], "result": {"id": "arcanum:mana_elixir_small", "count": 1}}) if False else None
print("ok")

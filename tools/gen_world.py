# Генерирует: координаты 7 городов и подземелий (Cities.java) и пергаментную карту материка.
import math, os, random
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
M = 0xFFFFFFFF
def s32(v):
    v &= M
    return v - (1 << 32) if v & 0x80000000 else v

def hsh(x, z, seed):
    h = (x * 374761393 + z * 668265263 + seed * 1442695041) & M
    h = ((h ^ (h >> 13)) * 1274126177) & M
    h ^= h >> 16
    return h
def rnd(x, z, seed): return ((hsh(x, z, seed) & 0xFFFFFF) / float(0x1000000)) * 2.0 - 1.0
def smooth(t): return t * t * (3.0 - 2.0 * t)
def lerp(a, b, t): return a + (b - a) * t
def vnoise(x, z, seed):
    xi, zi = math.floor(x), math.floor(z)
    fx, fz = smooth(x - xi), smooth(z - zi)
    a, b, c, d = rnd(xi, zi, seed), rnd(xi+1, zi, seed), rnd(xi, zi+1, seed), rnd(xi+1, zi+1, seed)
    return lerp(lerp(a, b, fx), lerp(c, d, fx), fz)
def fbm(x, z, seed, octv):
    s = amp = 1.0; s = 0.0; norm = 0.0; f = 1.0; amp = 1.0
    for i in range(octv):
        s += amp * vnoise(x * f, z * f, seed + i * 131); norm += amp; amp *= 0.5; f *= 2.0
    return s / norm

SEA = 63; MAP_HALF = 18000
CONT = [(0, 0, 5600), (-12000, -1800, 4300), (11800, 3200, 4100)]
def shape(x, z):
    best = -0.9
    for i, (cx0, cz0, R) in enumerate(CONT):
        ox, oz = x - cx0, z - cz0
        if math.sqrt(ox * ox + oz * oz) / R > 2.2: continue
        wx = ox + 380.0 * fbm(x / 900.0, z / 900.0, 11 + i * 7, 3)
        wz = oz + 380.0 * fbm(x / 900.0 + 50.5, z / 900.0 + 50.5, 12 + i * 7, 3)
        d = math.sqrt(wx * wx + wz * wz) / R
        best = max(best, 1.0 - d + 0.30 * fbm(x / 1400.0, z / 1400.0, 13 + i * 7, 3))
    return best
def continent_of(x, z):
    return max(range(3), key=lambda i: 1.0 - math.hypot(x - CONT[i][0], z - CONT[i][1]) / CONT[i][2])
def height(x, z):
    s = shape(x, z)
    if s <= 0:
        depth = min(1.0, -s * 3.0); return math.floor(SEA - 2 - depth * 38.0)
    coast = min(1.0, s * 6.0)
    hills = 0.5 + 0.5 * fbm(x / 260.0, z / 260.0, 21, 4)
    mount = max(0.0, fbm(x / 700.0 + 7.0, z / 700.0 + 7.0, 22, 3))
    return math.floor(SEA + 1 + coast * (3.0 + hills * 14.0) + mount * mount * coast * 55.0 * min(1.0, s * 1.5))
def biome(x, z):
    s = shape(x, z)
    if s <= -0.15: return 0
    if s <= 0: return 1
    if s < 0.02: return 2
    if height(x, z) > 105: return 8
    t, m = fbm(x / 1100.0, z / 1100.0, 31, 2), fbm(x / 900.0, z / 900.0, 32, 2)
    if t > 0.30 and m < 0.10: return 6
    if t < -0.30: return 5
    if m > 0.35 and t > -0.10: return 7
    if m > 0.10: return 4
    return 3
def buildable(x, z):
    if shape(x, z) < 0.18: return False
    h = height(x, z)
    if h < SEA + 3 or h > 95: return False
    return biome(x, z) not in (8, 7)

if __name__ == "__main__" and os.environ.get("SELFTEST"):
    for (x, z) in [(0, 0), (-1234, 777), (3000, -2999), (55, -2048), (-17, 4096)]:
        print(x, z, "%.12f" % shape(x, z), height(x, z), biome(x, z))
    raise SystemExit

# ---------- города ----------
rng = random.Random(20261211)
CITY_NAMES = ["Златоград", "Железный Предел", "Серебряный Брод", "Вороний Утёс", "Дубрава",
              "Эльдорар", "Лунная Гавань", "Белый Оплот", "Тихая Заводь",
              "Саргон", "Песчаный Венец", "Красный Предел"]
DUNGEON_NAMES = ["Склеп Забытых Королей", "Шахты Безумного Гнома", "Башня Мёртвого Мага", "Катакомбы Теней", "Чрево Каменного Дракона",
                 "Обитель Падших Рыцарей", "Бездна Рассвета", "Храм Ледяного Червя", "Гнездо Гидры",
                 "Гробница Песков", "Кузница Демонов", "Тюрьма Древних"]
PLAN = [(0, 5), (1, 4), (2, 3)]   # материк, число городов (первый — столица)
WALL_CAP, WALL_CITY = 135, 80
def site_ok(x, z, reach):
    hs = []
    for dx in (-reach, 0, reach):
        for dz in (-reach, 0, reach):
            if not buildable(x + dx, z + dz): return False
            hs.append(height(x + dx, z + dz))
    return max(hs) - min(hs) <= 9
cities, cont, capital, wall = [], [], [], []
for (ci, n) in PLAN:
    ccx, ccz, R = CONT[ci]
    for k in range(n):
        cap = (k == 0)
        reach = int((WALL_CAP if cap else WALL_CITY) * 0.7)
        best, bd = None, -1
        for _ in range(3000):
            a = rng.random() * math.tau
            r = math.sqrt(rng.random()) * R * (0.35 if cap else 0.7)
            x, z = int(ccx + math.cos(a) * r), int(ccz + math.sin(a) * r)
            if continent_of(x, z) != ci or not site_ok(x, z, reach): continue
            others = [math.hypot(x - c[0], z - c[1]) for c, cc in zip(cities, cont) if cc == ci]
            d = min(others or [9999])
            if d < 700: continue
            if cap:
                best = (x, z); break
            if d > bd: bd, best = d, (x, z)
        assert best, "нет места для города"
        cities.append(best); cont.append(ci); capital.append(cap); wall.append(WALL_CAP if cap else WALL_CITY)
dungeons = []
for i, (x, z) in enumerate(cities):
    for _ in range(800):
        a = rng.random() * math.tau; r = (wall[i] + 150) + rng.random() * 90
        dx, dz = int(x + math.cos(a) * r), int(z + math.sin(a) * r)
        if buildable(dx, dz) and site_ok(dx, dz, 30) and all(math.hypot(dx - c[0], dz - c[1]) > wall[j] + 140 for j, c in enumerate(cities) if j != i):
            dungeons.append((dx, dz)); break
    else:
        raise SystemExit("нет места для подземелья")
print("cities", cities); print("dungeons", dungeons)

def arr(items): return ", ".join(items)
jv = ["package com.arcanum.world;", "", "/** Сгенерировано tools/gen_world.py: 3 материка, 12 городов (по одной столице на материк) и вход в подземелье у каждого. */", "public final class Cities {",
      "\tpublic static final int COUNT = %d;" % len(cities),
      "\tpublic static final String[] NAME = {%s};" % arr('"%s"' % n for n in CITY_NAMES),
      "\tpublic static final String[] DUNGEON = {%s};" % arr('"%s"' % n for n in DUNGEON_NAMES),
      "\tpublic static final int[][] CITY = {%s};" % arr("{%d, %d}" % c for c in cities),
      "\tpublic static final int[][] GATE = {%s};" % arr("{%d, %d}" % c for c in dungeons),
      "\t/** Материк города: 0 — главный, 1 — западный, 2 — восточный. */",
      "\tpublic static final int[] CONT = {%s};" % arr(str(c) for c in cont),
      "\t/** Столица материка (только в ней живёт король и стоит замок). */",
      "\tpublic static final boolean[] CAPITAL = {%s};" % arr("true" if c else "false" for c in capital),
      "\t/** Радиус городской стены. */",
      "\tpublic static final int[] WALL = {%s};" % arr(str(w) for w in wall),
      "}", ""]
open(os.path.join(ROOT, "src/main/java/com/arcanum/world/Cities.java"), "w", encoding="utf-8").write("\n".join(jv))

# ---------- пергаментная карта ----------
N = 768
rnd2 = random.Random(5)
def wpos(px, py): return (px / N * 2 - 1) * MAP_HALF, (py / N * 2 - 1) * MAP_HALF
land = [[shape(*wpos(px, py)) > 0 for px in range(N)] for py in range(N)]
hmap = [[0]*N for _ in range(N)]
im = Image.new("RGB", (N, N))
px = im.load()
for y in range(N):
    for x in range(N):
        n = rnd2.randint(-9, 9)
        # состаренная бумага: пятна по краям
        ex = min(x, N-1-x, y, N-1-y) / 70.0
        vig = 0.0 if ex >= 1 else (1 - ex) ** 2 * 55
        px[x, y] = (int(226 + n - vig * .55), int(198 + n - vig * .75), int(143 + n - vig * 1.2))
# пятна
ov = Image.new("RGBA", (N, N), (0, 0, 0, 0)); od = ImageDraw.Draw(ov)
for _ in range(26):
    cx, cy, r = rnd2.randint(0, N), rnd2.randint(0, N), rnd2.randint(14, 60)
    od.ellipse([cx-r, cy-r, cx+r, cy+r], fill=(150, 100, 40, rnd2.randint(8, 22)))
ov = ov.filter(ImageFilter.GaussianBlur(9)); im.paste(ov, (0, 0), ov)
d = ImageDraw.Draw(im)
BR = (92, 56, 26); BR2 = (140, 98, 52)
def isl(x, y): return 0 <= x < N and 0 <= y < N and land[y][x]
coast = set()
for y in range(N):
    for x in range(N):
        if land[y][x] and not all(isl(x+dx, y+dy) for dx, dy in ((1,0),(-1,0),(0,1),(0,-1))):
            coast.add((x, y))
# морская штриховка (волны) вокруг берега: расширяем береговую линию контурами
dist = {}
frontier = list(coast)
for p in frontier: dist[p] = 0
for step in range(1, 15):
    nxt = []
    for (x, y) in frontier:
        for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
            q = (x+dx, y+dy)
            if 0 <= q[0] < N and 0 <= q[1] < N and q not in dist and not land[q[1]][q[0]]:
                dist[q] = step; nxt.append(q)
    frontier = nxt
for (x, y), dd in dist.items():
    if dd in (4, 8, 12) and (x + y) % 2 == 0: px[x, y] = BR2
for (x, y) in coast:
    for dx in (0, 1):
        for dy in (0, 1): px[min(N-1, x+dx), min(N-1, y+dy)] = BR
# горы (^) и леса (точки)
for _ in range(2600):
    x, y = rnd2.randint(4, N-5), rnd2.randint(4, N-5)
    if not land[y][x]: continue
    wx, wz = wpos(x, y)
    b = biome(int(wx), int(wz))
    if b == 8 and rnd2.random() < 0.6:
        d.line([(x-3, y+2), (x, y-3), (x+3, y+2)], fill=BR, width=1); d.line([(x, y-3), (x+1, y+2)], fill=BR2)
    elif b in (4, 5) and rnd2.random() < 0.15:
        d.ellipse([x-1, y-1, x+1, y+1], outline=BR2)
    elif b == 6 and rnd2.random() < 0.05:
        d.point((x, y), fill=BR2); d.point((x+2, y+1), fill=BR2)
# рамка и роза ветров
d.rectangle([5, 5, N-6, N-6], outline=BR, width=2); d.rectangle([10, 10, N-11, N-11], outline=BR2, width=1)
cx, cy = 62, 62
d.ellipse([cx-24, cy-24, cx+24, cy+24], outline=BR2)
d.polygon([(cx, cy-30), (cx+5, cy), (cx, cy+30), (cx-5, cy)], outline=BR, fill=(200, 160, 100))
d.polygon([(cx-30, cy), (cx, cy-5), (cx+30, cy), (cx, cy+5)], outline=BR, fill=(210, 170, 110))
d.text((cx-3, cy-44), "N", fill=BR)
os.makedirs(os.path.join(ROOT, "src/main/resources/assets/arcanum/textures/gui"), exist_ok=True)
im.save(os.path.join(ROOT, "src/main/resources/assets/arcanum/textures/gui/continent_map.png"))
print("map ok")

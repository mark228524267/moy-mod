"""Текстуры брони по настоящей развёртке ванильной брони (64x32): шлем, нагрудник с наплечниками, поножи, ботинки."""
import os, random
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/arcanum/textures/models/armor')
os.makedirs(OUT, exist_ok=True)

PAL = {
 'steel':   dict(base=(158,166,180), hi=(232,236,244), dark=(58,62,74),  trim=(104,110,124), acc=(200,60,55),  glow=None),
 'mithril': dict(base=(62,190,212),  hi=(200,252,255), dark=(16,78,102), trim=(36,136,164),  acc=(190,255,255), glow=(190,255,255)),
 'royal':   dict(base=(78,40,112),   hi=(146,92,190),  dark=(26,12,46),  trim=(238,198,56),  acc=(214,40,62),  glow=(255,225,110)),
}
def cl(v): return max(0, min(255, int(v)))
def sh(c, k): return tuple(cl(v*k) for v in c)

class Tex:
    def __init__(self, p, seed):
        self.p = p; self.im = Image.new('RGBA', (64, 32), (0,0,0,0)); self.px = self.im.load(); self.r = random.Random(seed)
    def put(self, x, y, c):
        if 0 <= x < 64 and 0 <= y < 32: self.px[x, y] = tuple(c)[:3] + (255,)
    def metal(self, x0, y0, w, h, rows=None, sheen=1.0):
        """Металлическая пластина w×h: фаска, градиент, заклёпки. rows — какие строки рисовать."""
        p = self.p
        for ly in range(h):
            if rows and not (rows[0] <= ly <= rows[1]): continue
            for lx in range(w):
                edge = lx in (0, w-1) or ly in (0, h-1)
                c = sh(p['base'], (1.12 - 0.28*ly/max(1, h-1)) * sheen)
                if ly == 1 and 0 < lx < w-1: c = sh(p['hi'], 0.85)          # блик на верхней фаске
                if lx == 1 and 0 < ly < h-1 and w > 3: c = sh(c, 1.12)
                if edge: c = sh(p['trim'], 0.8 + 0.2*(ly == 0))
                if w >= 6 and h >= 6 and (lx in (1, w-2)) and (ly in (1, h-2)): c = p['hi']  # заклёпки
                n = self.r.randint(-6, 6)
                self.put(x0+lx, y0+ly, tuple(cl(v+n) for v in c))
    def fill(self, x0, y0, w, h, c, noise=4):
        for ly in range(h):
            for lx in range(w):
                n = self.r.randint(-noise, noise)
                self.put(x0+lx, y0+ly, tuple(cl(v+n) for v in c))
    def hline(self, x0, y, w, c):
        for i in range(w): self.put(x0+i, y, c)
    def vline(self, x, y0, h, c):
        for i in range(h): self.put(x, y0+i, c)
    def chain(self, x0, y0, w, h):
        d, b = self.p['dark'], self.p['trim']
        for ly in range(h):
            for lx in range(w):
                self.put(x0+lx, y0+ly, sh(b, 0.85) if (lx+ly) % 2 == 0 else sh(d, 1.2))

def helmet(t, name):
    p = t.p
    # верх, низ, бока, затылок
    t.metal(8, 0, 8, 8, sheen=1.05); t.metal(16, 0, 8, 8, sheen=0.7)
    t.metal(0, 8, 8, 8); t.metal(16, 8, 8, 8); t.metal(24, 8, 8, 8)
    # гребень по верху
    crest = {'steel': p['trim'], 'mithril': p['hi'], 'royal': p['acc']}[name]
    for ly in range(8):
        t.put(11, ly, crest); t.put(12, ly, sh(crest, 1.15))
    # лицо: лоб, прорезь визора, наносник, щёки (середина лица — прозрачная, видно игрока)
    t.metal(8, 8, 8, 8, rows=(0, 3))
    t.hline(8, 11, 8, p['trim'])
    t.fill(9, 12, 6, 2, (14, 14, 22), 2)
    if p['glow']:
        for gx in (10, 13): t.put(gx, 12, p['glow']); t.put(gx, 13, sh(p['glow'], 0.7))
    for ly in range(4, 8):
        for lx in (0, 1, 6, 7): t.px[8+lx, 8+ly] = (0, 0, 0, 0)
    for ly in range(4, 8):
        for lx in (0, 1, 6, 7): t.put(8+lx, 8+ly, sh(p['base'], 1.0 - 0.06*ly) if ly < 8 else p['trim'])
    for ly in (6, 7):
        for lx in (3, 4): t.put(8+lx, 8+ly, sh(p['trim'], 1.0))
    t.hline(8, 15, 2, p['trim']); t.hline(14, 15, 2, p['trim'])
    # боковые края шлема (щёчные пластины) и рога/пластина — рисуем на боках узор
    for ly in range(2, 6): t.put(0+3, 8+ly, p['trim']); t.put(16+4, 8+ly, p['trim'])
    if name == 'royal':
        t.put(11, 9, p['acc']); t.put(12, 9, p['acc'])          # рубин на лбу
    if name == 'mithril':
        t.put(11, 9, p['glow']); t.put(12, 9, p['glow'])

def chest(t, name):
    p = t.p
    # торс: перед (20,20) 8x12, спина (32,20), бока (16,20)/(28,20) 4x12, верх/низ
    t.metal(20, 20, 8, 12); t.metal(32, 20, 8, 12, sheen=0.9)
    t.metal(16, 20, 4, 12, sheen=0.9); t.metal(28, 20, 4, 12, sheen=0.9)
    t.metal(20, 16, 8, 4, sheen=1.05); t.metal(28, 16, 8, 4, sheen=0.6)
    for ox, front in ((20, True), (32, False)):
        t.vline(ox+3, 21, 10, sh(p['hi'], 0.9)); t.vline(ox+4, 21, 10, sh(p['hi'], 0.7))   # центральное ребро
        t.hline(ox+1, 24, 6, p['dark']); t.hline(ox+1, 28, 6, p['dark'])                 # стыки пластин
        t.hline(ox, 31, 8, p['trim'])
        if front:
            for dx in (3, 4):
                for dy in (22, 23): t.put(ox+dx, dy, p['acc'])                            # эмблема-самоцвет
            if p['glow']: t.put(ox+3, 22, p['glow'])
    for ox in (16, 28): t.hline(ox, 24, 4, p['dark']); t.hline(ox, 28, 4, p['dark'])
    # руки: правая (40,16), 4x12x4; грани по 4 пикс. Наплечник, кольчужный рукав, наруч
    for ax in (44, 48, 40, 52):  # лицо, внутр., внеш., зад
        t.fill(ax, 20, 4, 12, p['dark'])
        t.chain(ax, 25, 4, 3)
        t.metal(ax, 20, 4, 5, sheen=1.1)                # наплечник
        t.hline(ax, 24, 4, p['trim'])
        t.metal(ax, 28, 4, 4, sheen=0.95)               # наруч
        t.hline(ax, 28, 4, p['trim'])
    t.metal(44, 16, 4, 4, sheen=1.15)                   # верх плеча
    t.fill(48, 16, 4, 4, p['dark'])
    t.put(45, 21, p['hi']); t.put(46, 21, p['hi'])

def boots(t, name):
    p = t.p
    for fx in (0, 4, 8, 12):          # право/перед/лево/зад — по 4 пикс.
        t.metal(fx, 27, 4, 5, rows=(0, 4))
        t.hline(fx, 27, 4, p['trim']); t.hline(fx, 31, 4, p['dark'])
    t.fill(8, 16, 4, 4, p['dark'])    # подошва
    t.put(5, 30, p['hi']); t.put(6, 30, p['hi']); t.put(5, 29, sh(p['hi'], 0.8)); t.put(6, 29, sh(p['hi'], 0.8))  # носок
    if name != 'steel': t.hline(4, 27, 4, p['acc'] if name == 'royal' else p['glow'])

def leggings(t, name):
    p = t.p
    # пояс: верхние 4 строки торса (перед/зад/бока), ремень + набедренные пластины
    for (bx, bw) in ((20, 8), (32, 8), (16, 4), (28, 4)):
        t.fill(bx, 20, bw, 2, (74, 48, 28), 5)                      # кожаный ремень
        t.metal(bx, 22, bw, 2)                                      # пластины
    for dx in (3, 4):
        t.put(20+dx, 20, p['trim']); t.put(20+dx, 21, p['trim'])    # пряжка
    t.put(23, 20, p['acc']); 
    # ноги: 4 грани (0,4,8,12), по 4x12
    for fx in (0, 4, 8, 12):
        t.metal(fx, 20, 4, 12)
        t.hline(fx, 25, 4, p['dark'])                               # край бедренной пластины
        t.metal(fx, 26, 4, 3, sheen=1.2)                            # наколенник
        t.hline(fx, 26, 4, p['trim']); t.hline(fx, 28, 4, p['trim'])
    t.put(5, 27, p['acc']); t.put(6, 27, p['acc'])                  # камень на колене (перед)
    t.fill(4, 16, 4, 4, sh(p['base'], 0.8)); t.fill(8, 16, 4, 4, p['dark'])

for name, p in PAL.items():
    for layer in (1, 2):
        t = Tex(p, hash(name) % 1000 + layer)
        if layer == 1: helmet(t, name); chest(t, name); boots(t, name)
        else: leggings(t, name)
        t.im.save(os.path.join(OUT, f'{name}_layer_{layer}.png'))
print('armor textures ok')

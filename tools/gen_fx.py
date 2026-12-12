"""Генерирует белые полупрозрачные текстуры эффектов заклинаний (цвет задаётся в рендерере)."""
import math, random, os
from PIL import Image, ImageDraw, ImageFilter
OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/arcanum/textures/fx')
os.makedirs(OUT, exist_ok=True)
S, K = 256, 4  # итоговый размер, суперсэмплинг
W = (255, 255, 255, 255)

def canvas(): return Image.new('RGBA', (S*K, S*K), (255, 255, 255, 0))
def save(im, name, blur=0):
    im = im.resize((S, S), Image.LANCZOS)
    if blur: im = im.filter(ImageFilter.GaussianBlur(blur))
    im.save(os.path.join(OUT, name))
def pt(a, r): return (S*K/2 + math.cos(a)*r*K, S*K/2 + math.sin(a)*r*K)

def orb():
    im = Image.new('RGBA', (S, S))
    px = im.load()
    for y in range(S):
        for x in range(S):
            d = math.hypot(x-S/2+.5, y-S/2+.5)/(S/2)
            a = max(0, 1-d)
            a = a**1.6 + (0.6 if d < 0.25 else 0)*(1-d/0.25)
            px[x, y] = (255, 255, 255, int(min(1, a)*255))
    im.save(os.path.join(OUT, 'orb.png'))

def beam():
    im = Image.new('RGBA', (S, S)); px = im.load()
    for y in range(S):
        v = abs((y+.5)/S*2-1)
        a = (1-v)**1.8
        for x in range(S):
            px[x, y] = (255, 255, 255, int(a*255))
    im.save(os.path.join(OUT, 'beam.png'))

def stream():
    im = Image.new('RGBA', (S, S)); px = im.load()
    for y in range(S):
        v = (y+.5)/S*2-1
        for x in range(S):
            u = x/S*2*math.pi
            wob = 0.25*math.sin(u*2+v*3) + 0.15*math.sin(u*5)
            vv = abs(v+wob*0.5)
            a = max(0, 1-vv)**1.3 * (0.75+0.25*math.sin(u*4 - v*5))
            px[x, y] = (255, 255, 255, int(max(0, min(1, a))*255))
    im.save(os.path.join(OUT, 'stream.png'))

def bolt():
    random.seed(7)
    im = canvas(); d = ImageDraw.Draw(im)
    def path(amp, n):
        ys = S*K/2; pts = []
        for i in range(n+1):
            ys += random.uniform(-amp, amp)*K; ys = max(S*K*.2, min(S*K*.8, ys))
            pts.append((i*S*K/n, ys))
        return pts
    main = path(22, 14); main[0] = (0, S*K/2); main[-1] = (S*K, S*K/2)
    for w, c in ((14*K, (255, 255, 255, 90)), (6*K, (255, 255, 255, 200)), (2*K, W)):
        d.line(main, fill=c, width=w, joint='curve')
    for _ in range(5):
        i = random.randrange(2, 12); x, y = main[i]; br = [(x, y)]
        for _ in range(4):
            x += random.uniform(8, 20)*K; y += random.uniform(-26, 26)*K; br.append((x, y))
        d.line(br, fill=(255, 255, 255, 190), width=3*K, joint='curve')
    save(im, 'bolt.png', 0.6)

def ring_pts(d, r, w, col=W): d.ellipse([S*K/2-r*K, S*K/2-r*K, S*K/2+r*K, S*K/2+r*K], outline=col, width=int(w*K))

def poly(d, n, r, rot, w=1.5, step=1):
    pts = [pt(rot+i*2*math.pi/n, r) for i in range(n)]
    for i in range(n): d.line([pts[i], pts[(i+step) % n]], fill=W, width=int(w*K))

def circle_outer():
    im = canvas(); d = ImageDraw.Draw(im)
    ring_pts(d, 126, 3); ring_pts(d, 120, 1.4); ring_pts(d, 100, 2.2); ring_pts(d, 94, 1)
    for i in range(72):  # риски-«руны» между кольцами
        a = i*2*math.pi/72
        l = 100 if i % 3 else 114
        d.line([pt(a, 102), pt(a, 118 if i % 3 else 119)], fill=W, width=int(1.6*K))
    for i in range(24):  # блоки-руны
        a = i*2*math.pi/24 + 0.06
        p1, p2 = pt(a, 104), pt(a+0.1, 112)
        d.rectangle([min(p1[0], p2[0]), min(p1[1], p2[1]), max(p1[0], p2[0]), max(p1[1], p2[1])], outline=W, width=K)
    poly(d, 6, 92, -math.pi/2, 1.6, 2); poly(d, 6, 92, -math.pi/2+math.pi/6, 1.6, 2)
    for i in range(6):
        a = -math.pi/2+i*math.pi/3
        c = pt(a, 92); d.ellipse([c[0]-9*K, c[1]-9*K, c[0]+9*K, c[1]+9*K], outline=W, width=int(1.6*K))
        c2 = pt(a, 92); d.ellipse([c2[0]-3*K, c2[1]-3*K, c2[0]+3*K, c2[1]+3*K], fill=W)
    save(im, 'circle_outer.png', 0.5)

def circle_inner():
    im = canvas(); d = ImageDraw.Draw(im)
    ring_pts(d, 120, 2.4); ring_pts(d, 82, 1.6); ring_pts(d, 40, 1.6)
    poly(d, 5, 118, -math.pi/2, 1.8, 2)       # пентаграмма
    poly(d, 3, 116, -math.pi/2, 1.4); poly(d, 3, 116, math.pi/2, 1.4)
    for i in range(12):
        a = i*math.pi/6; d.line([pt(a, 42), pt(a, 80)], fill=W, width=int(1.2*K))
        c = pt(a+math.pi/12, 100); d.ellipse([c[0]-4*K, c[1]-4*K, c[0]+4*K, c[1]+4*K], outline=W, width=K)
    save(im, 'circle_inner.png', 0.5)

def circle_petals():
    im = canvas(); d = ImageDraw.Draw(im)
    n = 8
    for i in range(n):
        a = i*2*math.pi/n
        pts = []
        for t in range(41):
            u = t/40*2*math.pi
            rr = 60*(math.sin(u/2)**1.0)
            pts.append(pt(a + 0.0, 0))  # placeholder
        # лепесток — эллипс вдоль луча
        cx, cy = pt(a, 78)
        for k in range(0, 360, 4):
            th = math.radians(k)
            ex, ey = 30*math.cos(th), 11*math.sin(th)
            pts.append((cx + (ex*math.cos(a)-ey*math.sin(a))*K, cy + (ex*math.sin(a)+ey*math.cos(a))*K))
        d.polygon(pts[41:], outline=W)
        d.line(pts[41:]+[pts[41]], fill=W, width=int(1.8*K))
    ring_pts(d, 40, 2); ring_pts(d, 14, 3)
    for i in range(16):
        a = i*math.pi/8; d.line([pt(a, 16), pt(a, 38)], fill=W, width=K)
    save(im, 'circle_petals.png', 0.5)

def ring():
    im = Image.new('RGBA', (S, S)); px = im.load()
    for y in range(S):
        for x in range(S):
            d = math.hypot(x-S/2+.5, y-S/2+.5)/(S/2)
            a = math.exp(-((d-0.9)/0.07)**2) + 0.25*math.exp(-((d-0.8)/0.14)**2)
            px[x, y] = (255, 255, 255, int(min(1, a)*255))
    im.save(os.path.join(OUT, 'ring.png'))

for f in (orb, beam, stream, bolt, circle_outer, circle_inner, circle_petals, ring): f()
print('fx textures ok')

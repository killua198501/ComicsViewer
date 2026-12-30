"""Generate the original, bundled InkFolio demo gallery with Pillow.

Usage: python generate_demo_assets.py <assets_root> <font_file>
All artwork is drawn from primitives and gradients; no third-party images are used.
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ASSETS = Path(sys.argv[1])
FONT = Path(sys.argv[2])
OUT = ASSETS / "demo" / "sea_of_ink"
OUT.mkdir(parents=True, exist_ok=True)
W, H = 840, 1180


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def gradient(top, bottom, accent=None):
    img = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        if accent:
            c = lerp(top, accent, t * 1.6) if t < 0.625 else lerp(accent, bottom, (t - 0.625) / 0.375)
        else:
            c = lerp(top, bottom, t)
        d.line([(0, y), (W, y)], fill=c)
    return img


def add_glow(base, center, radius, color, alpha=100, blur=80):
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x, y = center
    d.ellipse([x - radius, y - radius, x + radius, y + radius], fill=(*color, alpha))
    layer = layer.filter(ImageFilter.GaussianBlur(blur))
    base.alpha_composite(layer)


def font(size, weight=None):
    return ImageFont.truetype(str(FONT), size)


def text(d, xy, value, size, fill, anchor="la", spacing=12):
    d.multiline_text(xy, value, font=font(size), fill=fill, anchor=anchor, spacing=spacing, align="center")


def stars(base, seed, count=150, top=0, bottom=700):
    rng = random.Random(seed)
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for _ in range(count):
        x = rng.randint(2, W - 3)
        y = rng.randint(top, bottom)
        r = rng.choice([1, 1, 1, 2, 2, 3, 4])
        a = rng.randint(50, 220)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 243, 214, a))
        if r == 4:
            d.line([(x - 10, y), (x + 10, y)], fill=(255, 243, 214, 50), width=1)
            d.line([(x, y - 10), (x, y + 10)], fill=(255, 243, 214, 50), width=1)
    base.alpha_composite(layer)


def wave(base, y0, color, amp=20, phase=0, alpha=120):
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    pts = [(0, H)]
    for x in range(0, W + 8, 8):
        y = y0 + math.sin(x / 95 + phase) * amp + math.sin(x / 37 + phase * 1.7) * amp * 0.3
        pts.append((x, y))
    pts.append((W, H))
    d.polygon(pts, fill=(*color, alpha))
    base.alpha_composite(layer)


def whale(draw, cx, cy, scale=1.0, color=(13, 35, 56, 235)):
    def p(x, y):
        return (cx + x * scale, cy + y * scale)

    body = [p(-250, -10), p(-210, -68), p(-120, -98), p(-20, -88), p(85, -55), p(176, -8), p(210, 15), p(182, 42), p(100, 65), p(-20, 72), p(-123, 62), p(-178, 94), p(-203, 130), p(-222, 131), p(-201, 72), p(-230, 24)]
    draw.polygon(body, fill=color)
    # Tail stock and flukes.
    draw.polygon([p(-205, 3), p(-290, -70), p(-350, -96), p(-337, -44), p(-270, 17), p(-335, 84), p(-361, 120), p(-310, 98)], fill=color)
    # Pectoral fin.
    draw.polygon([p(10, 30), p(95, 138), p(151, 171), p(105, 102), p(49, 21)], fill=color)
    # Pale belly is drawn as separate translucent shape.
    belly = [p(-186, 44), p(-75, 62), p(94, 56), p(155, 36), p(86, 52), p(-31, 59), p(-143, 53)]
    draw.polygon(belly, fill=(191, 226, 226, 68))
    # Eye.
    ex, ey = p(120, -5)
    draw.ellipse([ex - 3 * scale, ey - 3 * scale, ex + 3 * scale, ey + 3 * scale], fill=(244, 208, 134, 235))


def page_base(top, bottom, accent=None):
    return gradient(top, bottom, accent).convert("RGBA")


def save(img, n):
    path = OUT / f"{n:02d}.png"
    img.convert("RGB").save(path, optimize=True)
    print(path.name, path.stat().st_size)


# 01 — Cover
img = page_base((9, 21, 45), (22, 67, 85), (32, 95, 110))
add_glow(img, (570, 262), 178, (220, 235, 215), 40, 70)
d = ImageDraw.Draw(img)
stars(img, 1, 220, 0, 780)
d = ImageDraw.Draw(img)
d.ellipse([459, 130, 689, 360], fill=(246, 233, 202, 245))
d.ellipse([516, 115, 697, 296], fill=(25, 63, 75, 100))
for k in range(5):
    x, y = 598 + k * 12, 290 + k * 13
    d.ellipse([x - 42, y - 12, x + 42, y + 12], fill=(248, 222, 176, 145 - k * 22))
for k in range(5):
    wave(img, 750 + k * 68, (36, 107, 121), 18 + k * 5, k * 1.5, 100 - k * 10)
d = ImageDraw.Draw(img, "RGBA")
whale(d, 500, 780, 1.02, (9, 30, 48, 240))
# Reflection ripples beneath the whale.
for k in range(9):
    y = 920 + k * 24
    x1 = 286 - k * 19
    x2 = 659 + k * 12
    d.line([(x1, y), (x2, y)], fill=(236, 203, 138, max(0, 95 - k * 10)), width=2)
text(d, (83, 132), "墨 海", 112, (247, 235, 210), "la", 24)
text(d, (94, 270), "拾 光", 112, (247, 235, 210), "la", 24)
text(d, (100, 420), "夜 航 手 记", 30, (211, 190, 146), "la")
d.rectangle([100, 480, 258, 482], fill=(230, 174, 114, 230))
text(d, (100, 508), "第一册  ·  潮汐与灯塔", 25, (183, 207, 204), "la")
text(d, (W // 2, 1075), "I N K F O L I O   原 创 示 例 画 集", 21, (211, 225, 219), "ma")
save(img, 1)

# 02 — Departure
img = page_base((11, 18, 43), (49, 54, 96), (143, 78, 93))
add_glow(img, (212, 380), 170, (255, 226, 175), 50, 80)
stars(img, 2, 130, 0, 690)
d = ImageDraw.Draw(img, "RGBA")
d.ellipse([86, 270, 332, 516], fill=(251, 231, 189, 245))
d.ellipse([142, 254, 319, 431], fill=(27, 30, 64, 180))
# horizon layers
d.rectangle([0, 785, W, H], fill=(12, 22, 44, 245))
skyline = Image.new("RGBA", img.size, (0, 0, 0, 0))
sd = ImageDraw.Draw(skyline)
rng = random.Random(22)
x = -10
while x < W:
    bw = rng.randint(30, 78)
    bh = rng.randint(55, 235)
    sd.rectangle([x, 835 - bh, x + bw, 930], fill=(14, 27, 53, 255))
    for _ in range(rng.randint(1, 4)):
        wx = rng.randint(x + 6, x + bw - 7)
        wy = rng.randint(835 - bh + 15, 825)
        sd.rectangle([wx, wy, wx + 6, wy + 10], fill=(242, 191, 118, 200))
    x += bw + rng.randint(2, 10)
img.alpha_composite(skyline)
d = ImageDraw.Draw(img, "RGBA")
# bridge
d.rectangle([0, 875, W, 908], fill=(7, 17, 35, 245))
for px in range(55, W, 100):
    d.rectangle([px, 872, px + 12, 965], fill=(7, 17, 35, 245))
    d.arc([px + 8, 893, px + 98, 972], 180, 300, fill=(7, 17, 35, 245), width=5)
# train silhouette on bridge
for i in range(5):
    cw = 116
    cx0 = 90 + i * 125
    base_y = 887
    d.rounded_rectangle([cx0, base_y - 82, cx0 + cw, base_y], radius=15, fill=(16, 31, 53, 255))
    for w in range(4):
        d.rounded_rectangle([cx0 + 11 + w * 25, base_y - 66, cx0 + 29 + w * 25, base_y - 38], radius=5, fill=(255, 192, 106, 240))
    d.ellipse([cx0 + 15, base_y - 2, cx0 + 34, base_y + 17], fill=(6, 13, 27, 255))
    d.ellipse([cx0 + 78, base_y - 2, cx0 + 97, base_y + 17], fill=(6, 13, 27, 255))
# smoke ribbon
for k in range(13):
    x = 127 + k * 27
    y = 790 - math.sin(k * 0.43) * 24 - k * 13
    r = 16 + k * 3
    d.ellipse([x - r, y - r * 0.6, x + r, y + r * 0.6], fill=(231, 219, 204, max(5, 65 - k * 4)))
for k in range(4):
    wave(img, 986 + k * 40, (22, 42, 72), 12 + k * 3, k * 1.2, 110)
d = ImageDraw.Draw(img, "RGBA")
text(d, (78, 86), "第 一 幕", 30, (238, 185, 125), "la")
text(d, (78, 140), "雾 里 的 站 台", 61, (247, 238, 219), "la")
text(d, (80, 234), "十一时四十七分，末班车从星海边驶来。", 26, (220, 215, 214), "la")
text(d, (W - 64, 1095), "02", 42, (247, 220, 177), "ra")
save(img, 2)

# 03 — Floating book and constellations
img = page_base((8, 17, 41), (20, 50, 92), (57, 51, 107))
stars(img, 31, 220, 0, 950)
add_glow(img, (420, 625), 250, (233, 186, 118), 40, 110)
d = ImageDraw.Draw(img, "RGBA")
# constellation
pts = [(130, 270), (212, 205), (278, 320), (390, 270), (460, 355), (585, 230), (668, 300), (730, 204)]
for i in range(len(pts) - 1):
    d.line([pts[i], pts[i + 1]], fill=(236, 214, 172, 110), width=2)
for x, y in pts:
    d.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(255, 234, 191, 240))
# open book
cy = 720
for side in (-1, 1):
    cover = [(420, 650), (420 + side * 306, 605), (420 + side * 283, 819), (420, 775)]
    pages = [(420, 632), (420 + side * 264, 588), (420 + side * 251, 757), (420, 784)]
    d.polygon(cover, fill=(35, 39, 70, 255))
    d.polygon(pages, fill=(244, 231, 201, 255))
    for j in range(7):
        y0 = 635 + j * 18 + (side + 1) * 4
        x1 = 420 + side * 235
        d.line([(420 + side * 14, y0 + 24), (x1, y0 - 20)], fill=(86, 88, 107, 150), width=3)
    for j in range(6):
        y0 = 718 + j * 9
        d.line([(420 + side * (70 + j * 24), y0), (420 + side * 232, y0 - 26)], fill=(172, 139, 95, 120), width=2)
d.line([(420, 627), (420, 783)], fill=(84, 73, 70, 190), width=4)
# light strokes leaving the book
for i in range(12):
    x0 = 350 + i * 8
    y0 = 620 - i * 4
    d.arc([x0 - 130, y0 - 200, x0 + 180, y0 + 30], 220, 300, fill=(255, 219, 156, 45 + i * 3), width=3)
d.ellipse([405, 565, 435, 595], fill=(255, 238, 197, 200))
d.ellipse([376, 598, 464, 618], fill=(255, 230, 180, 84))
text(d, (78, 82), "第 二 幕", 30, (238, 185, 125), "la")
text(d, (78, 136), "翻 开 星 图", 61, (247, 238, 219), "la")
text(d, (78, 230), "有些书页，只在夜里发光。", 27, (222, 218, 224), "la")
text(d, (W // 2, 938), "“ 每一个故事，都是一颗尚未命名的星。 ”", 34, (243, 224, 188), "ma")
text(d, (W // 2, 1042), "—— 摘自《夜航札记》", 24, (168, 187, 213), "ma")
text(d, (W - 64, 1095), "03", 42, (247, 220, 177), "ra")
save(img, 3)

# 04 — The whale under water
img = page_base((11, 46, 75), (5, 24, 45), (24, 111, 124))
add_glow(img, (300, 300), 285, (104, 197, 191), 62, 120)
img = img.filter(ImageFilter.GaussianBlur(0.35))
d = ImageDraw.Draw(img, "RGBA")
# light shafts
for k in range(8):
    x = 110 + k * 90
    d.polygon([(x, 0), (x + 35 + k * 12, 0), (x + 135 + k * 14, 850), (x - 45 + k * 12, 850)], fill=(133, 215, 207, 16))
# bubbles
rng = random.Random(2)
for _ in range(90):
    x, y, r = rng.randint(30, 810), rng.randint(150, 1100), rng.choice([1, 2, 3, 4, 6])
    d.ellipse([x - r, y - r, x + r, y + r], outline=(183, 234, 222, rng.randint(30, 125)), width=1)
whale(d, 410, 610, 1.28, (9, 38, 62, 224))
# soft highlight on the back
for i in range(16):
    x = 230 + i * 17
    y = 482 - math.sin(i / 16 * math.pi) * 52
    d.ellipse([x - 8, y - 2, x + 8, y + 4], fill=(157, 215, 203, 26))
# tiny library carried on the whale
bx, by = 378, 473
d.polygon([(bx - 72, by + 30), (bx + 72, by + 30), (bx + 59, by - 60), (bx - 59, by - 60)], fill=(34, 43, 63, 255))
d.polygon([(bx - 78, by - 55), (bx, by - 100), (bx + 78, by - 55), (bx + 68, by - 35), (bx - 68, by - 35)], fill=(24, 30, 48, 255))
d.rectangle([bx - 16, by - 14, bx + 17, by + 30], fill=(235, 177, 108, 255))
for xx in (-46, -28, 28, 46):
    d.rectangle([xx + bx - 7, by - 30, xx + bx + 7, by + 5], fill=(247, 203, 125, 245))
for k in range(4):
    wave(img, 990 + k * 40, (14, 62, 83), 14 + k * 3, k, 100)
d = ImageDraw.Draw(img, "RGBA")
text(d, (78, 82), "第 三 幕", 30, (238, 196, 135), "la")
text(d, (78, 136), "鲸 落 之 前", 61, (244, 238, 218), "la")
text(d, (78, 230), "它把整座图书馆，驮在背上，游过最深的夜。", 26, (212, 231, 223), "la")
text(d, (W // 2, 985), "“ 不必急着抵达。海会记得每一次呼吸。 ”", 33, (243, 224, 188), "ma")
text(d, (W - 64, 1095), "04", 42, (247, 220, 177), "ra")
save(img, 4)

# 05 — Lighthouse island at dusk
img = page_base((24, 34, 78), (115, 77, 107), (211, 138, 123))
add_glow(img, (590, 552), 235, (255, 188, 144), 45, 100)
d = ImageDraw.Draw(img, "RGBA")
d.ellipse([505, 472, 649, 616], fill=(255, 220, 176, 250))
stars(img, 13, 75, 0, 500)
d = ImageDraw.Draw(img, "RGBA")
for k in range(7):
    wave(img, 680 + k * 62, lerp((37, 60, 107), (17, 35, 69), k / 6), 17 + k * 2, k * 0.9, 170)
d = ImageDraw.Draw(img, "RGBA")
# island
d.polygon([(68, 874), (190, 828), (365, 804), (528, 831), (666, 879)], fill=(22, 35, 55, 255))
d.polygon([(182, 830), (336, 783), (452, 798), (547, 833), (370, 809)], fill=(41, 65, 75, 255))
# lighthouse
lx = 308
d.polygon([(lx - 44, 788), (lx - 25, 520), (lx + 28, 520), (lx + 50, 788)], fill=(233, 221, 199, 255))
for y, w in ((590, 70), (690, 87)):
    d.polygon([(lx - w // 2, y), (lx + w // 2, y), (lx + w // 2 + 4, y + 35), (lx - w // 2 - 4, y + 35)], fill=(170, 76, 80, 255))
d.rectangle([lx - 39, 486, lx + 42, 523], fill=(33, 39, 59, 255))
d.rectangle([lx - 25, 494, lx + 28, 519], fill=(255, 222, 151, 255))
d.polygon([(lx - 50, 488), (lx, 442), (lx + 54, 488)], fill=(32, 35, 55, 255))
d.rectangle([lx - 11, 739, lx + 15, 790], fill=(67, 55, 65, 255))
# lantern beams
for direction in (-1, 1):
    startx = lx + direction * 28
    d.polygon([(startx, 498), (lx + direction * 680, 282), (lx + direction * 680, 590)], fill=(255, 213, 145, 26))
# stars falling to sea
for k in range(16):
    x = 110 + k * 43
    y = 300 + 35 * math.sin(k * 1.9)
    d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=(255, 230, 186, 150))
text(d, (78, 82), "第 四 幕", 30, (238, 196, 135), "la")
text(d, (78, 136), "把 灯 留 给 远 方", 60, (247, 238, 219), "la")
text(d, (78, 230), "潮声退去以后，小岛只剩一盏不肯睡去的灯。", 26, (248, 218, 209), "la")
text(d, (W // 2, 964), "“ 举灯并非为了照亮路，", 35, (246, 226, 191), "ma")
text(d, (W // 2, 1018), "  而是为了看见，谁也在夜里走着。 ”", 35, (246, 226, 191), "ma")
text(d, (W - 64, 1095), "05", 42, (247, 220, 177), "ra")
save(img, 5)

# 06 — Rain on the reading room window
img = page_base((14, 24, 39), (23, 51, 67), (74, 102, 110)).convert("RGBA")
# Bokeh city lights behind glass.
glow = Image.new("RGBA", img.size, (0, 0, 0, 0))
gd = ImageDraw.Draw(glow)
rng = random.Random(99)
for _ in range(45):
    x, y = rng.randint(40, 800), rng.randint(150, 1000)
    r = rng.randint(8, 32)
    col = rng.choice([(255, 190, 108), (238, 151, 113), (131, 197, 183), (246, 224, 190)])
    gd.ellipse([x - r, y - r, x + r, y + r], fill=(*col, rng.randint(20, 48)))
glow = glow.filter(ImageFilter.GaussianBlur(16))
img.alpha_composite(glow)
d = ImageDraw.Draw(img, "RGBA")
# window mullions
for x in (0, 402, 810):
    d.rectangle([x, 0, x + 30, H], fill=(10, 19, 30, 255))
d.rectangle([0, 0, W, 52], fill=(10, 19, 30, 255))
d.rectangle([0, 1030, W, H], fill=(20, 32, 45, 255))
d.line([(0, 1030), (W, 1030)], ray := (226, 157, 102, 140), width=2)
# raindrops on glass
rng = random.Random(49)
for _ in range(95):
    x = rng.randint(34, 798)
    y = rng.randint(70, 1010)
    length = rng.randint(8, 62)
    col = rng.choice([(176, 216, 220, 75), (235, 231, 211, 42), (110, 170, 182, 90)])
    d.line([(x, y), (x + rng.randint(-3, 3), y + length)], fill=col, width=rng.choice([1, 2]))
    d.ellipse([x - 3, y - 4, x + 3, y + 4], fill=(211, 235, 230, 100))
# Open book in foreground and hands silhouette.
d.ellipse([475, 850, 600, 889], fill=(205, 156, 119, 240))
d.ellipse([340, 858, 470, 897], fill=(205, 156, 119, 240))
d.polygon([(263, 783), (430, 835), (592, 783), (756, 789), (604, 982), (424, 1021), (257, 977)], fill=(40, 32, 36, 255))
d.polygon([(270, 770), (428, 812), (428, 981), (263, 946)], fill=(241, 228, 200, 255))
d.polygon([(428, 812), (588, 770), (745, 777), (594, 936), (428, 981)], fill=(230, 214, 185, 255))
for side in (-1, 1):
    for j in range(5):
        y = 823 + j * 27
        if side < 0:
            d.line([(298, y), (398, y + 35)], fill=(117, 104, 103, 120), width=3)
        else:
            d.line([(458, y + 35), (566, y - 1)], fill=(117, 104, 103, 120), width=3)
d.line([(428, 811), (428, 980)], fill=(111, 89, 85, 180), width=3)
text(d, (78, 82), "第 五 幕", 30, (238, 196, 135), "la")
text(d, (78, 136), "雨 夜 的 窗", 61, (247, 238, 219), "la")
text(d, (78, 230), "万家灯火隔着雨，像一页被打湿的插画。", 26, (217, 233, 228), "la")
text(d, (W // 2, 1060), "“ 今晚不赶路，只读完这一章。 ”", 34, (248, 226, 186), "ma")
text(d, (W - 64, 1132), "06", 42, (247, 220, 177), "ra")
save(img, 6)

# 07 — Library above the clouds
img = page_base((46, 57, 103), (188, 139, 154), (245, 191, 152))
add_glow(img, (430, 530), 310, (255, 208, 165), 70, 110)
d = ImageDraw.Draw(img, "RGBA")
stars(img, 77, 85, 0, 520)
# cloud banks layered
rng = random.Random(88)
for layer, (yy, col, alpha) in enumerate([(720, (148, 119, 145), 120), (850, (199, 164, 172), 180), (960, (237, 204, 190), 225)]):
    cloud = Image.new("RGBA", img.size, (0, 0, 0, 0))
    cd = ImageDraw.Draw(cloud)
    for _ in range(18):
        x = rng.randint(-80, W + 80)
        y = yy + rng.randint(-45, 70)
        rw = rng.randint(110, 250)
        rh = rng.randint(40, 90)
        cd.ellipse([x - rw // 2, y - rh // 2, x + rw // 2, y + rh // 2], fill=(*col, alpha))
    cloud = cloud.filter(ImageFilter.GaussianBlur(14))
    img.alpha_composite(cloud)
d = ImageDraw.Draw(img, "RGBA")
# island base above the clouds
d.ellipse([112, 792, 735, 908], fill=(87, 84, 112, 255))
d.ellipse([171, 772, 680, 873], fill=(118, 113, 123, 240))
# central tower with books/arches
for k, (ww, hh, yy, col) in enumerate([(365, 110, 742, (79, 72, 96)), (288, 180, 654, (101, 85, 102)), (218, 246, 574, (126, 98, 108)), (150, 280, 526, (153, 111, 110))]):
    d.rounded_rectangle([420 - ww // 2, yy, 420 + ww // 2, yy + hh], radius=16, fill=(*col, 255))
    d.pieslice([420 - ww // 2 + 10, yy - ww // 4 + 10, 420 + ww // 2 - 10, yy + ww // 4 + 10], 180, 360, fill=(*col, 255))
# glowing arched windows
for row, (y, count, ww) in enumerate([(705, 5, 25), (640, 4, 26), (570, 3, 30), (522, 2, 32)]):
    for i in range(count):
        xx = 420 + (i - (count - 1) / 2) * (ww + 26)
        d.rounded_rectangle([xx - ww // 2, y, xx + ww // 2, y + 44], radius=12, fill=(255, 207, 139, 235))
        d.rectangle([xx - 2, y + 5, xx + 2, y + 44], fill=(146, 100, 99, 120))
# staircase in the sky
for i in range(15):
    x = 200 + i * 17
    y = 735 - i * 21
    w = 95 - i * 3
    d.rounded_rectangle([x, y, x + w, y + 12], radius=4, fill=(240, 201, 154, 190 - i * 7))
# floating books
for bx, by, bw, bh, ang in [(577, 370, 109, 150, 14), (676, 442, 86, 122, -11), (120, 512, 85, 116, -17), (208, 349, 65, 91, 13), (667, 596, 58, 80, 22)]:
    card = Image.new("RGBA", (bw + 50, bh + 30), (0, 0, 0, 0))
    cd = ImageDraw.Draw(card)
    cd.rounded_rectangle([25, 15, 25 + bw, 15 + bh], radius=7, fill=(35, 47, 73, 255))
    cd.rectangle([25, 15, 40, 15 + bh], fill=(232, 175, 111, 255))
    cd.rectangle([52, 37, 25 + bw - 12, 43], fill=(203, 172, 131, 230))
    cd.rectangle([52, 56, 25 + bw - 30, 61], fill=(157, 147, 144, 190))
    cd.ellipse([25 + bw // 2 - 9, 15 + bh // 2, 25 + bw // 2 + 9, 15 + bh // 2 + 18], outline=(232, 187, 133, 230), width=3)
    card = card.rotate(ang, resample=Image.Resampling.BICUBIC, expand=False)
    img.alpha_composite(card, (bx - 25, by - 15))
d = ImageDraw.Draw(img, "RGBA")
text(d, (78, 82), "第 六 幕", 30, (255, 229, 191), "la")
text(d, (78, 136), "云 端 的 图 书 馆", 59, (255, 245, 225), "la")
text(d, (78, 230), "当第一缕晨光照来，所有的故事都有了屋顶。", 26, (246, 227, 211), "la")
text(d, (W // 2, 1028), "“ 我们读过的每一页，都会成为归处。 ”", 35, (255, 239, 210), "ma")
text(d, (W - 64, 1128), "07", 42, (255, 231, 194), "ra")
save(img, 7)

# 08 — Dawn and a paper boat
img = page_base((28, 65, 101), (235, 169, 118), (255, 211, 143))
add_glow(img, (586, 462), 215, (255, 234, 172), 65, 80)
d = ImageDraw.Draw(img, "RGBA")
d.ellipse([470, 346, 708, 584], fill=(255, 241, 202, 250))
# soft clouds in morning sky
cloud = Image.new("RGBA", img.size, (0, 0, 0, 0))
cd = ImageDraw.Draw(cloud)
for _ in range(20):
    x = random.Random(_).randint(0, W)
    y = random.Random(_ + 40).randint(250, 550)
    rw = random.Random(_ + 9).randint(120, 270)
    rh = random.Random(_ + 4).randint(16, 38)
    cd.ellipse([x - rw // 2, y - rh // 2, x + rw // 2, y + rh // 2], fill=(255, 222, 183, 40))
img.alpha_composite(cloud.filter(ImageFilter.GaussianBlur(12)))
d = ImageDraw.Draw(img, "RGBA")
for k in range(7):
    wave(img, 660 + k * 61, lerp((110, 137, 150), (28, 67, 99), k / 6), 17 + k * 2, k * 0.85 + 0.4, 200)
d = ImageDraw.Draw(img, "RGBA")
# Sun reflection
for k in range(20):
    y = 690 + k * 19
    ww = max(8, 84 - k * 3) + random.Random(k).randint(-14, 14)
    d.rounded_rectangle([586 - ww, y, 586 + ww, y + 4], radius=2, fill=(255, 217, 157, max(20, 170 - k * 7)))
# Paper boat
bx, by = 412, 820
d.polygon([(bx - 142, by), (bx + 142, by), (bx + 94, by + 74), (bx - 94, by + 74)], fill=(247, 236, 215, 255))
d.polygon([(bx, by - 132), (bx + 142, by), (bx, by - 15)], fill=(231, 218, 194, 255))
d.polygon([(bx, by - 132), (bx - 142, by), (bx, by - 15)], fill=(255, 243, 222, 255))
d.line([(bx, by - 132), (bx, by - 15)], fill=(194, 168, 143, 150), width=2)
# Bookmark sail with tiny star
d.line([(bx + 2, by - 20), (bx + 4, by - 174)], fill=(96, 66, 54, 230), width=4)
d.polygon([(bx + 8, by - 170), (bx + 78, by - 139), (bx + 8, by - 99)], fill=(238, 174, 113, 240))
d.ellipse([bx + 35, by - 142, bx + 47, by - 130], fill=(255, 243, 204, 245))
# reflection under boat
for k in range(4):
    y = by + 98 + k * 15
    d.line([(bx - 165 + k * 25, y), (bx + 165 - k * 25, y)], fill=(34, 76, 103, 95 - k * 16), width=3)
# birds
for xx, yy, ss in [(182, 368, 18), (238, 415, 12), (706, 283, 11)]:
    d.arc([xx - ss, yy - ss // 2, xx, yy + ss // 2], 205, 335, fill=(45, 57, 79, 210), width=3)
    d.arc([xx, yy - ss // 2, xx + ss, yy + ss // 2], 205, 335, fill=(45, 57, 79, 210), width=3)
text(d, (78, 82), "终 章", 30, (255, 235, 199), "la")
text(d, (78, 136), "下 一 页", 67, (255, 247, 228), "la")
text(d, (78, 234), "晨光把海面翻到了崭新的一页。", 27, (255, 237, 211), "la")
text(d, (W // 2, 996), "“ 故事没有结束，", 38, (255, 242, 216), "ma")
text(d, (W // 2, 1053), "  它只是等你，再翻一页。 ”", 38, (255, 242, 216), "ma")
save(img, 8)

print("Generated", len(list(OUT.glob("*.png"))), "original pages at", OUT)

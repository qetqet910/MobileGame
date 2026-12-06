"""
스테이지 배경 3세트를 만듭니다. 각 세트: 하늘(bg_sky_N), 먼 층(bg_far_N), 가까운 층(bg_near_N), 길(bg_street_N).
  1: 부두 창고가 - 안개 낀 청록빛 밤, 화물선과 크레인, 나무 부두
  2: 재즈 거리   - 보랏빛 밤, 네온 간판, 젖은 아스팔트
  3: 시청 마천루 - 핏빛 노을, 아르데코 첨탑, 탐조등, 대리석 광장
가까운 층·먼 층은 가로로 이어 붙일 수 있게(타일) 만듭니다.
"""
import math
import os
import random

from PIL import Image, ImageDraw

from gen_assets import c, rect, shade


def gradient(w, h, top, bottom):
    img = Image.new("RGBA", (w, h))
    px = img.load()
    for y in range(h):
        t = y / (h - 1)
        col = tuple(int(top[k] + (bottom[k] - top[k]) * t) for k in range(3)) + (255,)
        for x in range(w):
            px[x, y] = col
    return img


def sky(out, n, top, bottom, moon, moon_color, stars, searchlights=False, fog=None):
    w, h = 128, 128
    img = gradient(w, h, top, bottom)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    rnd = random.Random(n)
    for _ in range(stars):
        gd.point([rnd.randrange(w), rnd.randrange(70)], fill=c(220, 220, 255, rnd.randrange(80, 220)))
    if moon:
        mx, my = moon
        for r, a in ((18, 16), (14, 28), (11, 50)):
            gd.ellipse([mx - r, my - r, mx + r, my + r], fill=(*moon_color[:3], a))
    if searchlights:
        for base_x, angle in ((20, -0.35), (70, 0.25), (110, -0.15)):
            for k in range(3):
                dx = math.tan(angle) * h
                gd.polygon([(base_x - 2 - k, h), (base_x + 2 + k, h),
                            (base_x + dx + 8 + k * 3, 0), (base_x + dx - 8 - k * 3, 0)], fill=c(255, 230, 180, 12))
    if fog:
        for y in range(h - 40, h):
            a = int((y - (h - 40)) / 40 * fog[3])
            gd.line([0, y, w, y], fill=(*fog[:3], a))
    img = Image.alpha_composite(img, glow)
    if moon:
        d = ImageDraw.Draw(img)
        mx, my = moon
        d.ellipse([mx - 8, my - 8, mx + 8, my + 8], fill=moon_color)
        d.ellipse([mx - 4, my - 4, mx, my], fill=shade(moon_color, 0.9))
    img.save(os.path.join(out, f"bg_sky_{n}.png"))


class Layer:
    """가로 타일 그림. 오른쪽 끝을 넘는 도형은 왼쪽에도 같이 그려서 이음매가 없게 합니다."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        self.img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.top_marks = []

    def rect(self, x0, y0, x1, y1, color, glow=False):
        d = ImageDraw.Draw(self.glow if glow else self.img)
        for off in (0, -self.w, self.w):
            rect(d, x0 + off, y0, x1 + off, y1, color)

    def poly(self, points, color, glow=False):
        d = ImageDraw.Draw(self.glow if glow else self.img)
        for off in (0, -self.w, self.w):
            d.polygon([(x + off, y) for x, y in points], fill=color)

    def line(self, points, color, width=1):
        d = ImageDraw.Draw(self.img)
        for off in (0, -self.w, self.w):
            d.line([(x + off, y) for x, y in points], fill=color, width=width)

    def mark(self, x0, y0, x1, y1, color):
        """빛 번짐 뒤에 위에 덧그릴 것(네온 글자 등)."""
        self.top_marks.append((x0, y0, x1, y1, color))

    def save(self, path):
        img = Image.alpha_composite(self.img, self.glow)
        d = ImageDraw.Draw(img)
        for x0, y0, x1, y1, color in self.top_marks:
            for off in (0, -self.w, self.w):
                rect(d, x0 + off, y0, x1 + off, y1, color)
        img.save(path)


def windows(layer, rnd, x, y0, bw, h, rate, warm=c(220, 180, 90)):
    for wy in range(y0 + 4, h - 6, 5):
        for wx in range(x + 3, x + bw - 3, 4):
            if rnd.random() < rate:
                layer.rect(wx, wy, wx + 1, wy + 1, shade(warm, rnd.uniform(0.55, 1.0)))


def lamps(layer, xs, color=c(255, 230, 150)):
    h = layer.h
    for lx in xs:
        for k in range(1, 15):
            layer.rect(lx + 4 - k, h - 44 + k * 3, lx + 4 + k, h - 42 + k * 3, (*color[:3], 16), glow=True)
        layer.mark(lx, h - 46, lx + 1, h - 1, c(16, 16, 20))
        layer.mark(lx - 2, h - 48, lx + 5, h - 46, c(16, 16, 20))
        layer.mark(lx + 3, h - 45, lx + 5, h - 44, color)


# ---------------------------------------------------------------- 1. 부두

def docks(out):
    sky(out, 1, (8, 20, 28), (52, 78, 80), moon=(30, 26), moon_color=c(210, 220, 210), stars=20,
        fog=(150, 175, 170, 90))
    # 먼 층: 바다 위 화물선과 크레인
    far = Layer(256, 96)
    rnd = random.Random(11)
    col = c(30, 48, 56)
    far.rect(0, 84, 255, 95, c(24, 40, 48))
    for x in (10, 120, 190):
        hw = rnd.randint(50, 64)
        far.poly([(x, 70), (x + hw, 70), (x + hw - 6, 86), (x + 6, 86)], col)
        far.rect(x + 10, 58, x + 26, 70, col)
        far.rect(x + 16, 46, x + 20, 58, col)
        far.rect(x + 40, 62, x + 44, 70, col)
        far.rect(x + 14, 62, x + 15, 63, c(230, 200, 120))
    for x in (80, 236):
        far.rect(x, 30, x + 2, 86, col)
        far.rect(x - 20, 30, x + 24, 32, col)
        far.line([(x - 20, 32), (x - 20, 50)], col)
    far.save(os.path.join(out, "bg_far_1.png"))
    # 가까운 층: 박공지붕 창고, 나무 상자, 크레인
    near = Layer(256, 112)
    rnd = random.Random(12)
    x = 0
    while x < 256:
        bw, bh = rnd.randint(44, 66), rnd.randint(42, 64)
        y0 = 112 - bh
        wall = shade(c(46, 40, 38), rnd.uniform(0.85, 1.15))
        near.rect(x, y0, x + bw - 1, 111, wall)
        near.poly([(x - 2, y0), (x + bw // 2, y0 - 14), (x + bw + 1, y0)], shade(wall, 0.8))
        for sx in range(x + 2, x + bw - 2, 3):
            near.rect(sx, y0 + 2, sx, 111, shade(wall, 0.85))
        near.rect(x + bw // 2 - 8, 111 - 22, x + bw // 2 + 8, 111, c(26, 22, 22))
        near.rect(x + 6, y0 + 8, x + 12, y0 + 12, c(220, 180, 100))
        if rnd.random() < 0.6:
            near.rect(x + 4, y0 + 18, x + 20, y0 + 22, c(80, 200, 220, 60), glow=True)
            near.mark(x + 5, y0 + 19, x + 19, y0 + 21, c(120, 230, 240))
        x += bw + rnd.randint(4, 10)
    for cx0 in (30, 150):
        near.rect(cx0, 104, cx0 + 14, 111, c(110, 80, 50))
        near.rect(cx0 + 4, 96, cx0 + 14, 103, c(96, 70, 44))
        near.rect(cx0, 104, cx0 + 14, 104, c(70, 50, 30))
    crane = c(20, 26, 30)
    near.rect(214, 20, 217, 111, crane)
    for y in range(24, 110, 8):
        near.line([(214, y), (217, y + 8)], c(40, 50, 54))
    near.rect(180, 18, 250, 21, crane)
    near.line([(184, 21), (184, 46)], crane)
    near.rect(181, 46, 187, 50, c(120, 90, 40))
    lamps(near, (96, 236), color=c(200, 240, 230))
    near.save(os.path.join(out, "bg_near_1.png"))
    # 길: 나무 부두 판자
    w, h = 128, 64
    img = Image.new("RGBA", (w, h), c(70, 52, 36))
    d = ImageDraw.Draw(img)
    rnd = random.Random(13)
    rect(d, 0, 0, w - 1, 8, c(56, 56, 60))
    rect(d, 0, 9, w - 1, 10, c(30, 24, 20))
    for y in range(11, h, 7):
        rect(d, 0, y, w - 1, y, c(40, 30, 22))
        for x in range(rnd.randint(0, 20), w, rnd.randint(28, 40)):
            rect(d, x, y + 1, x, y + 6, c(46, 34, 24))
    for _ in range(80):
        d.point([rnd.randrange(w), rnd.randrange(12, h)], fill=c(88, 66, 46))
    for bx in (16, 80):
        rect(d, bx, 1, bx + 5, 8, c(30, 30, 34))
        rect(d, bx - 1, 1, bx + 6, 2, c(50, 50, 56))
    img.save(os.path.join(out, "bg_street_1.png"))


# ---------------------------------------------------------------- 2. 재즈 거리

def jazz(out):
    sky(out, 2, (10, 12, 30), (70, 44, 78), moon=(96, 28), moon_color=c(236, 230, 205), stars=40)
    for n, (w, h, color, min_h, max_h, rate, neon, seed) in (
            ("bg_far_2", (256, 96, c(38, 40, 64), 30, 88, 0.08, False, 5)),
            ("bg_near_2", (256, 112, c(22, 22, 34), 40, 108, 0.05, True, 7))):
        layer = Layer(w, h)
        rnd = random.Random(seed)
        x = 0
        while x < w:
            bw, bh = rnd.randint(14, 34), rnd.randint(min_h, max_h)
            y0 = h - bh
            col = shade(color, rnd.uniform(0.85, 1.15))
            layer.rect(x, y0, x + bw - 1, h - 1, col)
            if rnd.random() < 0.3:
                layer.rect(x + 3, y0 - 4, x + bw - 4, y0 - 1, col)
            windows(layer, rnd, x, y0, bw, h, rate)
            if neon and rnd.random() < 0.35:
                nc = rnd.choice([c(255, 70, 150), c(80, 220, 255), c(255, 200, 60)])
                ny = y0 + rnd.randint(6, max(7, bh // 2))
                layer.rect(x + 1, ny - 2, x + 14, ny + 6, (*nc[:3], 70), glow=True)
                layer.mark(x + 3, ny, x + 12, ny + 4, nc)
                layer.mark(x + 4, ny + 1, x + 11, ny + 3, shade(nc, 0.6))
            if neon and rnd.random() < 0.4:
                for fy in range(y0 + 8, h - 10, 12):
                    layer.rect(x + 2, fy, x + 10, fy, c(10, 10, 14))
                    layer.line([(x + 2, fy), (x + 10, fy + 12)], c(10, 10, 14))
            x += bw + rnd.randint(0, 3)
        if neon:
            lamps(layer, (40, 168))
        layer.save(os.path.join(out, n + ".png"))
    w, h = 128, 64
    img = Image.new("RGBA", (w, h), c(34, 34, 44))
    d = ImageDraw.Draw(img)
    rnd = random.Random(9)
    rect(d, 0, 0, w - 1, 9, c(66, 64, 74))
    rect(d, 0, 10, w - 1, 11, c(24, 22, 28))
    for x in range(0, w, 16):
        rect(d, x, 0, x, 9, c(52, 50, 60))
    for _ in range(140):
        d.point([rnd.randrange(w), rnd.randrange(13, h)], fill=c(48, 48, 60))
    refl = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    rd = ImageDraw.Draw(refl)
    for x0, col in ((20, c(255, 70, 150, 50)), (70, c(80, 220, 255, 45)), (104, c(255, 220, 140, 40))):
        for y in range(14, h, 3):
            ww = rnd.randint(3, 7)
            rect(rd, x0 - ww // 2, y, x0 + ww // 2, y, col)
    Image.alpha_composite(img, refl).save(os.path.join(out, "bg_street_2.png"))


# ---------------------------------------------------------------- 3. 시청 마천루

def uptown(out):
    sky(out, 3, (26, 8, 14), (130, 56, 40), moon=(100, 34), moon_color=c(250, 210, 160), stars=10,
        searchlights=True)
    # 먼 층: 첨탑이 있는 아르데코 고층 건물
    far = Layer(256, 96)
    rnd = random.Random(21)
    x = 0
    while x < 256:
        bw, bh = rnd.randint(18, 30), rnd.randint(50, 92)
        y0 = 96 - bh
        col = shade(c(44, 22, 26), rnd.uniform(0.85, 1.15))
        far.rect(x, y0, x + bw - 1, 95, col)
        far.rect(x + 3, y0 - 6, x + bw - 4, y0 - 1, col)
        far.rect(x + 6, y0 - 11, x + bw - 7, y0 - 7, col)
        far.rect(x + bw // 2 - 1, y0 - 20, x + bw // 2, y0 - 12, col)
        windows(far, rnd, x, y0, bw, 96, 0.06, warm=c(240, 170, 90))
        x += bw + rnd.randint(1, 6)
    far.save(os.path.join(out, "bg_far_3.png"))
    # 가까운 층: 금색 띠를 두른 계단식 건물, 시청 돔
    near = Layer(256, 112)
    rnd = random.Random(22)
    x = 0
    while x < 256:
        bw, bh = rnd.randint(28, 44), rnd.randint(56, 106)
        y0 = 112 - bh
        col = shade(c(28, 16, 20), rnd.uniform(0.85, 1.15))
        near.rect(x, y0, x + bw - 1, 111, col)
        near.rect(x + 4, y0 - 6, x + bw - 5, y0 - 1, col)
        for gy in (y0, y0 + 12):
            near.rect(x, gy, x + bw - 1, gy, c(170, 130, 60))
        for vx in range(x + 4, x + bw - 3, 6):
            near.rect(vx, y0 + 14, vx, 111, shade(col, 1.25))
        windows(near, rnd, x, y0 + 14, bw, 112, 0.05, warm=c(250, 190, 110))
        if rnd.random() < 0.25:
            near.rect(x + bw // 2 - 4, y0 - 20, x + bw // 2 + 3, y0 - 7, c(180, 30, 40))
            near.rect(x + bw // 2 - 1, y0 - 26, x + bw // 2, y0 - 20, c(20, 20, 20))
        x += bw + rnd.randint(2, 6)
    # 시청 돔
    near.rect(110, 56, 160, 111, c(36, 26, 28))
    near.poly([(112, 56), (135, 34), (158, 56)], c(44, 32, 32))
    for px_ in range(114, 158, 6):
        near.rect(px_, 62, px_ + 2, 111, c(70, 56, 52))
    near.rect(132, 24, 138, 34, c(170, 130, 60))
    lamps(near, (60, 196), color=c(255, 210, 160))
    near.save(os.path.join(out, "bg_near_3.png"))
    # 길: 대리석 광장
    w, h = 128, 64
    img = Image.new("RGBA", (w, h), c(70, 62, 64))
    d = ImageDraw.Draw(img)
    rnd = random.Random(23)
    rect(d, 0, 0, w - 1, 9, c(110, 100, 96))
    rect(d, 0, 10, w - 1, 11, c(170, 130, 60))
    for y in range(12, h, 13):
        rect(d, 0, y, w - 1, y, c(56, 48, 50))
    for x in range(0, w, 32):
        rect(d, x, 12, x, h - 1, c(56, 48, 50))
    for _ in range(60):
        d.point([rnd.randrange(w), rnd.randrange(12, h)], fill=c(92, 84, 86))
    img.save(os.path.join(out, "bg_street_3.png"))


def generate(out):
    docks(out)
    jazz(out)
    uptown(out)

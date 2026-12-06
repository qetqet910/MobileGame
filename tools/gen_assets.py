"""
룰렛 택틱스(하드보일드 판타지) 에셋 생성기.
외부 에셋 없이 픽셀아트 스프라이트 시트, 배경, 효과, 효과음을 코드로 그립니다.
실행: 프로젝트 루트에서  python tools/gen_assets.py

캐릭터 시트 규격: 칸 32x40px, 4열 x 4행 (128x160)
  0행 대기(Idle) 4프레임 / 1행 걷기(Walk) 4 / 2행 공격(Attack) 4 / 3행 쓰러짐(Dead) 4
  모든 캐릭터는 오른쪽을 봅니다. 적은 게임에서 좌우를 뒤집어 그립니다.
"""
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")
RAW = os.path.join(ROOT, "app", "src", "main", "res", "raw")
W, H = 32, 40
CX = 14
OUTLINE = (14, 10, 18, 255)
SKIN = (232, 200, 168, 255)
SKIN_SHADOW = (168, 126, 100, 255)
GOLD = (236, 196, 72, 255)


def c(r, g, b, a=255):
    return (r, g, b, a)


def shade(color, f):
    return tuple(max(0, min(255, int(v * f))) for v in color[:3]) + (255,)


def rect(d, x0, y0, x1, y1, color):
    if x1 < x0 or y1 < y0:
        return
    d.rectangle([x0, y0, x1, y1], fill=color)


def add_outline(img):
    """투명 픽셀 중 그림과 맞닿은 곳을 검게 칠해 윤곽선을 만듭니다."""
    px = img.load()
    w, h = img.size
    marks = []
    for y in range(h):
        for x in range(w):
            if px[x, y][3] != 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and px[nx, ny][3] > 0 and px[nx, ny] != OUTLINE:
                    marks.append((x, y))
                    break
    for x, y in marks:
        px[x, y] = OUTLINE
    return img


# ---------------------------------------------------------------- 캐릭터

def draw_weapon(d, p, arm, hx, hy, strike, frame):
    """hx, hy: 손 위치. arm: 팔 자세. strike: 공격이 맞는 프레임인지."""
    weapon = p["weapon"]
    dark = c(46, 46, 54)
    if weapon in ("pistol", "tommy"):
        if arm == "forward":
            if weapon == "pistol":
                rect(d, hx + 1, hy - 1, hx + 5, hy, dark)
                rect(d, hx + 1, hy + 1, hx + 2, hy + 2, dark)
            else:
                rect(d, hx, hy - 1, hx + 9, hy + 1, dark)
                rect(d, hx + 2, hy + 2, hx + 5, hy + 4, c(70, 50, 36))
                rect(d, hx - 3, hy, hx - 1, hy + 1, c(90, 60, 40))
            if strike:
                fx = hx + (6 if weapon == "pistol" else 10)
                rect(d, fx, hy - 2, fx + 2, hy + 1, c(255, 210, 90))
                rect(d, fx + 1, hy - 1, fx + 3, hy, c(255, 255, 230))
        else:
            rect(d, hx, hy + 1, hx + 1, hy + 4, dark)
    elif weapon == "rifle":
        wood = c(96, 64, 40)
        if arm == "forward":
            rect(d, hx - 6, hy, hx + 13, hy, dark)
            rect(d, hx - 6, hy + 1, hx - 1, hy + 2, wood)
            rect(d, hx + 1, hy - 2, hx + 4, hy - 1, dark)  # 조준경
            if strike:
                rect(d, hx + 14, hy - 1, hx + 16, hy + 1, c(255, 220, 120))
                rect(d, hx + 15, hy, hx + 17, hy, c(255, 255, 230))
        else:
            rect(d, hx + 1, hy - 14, hx + 1, hy + 3, dark)
            rect(d, hx + 1, hy - 1, hx + 2, hy + 3, wood)
    elif weapon == "knuckle":
        if arm == "forward":
            rect(d, hx, hy - 1, hx + 2, hy + 1, GOLD)
            if strike:
                rect(d, hx + 3, hy - 3, hx + 3, hy - 2, c(255, 255, 220))
                rect(d, hx + 4, hy, hx + 5, hy, c(255, 255, 220))
                rect(d, hx + 3, hy + 2, hx + 3, hy + 3, c(255, 255, 220))
        else:
            rect(d, hx, hy, hx + 1, hy + 1, GOLD)
    elif weapon == "fist":
        stone = shade(p["coat"], 1.2)
        rect(d, hx - 1, hy - 2, hx + 3, hy + 2, stone)
        if strike:
            rect(d, hx + 4, hy - 3, hx + 5, hy + 3, c(255, 255, 220, 200))
    elif weapon in ("bat", "baton"):
        col = c(130, 86, 50) if weapon == "bat" else c(30, 30, 36)
        if arm == "up":
            rect(d, hx, hy - 9, hx + 1, hy, col)
        elif arm == "forward":
            rect(d, hx + 1, hy - 1, hx + 10, hy, col)
            if weapon == "bat":
                rect(d, hx + 7, hy - 2, hx + 10, hy + 1, col)
            if strike:
                rect(d, hx + 11, hy - 3, hx + 12, hy + 2, c(255, 255, 220, 200))
        else:
            rect(d, hx, hy, hx + 1, hy + 8, col)
    elif weapon == "flask":
        green = c(90, 230, 110)
        if arm == "up":
            rect(d, hx, hy - 4, hx + 1, hy - 1, green)
            rect(d, hx, hy - 5, hx + 1, hy - 5, c(200, 200, 200))
        elif arm == "forward" and frame == 1:
            rect(d, hx + 3, hy - 3, hx + 4, hy, green)
        elif arm == "down":
            rect(d, hx, hy + 1, hx + 1, hy + 4, green)
            rect(d, hx, hy, hx + 1, hy, c(200, 200, 200))
    elif weapon == "anchor":
        iron = c(84, 86, 96)
        if arm == "up":
            rect(d, hx, hy - 12, hx + 1, hy, iron)
            rect(d, hx - 3, hy - 12, hx + 4, hy - 11, iron)
        else:
            reach = 12 if strike else 8
            rect(d, hx, hy - 1, hx + reach, hy, iron)
            rect(d, hx + reach, hy - 4, hx + reach + 1, hy + 3, iron)
            rect(d, hx + reach - 2, hy - 4, hx + reach - 1, hy - 4, iron)
            rect(d, hx + reach - 2, hy + 3, hx + reach - 1, hy + 3, iron)
            if strike:
                rect(d, hx + reach + 3, hy - 4, hx + reach + 4, hy + 4, c(255, 255, 220, 200))
    elif weapon == "shield":
        steel = c(130, 140, 160)
        off = 3 if strike else 0
        rect(d, CX + 5 + off, 16, CX + 8 + off, 33, steel)
        rect(d, CX + 6 + off, 17, CX + 6 + off, 32, c(190, 200, 220))
        rect(d, CX + 5 + off, 24, CX + 8 + off, 24, shade(steel, 0.7))


def draw_char(p, kind, frame):
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    b = p.get("bulk", 0)
    coat = p["coat"]
    coat_dark = shade(coat, 0.7)
    pants = p["pants"]
    accent = p["accent"]
    skin = p.get("skin", SKIN)
    skin_shadow = p.get("skin_shadow", SKIN_SHADOW)

    bob, leg_a, arm, strike = 0, 0, "down", False
    if kind == "idle":
        bob = (0, 0, 1, 1)[frame]
    elif kind == "walk":
        leg_a = (-2, 0, 2, 0)[frame]
        bob = (0, 1, 0, 1)[frame]
    elif kind == "attack":
        if p["weapon"] in ("bat", "baton", "flask", "anchor"):
            arm = ("up", "forward", "forward", "down")[frame]
        elif p["weapon"] == "shield":
            arm = "down"
        else:
            arm = ("down", "forward", "forward", "forward")[frame]
        strike = frame in (1, 2) if p["weapon"] != "flask" else frame == 1
        if p["weapon"] in ("pistol", "tommy", "rifle"):
            strike = frame == 1 or (p["weapon"] == "tommy" and frame == 3)
    if p["weapon"] == "rifle" and kind == "attack":
        arm = "forward"

    # 뒷팔
    rect(d, CX - 4 - b, 19 + bob, CX - 3 - b, 26 + bob, coat_dark)
    # 다리
    la, lb = leg_a, -leg_a
    rect(d, CX - 3 + la, 31, CX - 1 + la, 37, pants)
    rect(d, CX + 1 + lb, 31, CX + 3 + lb, 37, shade(pants, 0.85))
    rect(d, CX - 3 + la, 38, CX + la, 38, c(20, 18, 20))
    rect(d, CX + 1 + lb, 38, CX + 4 + lb, 38, c(20, 18, 20))
    # 몸통(코트)
    top = 18 + bob
    rect(d, CX - 4 - b, top, CX + 4 + b, 30, coat)
    if p.get("flare", True):
        rect(d, CX - 5 - b, 27, CX + 5 + b, 31 + (1 if kind != "walk" else 0), coat)
        rect(d, CX - 5 - b, 31, CX - 5 - b, 31, coat_dark)
    rect(d, CX - 4 - b, top, CX - 3 - b, 30, coat_dark)  # 그늘진 등
    rect(d, CX - 4 - b, 25 + bob, CX + 4 + b, 25 + bob, shade(coat, 0.55))  # 허리띠
    if p.get("shirt"):
        rect(d, CX + 1, top, CX + 3 + b, 24 + bob, p["shirt"])
    if p.get("tie", True):
        rect(d, CX + 2, top, CX + 2, 23 + bob, accent)
    if p.get("badge"):
        rect(d, CX + 2 + b, 21 + bob, CX + 3 + b, 22 + bob, GOLD)
    if p.get("epaulet"):
        rect(d, CX - 3 - b, top, CX + 3 + b, top, GOLD)
    if p.get("rose"):
        rect(d, CX + 3, 20 + bob, CX + 3, 20 + bob, c(220, 40, 50))
    # 머리
    hb = 1 if p.get("bighead") else 0
    rect(d, CX - 2 - hb, 10 + bob - hb, CX + 3 + hb, 17 + bob, skin)
    rect(d, CX - 2 - hb, 10 + bob - hb, CX - 1 - hb, 17 + bob, skin_shadow)
    rect(d, CX + 4 + hb, 13 + bob, CX + 4 + hb, 14 + bob, skin)  # 코
    eye = p.get("eye", c(20, 16, 20))
    rect(d, CX + 2 + hb, 13 + bob, CX + 2 + hb, 13 + bob, eye)
    if p.get("beard"):
        rect(d, CX - 1 - hb, 15 + bob, CX + 4 + hb, 17 + bob, p["beard"])
    if p.get("shades"):
        rect(d, CX, 12 + bob, CX + 4 + hb, 13 + bob, c(10, 10, 14))
    if p.get("goggles"):
        rect(d, CX - 2, 10 + bob, CX + 4, 10 + bob, accent)
        rect(d, CX + 2, 9 + bob, CX + 4, 10 + bob, c(250, 220, 120))
    if p.get("cigar"):
        rect(d, CX + 4 + hb, 15 + bob, CX + 6 + hb, 15 + bob, c(120, 80, 50))
        rect(d, CX + 7 + hb, 15 + bob, CX + 7 + hb, 15 + bob, c(255, 90, 40))
    # 목 장식
    if p.get("scarf"):
        rect(d, CX - 3, 17 + bob, CX + 3, 18 + bob, accent)
        rect(d, CX - 5 - b, 18 + bob, CX - 4 - b, 22 + bob, accent)
    if p.get("bowtie"):
        rect(d, CX + 1, 18 + bob, CX + 4, 18 + bob, c(200, 40, 50))
    # 모자
    hat = p["hat"]
    hc = p.get("hat_color", c(40, 40, 46))
    if hat == "fedora":
        rect(d, CX - 4, 10 + bob, CX + 6, 10 + bob, hc)
        rect(d, CX - 2, 6 + bob, CX + 4, 9 + bob, hc)
        rect(d, CX - 2, 9 + bob, CX + 4, 9 + bob, p.get("band", accent))
        rect(d, CX, 6 + bob, CX + 2, 6 + bob, shade(hc, 0.7))
    elif hat == "cap":
        rect(d, CX - 3, 8 + bob, CX + 3, 10 + bob, hc)
        rect(d, CX + 3, 10 + bob, CX + 6, 10 + bob, shade(hc, 0.8))
    elif hat == "police":
        rect(d, CX - 3, 6 + bob, CX + 4, 8 + bob, hc)
        rect(d, CX - 2, 9 + bob, CX + 3, 9 + bob, c(20, 20, 26))
        rect(d, CX + 2, 10 + bob, CX + 6, 10 + bob, c(16, 16, 20))
        rect(d, CX + 1, 7 + bob, CX + 1, 7 + bob, GOLD)
    elif hat == "hair":
        rect(d, CX - 2, 9 + bob, CX + 3, 10 + bob, p.get("hair", c(40, 30, 24)))
        rect(d, CX - 3, 10 + bob, CX - 2, 13 + bob, p.get("hair", c(40, 30, 24)))
    # 앞팔과 무기
    if arm == "down":
        rect(d, CX + 1, 19 + bob, CX + 3, 26 + bob, coat)
        rect(d, CX + 1, 27 + bob, CX + 3, 27 + bob, skin)
        hx, hy = CX + 1, 27 + bob
    elif arm == "forward":
        rect(d, CX + 1, 20 + bob, CX + 8, 22 + bob, coat)
        rect(d, CX + 9, 20 + bob, CX + 10, 22 + bob, skin)
        hx, hy = CX + 10, 21 + bob
    else:  # up
        rect(d, CX + 1, 12 + bob, CX + 3, 19 + bob, coat)
        rect(d, CX + 1, 11 + bob, CX + 3, 11 + bob, skin)
        hx, hy = CX + 1, 11 + bob
    draw_weapon(d, p, arm, hx, hy, strike, frame)
    return add_outline(img)


def death_frames(p):
    base = draw_char(p, "idle", 0)
    frames = []
    for angle, tx, fade in ((25, 0, 1.0), (55, 4, 1.0), (85, 9, 1.0), (88, 9, 0.45)):
        f = base.rotate(angle, resample=Image.NEAREST, center=(CX, 38), translate=(tx, 0))
        if fade < 1.0:
            alpha = f.getchannel("A").point(lambda v: int(v * fade))
            f.putalpha(alpha)
        frames.append(f)
    return frames


def character_sheet(p, name):
    sheet = Image.new("RGBA", (W * 4, H * 4), (0, 0, 0, 0))
    for row, kind in enumerate(("idle", "walk", "attack")):
        for i in range(4):
            sheet.paste(draw_char(p, kind, i), (i * W, row * H))
    for i, f in enumerate(death_frames(p)):
        sheet.paste(f, (i * W, 3 * H), f)
    sheet.save(os.path.join(OUT, name + ".png"))


CHARACTERS = {
    # 우리 유닛 (accent는 GameData의 유닛 색과 같게)
    "unit_enforcer": dict(coat=c(112, 74, 50), pants=c(58, 44, 36), hat="cap", hat_color=c(84, 84, 90),
                          accent=c(220, 70, 60), scarf=True, tie=False, weapon="knuckle", bulk=1),
    "unit_hitman": dict(coat=c(42, 42, 50), pants=c(30, 30, 36), hat="fedora", hat_color=c(34, 34, 40),
                        accent=c(160, 110, 240), shirt=c(210, 210, 215), weapon="pistol"),
    "unit_sniper": dict(coat=c(70, 84, 64), pants=c(44, 50, 42), hat="fedora", hat_color=c(58, 66, 54),
                        accent=c(110, 210, 120), tie=False, scarf=True, weapon="rifle"),
    "unit_bodyguard": dict(coat=c(40, 50, 84), pants=c(30, 36, 60), hat="none", shades=True,
                           accent=c(110, 160, 240), shirt=c(220, 220, 225), weapon="shield", bulk=2),
    "unit_alchemist": dict(coat=c(96, 64, 74), pants=c(52, 40, 46), hat="hair", hair=c(150, 150, 150),
                           accent=c(255, 170, 60), goggles=True, tie=False, weapon="flask"),
    # 적
    "enemy_thug": dict(coat=c(196, 190, 176), pants=c(80, 60, 44), hat="cap", hat_color=c(96, 70, 50),
                       accent=c(60, 40, 30), flare=False, weapon="bat", bulk=1),
    "enemy_gunman": dict(coat=c(78, 78, 90), pants=c(54, 54, 64), hat="fedora", hat_color=c(90, 90, 98),
                         band=c(20, 20, 24), accent=c(190, 40, 40), shirt=c(200, 200, 205), weapon="pistol"),
    "enemy_cop": dict(coat=c(46, 62, 112), pants=c(34, 44, 80), hat="police", hat_color=c(40, 54, 100),
                      accent=c(30, 30, 40), badge=True, flare=False, weapon="baton", bulk=1),
    "enemy_golem": dict(coat=c(112, 112, 124), pants=c(90, 90, 100), hat="none", flare=False, bulk=3,
                        skin=c(140, 140, 150), skin_shadow=c(100, 100, 112), eye=c(90, 240, 255),
                        accent=c(112, 112, 124), tie=False, bowtie=True, bighead=True, weapon="fist"),
    "enemy_boss": dict(coat=c(226, 220, 206), pants=c(200, 194, 180), hat="fedora", hat_color=c(230, 226, 214),
                       band=c(20, 20, 24), accent=c(20, 20, 24), shirt=c(40, 40, 46), rose=True,
                       cigar=True, weapon="tommy", bulk=2),
    # 스테이지 1 보스: 부두 밀수왕 (닻을 휘둘러 주변을 한꺼번에 침)
    "enemy_boss_docks": dict(coat=c(48, 60, 78), pants=c(40, 44, 54), hat="cap", hat_color=c(214, 214, 206),
                             accent=c(200, 170, 60), tie=False, beard=c(120, 110, 100), flare=False,
                             weapon="anchor", bulk=3),
    # 스테이지 3 보스: 부패한 경찰청장 (부하 경관을 부름)
    "enemy_boss_chief": dict(coat=c(30, 32, 46), pants=c(26, 28, 40), hat="police", hat_color=c(30, 36, 66),
                             accent=c(200, 40, 40), badge=True, epaulet=True, cigar=True, weapon="pistol", bulk=2),
}


# ---------------------------------------------------------------- 효과·아이콘

def fx_sheet():
    """16x16 칸, 4x4. 0행 타격 불꽃 / 1행 물약 폭발 / 2행 치료 / 3행 연기."""
    s = 16
    sheet = Image.new("RGBA", (s * 4, s * 4), (0, 0, 0, 0))
    d = ImageDraw.Draw(sheet)
    for i in range(4):
        ox = i * s
        # 타격 불꽃: 커졌다가 사라짐
        r = (2, 4, 6, 7)[i]
        a = (255, 255, 200, 110)[i]
        col = c(255, 230, 120, a)
        d.line([ox + 8 - r, 8, ox + 8 + r, 8], fill=col)
        d.line([ox + 8, 8 - r, ox + 8, 8 + r], fill=col)
        if i < 3:
            d.line([ox + 8 - r // 2, 8 - r // 2, ox + 8 + r // 2, 8 + r // 2], fill=c(255, 255, 255, a))
            d.line([ox + 8 - r // 2, 8 + r // 2, ox + 8 + r // 2, 8 - r // 2], fill=c(255, 255, 255, a))
        # 물약 폭발
        oy = s
        r = (2, 4, 6, 7)[i]
        a = (255, 230, 160, 80)[i]
        d.ellipse([ox + 8 - r, oy + 8 - r, ox + 8 + r, oy + 8 + r], outline=c(90, 230, 110, a))
        if i < 3:
            d.ellipse([ox + 8 - r // 2, oy + 8 - r // 2, ox + 8 + r // 2, oy + 8 + r // 2], fill=c(150, 255, 150, a))
        for k in range(5):
            ang = k * 1.256 + 0.3
            px, py = ox + 8 + math.cos(ang) * (r + 1), oy + 8 + math.sin(ang) * (r + 1)
            d.point([px, py], fill=c(90, 230, 110, a))
        # 치료: 위로 떠오르는 십자
        oy = s * 2
        lift = i * 2
        a = (255, 255, 200, 100)[i]
        g = c(120, 255, 140, a)
        d.rectangle([ox + 7, oy + 9 - lift, ox + 8, oy + 14 - lift], fill=g)
        d.rectangle([ox + 5, oy + 11 - lift, ox + 10, oy + 12 - lift], fill=g)
        d.point([ox + 3, oy + 6 - lift], fill=c(255, 255, 255, a))
        d.point([ox + 12, oy + 4 - lift], fill=c(255, 255, 255, a))
        # 연기
        oy = s * 3
        r = (3, 4, 5, 6)[i]
        a = (200, 160, 110, 60)[i]
        d.ellipse([ox + 8 - r, oy + 9 - r, ox + 8 + r, oy + 9 + r], fill=c(120, 120, 130, a))
        d.ellipse([ox + 4 - r // 2, oy + 7 - r // 2, ox + 4 + r // 2, oy + 7 + r // 2], fill=c(150, 150, 160, a))
    sheet.save(os.path.join(OUT, "fx_sprites.png"))


def cash_icon():
    img = Image.new("RGBA", (32, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    rect(d, 2, 4, 29, 19, c(60, 120, 70))
    rect(d, 4, 6, 27, 17, c(110, 180, 110))
    rect(d, 12, 7, 19, 16, c(60, 120, 70))
    # 가운데 $ 모양
    rect(d, 14, 8, 17, 8, c(220, 250, 210))
    rect(d, 14, 9, 14, 11, c(220, 250, 210))
    rect(d, 14, 11, 17, 11, c(220, 250, 210))
    rect(d, 17, 12, 17, 14, c(220, 250, 210))
    rect(d, 14, 14, 17, 14, c(220, 250, 210))
    rect(d, 15, 7, 16, 15, c(220, 250, 210, 120))
    add_outline(img)
    img.save(os.path.join(OUT, "icon_cash.png"))


# ---------------------------------------------------------------- 은신처

def hideout():
    w, h = 48, 72
    img = Image.new("RGBA", (w, h), c(60, 34, 30))
    d = ImageDraw.Draw(img)
    for y in range(0, h, 4):
        for x in range((y // 4 % 2) * 4, w, 8):
            rect(d, x, y, x + 6, y + 2, c(84, 46, 38))
    rect(d, 14, 30, 33, h - 1, c(30, 20, 18))
    rect(d, 16, 32, 31, h - 1, c(56, 36, 26))
    rect(d, 21, 40, 26, 43, c(255, 200, 100))
    rect(d, 28, 52, 29, 53, GOLD)
    rect(d, 6, 10, 41, 22, c(255, 60, 70, 60))
    rect(d, 8, 12, 39, 20, c(255, 70, 80))
    rect(d, 10, 14, 37, 18, c(140, 20, 30))
    for x in range(12, 36, 5):
        rect(d, x, 15, x + 2, 17, c(255, 160, 160))
    img.save(os.path.join(OUT, "bg_hideout.png"))


if __name__ == "__main__":
    import gen_audio
    import gen_ui
    import gen_world

    os.makedirs(OUT, exist_ok=True)
    for old in ("bg_sky", "bg_city_far", "bg_city_near", "bg_street"):  # 예전 이름의 배경 정리
        path = os.path.join(OUT, old + ".png")
        if os.path.exists(path):
            os.remove(path)
    for name, params in CHARACTERS.items():
        character_sheet(params, name)
    fx_sheet()
    cash_icon()
    hideout()
    gen_world.generate(OUT)
    gen_ui.generate(OUT)
    gen_audio.generate(RAW)
    print("assets written to", OUT, "and", RAW)

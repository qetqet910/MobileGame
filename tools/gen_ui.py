"""
UI 스프라이트·영웅 특징 아이콘·한글 문구 이미지를 만듭니다.
UI 그림은 "화면 가로 1.0(NDC) = 200픽셀" 기준으로 그려서 게임 안 크기와 비율이 맞습니다.
문구는 게임에 폰트 렌더링이 없어서 맑은 고딕으로 미리 그린 이미지(txt_*.png)로 넣습니다.
문구 이미지는 1080×1920 화면에서 1픽셀 = 화면 1픽셀이 되도록 크기를 정했습니다.
"""
import os
import random

from PIL import Image, ImageDraw, ImageFont

from gen_assets import GOLD, add_outline, c, rect, shade

FONT_BOLD = "C:/Windows/Fonts/malgunbd.ttf"
BRASS = c(170, 136, 70)
BRASS_LIGHT = c(230, 196, 120)
BRASS_DARK = c(96, 72, 34)
CREAM = c(240, 228, 204)
RED = c(235, 90, 90)
GRAY = c(170, 166, 160)

# 영웅 승급 이름과 특성 설명 (GameData의 Units 순서, 레벨 1·2·3)
HEROES = [
    [("행동대장", "놋쇠 너클로 근접 격투"), ("해결사", "공격 속도 +30%"), ("보스의 오른팔", "적을 쓰러뜨리면 체력 25% 회복")],
    [("히트맨", "권총으로 빠르게 연사"), ("청부업자", "한 번에 두 발 발사"), ("그림자 사신", "체력 30% 이하 적에게 피해 2배")],
    [("저격수", "아주 먼 거리에서 저격"), ("밤의 눈", "25% 확률 치명타 (피해 2배)"), ("유령 저격수", "총알이 뒤의 적까지 관통")],
    [("보디가드", "방패로 버티는 탱커"), ("철벽 경호원", "방어력 +4"), ("불사신", "한 번 쓰러져도 체력 50%로 일어남")],
    [("암시장 연금술사", "다친 동료 치료 · 물약 투척"), ("밀주 의사", "주변 동료까지 함께 치료"), ("금단의 연금술", "물약 폭발 범위 2배")],
]

TEXTS = {
    "txt_title": ("룰렛 택틱스", 72, GOLD),
    "txt_subtitle": ("하드보일드 판타지", 30, CREAM),
    "txt_tap_start": ("화면을 탭하여 시작", 32, CREAM),
    "txt_win": ("승리 · 도시는 조용해졌다", 46, GOLD),
    "txt_lose": ("패배 · 은신처가 무너졌다", 46, RED),
    "txt_promo_title": ("승급 지도", 40, GOLD),
    "txt_merge_hint": ("같은 영웅 3명을 모으면 승급", 26, CREAM),
    "txt_close_hint": ("탭하여 닫기", 24, GRAY),
    "txt_nudge_hint": ("한 줄을 아래로 밀면 다시 돌림 · 라운드당 1회", 22, CREAM),
    "txt_stage_1": ("스테이지 1 · 부두 창고가", 44, CREAM),
    "txt_stage_2": ("스테이지 2 · 재즈 거리", 44, CREAM),
    "txt_stage_3": ("스테이지 3 · 시청 마천루", 44, CREAM),
    "txt_boss_1": ("보스 · 밀수왕 그레이브스", 38, RED),
    "txt_boss_2": ("보스 · 클럽 사장 비니 말로", 38, RED),
    "txt_boss_3": ("보스 · 청장 하든 크로우", 38, RED),
    "txt_boss_1_desc": ("닻을 휘둘러 주변을 한꺼번에 공격", 26, CREAM),
    "txt_boss_2_desc": ("기관단총을 쉬지 않고 난사", 26, CREAM),
    "txt_boss_3_desc": ("부하 경관을 계속 불러냄", 26, CREAM),
}


def text_image(text, size, color):
    font = ImageFont.truetype(FONT_BOLD, size)
    stroke = max(2, size // 12)
    box = font.getbbox(text, stroke_width=stroke)
    w, h = box[2] - box[0] + 8, box[3] - box[1] + 8
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ImageDraw.Draw(img).text((4 - box[0], 4 - box[1]), text, font=font, fill=color,
                             stroke_width=stroke, stroke_fill=c(18, 12, 10))
    return img


def texts(out):
    for name, (text, size, color) in TEXTS.items():
        text_image(text, size, color).save(os.path.join(out, name + ".png"))
    for hero, tiers in enumerate(HEROES):
        for level, (name, desc) in enumerate(tiers, start=1):
            text_image(name, 34, GOLD if level == 3 else CREAM).save(os.path.join(out, f"txt_u{hero}_{level}_name.png"))
            text_image(desc, 24, CREAM).save(os.path.join(out, f"txt_u{hero}_{level}_desc.png"))


# ---------------------------------------------------------------- 영웅 특징 아이콘 (24×24 × 5)

def trait_icons(out):
    s = 24
    sheet = Image.new("RGBA", (s * 5, s), (0, 0, 0, 0))
    icons = [Image.new("RGBA", (s, s), (0, 0, 0, 0)) for _ in range(5)]
    # 0 행동대장: 놋쇠 너클
    d = ImageDraw.Draw(icons[0])
    for i in range(4):
        d.ellipse([2 + i * 5, 6, 7 + i * 5, 11], outline=GOLD, width=2)
    rect(d, 3, 11, 20, 16, shade(GOLD, 0.8))
    rect(d, 4, 12, 19, 13, BRASS_LIGHT)
    # 1 히트맨: 리볼버
    d = ImageDraw.Draw(icons[1])
    steel = c(150, 154, 166)
    rect(d, 4, 7, 21, 9, steel)
    rect(d, 8, 6, 14, 12, shade(steel, 0.8))
    rect(d, 9, 7, 13, 11, steel)
    d.polygon([(6, 10), (11, 10), (9, 20), (4, 20)], fill=c(120, 76, 44))
    rect(d, 12, 12, 13, 14, shade(steel, 0.7))
    # 2 저격수: 조준경 달린 소총(대각선)
    d = ImageDraw.Draw(icons[2])
    d.line([(2, 20), (21, 3)], fill=c(60, 60, 68), width=2)
    d.line([(2, 21), (9, 15)], fill=c(120, 80, 46), width=4)
    d.line([(9, 11), (15, 6)], fill=c(30, 30, 34), width=3)
    d.point([(15, 5)], fill=c(140, 230, 140))
    # 3 보디가드: 방패
    d = ImageDraw.Draw(icons[3])
    d.polygon([(4, 3), (19, 3), (19, 12), (11, 21), (4, 12)], fill=c(120, 132, 156))
    d.polygon([(6, 5), (17, 5), (17, 11), (11, 18), (6, 11)], fill=c(70, 110, 200))
    rect(d, 10, 6, 12, 15, CREAM)
    rect(d, 7, 9, 15, 10, CREAM)
    # 4 연금술사: 둥근 플라스크
    d = ImageDraw.Draw(icons[4])
    rect(d, 9, 2, 14, 4, c(150, 110, 70))
    rect(d, 10, 5, 13, 9, c(200, 220, 230))
    d.ellipse([4, 8, 19, 22], fill=c(200, 220, 230))
    d.ellipse([5, 12, 18, 21], fill=c(90, 230, 110))
    d.point([(9, 15), (13, 17), (11, 13)], fill=c(220, 255, 220))
    for i, icon in enumerate(icons):
        add_outline(icon)
        sheet.paste(icon, (i * s, 0), icon)
    sheet.save(os.path.join(out, "icons_traits.png"))
    # 아래 화살표(한 줄 다시 돌리기 표시, 승급 화살표)
    arrow = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(arrow)
    rect(d, 6, 1, 9, 8, GOLD)
    d.polygon([(2, 8), (13, 8), (7, 14)], fill=GOLD)
    add_outline(arrow)
    arrow.save(os.path.join(out, "icon_arrow.png"))


# ---------------------------------------------------------------- UI 판들

def brass_frame(d, w, h, inset=0, width=3):
    for i in range(width):
        col = BRASS_LIGHT if i == 0 else (BRASS if i < width - 1 else BRASS_DARK)
        d.rectangle([inset + i, inset + i, w - 1 - inset - i, h - 1 - inset - i], outline=col)


def deco_corners(d, w, h, size=6):
    for (x, y, sx, sy) in ((0, 0, 1, 1), (w - 1, 0, -1, 1), (0, h - 1, 1, -1), (w - 1, h - 1, -1, -1)):
        for k in range(size):
            d.point([(x + sx * k, y + sy * (size - 1 - k) // 2)], fill=BRASS_LIGHT)
        rect(d, min(x, x + sx * 3), min(y, y + sy * 3), max(x, x + sx * 3), max(y, y + sy * 3), BRASS_LIGHT)


def noise_fill(img, base, amount, seed):
    rnd = random.Random(seed)
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            f = 1 + rnd.uniform(-amount, amount)
            px[x, y] = shade(base, f)


def slot_frame(out):
    """룰렛 슬롯머신: 붉은 옻칠 몸체 + 놋쇠 테두리 + 상아색 릴 3개. 칸 위치는 Layout과 같게."""
    w, h = 172, 167
    img = Image.new("RGBA", (w, h), c(80, 18, 24))
    noise_fill(img, c(80, 18, 24), 0.06, 1)
    d = ImageDraw.Draw(img)
    brass_frame(d, w, h)
    for col in range(3):
        cx = 86 + (col - 1) * 54
        x0, x1 = cx - 26, cx + 25
        for y in range(4, h - 4):
            # 원통처럼 위아래로 갈수록 어두워지는 릴
            t = abs(y - h / 2) / (h / 2)
            base = shade(c(236, 224, 196), 1.0 - 0.45 * t * t)
            rect(d, x0, y, x1, y, base)
        rect(d, x0 - 1, 4, x0 - 1, h - 5, BRASS_DARK)
        rect(d, x1 + 1, 4, x1 + 1, h - 5, BRASS_DARK)
        for row in (0, 1):
            y = int(83.5 + (row - 0.5) * 54.3)
            rect(d, x0, y, x1, y, c(150, 120, 96))
    # 가운데 줄 표시 화살
    for x0, direction in ((3, 1), (w - 4, -1)):
        d.polygon([(x0, 78), (x0, 89), (x0 + direction * 5, 83)], fill=c(230, 60, 60))
    deco_corners(d, w, h)
    img.save(os.path.join(out, "ui_slot_frame.png"))


def button(out, name, w, h, top, bottom):
    img = Image.new("RGBA", (w, h))
    px = img.load()
    for y in range(h):
        t = y / (h - 1)
        col = tuple(int(top[k] + (bottom[k] - top[k]) * t) for k in range(3)) + (255,)
        for x in range(w):
            px[x, y] = col
    d = ImageDraw.Draw(img)
    brass_frame(d, w, h)
    rect(d, 4, 4, w - 5, 5, shade(top, 1.3))
    # 양옆 아르데코 셰브론
    for k in range(3):
        y = h // 2
        d.line([(8 + k * 5, y - 6), (13 + k * 5, y), (8 + k * 5, y + 6)], fill=BRASS)
        d.line([(w - 9 - k * 5, y - 6), (w - 14 - k * 5, y), (w - 9 - k * 5, y + 6)], fill=BRASS)
    deco_corners(d, w, h, 5)
    img.save(os.path.join(out, name + ".png"))


def bench_slot(out):
    w, h = 60, 57
    img = Image.new("RGBA", (w, h), c(40, 28, 22))
    noise_fill(img, c(40, 28, 22), 0.08, 3)
    d = ImageDraw.Draw(img)
    for y in range(0, h, 6):
        rect(d, 0, y, w - 1, y, c(32, 22, 18))
    rect(d, 4, 4, w - 5, h - 5, c(24, 18, 16))
    rect(d, 4, 4, w - 5, 5, c(16, 12, 10))
    for (x, y) in ((0, 0), (w - 6, 0), (0, h - 6), (w - 6, h - 6)):
        rect(d, x, y, x + 5, y + 5, BRASS)
        rect(d, x + 1, y + 1, x + 4, y + 4, BRASS_LIGHT)
        rect(d, x + 2, y + 2, x + 3, y + 3, BRASS_DARK)
    img.save(os.path.join(out, "ui_bench_slot.png"))


def hud_bar(out):
    w, h = 400, 43
    img = Image.new("RGBA", (w, h), c(14, 12, 14))
    noise_fill(img, c(16, 14, 16), 0.1, 4)
    d = ImageDraw.Draw(img)
    rect(d, 0, h - 3, w - 1, h - 3, BRASS_LIGHT)
    rect(d, 0, h - 2, w - 1, h - 1, BRASS_DARK)
    for cx in (128, 272):  # 칸 구분용 놋쇠 세로선
        rect(d, cx, 8, cx, h - 8, BRASS_DARK)
    img.save(os.path.join(out, "ui_hud.png"))


def bottom_panel(out):
    w, h = 400, 238
    img = Image.new("RGBA", (w, h), c(30, 22, 20))
    noise_fill(img, c(30, 22, 20), 0.12, 5)
    d = ImageDraw.Draw(img)
    rect(d, 0, 0, w - 1, 1, BRASS_LIGHT)
    rect(d, 0, 2, w - 1, 3, BRASS_DARK)
    rect(d, 0, 61, w - 1, 61, BRASS_DARK)  # 대기열 아래 구분선
    for x in range(6, w, 24):
        rect(d, x, 6, x + 1, 7, BRASS)
    img.save(os.path.join(out, "ui_bottom.png"))


def case_file(out):
    """승급 지도 패널: 느와르 탐정의 '사건 파일' 서류철 모양."""
    w, h = 180, 267
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    folder = c(150, 118, 72)
    rect(d, 0, 10, w - 1, h - 1, folder)
    rect(d, 10, 0, 70, 12, folder)
    paper = Image.new("RGBA", (w - 12, h - 24), c(44, 38, 36))
    noise_fill(paper, c(44, 38, 36), 0.06, 6)
    img.paste(paper, (6, 18))
    d = ImageDraw.Draw(img)
    for y in range(40, h - 10, 12):
        rect(d, 10, y, w - 11, y, c(52, 46, 44))
    rect(d, w - 40, 20, w - 12, 30, c(150, 40, 40))  # "기밀" 도장 자리
    rect(d, w - 38, 22, w - 14, 28, c(110, 26, 26))
    d.rectangle([0, 10, w - 1, h - 1], outline=shade(folder, 0.6))
    img.save(os.path.join(out, "ui_case_file.png"))


def generate(out):
    trait_icons(out)
    slot_frame(out)
    button(out, "ui_button_spin", 168, 78, (40, 84, 56), (18, 44, 30))
    button(out, "ui_button_fight", 168, 57, (170, 34, 44), (90, 14, 22))
    bench_slot(out)
    hud_bar(out)
    bottom_panel(out)
    case_file(out)
    texts(out)

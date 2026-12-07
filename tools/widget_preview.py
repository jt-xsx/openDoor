"""渲染小组件三档尺寸的设计预览（非真机截图，仅示意布局与配色）。"""
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi", "widget_key_art.png")
OUT = os.path.join(os.path.dirname(ROOT), "dist", "widget-preview.png")

S = 3.0  # dp -> px 放大倍数


def font(size_dp, bold=False):
    px = int(size_dp * S)
    windows = [r"C:\Windows\Fonts\msyhbd.ttc", r"C:\Windows\Fonts\msyh.ttc"] if bold else [
        r"C:\Windows\Fonts\msyh.ttc",
        r"C:\Windows\Fonts\simhei.ttf",
    ]
    others = [
        "/System/Library/Fonts/PingFang.ttc",
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc" if bold
        else "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
    ]
    for path in windows + others:
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, px)
            except Exception:
                continue
    return ImageFont.load_default()


def gradient_card(w, h, radius):
    card = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    grad = Image.new("RGB", (1, h))
    top, bottom = (27, 58, 87), (11, 21, 38)
    for y in range(h):
        t = y / max(1, h - 1)
        grad.putpixel((0, y), tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)))
    grad = grad.resize((w, h))
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius=radius, fill=255)
    card.paste(grad, (0, 0), mask)
    ImageDraw.Draw(card).rounded_rectangle(
        [0, 0, w - 1, h - 1], radius=radius, outline=(255, 255, 255, 60), width=2
    )
    return card


def centered(draw, xy_box, text, fnt, fill):
    x0, y0, x1, y1 = xy_box
    bbox = draw.textbbox((0, 0), text, font=fnt)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    draw.text(
        (x0 + (x1 - x0 - tw) / 2 - bbox[0], y0 + (y1 - y0 - th) / 2 - bbox[1]),
        text,
        font=fnt,
        fill=fill,
    )


def square_2x2():
    w = int(150 * S)
    h = int(150 * S)
    card = gradient_card(w, h, int(22 * S))
    d = ImageDraw.Draw(card)
    art = Image.open(ART).convert("RGBA").resize((int(58 * S), int(58 * S)), Image.LANCZOS)
    card.alpha_composite(art, ((w - art.width) // 2, int(12 * S)))
    y = int(10 * S) + art.height + int(5 * S)
    centered(d, (0, y, w, y + int(18 * S)), "一键开门", font(12, True), (255, 255, 255, 255))
    centered(d, (8, y + int(18 * S), w - 8, y + int(32 * S)), "1栋大门", font(13), (255, 255, 255, 220))
    centered(d, (8, y + int(32 * S), w - 8, y + int(44 * S)), "示例小区", font(10), (255, 255, 255, 160))
    return card


def wide_2x1():
    w = int(150 * S)
    h = int(70 * S)
    card = gradient_card(w, h, int(20 * S))
    d = ImageDraw.Draw(card)
    art = Image.open(ART).convert("RGBA").resize((int(46 * S), int(46 * S)), Image.LANCZOS)
    card.alpha_composite(art, (int(12 * S), (h - art.height) // 2))
    x = int(12 * S) + art.width + int(10 * S)
    d.text((x, int(12 * S)), "一键开门", font=font(12, True), fill=(255, 255, 255, 255))
    d.text((x, int(24 * S)), "1栋大门", font=font(12), fill=(255, 255, 255, 220))
    d.text((x, int(36 * S)), "示例小区", font=font(9), fill=(255, 255, 255, 160))
    return card


def compact_1x1():
    w = int(70 * S)
    h = int(70 * S)
    card = gradient_card(w, h, int(16 * S))
    d = ImageDraw.Draw(card)
    art = Image.open(ART).convert("RGBA").resize((int(34 * S), int(34 * S)), Image.LANCZOS)
    card.alpha_composite(art, ((w - art.width) // 2, int(5 * S)))
    centered(
        d,
        (2, int(42 * S), w - 2, h - int(4 * S)),
        "1栋大门",
        font(8, True),
        (255, 255, 255, 255),
    )
    return card


def main():
    cards = [compact_1x1(), wide_2x1(), square_2x2()]
    pad = 24
    W = sum(c.width for c in cards) + pad * (len(cards) + 1)
    H = max(c.height for c in cards) + pad * 2 + 28
    canvas = Image.new("RGBA", (W, H), (232, 236, 241, 255))
    x = pad
    labels = ["1x1 紧凑", "2x1 宽版", "2x2 常规"]
    d = ImageDraw.Draw(canvas)
    for card, label in zip(cards, labels):
        canvas.alpha_composite(card, (x, pad))
        d.text((x + 4, pad + card.height + 8), label, font=font(9), fill=(90, 96, 104, 255))
        x += card.width + pad
    canvas.convert("RGB").save(OUT)
    print("wrote", OUT, canvas.size)


if __name__ == "__main__":
    main()

"""生成 sfpOpen 的启动图标与小组件钥匙图标。

输入：
  ../app图标.jpeg  （实际是 PNG，1536x1536）
  ../钥匙.jpeg     （实际是 PNG，1536x1536）
输出：
  app/src/main/res/mipmap-*/ic_launcher.png / ic_launcher_round.png
  app/src/main/res/mipmap-*/ic_launcher_foreground.png  （自适应图标前景，带透明留白）
  app/src/main/res/drawable-nodpi/ic_widget_key.png     （小组件钥匙图标，透明背景）
"""
import os
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WORKSPACE = os.path.dirname(ROOT)
RES = os.path.join(ROOT, "app", "src", "main", "res")

APP_SRC = os.path.join(ROOT, "artwork", "app-icon.png")
KEY_SRC = os.path.join(ROOT, "artwork", "key.png")

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}


def load_cropped(path, keep_ratio=0.8):
    """居中裁掉外围 10%（同时去掉右下角的水印），保持正方形。"""
    img = Image.open(path).convert("RGB")
    w, h = img.size
    side = int(min(w, h) * keep_ratio)
    left = (w - side) // 2
    top = (h - side) // 2
    return img.crop((left, top, left + side, top + side))


def rounded(img, radius_ratio=0.22):
    side = img.size[0]
    mask = Image.new("L", (side, side), 0)
    draw = ImageDraw.Draw(mask)
    draw.rounded_rectangle([0, 0, side - 1, side - 1], radius=int(side * radius_ratio), fill=255)
    out = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    out.paste(img.convert("RGBA"), (0, 0), mask)
    return out


def legacy_icon(img, px):
    return img.resize((px, px), Image.LANCZOS)


def adaptive_foreground(img, px, content_ratio=0.66):
    """108dp 画布，图形占中间 66%，其余透明（自适应图标安全区）。"""
    canvas = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    inner = int(px * content_ratio)
    art = rounded(img.resize((inner, inner), Image.LANCZOS), 0.2)
    offset = (px - inner) // 2
    canvas.paste(art, (offset, offset), art)
    return canvas


def corner_color(img):
    """取左上角颜色作为自适应图标背景色。"""
    px = img.resize((16, 16), Image.LANCZOS).load()
    r = g = b = 0
    for x in range(4):
        for y in range(4):
            pr, pg, pb = px[x, y][:3]
            r += pr
            g += pg
            b += pb
    return (r // 16, g // 16, b // 16)


def remove_specks(alpha, min_area=200):
    """按连通域面积过滤：保留钥匙本体与内圈等大块，去掉零星星点。"""
    import numpy as np
    from collections import deque

    alpha_np = np.array(alpha)
    binary = alpha_np > 20
    if not binary.any():
        return alpha

    h, w = binary.shape
    visited = np.zeros_like(binary)
    keep = np.zeros_like(binary)

    for y in range(h):
        row = binary[y]
        if not row.any():
            continue
        for x in np.nonzero(row)[0]:
            if visited[y, x]:
                continue
            visited[y, x] = True
            queue = deque([(y, int(x))])
            comp = []
            while queue:
                cy, cx = queue.popleft()
                comp.append((cy, cx))
                for ny, nx in ((cy - 1, cx), (cy + 1, cx), (cy, cx - 1), (cy, cx + 1)):
                    if 0 <= ny < h and 0 <= nx < w and binary[ny, nx] and not visited[ny, nx]:
                        visited[ny, nx] = True
                        queue.append((ny, nx))
            if len(comp) >= min_area:
                for cy, cx in comp:
                    keep[cy, cx] = True

    cleaned = np.where(keep, alpha_np, 0).astype(np.uint8)
    if not cleaned.any():
        return alpha
    return Image.fromarray(cleaned)


def widget_cell_bg():
    """1×1 小组件底图：用原图（保留深色背景、发光、光点），去水印 + 圆角。"""
    img = Image.open(KEY_SRC).convert("RGB")
    w, h = img.size
    side = int(min(w, h) * 0.88)
    left = (w - side) // 2
    top = (h - side) // 2
    cropped = img.crop((left, top, left + side, top + side))
    return rounded(cropped, 0.18).resize((768, 768), Image.LANCZOS)


def widget_art():
    """小组件图形：钥匙带发光、透明背景（不要黑框），并尽量裁紧让钥匙占满。"""
    import numpy as np

    img = Image.open(KEY_SRC).convert("RGB")
    w, h = img.size
    gray = img.convert("L")
    mask = gray.point(lambda v: 255 if v > 200 else 0)
    arr = np.array(mask) > 0
    col_ok = np.where(arr.sum(axis=0) >= 8)[0]
    row_ok = np.where(arr.sum(axis=1) >= 8)[0]
    if col_ok.size and row_ok.size:
        x0, x1 = int(col_ok.min()), int(col_ok.max()) + 1
        y0, y1 = int(row_ok.min()), int(row_ok.max()) + 1
        pad = int(max(x1 - x0, y1 - y0) * 0.03)
        x0, y0 = max(0, x0 - pad), max(0, y0 - pad)
        x1, y1 = min(w, x1 + pad), min(h, y1 + pad)
        side = max(x1 - x0, y1 - y0)
        cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
        img = img.crop(
            (
                max(0, cx - side // 2),
                max(0, cy - side // 2),
                min(w, cx + side // 2),
                min(h, cy + side // 2),
            )
        )

    # 亮度 → alpha：背景/十字线/星点(<135) 全透明，钥匙与光晕保留
    lum = img.convert("L")
    alpha = lum.point(lambda v: 0 if v < 135 else min(255, int((v - 135) * 2.1)))
    alpha = alpha.filter(ImageFilter.GaussianBlur(1.0))
    out = img.convert("RGBA")
    out.putalpha(alpha)
    return out.resize((512, 512), Image.LANCZOS)


def widget_key():
    """抠出钥匙：按亮度生成 alpha，去掉深色背景、十字线与星点。"""
    img = Image.open(KEY_SRC).convert("RGB")
    w, h = img.size

    # 只用很亮的像素（钥匙本体）定位包围盒；按行/列亮像素数量过滤掉零星星点
    gray = img.convert("L")
    mask = gray.point(lambda v: 255 if v > 200 else 0)
    import numpy as np

    arr = np.array(mask) > 0
    col_ok = np.where(arr.sum(axis=0) >= 8)[0]
    row_ok = np.where(arr.sum(axis=1) >= 8)[0]
    if col_ok.size and row_ok.size:
        x0, x1 = int(col_ok.min()), int(col_ok.max()) + 1
        y0, y1 = int(row_ok.min()), int(row_ok.max()) + 1
        pad = int(max(x1 - x0, y1 - y0) * 0.10)
        x0, y0 = max(0, x0 - pad), max(0, y0 - pad)
        x1, y1 = min(w, x1 + pad), min(h, y1 + pad)
        side = max(x1 - x0, y1 - y0)
        cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
        img = img.crop((max(0, cx - side // 2), max(0, cy - side // 2),
                        min(w, cx + side // 2), min(h, cy + side // 2)))

    # 亮度 → alpha：背景/十字线(<90) 全透明，发光(~120) 半透明，钥匙本体(~220) 不透明
    lum = img.convert("L")
    alpha = lum.point(lambda v: 0 if v < 140 else min(255, int((v - 140) * 2.4)))
    # 轻微模糊让发光更柔和
    alpha = alpha.filter(ImageFilter.GaussianBlur(1.2))
    alpha = remove_specks(alpha)

    out = img.convert("RGBA")
    out.putalpha(alpha)
    return out.resize((512, 512), Image.LANCZOS)


def main():
    app_img = load_cropped(APP_SRC)
    bg = corner_color(app_img)
    print("adaptive background color: #%02X%02X%02X" % bg)

    for density, scale in DENSITIES.items():
        folder = os.path.join(RES, f"mipmap-{density}")
        os.makedirs(folder, exist_ok=True)

        legacy_px = int(48 * scale)
        legacy_icon(app_img, legacy_px).save(os.path.join(folder, "ic_launcher.png"))
        legacy_icon(app_img, legacy_px).save(os.path.join(folder, "ic_launcher_round.png"))

        fg_px = int(108 * scale)
        adaptive_foreground(app_img, fg_px).save(
            os.path.join(folder, "ic_launcher_foreground.png")
        )
        print("mipmap-%s: legacy %dpx, foreground %dpx" % (density, legacy_px, fg_px))

    drawable = os.path.join(RES, "drawable-nodpi")
    os.makedirs(drawable, exist_ok=True)
    widget_key().save(os.path.join(drawable, "ic_widget_key.png"))
    print("widget key -> drawable-nodpi/ic_widget_key.png")
    widget_art().save(os.path.join(drawable, "widget_key_art.png"))
    print("widget art -> drawable-nodpi/widget_key_art.png")
    widget_cell_bg().save(os.path.join(drawable, "widget_cell_bg.png"))
    print("widget bg  -> drawable-nodpi/widget_cell_bg.png")

    colors = os.path.join(RES, "values", "colors.xml")
    with open(colors, "w", encoding="utf-8") as fh:
        fh.write(
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '    <color name="ic_launcher_background">#%02X%02X%02X</color>\n'
            "</resources>\n" % bg
        )
    print("wrote values/colors.xml")


if __name__ == "__main__":
    main()

"""Builds the Play Store screenshots and feature graphic from raw emulator captures.

    python3 playstore/make_store_assets.py

Inputs:  playstore/screenshots/raw/{en,fil}/*.png  (1080x2400 captures of the app)
Outputs: playstore/screenshots/{en,fil}/NN_name.png (1080x2160, captioned; Play allows at most 2:1)
         playstore/feature-graphic.png, playstore/feature-graphic-fil.png (1024x500)
         playstore/play-store-icon.png (512x512, same mark as the launcher icon)

To refresh the raw captures, see "Screenshots" in listing.txt.
"""
import os
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
FOREST = (31, 91, 58)
FOREST_DEEP = (14, 58, 34)
PAPER = (237, 239, 232)
MINT = (143, 209, 169)
SOIL_TOP = (205, 183, 151)
SOIL_DEEP = (168, 138, 102)
FONT_BOLD = "/System/Library/Fonts/Supplemental/Arial Bold.ttf"
FONT = "/System/Library/Fonts/Supplemental/Arial.ttf"

# (raw capture, English caption, Filipino caption). Order = order on the store; the first three matter most.
SHOTS = [
    ("results", "Your soil score\nin about a minute", "Score ng iyong lupa\nsa loob ng isang minuto"),
    ("plotresult", "See what each\nbed needs", "Alamin ang kailangan\nng bawat bed"),
    ("fix", "Clear steps\nto fix it", "Malinaw na hakbang\npara maayos ito"),
    ("live", "7 readings from\none probe", "7 reading mula sa\nisang probe"),
    ("plots", "Track every plot\nover time", "Subaybayan ang\nbawat plot"),
    ("map", "See where\nyou tested", "Tingnan kung saan\nka nag-test"),
    ("ph", "Understand pH\nat a glance", "Unawain ang pH\nsa isang tingin"),
    ("history", "Every test saved,\neven offline", "Naka-save ang bawat test,\nkahit offline"),
]


def font(path, size):
    return ImageFont.truetype(path, size)


def rounded(im, radius):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.size[0] - 1, im.size[1] - 1], radius, fill=255)
    out = Image.new("RGBA", im.size)
    out.paste(im, (0, 0), mask)
    return out


def screenshot(raw_path, caption, out_path):
    W, H = 1080, 2160
    canvas = Image.new("RGB", (W, H), FOREST)
    d = ImageDraw.Draw(canvas)
    # Caption, centred, up to 2 lines.
    f = font(FONT_BOLD, 76)
    lines = caption.split("\n")
    y = 90
    for line in lines:
        w = d.textlength(line, font=f)
        while w > W - 120:  # long Filipino lines: shrink to fit
            f = font(FONT_BOLD, f.size - 4)
            w = d.textlength(line, font=f)
    for line in lines:
        w = d.textlength(line, font=f)
        d.text(((W - w) / 2, y), line, font=f, fill="white")
        y += int(f.size * 1.18)
    # Phone screen below, with a soft frame.
    shot = Image.open(raw_path).convert("RGB")
    top = 380
    target_h = H - top - 60
    scale = target_h / shot.height
    shot = shot.resize((int(shot.width * scale), target_h), Image.LANCZOS)
    x = (W - shot.width) // 2
    frame = Image.new("RGBA", (shot.width + 24, shot.height + 24), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle([0, 0, frame.width - 1, frame.height - 1], 62, fill=FOREST_DEEP)
    canvas.paste(frame, (x - 12, top - 12), frame)
    canvas.paste(rounded(shot, 52), (x, top), rounded(shot, 52))
    canvas.save(out_path, optimize=True)


def brand_mark(d, x, y, size, tile, ink):
    d.rounded_rectangle([x, y, x + size, y + size], int(size * 0.28), fill=tile)
    sw = max(2, int(size * 0.06))
    for fy in (0.5, 0.62, 0.74):
        d.line([(x + size * 0.27, y + size * fy), (x + size * 0.73, y + size * fy)], fill=ink, width=sw)
    d.line([(x + size * 0.5, y + size * 0.42), (x + size * 0.5, y + size * 0.24)], fill=ink, width=sw)
    d.line([(x + size * 0.42, y + size * 0.31), (x + size * 0.5, y + size * 0.24)], fill=ink, width=sw)
    d.line([(x + size * 0.58, y + size * 0.31), (x + size * 0.5, y + size * 0.24)], fill=ink, width=sw)


def play_icon(out_path):
    """Full-bleed square; Play rounds the corners itself. Same mark as ic_launcher_foreground.xml."""
    S = 512
    big = Image.new("RGB", (S * 4, S * 4), FOREST)  # draw large, then downsample for smooth edges
    d = ImageDraw.Draw(big)
    k = S * 4 / 108  # adaptive-icon viewport is 108 units; the mark fills more of it here
    # Scale the mark up a little (the launcher version sits inside the 66-unit safe zone).
    scale, cx, cy = 1.35, 54, 53.4
    def p(x, y): return ((cx + (x - cx) * scale) * k, (cy + (y - cy) * scale) * k)
    w = int(4.2 * scale * k)
    lines = [((40.2, 54), (67.8, 54)), ((40.2, 61.2), (67.8, 61.2)), ((40.2, 68.4), (67.8, 68.4)),
             ((54, 49.2), (54, 38.4)), ((49.2, 42.6), (54, 38.4)), ((54, 38.4), (58.8, 42.6))]
    for a, b in lines:
        a, b = p(*a), p(*b)
        d.line([a, b], fill="white", width=w)
        for c in (a, b):  # round caps
            d.ellipse([c[0] - w / 2, c[1] - w / 2, c[0] + w / 2, c[1] + w / 2], fill="white")
    big.resize((S, S), Image.LANCZOS).save(out_path, optimize=True)


def feature_graphic(lang, out_path):
    W, H = 1024, 500
    im = Image.new("RGB", (W, H), FOREST)
    d = ImageDraw.Draw(im)
    # Soil along the bottom, with a sprout, as in the app.
    d.rectangle([0, 420, W, H], fill=SOIL_TOP)
    d.line([(0, 420), (W, 420)], fill=SOIL_DEEP, width=4)
    for i, sx in enumerate((60, 180, 310, 430, 560)):
        d.ellipse([sx, 448 + (i % 2) * 14, sx + 7, 455 + (i % 2) * 14], fill=(122, 90, 58))
    brand_mark(d, 64, 70, 76, PAPER, FOREST)
    d.text((160, 78), "Linang", font=font(FONT_BOLD, 58), fill="white")
    if lang == "fil":
        head, sub = "Kilalanin ang lupa\nbago magtanim.", "pH · Halumigmig · NPK mula sa\nUSB-C soil probe"
    else:
        head, sub = "Know your soil\nbefore you plant.", "pH · Moisture · NPK from a\nUSB-C soil probe"
    d.multiline_text((64, 180), head, font=font(FONT_BOLD, 46), fill="white", spacing=8)
    d.multiline_text((64, 312), sub, font=font(FONT, 26), fill=MINT, spacing=6)
    # A slice of the Results screen on the right, rising out of the soil.
    shot = Image.open(os.path.join(HERE, "screenshots", "raw", lang, "results.png")).convert("RGB")
    shot = shot.crop((0, 300, 1080, 1700))
    w = 380
    shot = shot.resize((w, int(shot.height * w / shot.width)), Image.LANCZOS)
    x, y = W - w - 60, 60
    visible = shot.crop((0, 0, w, 420 - y))
    frame = Image.new("RGBA", (w + 16, visible.height + 8), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle([0, 0, frame.width - 1, frame.height + 40], 36, fill=FOREST_DEEP)
    im.paste(frame, (x - 8, y - 8), frame)
    mask = Image.new("L", visible.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, visible.height + 40], 30, fill=255)
    im.paste(visible, (x, y), mask)
    d.line([(0, 420), (W, 420)], fill=SOIL_DEEP, width=4)
    im.save(out_path, optimize=True)


if __name__ == "__main__":
    for lang, col in (("en", 1), ("fil", 2)):
        out_dir = os.path.join(HERE, "screenshots", lang)
        os.makedirs(out_dir, exist_ok=True)
        for i, row in enumerate(SHOTS, 1):
            screenshot(os.path.join(HERE, "screenshots", "raw", lang, row[0] + ".png"), row[col],
                       os.path.join(out_dir, f"{i:02d}_{row[0]}.png"))
        feature_graphic(lang, os.path.join(HERE, "feature-graphic.png" if lang == "en" else "feature-graphic-fil.png"))
    play_icon(os.path.join(HERE, "play-store-icon.png"))
    print("done")

import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

OUT_DIR = "marketing_launch_kit/itchio"
os.makedirs(OUT_DIR, exist_ok=True)

LOGO_PATH = "shared/src/commonMain/composeResources/drawable/neuro_logo_n_standalone.png"
CIRCUIT_PATH = "shared/src/commonMain/composeResources/drawable/bg_neuro_circuit_01.png"
CARET_PATH = "shared/src/commonMain/composeResources/drawable/picky_char_caret.png"
SHOT_ADULT = "marketing_launch_kit/01_Adult_Dashboard.png"
SHOT_KIDS = "marketing_launch_kit/02_Kids_Adventure_Mode.png"


def load_font(size: int, bold: bool = False):
    candidates = (
        ["segoeuib.ttf", "arialbd.ttf", "C:/Windows/Fonts/segoeuib.ttf", "C:/Windows/Fonts/arialbd.ttf"]
        if bold
        else ["segoeui.ttf", "arial.ttf", "C:/Windows/Fonts/segoeui.ttf", "C:/Windows/Fonts/arial.ttf"]
    )
    for path in candidates:
        try:
            return ImageFont.truetype(path, size)
        except Exception:
            continue
    return ImageFont.load_default()


def rounded_rect_mask(size, radius):
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size[0], size[1]], radius=radius, fill=255)
    return mask


def make_aurora_bg(w: int, h: int) -> Image.Image:
    base = Image.new("RGBA", (w, h), (7, 11, 22, 255))

    # Subtle blended single circuit texture (no seam!)
    if os.path.exists(CIRCUIT_PATH):
        circ = Image.open(CIRCUIT_PATH).convert("RGBA")
        # Crop left clean portion (avoiding the center split seam) and scale smoothly
        cw, ch = circ.size
        crop_box = (0, 0, max(1, cw // 2 - 12), ch)
        circ = circ.crop(crop_box).resize((w, h), Image.Resampling.LANCZOS)
        # Lower opacity to ~18% so text is ultra crisp
        r, g, b, a = circ.split()
        a = a.point(lambda p: int(p * 0.16))
        circ = Image.merge("RGBA", (r, g, b, a))
        base = Image.alpha_composite(base, circ)

    # Luminous cyan + purple + sage studio glow
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-int(w * 0.12), -int(h * 0.35), int(w * 0.45), int(h * 1.15)], fill=(0, 229, 255, 58))
    gd.ellipse([int(w * 0.42), -int(h * 0.40), int(w * 0.98), int(h * 0.95)], fill=(168, 85, 247, 52))
    gd.ellipse([int(w * 0.62), int(h * 0.25), int(w * 1.12), int(h * 1.35)], fill=(122, 158, 126, 56))
    glow = glow.filter(ImageFilter.GaussianBlur(max(w, h) // 14))
    return Image.alpha_composite(base, glow)


def draw_pill(draw: ImageDraw.ImageDraw, x: int, y: int, text: str, font, bg, border, fg=(244, 247, 255, 255), pad_x=14, pad_y=7):
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    th = bbox[3] - bbox[1]
    pw = tw + pad_x * 2
    ph = th + pad_y * 2
    draw.rounded_rectangle([x, y, x + pw, y + ph], radius=ph // 2, fill=bg, outline=border, width=2)
    draw.text((x + pad_x, y + pad_y - bbox[1]), text, font=font, fill=fg)
    return pw, ph


def draw_centered_text(draw: ImageDraw.ImageDraw, cx: int, y: int, text: str, font, fill):
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    draw.text((cx - tw // 2, y - bbox[1]), text, font=font, fill=fill)
    return bbox[3] - bbox[1]


def paste_head_safe_portrait(canvas: Image.Image, img_path: str, box_xywh, radius=18):
    if not os.path.exists(img_path):
        return
    x, y, bw, bh = box_xywh
    src = Image.open(img_path).convert("RGBA")
    sw, sh = src.size
    # Scale to cover while anchoring near top (head-safe!)
    scale = max(bw / sw, bh / sh)
    nw, nh = int(sw * scale), int(sh * scale)
    resized = src.resize((nw, nh), Image.Resampling.LANCZOS)
    left = max(0, (nw - bw) // 2)
    top = 0  # head-safe top anchor
    cropped = resized.crop((left, top, left + bw, top + bh))
    mask = rounded_rect_mask((bw, bh), radius)
    canvas.paste(cropped, (x, y), mask)


logo = Image.open(LOGO_PATH).convert("RGBA")

# ==============================================================================
# 1. ITCH.IO PAGE HEADER BANNER (960 x 280) — Sleek so "Run app" stays visible!
# ==============================================================================
bw, bh = 960, 280
banner = make_aurora_bg(bw, bh)
bd = ImageDraw.Draw(banner)

# Left logo with soft halo
halo = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
ImageDraw.Draw(halo).ellipse([26, 46, 206, 226], fill=(0, 229, 255, 65))
halo = halo.filter(ImageFilter.GaussianBlur(24))
banner = Image.alpha_composite(banner, halo)
bd = ImageDraw.Draw(banner)

logo_b = logo.resize((164, 164), Image.Resampling.LANCZOS)
banner.paste(logo_b, (34, 58), logo_b)

# Center Typography
f_brand = load_font(15, bold=True)
f_title = load_font(42, bold=True)
f_sub = load_font(19, bold=False)
f_pill = load_font(14, bold=True)

bd.text((222, 32), "CHARITY'S 411 WORLD OF DIFFERENT THINKING APPS", font=f_brand, fill=(155, 204, 160, 255))
bd.text((220, 56), "NeuroOS", font=f_title, fill=(0, 229, 255, 255))
# Place "+ P.I.C.K.Y. Planner" right next to NeuroOS
nb = bd.textbbox((220, 56), "NeuroOS", font=f_title)
bd.text((nb[2] + 12, 64), "+ P.I.C.K.Y. Planner", font=load_font(30, bold=True), fill=(244, 247, 255, 255))

bd.text(
    (222, 115),
    "Offline Focus OS & All-in-One Planner for Neurodivergent Minds",
    font=load_font(17, bold=False),
    fill=(212, 222, 238, 255),
)

# Feature Pills row 1 & 2
px, py = 222, 154
for label, bg, border, fg in [
    ("SensoryShield", (11, 30, 46, 225), (0, 229, 255, 190), (140, 242, 255, 255)),
    ("P.I.C.K.Y. Planner", (22, 42, 28, 225), (122, 158, 126, 210), (186, 232, 190, 255)),
    ("Smart PDF Intake", (34, 20, 54, 225), (168, 85, 247, 200), (224, 186, 255, 255)),
]:
    pw, _ = draw_pill(bd, px, py, label, f_pill, bg, border, fg, pad_x=13, pad_y=6)
    px += pw + 10

px, py = 222, 198
for label, bg, border, fg in [
    ("5 Calm Mini-Games", (42, 34, 14, 225), (255, 213, 79, 195), (255, 234, 150, 255)),
    ("Kids Safe Mode", (14, 38, 42, 225), (78, 205, 196, 195), (166, 245, 238, 255)),
    ("100% Offline & Private", (20, 26, 40, 225), (148, 163, 184, 160), (226, 232, 240, 255)),
]:
    pw, _ = draw_pill(bd, px, py, label, f_pill, bg, border, fg, pad_x=13, pad_y=6)
    px += pw + 10

# Right Framed Companion Preview Card (Head-Safe Caret)
card_x, card_y, card_w, card_h = 776, 30, 156, 220
bd.rounded_rectangle(
    [card_x - 3, card_y - 3, card_x + card_w + 3, card_y + card_h + 3],
    radius=20,
    fill=(18, 26, 42, 240),
    outline=(122, 158, 126, 220),
    width=2,
)
paste_head_safe_portrait(banner, CARET_PATH, (card_x, card_y, card_w, 174), radius=16)
bd = ImageDraw.Draw(banner)
draw_centered_text(bd, card_x + card_w // 2, card_y + 183, "WEB + WINDOWS", load_font(13, bold=True), (155, 230, 165, 255))
draw_centered_text(bd, card_x + card_w // 2, card_y + 201, "Play Free Below", load_font(12, bold=False), (203, 213, 225, 255))

# Subtle outer neon frame
bd.rounded_rectangle([2, 2, bw - 3, bh - 3], radius=16, outline=(0, 229, 255, 105), width=2)
banner.save(os.path.join(OUT_DIR, "01_itchio_banner_960x280.png"))
print("Generated 01_itchio_banner_960x280.png")

# ==============================================================================
# 2. ITCH.IO SEARCH COVER THUMBNAIL (630 x 500) — Built to POP in itch search!
# ==============================================================================
cw, ch = 630, 500
cover = make_aurora_bg(cw, ch)
cd = ImageDraw.Draw(cover)

# Top badge pill
top_pill_text = "100% OFFLINE  •  PLAY IN BROWSER & WINDOWS"
f_top = load_font(14, bold=True)
tb = cd.textbbox((0, 0), top_pill_text, font=f_top)
tpw = (tb[2] - tb[0]) + 28
draw_pill(cd, (cw - tpw) // 2, 24, top_pill_text, f_top, (14, 34, 46, 235), (0, 229, 255, 200), (150, 245, 255, 255), pad_x=14, pad_y=6)

# Center glowing logo
chalo = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
ImageDraw.Draw(chalo).ellipse([cw // 2 - 96, 66, cw // 2 + 96, 258], fill=(0, 229, 255, 70))
ImageDraw.Draw(chalo).ellipse([cw // 2 - 74, 88, cw // 2 + 74, 236], fill=(168, 85, 247, 70))
chalo = chalo.filter(ImageFilter.GaussianBlur(28))
cover = Image.alpha_composite(cover, chalo)
cd = ImageDraw.Draw(cover)

logo_c = logo.resize((164, 164), Image.Resampling.LANCZOS)
cover.paste(logo_c, (cw // 2 - 82, 76), logo_c)

# Big readable title (stays legible even at tiny itch.io browse thumbnail size!)
draw_centered_text(cd, cw // 2, 252, "NeuroOS", load_font(56, bold=True), (0, 229, 255, 255))
draw_centered_text(cd, cw // 2, 316, "+ P.I.C.K.Y. Planner", load_font(28, bold=True), (168, 224, 174, 255))
draw_centered_text(cd, cw // 2, 358, "Focus OS  •  Sensory Safe  •  All-in-One Planner", load_font(19, bold=True), (240, 244, 252, 255))

# Bottom glass feature bar
cd.rounded_rectangle([28, 400, cw - 28, 452], radius=14, fill=(13, 20, 36, 225), outline=(168, 85, 247, 150), width=2)
draw_centered_text(
    cd,
    cw // 2,
    417,
    "Smart PDF Intake   |   5 Calm Mini-Games   |   Kids Safe Mode",
    load_font(15, bold=True),
    (226, 210, 255, 255),
)

draw_centered_text(cd, cw // 2, 468, "Charity's 411 World of Different Thinking Apps", load_font(13, bold=False), (160, 176, 198, 255))
cd.rounded_rectangle([3, 3, cw - 4, ch - 4], radius=16, outline=(0, 229, 255, 130), width=3)

cover.save(os.path.join(OUT_DIR, "02_itchio_cover_630x500.png"))
print("Generated 02_itchio_cover_630x500.png")

# ==============================================================================
# 3. ITCH.IO EMBED PREVIEW / FEATURED SCREENSHOT (1280 x 720)
#    (Great both as your #1 Screenshot AND as a seamless page/embed showcase!)
# ==============================================================================
sw, sh = 1280, 720
promo = make_aurora_bg(sw, sh)
pd = ImageDraw.Draw(promo)

draw_centered_text(pd, sw // 2, 36, "TRY NEUROOS + P.I.C.K.Y. PLANNER INSTANTLY", load_font(34, bold=True), (0, 229, 255, 255))
draw_centered_text(pd, sw // 2, 82, "Built by a neurodivergent founder for busy brains, students & families — 100% offline", load_font(20, bold=False), (212, 222, 238, 255))

# 3 Framed Showcase Cards across the middle
cards = [
    (SHOT_ADULT, "Executive Focus & SensoryShield", "Energy-aware tasks, TimeAnchor & 5 calm mini-games", (0, 229, 255, 180)),
    (CARET_PATH, "P.I.C.K.Y. All-in-One Planner", "Monthly themes, stickers, bills & Smart PDF Intake", (122, 158, 126, 200)),
    (SHOT_KIDS, "Kids Mode & Parent Controls", "Parent-approved safe links & reward tickets", (168, 85, 247, 190)),
]

card_w, card_h = 370, 490
gap = 34
start_x = (sw - (card_w * 3 + gap * 2)) // 2
top_y = 140

for i, (img_path, title, sub, border_col) in enumerate(cards):
    cx = start_x + i * (card_w + gap)
    pd.rounded_rectangle([cx, top_y, cx + card_w, top_y + card_h], radius=22, fill=(13, 19, 34, 235), outline=border_col, width=2)
    box_x, box_y, box_w, box_h = cx + 14, top_y + 14, card_w - 28, 360
    if i == 1:
        paste_head_safe_portrait(promo, img_path, (box_x, box_y, box_w, box_h), radius=14)
    elif os.path.exists(img_path):
        # Fit full phone screenshot cleanly inside a subtle dark frame without clipping!
        pd.rounded_rectangle([box_x, box_y, box_x + box_w, box_y + box_h], radius=14, fill=(8, 12, 24, 255))
        src = Image.open(img_path).convert("RGBA")
        sw0, sh0 = src.size
        sc = min((box_w - 12) / sw0, (box_h - 12) / sh0)
        nw0, nh0 = int(sw0 * sc), int(sh0 * sc)
        fitted = src.resize((nw0, nh0), Image.Resampling.LANCZOS)
        fx = box_x + (box_w - nw0) // 2
        fy = box_y + (box_h - nh0) // 2
        promo.paste(fitted, (fx, fy), rounded_rect_mask((nw0, nh0), 10))
    pd = ImageDraw.Draw(promo)
    draw_centered_text(pd, cx + card_w // 2, top_y + 392, title, load_font(19, bold=True), (244, 247, 255, 255))
    draw_centered_text(pd, cx + card_w // 2, top_y + 424, sub, load_font(14, bold=False), (185, 198, 218, 255))

draw_centered_text(pd, sw // 2, 662, "100% Private  •  Zero Ads  •  Zero Cloud Uploads  •  Web, Windows & Android", load_font(18, bold=True), (155, 230, 165, 255))
pd.rounded_rectangle([4, 4, sw - 5, sh - 5], radius=18, outline=(0, 229, 255, 110), width=3)

promo.save(os.path.join(OUT_DIR, "03_itchio_showcase_1280x720.png"))
print("Generated 03_itchio_showcase_1280x720.png")

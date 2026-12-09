import math
import os
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageOps

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import generate_itchio_graphics as g
import generate_itchio_studio_kit as kit

DOT = " \u2022 "
DOT_WIDE = "  \u2022  "

BRAND_ASSETS = r"C:\Users\grice\My Drive\Business\Charity's 411 World\Business Assets\Website\client\public\assets"
AWAKENED_LOGO = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "marketing_launch_kit", "brand_logo_evolution", "03_awakened_logo_transparent_1024x1024.png")
PRISM_LOGO = os.path.join(BRAND_ASSETS, "brand-prism-logo.jpg")
PHOENIX_MASCOT = os.path.join(BRAND_ASSETS, "mascot-rising-phoenix.jpg")
COOP_MASCOT = os.path.join(BRAND_ASSETS, "mascot-coop-duo.jpg")
CHROME_PULSE = os.path.join(BRAND_ASSETS, "portfolio-chrome-pulse.webp")
IDYLL_TWINE = os.path.join(BRAND_ASSETS, "portfolio-idyll-twine.webp")

# Deep obsidian black base (honoring Charity's Black & White roots, blending cleanly into itch.io #050812)
OUTER_BG = (5, 8, 18)


def paste_circular_emblem(canvas, img_path, x, y, size, border_col=(255, 255, 255, 255), outer_glow=(255, 255, 255, 175)):
    if not os.path.exists(img_path):
        return
    src = Image.open(img_path).convert("RGBA")
    sw, sh = src.size
    side = min(sw, sh)
    left = (sw - side) // 2
    top = (sh - side) // 2
    sq = src.crop((left, top, left + side, top + side)).resize((size, size), Image.Resampling.LANCZOS)

    # Dual halo: crisp white core light + prism outer shimmer
    halo = Image.new("RGBA", (size + 36, size + 36), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.ellipse([6, 6, size + 30, size + 30], fill=(0, 229, 255, 95))
    hd.ellipse([11, 11, size + 25, size + 25], fill=outer_glow)
    halo = halo.filter(ImageFilter.GaussianBlur(8))
    canvas.alpha_composite(halo, (x - 18, y - 18))

    # Circular mask
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size, size], fill=255)
    canvas.paste(sq, (x, y), mask)

    d = ImageDraw.Draw(canvas)
    # Crisp Black & White double ring around the Prism Logo
    d.ellipse([x - 2, y - 2, x + size + 2, y + size + 2], outline=(10, 12, 20, 255), width=3)
    d.ellipse([x, y, x + size, y + size], outline=border_col, width=3)


def draw_bw_to_prism_line(draw, x1, y1, x2, y2, thickness=3):
    """Draws a horizontal gradient bar that begins Pure White (B&W heritage)
    and refracts into Cyan -> Royal Violet -> Neon Magenta -> Sovereign Gold."""
    stops = [
        (0.00, (255, 255, 255)),
        (0.24, (235, 244, 255)),
        (0.45, (0, 229, 255)),
        (0.68, (157, 78, 221)),
        (0.86, (255, 42, 133)),
        (1.00, (250, 204, 21)),
    ]
    span = max(1, x2 - x1)
    for px in range(x1, x2 + 1):
        t = (px - x1) / span
        col = stops[-1][1]
        for idx in range(len(stops) - 1):
            t0, c0 = stops[idx]
            t1, c1 = stops[idx + 1]
            if t0 <= t <= t1:
                u = (t - t0) / max(1e-6, (t1 - t0))
                col = tuple(int(c0[i] * (1 - u) + c1[i] * u) for i in range(3))
                break
        draw.line([(px, y1), (px, y1 + thickness - 1)], fill=col + (248,))


def draw_title_with_drop_shadow(canvas, x, y, text, font):
    """Draws the hero title with a rich multi-layer studio drop shadow + subtle prism edge lift."""
    w, h = canvas.size

    # 1) Soft deep obsidian ambient shadow (gives real elevation!)
    soft_shadow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(soft_shadow)
    sd.text((x + 3, y + 5), text, font=font, fill=(0, 0, 0, 245))
    sd.text((x + 5, y + 7), text, font=font, fill=(0, 0, 0, 210))
    soft_shadow = soft_shadow.filter(ImageFilter.GaussianBlur(4.5))
    canvas.alpha_composite(soft_shadow)

    # 2) Subtle luminous prism rim bloom behind the letters (colors emerging behind B&W typography!)
    prism_glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pd = ImageDraw.Draw(prism_glow)
    pd.text((x - 1, y + 1), text, font=font, fill=(0, 229, 255, 115))
    pd.text((x + 2, y + 2), text, font=font, fill=(255, 42, 133, 95))
    prism_glow = prism_glow.filter(ImageFilter.GaussianBlur(3.0))
    canvas.alpha_composite(prism_glow)

    # 3) Crisp hard drop shadow + pure white studio-grade lettering
    d = ImageDraw.Draw(canvas)
    d.text((x + 2, y + 3), text, font=font, fill=(4, 6, 12, 245))
    d.text((x, y), text, font=font, fill=(255, 255, 255, 255))


def make_monochrome_circuit_canvas(w, h):
    """Creates a crisp Black & White architectural circuit foundation on pure obsidian black,
    ready for living Signature Prism colors to emerge from it."""
    base = Image.new("RGBA", (w, h), (7, 8, 13, 255))
    if os.path.exists(g.CIRCUIT_BG):
        circ = g.fit_cover(g.CIRCUIT_BG, w, h, top_anchor=False).convert("RGB")
        # Convert circuit artwork to crisp high-contrast monochrome silver/white lines!
        gray = ImageOps.grayscale(circ)
        gray = ImageOps.autocontrast(gray, cutoff=4)
        bw_rgba = Image.merge("RGBA", (gray, gray, gray, Image.new("L", (w, h), 96)))
        base = Image.alpha_composite(base, bw_rgba)

    # Subtle crisp white monochrome blueprint grid on the left side (B&W origin anchor)
    grid = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grid)
    step = 28
    for gx in range(14, int(w * 0.52), step):
        fade = max(0.0, 1.0 - gx / (w * 0.52))
        a = int(28 * fade)
        gd.line([(gx, 10), (gx, h - 10)], fill=(255, 255, 255, a), width=1)
    for gy in range(14, h - 10, step):
        gd.line([(14, gy), (int(w * 0.48), gy)], fill=(255, 255, 255, 16), width=1)
    base = Image.alpha_composite(base, grid)
    return base


def draw_prism_emergence_rays(canvas):
    """Visual metaphor: Pure white light enters the Black & White origin on the left,
    meets Charity's Prism Logo, and refracts outward into living Signature Prism colors!"""
    w, h = canvas.size
    rays = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rays)

    # Pure crisp white incoming beam from left edge into the Prism Logo center (63, 57)
    rd.polygon([(-10, 44), (66, 52), (66, 64), (-10, 74)], fill=(255, 255, 255, 68))
    rd.line([(0, 58), (64, 58)], fill=(255, 255, 255, 130), width=3)

    # Emerging living color spectrum fanning out from the Prism Logo across the banner!
    origin_x, origin_y = 68, 58
    spectrum_bands = [
        ([(origin_x, origin_y - 4), (560, -10), (760, 42), (origin_x, origin_y + 4)], (0, 229, 255, 64)),
        ([(origin_x, origin_y), (740, 26), (960, 108), (origin_x, origin_y + 8)], (157, 78, 221, 58)),
        ([(origin_x, origin_y + 4), (960, 96), (960, 215), (origin_x, origin_y + 12)], (255, 42, 133, 52)),
        ([(origin_x, origin_y + 8), (960, 200), (960, 320), (origin_x, origin_y + 16)], (250, 204, 21, 44)),
        ([(origin_x, origin_y + 12), (680, 368), (420, 368), (origin_x, origin_y + 18)], (74, 222, 128, 42)),
    ]
    for poly, col in spectrum_bands:
        rd.polygon(poly, fill=col)

    rays = rays.filter(ImageFilter.GaussianBlur(24))
    canvas.alpha_composite(rays)

    # Crisp subtle light streak overlay (not blurred too heavily so the prism emergence reads clearly!)
    streaks = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(streaks)
    sd.line([(6, 57), (58, 57)], fill=(255, 255, 255, 165), width=2)
    sd.line([(86, 54), (528, 22)], fill=(0, 229, 255, 58), width=2)
    sd.line([(88, 60), (528, 74)], fill=(157, 78, 221, 50), width=2)
    sd.line([(86, 65), (528, 124)], fill=(255, 42, 133, 45), width=2)
    streaks = streaks.filter(ImageFilter.GaussianBlur(1.5))
    canvas.alpha_composite(streaks)


def build_prism_creator_banner():
    """Official Charity's 411 World 960x368 Creator Studio Banner:
    Black & White monochrome foundation with living Signature Prism colors emerging from it,
    dimensional drop-shadow title, and Charity's bridge-building community mission!"""
    w, h = 960, 368
    img = make_monochrome_circuit_canvas(w, h)

    # White beam -> emerging Signature Prism refraction across the B&W canvas!
    draw_prism_emergence_rays(img)

    # Soft color glow concentrated on the right half (where worlds bloom in full living color)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([480, -30, 990, 250], fill=(255, 42, 133, 54))
    gd.ellipse([540, 140, 990, 410], fill=(250, 204, 21, 46))
    gd.ellipse([340, -50, 720, 220], fill=(0, 229, 255, 48))
    gd.ellipse([220, 180, 580, 400], fill=(157, 78, 221, 42))
    glow = glow.filter(ImageFilter.GaussianBlur(44))
    img = Image.alpha_composite(img, glow)

    # Feather smoothly into #050812
    img = kit.feather_edges_into(img, OUTER_BG, margin_x=10, margin_y=8)

    d = ImageDraw.Draw(img)
    # Crisp high-contrast Black & White frame border + White-to-Prism emerging top accent bar!
    d.rounded_rectangle([10, 8, w - 10, h - 8], radius=20, outline=(255, 255, 255, 160), width=2)
    draw_bw_to_prism_line(d, 34, 8, w - 34, 8, thickness=4)

    # --- LEFT SIDE (x = 24..518): AWAKENED C+INFINITY PHOENIX LOGO + DROP-SHADOW TITLE + MISSION + 6 PILLARS ---
    if os.path.exists(AWAKENED_LOGO):
        aw_em = Image.open(AWAKENED_LOGO).convert("RGBA").resize((90, 90), Image.Resampling.LANCZOS)
        img.alpha_composite(aw_em, (18, 12))
    else:
        paste_circular_emblem(img, PRISM_LOGO, 26, 20, 74, border_col=(255, 255, 255, 255), outer_glow=(255, 255, 255, 165))

    d = ImageDraw.Draw(img)
    # Crisp Black & White badge pill with emerging prism border accent
    g.draw_pill(
        d, 114, 21,
        "DIFFERENT THINKER STUDIO" + DOT + "BRIDGING THE GAP",
        g.load_font(10, True),
        (10, 11, 18, 246), (255, 255, 255, 235), (255, 255, 255, 255),
        pad_x=10, pad_y=4,
    )
    # Title with rich dimensional drop shadow + subtle prism edge lift!
    draw_title_with_drop_shadow(img, 112, 46, "Charity's 411 World", g.load_font(39, True))

    d = ImageDraw.Draw(img)
    # Crisp high-contrast mission subtitle (with subtle drop shadow for clean readability!)
    sub_text = "From Black & White to Living Color" + DOT + "Communication, Diversity & Togetherness"
    f_sub = g.load_font(11, True)
    d.text((27, 103), sub_text, font=f_sub, fill=(0, 0, 0, 225))
    d.text((26, 102), sub_text, font=f_sub, fill=(248, 250, 252, 255))

    # 2x3 High-Contrast Obsidian B&W Craft Cards with Living Prism Color Emerging from Each Card!
    pillars = [
        ("RPG & Adventure Games", "MEVERSE, LumiQuest & quests", (255, 42, 133, 255), (22, 10, 24, 242)),
        ("Bridge of Communication", "78+ AAC Talk Board & SensoryShield", (0, 229, 255, 255), (9, 20, 30, 242)),
        ("Planners & Focus OS", "NeuroOS + P.I.C.K.Y. Planner", (74, 222, 128, 255), (10, 24, 18, 242)),
        ("Character Collector Sets", "Rising Phoenix & 4 original crews", (192, 132, 252, 255), (20, 12, 32, 242)),
        ("Trading Cards & Board Games", "Collectible decks & tabletop play", (250, 204, 21, 255), (26, 20, 10, 242)),
        ("Community & 411 Studios", "Online & in-person" + DOT + "Design Shop", (56, 189, 248, 255), (12, 18, 30, 242)),
    ]
    px0, py0 = 26, 127
    cw, ch = 238, 52
    gap_x, gap_y = 12, 10
    for idx, (title, sub, bcol, bgcol) in enumerate(pillars):
        col_i = idx % 2
        row_i = idx // 2
        tx = px0 + col_i * (cw + gap_x)
        ty = py0 + row_i * (ch + gap_y)
        # Subtle card drop shadow
        d.rounded_rectangle([tx + 2, ty + 3, tx + cw + 2, ty + ch + 3], radius=11, fill=(0, 0, 0, 155))
        # Deep obsidian card with crisp B&W inner contrast + emerging prism accent bar on left
        d.rounded_rectangle([tx, ty, tx + cw, ty + ch], radius=11, fill=bgcol, outline=(255, 255, 255, 90), width=1)
        d.rounded_rectangle([tx, ty, tx + cw, ty + ch], radius=11, outline=bcol[:3] + (195,), width=2)
        # Crisp white-to-color emerging spine strip on the left inside each card
        d.rounded_rectangle([tx + 7, ty + 9, tx + 13, ty + ch - 9], radius=3, fill=bcol)
        d.rectangle([tx + 7, ty + 9, tx + 13, ty + 20], fill=(255, 255, 255, 235))
        d.text((tx + 22, ty + 9), title, font=g.load_font(12, True), fill=(255, 255, 255, 255))
        d.text((tx + 22, ty + 28), sub, font=g.load_font(10, False), fill=(226, 232, 240, 240))

    # --- RIGHT SIDE (x = 530..938): LIVING COLOR WORLDS EMERGING FROM THE MONOCHROME FRAME ---
    rx, ry, rw, rh = 530, 20, 408, 288
    # Drop shadow behind right showcase frame
    d.rounded_rectangle([rx + 3, ry + 4, rx + rw + 3, ry + rh + 4], radius=16, fill=(0, 0, 0, 155))
    d.rounded_rectangle([rx, ry, rx + rw, ry + rh], radius=16, fill=(9, 11, 20, 224), outline=(255, 255, 255, 130), width=2)
    draw_bw_to_prism_line(d, rx + 18, ry, rx + rw - 18, ry, thickness=3)
    g.draw_pill(
        d, rx + 12, ry + 8,
        "411 STUDIOS" + DOT + "RISING PHOENIX" + DOT + "LIVING COLOR WORLDS",
        g.load_font(9, True),
        (12, 13, 22, 246), (255, 255, 255, 210), (255, 255, 255, 255),
        pad_x=9, pad_y=3,
    )

    # Top-Left Hero Mascot Card: Rising Phoenix (exact 1:1 uncropped contain on obsidian, magenta border!)
    g.paste_contain_card(
        img, PHOENIX_MASCOT,
        rx + 12, ry + 34, 138, 142,
        radius=11, bg_color=(10, 12, 22, 255), border_color=(255, 42, 133, 248), border_w=3,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 16, ry + 157, "RISING PHOENIX", g.load_font(8, True), (18, 10, 22, 246), (255, 42, 133, 240), (255, 228, 242, 255), pad_x=7, pad_y=2)

    # Top-Middle Collector Foil Card: Charity's 411 World Cast (exact 3:4 uncropped!)
    g.paste_contain_card(
        img, os.path.join(g.SHOWCASE, "edition_all_cast.jpg"),
        rx + 158, ry + 34, 114, 142,
        radius=11, bg_color=(244, 242, 236, 255), border_color=(250, 204, 21, 248), border_w=3,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 162, ry + 157, "COLLECTOR SET", g.load_font(8, True), (24, 18, 10, 246), (250, 204, 21, 240), (254, 243, 199, 255), pad_x=6, pad_y=2)

    # Top-Right Foil Card: Last Token League RPG/Arcade (exact 3:4 uncropped!)
    g.paste_contain_card(
        img, os.path.join(g.SHOWCASE, "edition_last_token.jpg"),
        rx + 280, ry + 34, 114, 142,
        radius=11, bg_color=(244, 242, 236, 255), border_color=(0, 229, 255, 248), border_w=3,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 284, ry + 157, "RPG & CARDS", g.load_font(8, True), (10, 22, 32, 246), (0, 229, 255, 240), (207, 250, 254, 255), pad_x=7, pad_y=2)

    # Bottom Row inside Showcase: CHROME PULSE + IDYLL TWINE + LIVE PLANNERS
    g.paste_rounded_card(
        img, CHROME_PULSE,
        rx + 12, ry + 184, 122, 94,
        radius=9, border_color=(0, 229, 255, 235), border_w=2, top_anchor=False,
    )
    g.paste_rounded_card(
        img, IDYLL_TWINE,
        rx + 142, ry + 184, 122, 94,
        radius=9, border_color=(74, 222, 128, 235), border_w=2, top_anchor=False,
    )
    g.paste_rounded_card(
        img, os.path.join(g.SHOWCASE, "preview_picky_month_live.jpg"),
        rx + 272, ry + 184, 122, 94,
        radius=9, border_color=(192, 132, 252, 235), border_w=2, top_anchor=True,
    )

    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 16, ry + 260, "CHROME PULSE", g.load_font(7, True), (10, 22, 34, 246), (0, 229, 255, 235), (224, 242, 254, 255), pad_x=5, pad_y=2)
    g.draw_pill(d, rx + 146, ry + 260, "IDYLL TWINE", g.load_font(7, True), (12, 28, 20, 246), (74, 222, 128, 235), (220, 252, 231, 255), pad_x=5, pad_y=2)
    g.draw_pill(d, rx + 276, ry + 260, "LIVE PLANNERS", g.load_font(7, True), (24, 14, 38, 246), (192, 132, 252, 235), (243, 232, 255, 255), pad_x=5, pad_y=2)

    # --- BOTTOM BLACK & WHITE -> LIVING PRISM MISSION RIBBON ---
    by = 318
    d.rounded_rectangle([24, by, w - 24, h - 16], radius=12, fill=(8, 10, 18, 248), outline=(255, 255, 255, 165), width=2)
    draw_bw_to_prism_line(d, 44, by, w - 44, by, thickness=3)
    ribbon = (
        "FINDING SPECIAL POWERS" + DOT_WIDE +
        "GAMES & RPGs" + DOT_WIDE +
        "PLANNERS" + DOT_WIDE +
        "AAC & SPECIAL NEEDS" + DOT_WIDE +
        "COLLECTOR SETS" + DOT_WIDE +
        "TRADING CARDS"
    )
    f_rib = g.load_font(11, True)
    bb = d.textbbox((0, 0), ribbon, font=f_rib)
    tw = bb[2] - bb[0]
    d.text(((w - tw) // 2 + 1, by + 11), ribbon, font=f_rib, fill=(0, 0, 0, 230))
    d.text(((w - tw) // 2, by + 10), ribbon, font=f_rib, fill=(255, 255, 255, 255))

    out = os.path.join(g.OUT_DIR, "09_itchio_creator_studio_banner_960x368.png")
    img.convert("RGB").save(out, optimize=True)
    print("Built Black&White->Prism creator banner:", out, round(os.path.getsize(out) / 1024, 1), "KB")


def build_prism_backgrounds():
    """Creates Black & White Monochrome -> Living Signature Prism Aurora-Wing backgrounds
    matching Charity's Black & White roots with vibrant prism colors emerging from within!"""
    def make_frame(w, h, pulse, add_motes=True, ang=0.0):
        base = Image.new("RGBA", (w, h), OUTER_BG + (255,))
        if os.path.exists(g.CIRCUIT_BG):
            circ = g.fit_cover(g.CIRCUIT_BG, w, h, top_anchor=False).convert("RGB")
            # Crisp Black & White monochrome circuit blueprint on the outer wings!
            gray = ImageOps.autocontrast(ImageOps.grayscale(circ), cutoff=4)
            bw_circ = Image.merge("RGBA", (gray, gray, gray, Image.new("L", (w, h), 255)))
            w_mask = Image.new("L", (w, h), 0)
            wd = ImageDraw.Draw(w_mask)
            wd.ellipse([-int(w * 0.12), int(h * 0.04), int(w * 0.34), int(h * 0.96)], fill=int(64 + 22 * pulse))
            wd.ellipse([int(w * 0.66), int(h * 0.04), int(w * 1.12), int(h * 0.96)], fill=int(64 + 22 * (1.0 - pulse)))
            wd.ellipse([int(w * 0.15), -int(h * 0.10), int(w * 0.85), int(h * 0.32)], fill=int(32 + 12 * pulse))
            w_mask = w_mask.filter(ImageFilter.GaussianBlur(int(w * 0.055)))
            bw_circ.putalpha(w_mask)
            base = Image.alpha_composite(base, bw_circ)

        glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        # Pure white light seam + Signature Prism wings emerging softly out of monochrome!
        gd.ellipse([-int(w * 0.14), int(h * 0.02), int(w * 0.24), int(h * 0.44)], fill=(255, 255, 255, int(22 + 12 * pulse)))
        gd.ellipse([-int(w * 0.16), int(h * 0.18), int(w * 0.30), int(h * 0.72)], fill=(0, 229, 255, int(44 + 22 * pulse)))
        gd.ellipse([-int(w * 0.14), int(h * 0.48), int(w * 0.28), int(h * 1.04)], fill=(157, 78, 221, int(38 + 18 * (1.0 - pulse))))
        gd.ellipse([int(w * 0.70), -int(h * 0.10), int(w * 1.16), int(h * 0.58)], fill=(255, 42, 133, int(42 + 20 * (1.0 - pulse))))
        gd.ellipse([int(w * 0.72), int(h * 0.42), int(w * 1.14), int(h * 1.06)], fill=(250, 204, 21, int(32 + 16 * pulse)))
        gd.ellipse([int(w * 0.24), -int(h * 0.20), int(w * 0.76), int(h * 0.26)], fill=(255, 255, 255, int(18 + 10 * pulse)))
        glow = glow.filter(ImageFilter.GaussianBlur(int(w * 0.065)))
        base = Image.alpha_composite(base, glow)

        # Crisp White-to-Prism Constellation Bridge nodes
        nodes = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        nd = ImageDraw.Draw(nodes)
        pts = [
            (0.03, 0.14), (0.11, 0.22), (0.06, 0.36), (0.14, 0.46),
            (0.05, 0.60), (0.13, 0.72), (0.04, 0.84), (0.15, 0.88),
            (0.96, 0.16), (0.88, 0.24), (0.93, 0.38), (0.85, 0.48),
            (0.95, 0.62), (0.87, 0.74), (0.94, 0.86), (0.84, 0.89),
        ]
        px_pts = [(int(px * w), int(py * h)) for px, py in pts]
        links = [
            (0, 1), (1, 2), (2, 3), (2, 4), (3, 5), (4, 5), (4, 6), (5, 7),
            (8, 9), (9, 10), (10, 11), (10, 12), (11, 13), (12, 13), (12, 14), (13, 15),
        ]
        la = int(42 + 24 * pulse)
        for i, j in links:
            col = (255, 255, 255, la) if i in (0, 1, 8, 9) else ((0, 229, 255, la) if i < 8 else (255, 42, 133, la))
            nd.line([px_pts[i], px_pts[j]], fill=col, width=1)
        for idx, (px, py) in enumerate(px_pts):
            if idx in (0, 8):
                col = (255, 255, 255)
            elif idx % 3 == 0:
                col = (250, 204, 21)
            elif idx < 8:
                col = (0, 229, 255)
            else:
                col = (255, 42, 133)
            rg = 8 if w >= 1400 else 5
            nd.ellipse([px - rg, py - rg, px + rg, py + rg], fill=(col[0], col[1], col[2], int(34 + 32 * pulse)))
            nd.ellipse([px - 2, py - 2, px + 2, py + 2], fill=(col[0], col[1], col[2], int(155 + 65 * pulse)))
        base = Image.alpha_composite(base, nodes)

        if add_motes:
            ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            od = ImageDraw.Draw(ov)
            motes = [
                (0.04, 0.26, 1, (255, 255, 255)), (0.12, 0.54, -1, (0, 229, 255)),
                (0.08, 0.76, 1, (74, 222, 128)), (0.16, 0.32, -1, (157, 78, 221)),
                (0.95, 0.28, -1, (255, 255, 255)), (0.88, 0.56, 1, (255, 42, 133)),
                (0.92, 0.78, -1, (250, 204, 21)), (0.84, 0.34, 1, (0, 229, 255)),
            ]
            for mx, my, direction, col in motes:
                x = int(mx * w + math.sin(ang * direction) * (w * 0.01))
                y = int(my * h + math.cos(ang * direction) * (h * 0.02))
                am = int(55 + 65 * (0.5 + 0.5 * math.sin(ang + mx * 9)))
                od.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(col[0], col[1], col[2], am // 2))
                od.ellipse([x - 2, y - 2, x + 2, y + 2], fill=(col[0], col[1], col[2], min(230, am + 75)))
            base = Image.alpha_composite(base, ov)

        edge = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        ed = ImageDraw.Draw(edge)
        fade_h = int(h * 0.09)
        for y in range(fade_h):
            a = int(235 * (1.0 - y / fade_h))
            ed.line([(0, h - 1 - y), (w, h - 1 - y)], fill=OUTER_BG + (a,))
        base = Image.alpha_composite(base, edge)
        return base.convert("RGB")

    s_out = os.path.join(g.OUT_DIR, "10_itchio_bg_prism_static_1920x1080.png")
    make_frame(1920, 1080, 0.6, True, 0.8).save(s_out, optimize=True)
    print("Built B&W->Prism static BG:", s_out, round(os.path.getsize(s_out) / 1024, 1), "KB")

    frames = []
    n = 16
    for f in range(n):
        phase = 0.5 - 0.5 * math.cos(2 * math.pi * f / n)
        ang = 2 * math.pi * f / n
        fr = make_frame(960, 540, phase, True, ang)
        frames.append(fr.quantize(colors=64, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG))
    g_out = os.path.join(g.OUT_DIR, "11_itchio_bg_prism_gentle_animated.gif")
    frames[0].save(g_out, save_all=True, append_images=frames[1:], duration=340, loop=0, optimize=True)
    print("Built B&W->Prism animated BG:", g_out, round(os.path.getsize(g_out) / 1024 / 1024, 2), "MB")


if __name__ == "__main__":
    build_prism_creator_banner()
    build_prism_backgrounds()

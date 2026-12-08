import math
import os
import sys
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import generate_itchio_graphics as g
import generate_itchio_studio_kit as kit

DOT = " \u2022 "
DOT_WIDE = "  \u2022  "

BRAND_ASSETS = r"C:\Users\grice\My Drive\Business\Charity's 411 World\Business Assets\Website\client\public\assets"
PRISM_LOGO = os.path.join(BRAND_ASSETS, "brand-prism-logo.jpg")
PHOENIX_MASCOT = os.path.join(BRAND_ASSETS, "mascot-rising-phoenix.jpg")
COOP_MASCOT = os.path.join(BRAND_ASSETS, "mascot-coop-duo.jpg")
CHROME_PULSE = os.path.join(BRAND_ASSETS, "portfolio-chrome-pulse.webp")
IDYLL_TWINE = os.path.join(BRAND_ASSETS, "portfolio-idyll-twine.webp")

# Official Charity's 411 World Signature Prism palette (#00E5FF -> #9D4EDD -> #FF2A85)
OUTER_BG = (5, 8, 18)


def paste_circular_emblem(canvas, img_path, x, y, size, border_col=(0, 229, 255, 255), outer_glow=(255, 42, 133, 180)):
    if not os.path.exists(img_path):
        return
    src = Image.open(img_path).convert("RGBA")
    sw, sh = src.size
    side = min(sw, sh)
    left = (sw - side) // 2
    top = (sh - side) // 2
    sq = src.crop((left, top, left + side, top + side)).resize((size, size), Image.Resampling.LANCZOS)

    # Glow halo
    halo = Image.new("RGBA", (size + 24, size + 24), (0, 0, 0, 0))
    ImageDraw.Draw(halo).ellipse([8, 8, size + 16, size + 16], fill=outer_glow)
    halo = halo.filter(ImageFilter.GaussianBlur(7))
    canvas.alpha_composite(halo, (x - 12, y - 12))

    # Circular mask
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size, size], fill=255)
    canvas.paste(sq, (x, y), mask)

    d = ImageDraw.Draw(canvas)
    d.ellipse([x, y, x + size, y + size], outline=border_col, width=3)


def draw_prism_gradient_line(draw, x1, y1, x2, y2, thickness=3):
    """Draws a crisp horizontal Signature Prism bar: Cyan -> Royal Violet -> Neon Magenta."""
    c1 = (0, 229, 255)
    c2 = (157, 78, 221)
    c3 = (255, 42, 133)
    span = max(1, x2 - x1)
    for px in range(x1, x2 + 1):
        t = (px - x1) / span
        if t < 0.5:
            u = t * 2.0
            col = tuple(int(c1[i] * (1 - u) + c2[i] * u) for i in range(3)) + (245,)
        else:
            u = (t - 0.5) * 2.0
            col = tuple(int(c2[i] * (1 - u) + c3[i] * u) for i in range(3)) + (245,)
        draw.line([(px, y1), (px, y1 + thickness - 1)], fill=col)


def build_prism_creator_banner():
    """Official Signature Prism 960x368 Creator Studio Banner for charitys411world.itch.io
    featuring Charity's REAL brand-prism-logo, Rising Phoenix mascot, Chrome Pulse, Idyll Twine,
    Collector Sets, and NeuroOS + P.I.C.K.Y. Planner!"""
    w, h = 960, 368
    img = g.clean_circuit_canvas(w, h, dark_alpha=162)

    # Signature Prism atmospheric aura (Electric Cyan -> Royal Violet -> Neon Magenta + Sovereign Gold)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-50, -35, 380, 320], fill=(0, 229, 255, 86))
    gd.ellipse([220, -60, 620, 260], fill=(157, 78, 221, 74))
    gd.ellipse([540, -40, 1010, 290], fill=(255, 42, 133, 66))
    gd.ellipse([500, 150, 960, 410], fill=(250, 204, 21, 56))
    gd.ellipse([40, 190, 430, 410], fill=(74, 222, 128, 48))
    glow = glow.filter(ImageFilter.GaussianBlur(46))
    img = Image.alpha_composite(img, glow)

    # Feather smoothly into #050812
    img = kit.feather_edges_into(img, OUTER_BG, margin_x=10, margin_y=8)

    d = ImageDraw.Draw(img)
    d.rounded_rectangle([10, 8, w - 10, h - 8], radius=20, outline=(157, 78, 221, 180), width=2)
    # Signature Prism top accent bar
    draw_prism_gradient_line(d, 36, 9, w - 36, 9, thickness=3)

    # --- LEFT SIDE (x = 24..518): OFFICIAL PRISM LOGO + IDENTITY + 6 CRAFT PILLARS ---
    paste_circular_emblem(img, PRISM_LOGO, 26, 20, 74, border_col=(0, 229, 255, 255), outer_glow=(255, 42, 133, 145))

    d = ImageDraw.Draw(img)
    g.draw_pill(
        d, 114, 22,
        "NEURODIVERGENT DIFFERENT THINKER" + DOT + "CREATOR STUDIO",
        g.load_font(10, True),
        (28, 18, 56, 244), (255, 42, 133, 240), (255, 214, 234, 255),
        pad_x=10, pad_y=4,
    )
    d.text((112, 47), "Charity's 411 World", font=g.load_font(39, True), fill=(255, 255, 255, 255))
    d.text(
        (26, 102),
        "Everything created through my lens as a Different Thinker" + DOT + "Adults, Teens & Kids",
        font=g.load_font(12, True),
        fill=(254, 240, 138, 255),
    )

    # 2x3 Luminous Spectrum Craft Cards (all 6 core pillars of Charity's universe!)
    pillars = [
        ("RPG & Adventure Games", "MEVERSE, LumiQuest & quests", (255, 42, 133, 240), (54, 14, 42, 238)),
        ("Special Needs Mechanics", "SensoryShield & AAC-first UX", (0, 229, 255, 240), (10, 42, 64, 238)),
        ("Planners & Focus OS", "NeuroOS + P.I.C.K.Y. Planner", (74, 222, 128, 235), (16, 52, 36, 238)),
        ("Character Collector Sets", "Original crews & Rising Phoenix", (192, 132, 252, 240), (42, 20, 68, 238)),
        ("Trading Cards & Board Games", "Collectible decks & tabletop", (250, 204, 21, 240), (56, 38, 12, 238)),
        ("411 Studios Design Shop", "CHROME PULSE, IDYLL & 3D Art", (56, 189, 248, 240), (16, 34, 68, 238)),
    ]
    px0, py0 = 26, 129
    cw, ch = 238, 52
    gap_x, gap_y = 12, 10
    for idx, (title, sub, bcol, bgcol) in enumerate(pillars):
        col_i = idx % 2
        row_i = idx // 2
        tx = px0 + col_i * (cw + gap_x)
        ty = py0 + row_i * (ch + gap_y)
        d.rounded_rectangle([tx, ty, tx + cw, ty + ch], radius=11, fill=bgcol, outline=bcol, width=2)
        d.ellipse([tx + 10, ty + 16, tx + 18, ty + 24], fill=bcol)
        d.text((tx + 26, ty + 9), title, font=g.load_font(12, True), fill=(255, 255, 255, 255))
        d.text((tx + 26, ty + 28), sub, font=g.load_font(10, False), fill=(224, 242, 254, 235))

    # --- RIGHT SIDE (x = 530..938): REAL OFFICIAL MASCOT + 411 STUDIOS + COLLECTOR CARDS + PLANNER ---
    rx, ry, rw, rh = 530, 20, 408, 288
    d.rounded_rectangle([rx, ry, rx + rw, ry + rh], radius=16, fill=(10, 15, 32, 208), outline=(0, 229, 255, 165), width=2)
    g.draw_pill(
        d, rx + 12, ry + 8,
        "411 STUDIOS" + DOT + "RISING PHOENIX" + DOT + "COLLECTOR WORLDS",
        g.load_font(9, True),
        (46, 16, 54, 242), (255, 42, 133, 235), (255, 214, 234, 255),
        pad_x=9, pad_y=3,
    )

    # Top-Left Hero Mascot Card: Rising Phoenix (exact 1:1 uncropped contain on deep navy, magenta/gold foil border!)
    g.paste_contain_card(
        img, PHOENIX_MASCOT,
        rx + 12, ry + 34, 138, 142,
        radius=11, bg_color=(10, 12, 26, 255), border_color=(255, 42, 133, 245), border_w=3,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 16, ry + 157, "RISING PHOENIX", g.load_font(8, True), (58, 12, 38, 244), (255, 42, 133, 240), (255, 220, 238, 255), pad_x=7, pad_y=2)

    # Top-Middle Collector Foil Card: Charity's 411 World Cast (exact 3:4 uncropped!)
    g.paste_contain_card(
        img, os.path.join(g.SHOWCASE, "edition_all_cast.jpg"),
        rx + 158, ry + 34, 114, 142,
        radius=11, bg_color=(244, 242, 236, 255), border_color=(250, 204, 21, 245), border_w=3,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 162, ry + 157, "COLLECTOR SET", g.load_font(8, True), (56, 36, 10, 244), (250, 204, 21, 240), (254, 240, 138, 255), pad_x=6, pad_y=2)

    # Top-Right Foil Card: Last Token League RPG/Arcade (exact 3:4 uncropped!)
    g.paste_contain_card(
        img, os.path.join(g.SHOWCASE, "edition_last_token.jpg"),
        rx + 280, ry + 34, 114, 142,
        radius=11, bg_color=(244, 242, 236, 255), border_color=(0, 229, 255, 245), border_w=3,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 284, ry + 157, "RPG & CARDS", g.load_font(8, True), (12, 44, 66, 244), (0, 229, 255, 240), (165, 243, 252, 255), pad_x=7, pad_y=2)

    # Bottom Row inside Showcase: CHROME PULSE (411 Studios) + IDYLL TWINE (Cozy Fantasy) + LIVE PLANNER!
    # 3 crisp mini horizontal cards across the bottom! (122x94 each -> 1.30 ratio, near-exact match to 1400x1120!)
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
    g.draw_pill(d, rx + 16, ry + 260, "CHROME PULSE", g.load_font(7, True), (10, 32, 54, 244), (0, 229, 255, 235), (186, 230, 253, 255), pad_x=5, pad_y=2)
    g.draw_pill(d, rx + 146, ry + 260, "IDYLL TWINE", g.load_font(7, True), (14, 44, 32, 244), (74, 222, 128, 235), (220, 252, 231, 255), pad_x=5, pad_y=2)
    g.draw_pill(d, rx + 276, ry + 260, "LIVE PLANNERS", g.load_font(7, True), (42, 18, 64, 244), (192, 132, 252, 235), (243, 232, 255, 255), pad_x=5, pad_y=2)

    # --- BOTTOM SIGNATURE PRISM RIBBON ---
    by = 318
    d.rounded_rectangle([24, by, w - 24, h - 16], radius=12, fill=(10, 16, 34, 246), outline=(255, 42, 133, 210), width=2)
    ribbon = "GAMES" + DOT_WIDE + "PLANNERS" + DOT_WIDE + "SPECIAL NEEDS MECHANICS" + DOT_WIDE + "COLLECTOR SETS" + DOT_WIDE + "TRADING CARDS" + DOT_WIDE + "RPG & ADVENTURE"
    f_rib = g.load_font(12, True)
    bb = d.textbbox((0, 0), ribbon, font=f_rib)
    tw = bb[2] - bb[0]
    d.text(((w - tw) // 2, by + 9), ribbon, font=f_rib, fill=(244, 247, 255, 255))

    out = os.path.join(g.OUT_DIR, "09_itchio_creator_studio_banner_960x368.png")
    img.convert("RGB").save(out, optimize=True)
    print("Built Signature Prism creator banner:", out, round(os.path.getsize(out) / 1024, 1), "KB")


def build_prism_backgrounds():
    """Creates Signature Prism Aurora-Wing backgrounds (#00E5FF -> #9D4EDD -> #FF2A85 + Gold)
    matching Charity's official Charity's 411 World website & itch.io Creator Studio!"""
    def make_frame(w, h, pulse, add_motes=True, ang=0.0):
        base = Image.new("RGBA", (w, h), OUTER_BG + (255,))
        if os.path.exists(g.CIRCUIT_BG):
            circ = g.fit_cover(g.CIRCUIT_BG, w, h, top_anchor=False)
            w_mask = Image.new("L", (w, h), 0)
            wd = ImageDraw.Draw(w_mask)
            wd.ellipse([-int(w * 0.12), int(h * 0.04), int(w * 0.34), int(h * 0.96)], fill=int(58 + 22 * pulse))
            wd.ellipse([int(w * 0.66), int(h * 0.04), int(w * 1.12), int(h * 0.96)], fill=int(58 + 22 * (1.0 - pulse)))
            wd.ellipse([int(w * 0.15), -int(h * 0.10), int(w * 0.85), int(h * 0.32)], fill=int(30 + 12 * pulse))
            w_mask = w_mask.filter(ImageFilter.GaussianBlur(int(w * 0.055)))
            circ.putalpha(w_mask)
            base = Image.alpha_composite(base, circ)

        glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        # Signature Prism wings: Electric Cyan + Royal Violet on Left; Neon Magenta + Sovereign Gold on Right!
        gd.ellipse([-int(w * 0.16), -int(h * 0.08), int(w * 0.30), int(h * 0.60)], fill=(0, 229, 255, int(46 + 22 * pulse)))
        gd.ellipse([-int(w * 0.14), int(h * 0.44), int(w * 0.28), int(h * 1.04)], fill=(157, 78, 221, int(38 + 18 * (1.0 - pulse))))
        gd.ellipse([int(w * 0.70), -int(h * 0.10), int(w * 1.16), int(h * 0.58)], fill=(255, 42, 133, int(42 + 20 * (1.0 - pulse))))
        gd.ellipse([int(w * 0.72), int(h * 0.42), int(w * 1.14), int(h * 1.06)], fill=(250, 204, 21, int(32 + 16 * pulse)))
        gd.ellipse([int(w * 0.24), -int(h * 0.20), int(w * 0.76), int(h * 0.26)], fill=(157, 78, 221, int(24 + 10 * pulse)))
        glow = glow.filter(ImageFilter.GaussianBlur(int(w * 0.065)))
        base = Image.alpha_composite(base, glow)

        # Constellation nodes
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
            col = (0, 229, 255, la) if i < 8 else (255, 42, 133, la)
            nd.line([px_pts[i], px_pts[j]], fill=col, width=1)
        for idx, (px, py) in enumerate(px_pts):
            if idx % 3 == 0:
                col = (250, 204, 21)
            elif idx < 8:
                col = (0, 229, 255)
            else:
                col = (255, 42, 133)
            rg = 8 if w >= 1400 else 5
            nd.ellipse([px - rg, py - rg, px + rg, py + rg], fill=(col[0], col[1], col[2], int(34 + 32 * pulse)))
            nd.ellipse([px - 2, py - 2, px + 2, py + 2], fill=(col[0], col[1], col[2], int(145 + 65 * pulse)))
        base = Image.alpha_composite(base, nodes)

        if add_motes:
            ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            od = ImageDraw.Draw(ov)
            motes = [
                (0.04, 0.26, 1, (0, 229, 255)), (0.12, 0.54, -1, (157, 78, 221)),
                (0.08, 0.76, 1, (74, 222, 128)), (0.16, 0.32, -1, (250, 204, 21)),
                (0.95, 0.28, -1, (255, 42, 133)), (0.88, 0.56, 1, (250, 204, 21)),
                (0.92, 0.78, -1, (0, 229, 255)), (0.84, 0.34, 1, (157, 78, 221)),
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
    print("Built Prism static BG:", s_out, round(os.path.getsize(s_out) / 1024, 1), "KB")

    frames = []
    n = 16
    for f in range(n):
        phase = 0.5 - 0.5 * math.cos(2 * math.pi * f / n)
        ang = 2 * math.pi * f / n
        fr = make_frame(960, 540, phase, True, ang)
        frames.append(fr.quantize(colors=64, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG))
    g_out = os.path.join(g.OUT_DIR, "11_itchio_bg_prism_gentle_animated.gif")
    frames[0].save(g_out, save_all=True, append_images=frames[1:], duration=340, loop=0, optimize=True)
    print("Built Prism animated BG:", g_out, round(os.path.getsize(g_out) / 1024 / 1024, 2), "MB")


if __name__ == "__main__":
    build_prism_creator_banner()
    build_prism_backgrounds()

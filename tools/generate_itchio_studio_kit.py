import math
import os
import sys
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import generate_itchio_graphics as g

DOT = " \u2022 "
DOT_WIDE = "   \u2022   "

# Exact NeuroOS app midnight navy (#070B16) so Banner + App + BG2 fuse into one seamless canvas!
APP_BG_RGB = (7, 11, 22)
OUTER_BG_RGB = (5, 8, 18)


def feather_edges_into(img_rgba: Image.Image, target_rgb, margin_x=18, margin_y=12) -> Image.Image:
    """Softly dissolves the outer perimeter of a banner into target_rgb so it blends seamlessly into itch.io BG2."""
    w, h = img_rgba.size
    mask = Image.new("L", (w, h), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle([margin_x, margin_y, w - margin_x, h - margin_y], radius=22, fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(10))
    bg = Image.new("RGBA", (w, h), target_rgb + (255,))
    return Image.composite(img_rgba, bg, mask)


def build_ambient_frame(w=1920, h=1080, pulse=0.5, add_motes=False, frame_ang=0.0):
    """Creates a lush, sensory-safe dark-aurora & circuit-constellation backdrop
    designed specifically to frame itch.io's left & right page wings with ZERO seams."""
    base = Image.new("RGBA", (w, h), OUTER_BG_RGB + (255,))

    # Soft aurora-circuit framing on the LEFT and RIGHT wings (the visible margins outside the center column!)
    if os.path.exists(g.CIRCUIT_BG):
        circ = g.fit_cover(g.CIRCUIT_BG, w, h, top_anchor=False)
        # Keep circuit texture richer on left/right wings and ultra-calm in center + faded at top/bottom edges
        w_mask = Image.new("L", (w, h), 0)
        wd = ImageDraw.Draw(w_mask)
        # Left & right glowing wings
        wd.ellipse([-int(w * 0.12), int(h * 0.04), int(w * 0.34), int(h * 0.96)], fill=int(56 + 22 * pulse))
        wd.ellipse([int(w * 0.66), int(h * 0.04), int(w * 1.12), int(h * 0.96)], fill=int(56 + 22 * (1.0 - pulse)))
        # Subtle top header glow
        wd.ellipse([int(w * 0.15), -int(h * 0.10), int(w * 0.85), int(h * 0.32)], fill=int(32 + 12 * pulse))
        w_mask = w_mask.filter(ImageFilter.GaussianBlur(int(w * 0.055)))
        circ.putalpha(w_mask)
        base = Image.alpha_composite(base, circ)

    # Multi-layer dreamy NeuroOS aurora pools (cyan, indigo-violet, sage-emerald, warm gold)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    # Left wing: electric cyan upper + calming sage lower
    gd.ellipse([-int(w * 0.16), -int(h * 0.08), int(w * 0.30), int(h * 0.62)], fill=(0, 218, 255, int(44 + 22 * pulse)))
    gd.ellipse([-int(w * 0.14), int(h * 0.44), int(w * 0.28), int(h * 1.04)], fill=(72, 187, 148, int(30 + 16 * (1.0 - pulse))))
    # Right wing: violet-magenta upper + warm collector gold lower
    gd.ellipse([int(w * 0.70), -int(h * 0.10), int(w * 1.16), int(h * 0.58)], fill=(150, 92, 248, int(42 + 20 * (1.0 - pulse))))
    gd.ellipse([int(w * 0.72), int(h * 0.42), int(w * 1.14), int(h * 1.06)], fill=(246, 196, 83, int(34 + 18 * pulse)))
    # Top subtle center halo behind the Hero Banner
    gd.ellipse([int(w * 0.24), -int(h * 0.20), int(w * 0.76), int(h * 0.26)], fill=(0, 212, 255, int(24 + 10 * pulse)))
    glow = glow.filter(ImageFilter.GaussianBlur(int(w * 0.065)))
    base = Image.alpha_composite(base, glow)

    # Elegant geometric neural-circuit traces & luminous nodes on BOTH outer margins
    nodes = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    nd = ImageDraw.Draw(nodes)
    pts = [
        # Left wing constellation (x in 0.02..0.17)
        (0.03, 0.14), (0.11, 0.22), (0.06, 0.36), (0.14, 0.46),
        (0.05, 0.60), (0.13, 0.72), (0.04, 0.84), (0.15, 0.88),
        # Right wing constellation (x in 0.83..0.97)
        (0.96, 0.16), (0.88, 0.24), (0.93, 0.38), (0.85, 0.48),
        (0.95, 0.62), (0.87, 0.74), (0.94, 0.86), (0.84, 0.89),
    ]
    px_pts = [(int(px * w), int(py * h)) for px, py in pts]
    links = [
        (0, 1), (1, 2), (2, 3), (2, 4), (3, 5), (4, 5), (4, 6), (5, 7),
        (8, 9), (9, 10), (10, 11), (10, 12), (11, 13), (12, 13), (12, 14), (13, 15),
    ]
    line_a = int(42 + 24 * pulse)
    for i, j in links:
        col = (0, 229, 255, line_a) if i < 8 else (216, 180, 254, line_a)
        nd.line([px_pts[i], px_pts[j]], fill=col, width=1)
    for idx, (px, py) in enumerate(px_pts):
        if idx % 3 == 0:
            col = (246, 196, 83)
        elif idx < 8:
            col = (0, 229, 255)
        else:
            col = (192, 132, 252)
        rg = 8 if w >= 1400 else 5
        nd.ellipse([px - rg, py - rg, px + rg, py + rg], fill=(col[0], col[1], col[2], int(34 + 32 * pulse)))
        nd.ellipse([px - 2, py - 2, px + 2, py + 2], fill=(col[0], col[1], col[2], int(145 + 65 * pulse)))
    base = Image.alpha_composite(base, nodes)

    # Optional slow drifting starlight motes on outer wings only (for animated GIF)
    if add_motes:
        ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov)
        motes = [
            (0.04, 0.26, 1, (0, 229, 255)), (0.12, 0.54, -1, (246, 196, 83)),
            (0.08, 0.76, 1, (134, 239, 172)), (0.16, 0.32, -1, (192, 132, 252)),
            (0.95, 0.28, -1, (0, 229, 255)), (0.88, 0.56, 1, (246, 196, 83)),
            (0.92, 0.78, -1, (134, 239, 172)), (0.84, 0.34, 1, (192, 132, 252)),
        ]
        for mx, my, direction, col in motes:
            x = int(mx * w + math.sin(frame_ang * direction) * (w * 0.01))
            y = int(my * h + math.cos(frame_ang * direction) * (h * 0.02))
            am = int(55 + 65 * (0.5 + 0.5 * math.sin(frame_ang + mx * 9)))
            od.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(col[0], col[1], col[2], am // 2))
            od.ellipse([x - 2, y - 2, x + 2, y + 2], fill=(col[0], col[1], col[2], min(230, am + 75)))
        base = Image.alpha_composite(base, ov)

    # Seamless edge fade at very bottom/top so it NEVER shows a hard horizontal seam on tall pages
    edge = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ed = ImageDraw.Draw(edge)
    fade_h = int(h * 0.09)
    for y in range(fade_h):
        a = int(235 * (1.0 - y / fade_h))
        ed.line([(0, h - 1 - y), (w, h - 1 - y)], fill=OUTER_BG_RGB + (a,))
    base = Image.alpha_composite(base, edge)
    return base.convert("RGB")


def build_backgrounds():
    static_out = os.path.join(g.OUT_DIR, "07_itchio_bg_ambient_static_1920x1080.png")
    build_ambient_frame(1920, 1080, pulse=0.60, add_motes=True, frame_ang=0.8).save(static_out, optimize=True)
    print("Rebuilt static BG:", static_out, round(os.path.getsize(static_out) / 1024, 1), "KB")

    gif_w, gif_h = 960, 540
    frames = []
    num_frames = 16
    for f in range(num_frames):
        phase = 0.5 - 0.5 * math.cos(2 * math.pi * f / num_frames)
        ang = 2 * math.pi * f / num_frames
        fr = build_ambient_frame(gif_w, gif_h, pulse=phase, add_motes=True, frame_ang=ang)
        frames.append(fr.quantize(colors=64, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG))

    gif_out = os.path.join(g.OUT_DIR, "08_itchio_bg_gentle_glow_animated.gif")
    frames[0].save(gif_out, save_all=True, append_images=frames[1:], duration=340, loop=0, optimize=True)
    print("Rebuilt animated BG:", gif_out, round(os.path.getsize(gif_out) / 1024 / 1024, 2), "MB")


def build_creator_profile_banner():
    bw, bh = 960, 220
    ban = g.clean_circuit_canvas(bw, bh, dark_alpha=158)
    bglow = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    bgd = ImageDraw.Draw(bglow)
    bgd.ellipse([-40, -30, 340, 240], fill=(0, 229, 255, 76))
    bgd.ellipse([260, -60, 620, 210], fill=(168, 85, 247, 56))
    bgd.ellipse([580, 10, 990, 250], fill=(246, 196, 83, 62))
    bglow = bglow.filter(ImageFilter.GaussianBlur(42))
    ban = Image.alpha_composite(ban, bglow)
    ban = feather_edges_into(ban, OUTER_BG_RGB, margin_x=10, margin_y=8)

    bd = ImageDraw.Draw(ban)
    bd.rounded_rectangle([10, 8, bw - 10, bh - 8], radius=18, outline=(0, 229, 255, 175), width=2)

    if os.path.exists(g.LOGO_PATH):
        lg = Image.open(g.LOGO_PATH).convert("RGBA")
        lg.thumbnail((110, 110), Image.Resampling.LANCZOS)
        ban.alpha_composite(lg, (34, 54))

    bd = ImageDraw.Draw(ban)
    g.draw_pill(
        bd, 164, 30,
        "INDEPENDENT CREATOR STUDIO" + DOT + "BUILT FOR REAL BRAINS",
        g.load_font(12, True),
        (16, 54, 74, 240), (0, 229, 255, 240), (165, 243, 252, 255),
        pad_x=12, pad_y=4,
    )
    bd.text((164, 62), "Charity's 411 World", font=g.load_font(44, True), fill=(255, 255, 255, 255))
    bd.text(
        (166, 118),
        "Different Thinking Apps" + DOT + "Sensory-Safe Tools" + DOT + "Original Worlds & Games",
        font=g.load_font(15, True),
        fill=(254, 240, 138, 255),
    )

    g.draw_pill(bd, 166, 154, "Adults, Teens & Kids", g.load_font(12, True), (24, 60, 44, 238), (134, 239, 172, 230), (220, 252, 231, 255), pad_x=11, pad_y=4)
    g.draw_pill(bd, 336, 154, "100% Offline & Private", g.load_font(12, True), (18, 46, 74, 238), (56, 189, 248, 230), (224, 242, 254, 255), pad_x=11, pad_y=4)
    g.draw_pill(bd, 520, 154, "NeuroOS + P.I.C.K.Y. Planner", g.load_font(12, True), (52, 36, 12, 238), (246, 196, 83, 230), (254, 240, 138, 255), pad_x=11, pad_y=4)

    g.paste_contain_card(ban, os.path.join(g.SHOWCASE, "edition_kaiju.jpg"), 744, 26, 90, 120, radius=10, bg_color=(244, 240, 232, 255), border_color=(251, 146, 60, 220), border_w=2)
    g.paste_contain_card(ban, os.path.join(g.SHOWCASE, "edition_all_cast.jpg"), 814, 42, 110, 147, radius=12, bg_color=(244, 247, 242, 255), border_color=(0, 229, 255, 240), border_w=2)

    out = os.path.join(g.OUT_DIR, "09_itchio_creator_profile_banner_960x220.png")
    ban.convert("RGB").save(out, optimize=True)
    print("Rebuilt:", out)


def build_cover_style_project_banner():
    w, h = 960, 368
    img = g.clean_circuit_canvas(w, h, dark_alpha=168)

    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-40, 20, 320, 340], fill=(0, 229, 255, 78))
    gd.ellipse([230, -30, 490, 270], fill=(168, 85, 247, 56))
    gd.ellipse([300, 110, 560, 360], fill=(122, 158, 126, 70))
    gd.ellipse([520, 20, 960, 320], fill=(0, 229, 255, 50))
    gd.ellipse([700, 130, 990, 360], fill=(246, 196, 83, 56))
    glow = glow.filter(ImageFilter.GaussianBlur(46))
    img = Image.alpha_composite(img, glow)
    # Dissolve outer perimeter smoothly into exact #070B16 (NeuroOS app + itch.io BG2 color!)
    img = feather_edges_into(img, APP_BG_RGB, margin_x=10, margin_y=6)

    if os.path.exists(g.LOGO_PATH):
        logo = Image.open(g.LOGO_PATH).convert("RGBA")
        logo.thumbnail((54, 54), Image.Resampling.LANCZOS)
        img.alpha_composite(logo, (18, 10))

    d = ImageDraw.Draw(img)
    d.text((82, 8), "NeuroOS", font=g.load_font(30, True), fill=(255, 255, 255, 255))
    g.draw_pill(d, 218, 14, "2-IN-1 SUITE", g.load_font(12, True), (16, 56, 78, 242), (0, 229, 255, 255), (165, 243, 252, 255), pad_x=10, pad_y=4)
    g.draw_pill(d, 328, 14, "+ P.I.C.K.Y. PLANNER", g.load_font(12, True), (24, 62, 42, 242), (134, 239, 172, 245), (220, 252, 231, 255), pad_x=10, pad_y=4)
    g.draw_pill(d, 766, 14, "CHARITY'S 411 WORLD", g.load_font(12, True), (52, 38, 12, 242), (246, 196, 83, 245), (254, 240, 138, 255), pad_x=11, pad_y=4)
    d.text((82, 44), "Offline Focus OS & All-in-One Digital Planner" + DOT + "78+ AAC Talk Board" + DOT + "Built for Real Brains", font=g.load_font(13, True), fill=(186, 230, 253, 255))

    wx, wy, ww, wh = 18, 72, 274, 228
    wsh = Image.new("RGBA", (ww + 22, wh + 22), (0, 0, 0, 0))
    ImageDraw.Draw(wsh).rounded_rectangle([11, 11, ww + 11, wh + 11], radius=16, fill=(0, 0, 0, 170))
    wsh = wsh.filter(ImageFilter.GaussianBlur(7))
    img.alpha_composite(wsh, (wx - 11, wy - 7))

    d = ImageDraw.Draw(img)
    d.rounded_rectangle([wx, wy, wx + ww, wy + wh], radius=15, fill=(8, 13, 26, 246), outline=(0, 229, 255, 228), width=2)
    d.rounded_rectangle([wx + 2, wy + 2, wx + ww - 2, wy + 23], radius=13, fill=(13, 21, 40, 250))
    d.rectangle([wx + 2, wy + 14, wx + ww - 2, wy + 23], fill=(13, 21, 40, 250))
    for i, dot_col in enumerate([(248, 113, 113, 235), (250, 204, 21, 235), (74, 222, 128, 235)]):
        dx = wx + 11 + i * 11
        d.ellipse([dx, wy + 8, dx + 6, wy + 14], fill=dot_col)
    d.text((wx + 48, wy + 5), "NEUROOS" + DOT + "FOCUS OS", font=g.load_font(10, True), fill=(125, 211, 252, 255))

    rail_x, rail_y, rail_w = wx + 7, wy + 28, 34
    d.rounded_rectangle([rail_x, rail_y, rail_x + rail_w, wy + wh - 8], radius=10, fill=(12, 18, 34, 245), outline=(30, 58, 92, 200), width=1)
    nav_icons = [
        ("app/src/main/res/drawable/neuro_nav_home.png", True),
        ("app/src/main/res/drawable/neuro_nav_plan.png", False),
        ("app/src/main/res/drawable/neuro_nav_focus.png", False),
        ("app/src/main/res/drawable/neuro_nav_sensory.png", False),
        ("app/src/main/res/drawable/neuro_nav_rewards.png", False),
    ]
    iy = rail_y + 8
    for icon_path, active in nav_icons:
        if active:
            d = ImageDraw.Draw(img)
            d.ellipse([rail_x + 4, iy - 2, rail_x + 30, iy + 24], fill=(14, 116, 144, 220), outline=(0, 229, 255, 255), width=2)
        if os.path.exists(icon_path):
            ic = Image.open(icon_path).convert("RGBA")
            ic.thumbnail((18, 18), Image.Resampling.LANCZOS)
            img.alpha_composite(ic, (rail_x + 8, iy + 2))
        iy += 37

    cx = rail_x + rail_w + 8
    cw = wx + ww - cx - 26
    d = ImageDraw.Draw(img)
    d.text((cx, wy + 29), "Today" + DOT + "Calm", font=g.load_font(13, True), fill=(255, 255, 255, 255))
    g.draw_pill(d, cx + 114, wy + 29, "READY", g.load_font(8, True), (16, 62, 56, 235), (52, 211, 153, 220), (167, 243, 208, 255), 7, 2)

    py1 = wy + 52
    d.rounded_rectangle([cx, py1, cx + cw, py1 + 65], radius=11, fill=(16, 24, 46, 245), outline=(168, 85, 247, 195), width=2)
    d.text((cx + 9, py1 + 6), "CURRENT PRIORITY", font=g.load_font(8, True), fill=(192, 132, 252, 255))
    d.text((cx + 9, py1 + 18), "Deep Focus Sprint" + DOT + "25m", font=g.load_font(12, True), fill=(255, 255, 255, 255))
    d.rounded_rectangle([cx + 9, py1 + 38, cx + cw - 9, py1 + 58], radius=9, fill=(0, 229, 255, 255))
    d.text((cx + 25, py1 + 41), "Start Focus Session", font=g.load_font(11, True), fill=(5, 10, 22, 255))

    tiles = [
        ("SensoryShield", "Calm & Dim", (0, 229, 255, 210), (12, 42, 62, 235)),
        ("Talk Board", "78+ Buttons", (250, 204, 21, 210), (52, 38, 12, 235)),
        ("PDF Intake", "100% Local", (74, 222, 128, 210), (16, 52, 36, 235)),
        ("Kids Mode", "Parent Gate", (192, 132, 252, 210), (46, 22, 68, 235)),
    ]
    tw = (cw - 7) // 2
    th = 42
    ty0 = py1 + 72
    for idx, (t_title, t_sub, bcol, bgcol) in enumerate(tiles):
        tx = cx + (idx % 2) * (tw + 7)
        ty = ty0 + (idx // 2) * (th + 7)
        d.rounded_rectangle([tx, ty, tx + tw, ty + th], radius=9, fill=bgcol, outline=bcol, width=2)
        d.text((tx + 7, ty + 7), t_title, font=g.load_font(10, True), fill=(255, 255, 255, 255))
        d.text((tx + 7, ty + 23), t_sub, font=g.load_font(9, False), fill=(224, 242, 254, 240))

    bx, by, bw, bh = 274, 76, 152, 222
    bsh = Image.new("RGBA", (bw + 24, bh + 24), (0, 0, 0, 0))
    ImageDraw.Draw(bsh).rounded_rectangle([12, 12, bw + 12, bh + 12], radius=15, fill=(0, 0, 0, 195))
    bsh = bsh.filter(ImageFilter.GaussianBlur(8))
    img.alpha_composite(bsh, (bx - 14, by - 6))

    d = ImageDraw.Draw(img)
    tab_colors = [
        ("Jan", (165, 200, 245, 255)),
        ("Feb", (196, 181, 253, 255)),
        ("Mar", (167, 243, 208, 255)),
        ("Apr", (253, 230, 138, 255)),
        ("May", (254, 202, 202, 255)),
        ("Jun", (253, 186, 116, 255)),
    ]
    tab_y = by + 16
    for lbl, tcol in tab_colors:
        d.rounded_rectangle([bx + bw - 6, tab_y, bx + bw + 19, tab_y + 25], radius=5, fill=tcol, outline=(30, 41, 59, 180), width=1)
        d.text((bx + bw + 2, tab_y + 7), lbl, font=g.load_font(8, True), fill=(15, 23, 42, 255))
        tab_y += 32

    d.rounded_rectangle([bx, by, bx + bw, by + bh], radius=14, fill=(244, 247, 242, 255), outline=(122, 158, 126, 255), width=3)
    d.rounded_rectangle([bx + 2, by + 2, bx + 16, by + bh - 2], radius=11, fill=(104, 148, 112, 255))
    d.rectangle([bx + 10, by + 2, bx + 16, by + bh - 2], fill=(104, 148, 112, 255))

    g.paste_contain_card(
        img,
        os.path.join(g.SHOWCASE, "edition_all_cast.jpg"),
        bx + 30, by + 8, 102, 136,
        radius=10, bg_color=(244, 247, 242, 255), border_color=(122, 158, 126, 235), border_w=2,
    )

    d = ImageDraw.Draw(img)
    d.text((bx + 40, by + 148), "P.I.C.K.Y.", font=g.load_font(20, True), fill=(32, 54, 40, 255))
    d.text((bx + 26, by + 172), "ALL-IN-ONE PLANNER", font=g.load_font(9, True), fill=(82, 118, 88, 255))
    d.rounded_rectangle([bx + 22, by + 189, bx + bw - 10, by + 211], radius=8, fill=(104, 148, 112, 255))
    d.text((bx + 34, by + 194), "5 Collector Covers", font=g.load_font(10, True), fill=(255, 255, 255, 255))

    for ry in range(by + 16, by + bh - 14, 26):
        d.ellipse([bx + 8, ry + 1, bx + 16, ry + 9], fill=(45, 55, 50, 220))
        d.rounded_rectangle([bx - 6, ry + 2, bx + 13, ry + 8], radius=3, fill=(215, 226, 236, 255), outline=(90, 108, 122, 255), width=1)

    ox, oy, ow, oh = 462, 72, 480, 228
    d.rounded_rectangle([ox, oy, ox + ow, oy + oh], radius=16, fill=(10, 18, 34, 192), outline=(0, 229, 255, 145), width=2)
    g.draw_pill(d, ox + 12, oy + 8, "OPEN INSIDE P.I.C.K.Y." + DOT + "LIVE 2-PAGE SPREADS & CUSTOM THEMES", g.load_font(10, True), (18, 52, 44, 240), (134, 239, 172, 230), (220, 252, 231, 255), pad_x=10, pad_y=3)

    g.paste_contain_card(
        img,
        os.path.join(g.SHOWCASE, "preview_picky_month_live.jpg"),
        ox + 12, oy + 36, 280, 156,
        radius=11, bg_color=(232, 240, 230, 255), border_color=(134, 239, 172, 245), border_w=2,
    )
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([ox + 12, oy + 196, ox + 292, oy + 218], radius=8, fill=(14, 42, 34, 235), outline=(134, 239, 172, 180), width=1)
    d.text((ox + 22, oy + 201), "Live Spreads" + DOT + "Monthly" + DOT + "Weekly" + DOT + "Daily" + DOT + "Pen & Stickers", font=g.load_font(9, True), fill=(220, 252, 231, 255))

    g.paste_contain_card(
        img,
        os.path.join(g.SHOWCASE, "theme_retro_planner.jpg"),
        ox + 300, oy + 36, 168, 88,
        radius=10, bg_color=(248, 244, 236, 255), border_color=(250, 204, 21, 240), border_w=2,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, ox + 306, oy + 104, "RETRO STICKERS", g.load_font(8, True), (54, 36, 10, 238), (250, 204, 21, 235), (254, 240, 138, 255), pad_x=6, pad_y=2)

    g.paste_contain_card(
        img,
        os.path.join(g.SHOWCASE, "theme_good_morning_bear.jpg"),
        ox + 300, oy + 130, 168, 88,
        radius=10, bg_color=(246, 242, 250, 255), border_color=(192, 132, 252, 240), border_w=2,
    )
    d = ImageDraw.Draw(img)
    g.draw_pill(d, ox + 306, oy + 198, "COZY & MOOD PACKS", g.load_font(8, True), (46, 22, 68, 238), (192, 132, 252, 235), (243, 232, 255, 255), pad_x=6, pad_y=2)

    by_cta = 310
    d.rounded_rectangle([18, by_cta, w - 18, h - 8], radius=13, fill=(10, 22, 42, 246), outline=(246, 196, 83, 235), width=2)

    f_bold = g.load_font(16, True)
    f_sub = g.load_font(12, True)
    l1 = "TRY THE SAMPLE LIVE RIGHT NOW!" + DOT_WIDE + "DOWNLOAD BELOW FOR FULL ACCESS"
    l2 = "Special access to all our unlocked features + both full offline Windows Desktop editions!"

    bb1 = d.textbbox((0, 0), l1, font=f_bold)
    tw1 = bb1[2] - bb1[0]
    x1 = (w - tw1) // 2
    d.text((x1, by_cta + 6), l1, font=f_bold, fill=(255, 235, 148, 255))
    for ax in (x1 - 24, x1 + tw1 + 12):
        d.polygon([(ax, by_cta + 11), (ax + 12, by_cta + 11), (ax + 6, by_cta + 20)], fill=(0, 229, 255, 255))

    bb2 = d.textbbox((0, 0), l2, font=f_sub)
    tw2 = bb2[2] - bb2[0]
    d.text(((w - tw2) // 2, by_cta + 28), l2, font=f_sub, fill=(186, 238, 255, 255))

    out = os.path.join(g.OUT_DIR, "01_itchio_banner_cover_style_960x368.png")
    img.convert("RGB").save(out, optimize=True)
    print("Rebuilt:", out)


if __name__ == "__main__":
    build_backgrounds()
    build_creator_profile_banner()
    build_cover_style_project_banner()

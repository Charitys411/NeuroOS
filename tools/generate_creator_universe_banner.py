import os
import sys
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import generate_itchio_graphics as g
import generate_itchio_studio_kit as kit

DOT = " \u2022 "
DOT_WIDE = "  \u2022  "


def draw_foil_trading_card(canvas, img_path, x, y, w, h, title, badge_text, border_col, badge_bg, badge_fg):
    """Renders a sleek collectible trading card frame with foil rim, uncropped 3:4 art, and bottom foil nameplate."""
    sh = Image.new("RGBA", (w + 22, h + 22), (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([11, 11, w + 11, h + 11], radius=14, fill=(0, 0, 0, 195))
    sh = sh.filter(ImageFilter.GaussianBlur(7))
    canvas.alpha_composite(sh, (x - 11, y - 6))

    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle([x, y, x + w, y + h], radius=12, fill=(13, 20, 36, 250), outline=border_col, width=3)
    d.rounded_rectangle([x + 4, y + 4, x + w - 4, y + h - 4], radius=9, outline=(255, 255, 255, 70), width=1)

    # Exact 3:4 art window (w-14 = 106 -> art_h = 141 for crisp edge-to-edge fit!)
    art_w = w - 14
    art_h = h - 38
    g.paste_contain_card(
        canvas, img_path,
        x + 7, y + 7, art_w, art_h,
        radius=7, bg_color=(244, 242, 236, 255), border_color=border_col, border_w=1,
    )

    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle([x + 6, y + h - 29, x + w - 6, y + h - 6], radius=6, fill=badge_bg, outline=border_col, width=1)
    d.text((x + 11, y + h - 25), title, font=g.load_font(9, True), fill=(255, 255, 255, 255))
    bb = d.textbbox((0, 0), badge_text, font=g.load_font(8, True))
    tw = bb[2] - bb[0]
    d.text((x + w - 11 - tw, y + h - 24), badge_text, font=g.load_font(8, True), fill=badge_fg)


def build_flagship_creator_banner():
    """Flagship 960x368 Creator Studio Banner for charitys411world.itch.io:
    Showcases Charity's full creative universe through her Neurodivergent Different Thinker lens:
    Games, Planners, Special Needs Mechanics, Character Collector Sets, Trading Cards, RPG & Adventure!"""
    w, h = 960, 368
    img = g.clean_circuit_canvas(w, h, dark_alpha=156)

    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-50, -30, 380, 320], fill=(0, 229, 255, 82))
    gd.ellipse([230, -60, 620, 270], fill=(168, 85, 247, 66))
    gd.ellipse([480, 60, 920, 380], fill=(246, 196, 83, 68))
    gd.ellipse([660, -40, 1020, 270], fill=(236, 72, 153, 52))
    gd.ellipse([60, 190, 440, 410], fill=(122, 158, 126, 56))
    glow = glow.filter(ImageFilter.GaussianBlur(46))
    img = Image.alpha_composite(img, glow)

    img = kit.feather_edges_into(img, kit.OUTER_BG_RGB, margin_x=10, margin_y=8)

    d = ImageDraw.Draw(img)
    d.rounded_rectangle([10, 8, w - 10, h - 8], radius=20, outline=(0, 229, 255, 165), width=2)

    # --- LEFT SIDE (x = 26..518): CHARITY'S IDENTITY & 6 CREATIVE PILLARS ---
    if os.path.exists(g.LOGO_PATH):
        lg = Image.open(g.LOGO_PATH).convert("RGBA")
        lg.thumbnail((68, 68), Image.Resampling.LANCZOS)
        img.alpha_composite(lg, (26, 22))

    d = ImageDraw.Draw(img)
    g.draw_pill(
        d, 106, 22,
        "NEURODIVERGENT DIFFERENT THINKER" + DOT + "CREATOR STUDIO",
        g.load_font(11, True),
        (16, 54, 78, 244), (0, 229, 255, 245), (165, 243, 252, 255),
        pad_x=11, pad_y=4,
    )
    d.text((104, 48), "Charity's 411 World", font=g.load_font(40, True), fill=(255, 255, 255, 255))
    d.text(
        (28, 102),
        "Created through my lens as a Different Thinker" + DOT + "For Adults, Teens & Kids",
        font=g.load_font(12, True),
        fill=(254, 240, 138, 255),
    )

    # 2x3 Tactile "What I Create" Craft Cards
    pillars = [
        ("RPG & Adventure Games", "Console-style stories & quests", (232, 121, 249, 235), (50, 18, 66, 238)),
        ("Special Needs Mechanics", "Sensory-safe & AAC-first design", (0, 229, 255, 235), (12, 42, 64, 238)),
        ("Planners & Focus OS", "NeuroOS + P.I.C.K.Y. Planner", (134, 239, 172, 235), (18, 54, 38, 238)),
        ("Character Collector Sets", "4 Original Worlds & 9 Characters", (251, 191, 36, 235), (56, 38, 12, 238)),
        ("Trading Cards & Board Games", "Collectible decks & tabletop play", (251, 146, 60, 235), (58, 28, 14, 238)),
        ("100% Offline & Privacy-First", "No ads, no cloud, pure craft", (147, 197, 253, 235), (18, 34, 66, 238)),
    ]
    px0, py0 = 28, 130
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

    # --- RIGHT SIDE (x = 532..936): COLLECTIBLE WORLDS, TRADING CARDS & PLANNER SHOWCASE ---
    rx, ry, rw, rh = 532, 22, 404, 286
    d.rounded_rectangle([rx, ry, rx + rw, ry + rh], radius=16, fill=(10, 17, 34, 195), outline=(246, 196, 83, 165), width=2)
    g.draw_pill(
        d, rx + 12, ry + 8,
        "WORLDS" + DOT + "TRADING CARDS" + DOT + "COLLECTOR SETS" + DOT + "GAMES",
        g.load_font(9, True),
        (50, 34, 12, 242), (246, 196, 83, 235), (254, 240, 138, 255),
        pad_x=9, pad_y=3,
    )

    # Trio of Collectible Foil Trading Cards with generous breathing room below top pill!
    draw_foil_trading_card(
        img, os.path.join(g.SHOWCASE, "edition_last_token.jpg"),
        rx + 12, ry + 38, 120, 152,
        "RPG & ARCADE", "#01",
        (232, 121, 249, 245), (52, 18, 68, 245), (245, 208, 254, 255),
    )
    draw_foil_trading_card(
        img, os.path.join(g.SHOWCASE, "edition_all_cast.jpg"),
        rx + 142, ry + 34, 120, 156,
        "411 CAST SET", "FOIL",
        (0, 229, 255, 250), (14, 48, 70, 245), (165, 243, 252, 255),
    )
    draw_foil_trading_card(
        img, os.path.join(g.SHOWCASE, "edition_kaiju.jpg"),
        rx + 272, ry + 38, 120, 152,
        "ADVENTURE", "#02",
        (251, 146, 60, 245), (60, 30, 12, 245), (254, 215, 170, 255),
    )

    # Bottom crisp edge-to-edge previews (exact ~2.1:1 cover-fit with zero blank side bars!)
    g.paste_rounded_card(
        img, os.path.join(g.SHOWCASE, "preview_picky_month_live.jpg"),
        rx + 12, ry + 198, 186, 78,
        radius=9, border_color=(134, 239, 172, 235), border_w=2, top_anchor=True,
    )
    g.paste_rounded_card(
        img, os.path.join(g.SHOWCASE, "pack_character_sets.jpg"),
        rx + 206, ry + 198, 186, 78,
        radius=9, border_color=(246, 196, 83, 235), border_w=2, top_anchor=False,
    )

    d = ImageDraw.Draw(img)
    g.draw_pill(d, rx + 16, ry + 256, "INTERACTIVE PLANNERS", g.load_font(8, True), (14, 42, 32, 240), (134, 239, 172, 235), (220, 252, 231, 255), pad_x=7, pad_y=2)
    g.draw_pill(d, rx + 210, ry + 256, "COLLECTOR STICKER SETS", g.load_font(8, True), (52, 34, 10, 240), (246, 196, 83, 235), (254, 240, 138, 255), pad_x=7, pad_y=2)

    # --- BOTTOM SIGNATURE STUDIO RIBBON ---
    by = 318
    d.rounded_rectangle([24, by, w - 24, h - 16], radius=12, fill=(10, 20, 40, 244), outline=(0, 229, 255, 195), width=2)
    ribbon = "GAMES" + DOT_WIDE + "PLANNERS" + DOT_WIDE + "SPECIAL NEEDS MECHANICS" + DOT_WIDE + "COLLECTOR SETS" + DOT_WIDE + "TRADING CARDS" + DOT_WIDE + "RPG & ADVENTURE"
    f_rib = g.load_font(12, True)
    bb = d.textbbox((0, 0), ribbon, font=f_rib)
    tw = bb[2] - bb[0]
    d.text(((w - tw) // 2, by + 9), ribbon, font=f_rib, fill=(224, 246, 255, 255))

    out = os.path.join(g.OUT_DIR, "09_itchio_creator_studio_banner_960x368.png")
    img.convert("RGB").save(out, optimize=True)
    # Remove older drafts so only the sharpest canonical creator banner remains
    for old_name in ("09_itchio_creator_studio_banner_960x348.png", "09_itchio_creator_profile_banner_960x220.png"):
        old_p = os.path.join(g.OUT_DIR, old_name)
        if os.path.exists(old_p):
            os.remove(old_p)
    print("Built polished flagship creator banner:", out, round(os.path.getsize(out) / 1024, 1), "KB")


if __name__ == "__main__":
    build_flagship_creator_banner()

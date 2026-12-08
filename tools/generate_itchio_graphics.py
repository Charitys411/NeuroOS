import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

OUT_DIR = r"marketing_launch_kit\itchio"
os.makedirs(OUT_DIR, exist_ok=True)

DRAWABLES = r"shared\src\commonMain\composeResources\drawable"
SHOWCASE = r"docs\showcase"
LOGO_PATH = os.path.join(DRAWABLES, "neuro_logo_n_standalone.png")
CIRCUIT_BG = r"app\src\main\res\drawable-nodpi\bg_neuro_circuit_01.png"


def load_font(size: int, bold: bool = False):
    candidates = (
        ["C:/Windows/Fonts/segoeuib.ttf", "C:/Windows/Fonts/arialbd.ttf"]
        if bold
        else ["C:/Windows/Fonts/segoeui.ttf", "C:/Windows/Fonts/arial.ttf"]
    )
    for p in candidates:
        if os.path.exists(p):
            try:
                return ImageFont.truetype(p, size)
            except Exception:
                pass
    return ImageFont.load_default()


def rounded_mask(size, radius):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0], size[1]], radius=radius, fill=255)
    return m


def fit_cover(path, w, h, top_anchor=True):
    src = Image.open(path).convert("RGBA")
    sw, sh = src.size
    scale = max(w / sw, h / sh)
    nw, nh = int(sw * scale), int(sh * scale)
    resized = src.resize((nw, nh), Image.Resampling.LANCZOS)
    left = max(0, (nw - w) // 2)
    top = 0 if top_anchor else max(0, (nh - h) // 2)
    return resized.crop((left, top, left + w, top + h))


def paste_rounded_card(canvas, img_path, x, y, w, h, radius=18, border_color=(0, 229, 255, 190), border_w=3, top_anchor=True):
    if not os.path.exists(img_path):
        return
    card = fit_cover(img_path, w, h, top_anchor=top_anchor)
    # Soft drop shadow
    sh = Image.new("RGBA", (w + 18, h + 18), (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([9, 9, w + 9, h + 9], radius=radius, fill=(0, 0, 0, 145))
    sh = sh.filter(ImageFilter.GaussianBlur(7))
    canvas.alpha_composite(sh, (x - 9, y - 5))
    canvas.paste(card, (x, y), rounded_mask((w, h), radius))
    if border_w > 0:
        d = ImageDraw.Draw(canvas)
        d.rounded_rectangle([x, y, x + w, y + h], radius=radius, outline=border_color, width=border_w)


def clean_circuit_canvas(w, h, dark_alpha=188):
    if os.path.exists(CIRCUIT_BG):
        src = Image.open(CIRCUIT_BG).convert("RGBA")
        cw, ch = src.size
        # Seam-free left half crop!
        clean = src.crop((0, 0, max(1, cw // 2 - 12), ch))
        bg = clean.resize((w, h), Image.Resampling.LANCZOS)
        tint = Image.new("RGBA", (w, h), (6, 10, 22, dark_alpha))
        return Image.alpha_composite(bg, tint)
    return Image.new("RGBA", (w, h), (7, 11, 22, 255))


def draw_pill(draw, x, y, text, font, bg, border, fg=(255, 255, 255, 255), pad_x=14, pad_y=6):
    bb = draw.textbbox((0, 0), text, font=font)
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    pw, ph = tw + pad_x * 2, th + pad_y * 2
    draw.rounded_rectangle([x, y, x + pw, y + ph], radius=ph // 2, fill=bg, outline=border, width=2)
    draw.text((x + pad_x, y + pad_y - bb[1]), text, font=font, fill=fg)
    return pw, ph


def build_banner_960x280():
    w, h = 960, 280
    img = clean_circuit_canvas(w, h, dark_alpha=178)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-40, -20, 340, 300], fill=(0, 229, 255, 65))
    gd.ellipse([520, -30, 960, 310], fill=(168, 85, 247, 65))
    glow = glow.filter(ImageFilter.GaussianBlur(42))
    img = Image.alpha_composite(img, glow)

    # Left: NeuroOS Logo + Brand Title
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA")
        logo.thumbnail((116, 116), Image.Resampling.LANCZOS)
        img.alpha_composite(logo, (26, 42))

    d = ImageDraw.Draw(img)
    draw_pill(d, 156, 30, "CHARITY'S 411 WORLD • 100% OFFLINE", load_font(12, True), (12, 46, 68, 235), (0, 229, 255, 230), (165, 243, 252, 255), 11, 4)
    d.text((156, 60), "NeuroOS", font=load_font(46, True), fill=(255, 255, 255, 255))
    d.text((156, 114), "+ P.I.C.K.Y. Planner", font=load_font(26, True), fill=(155, 212, 162, 255))
    d.text((28, 174), "Adaptive Focus OS • SensoryShield • Kids Mode • Smart PDF Intake", font=load_font(14, True), fill=(224, 242, 254, 255))

    pills = [
        ("TRY IN BROWSER", (22, 62, 42, 240), (74, 222, 128, 255)),
        ("FULL WINDOWS APP", (18, 48, 86, 240), (56, 189, 248, 255)),
        ("4 COLLECTOR EDITIONS", (66, 28, 96, 240), (192, 132, 252, 255)),
    ]
    px = 28
    for txt, bgc, bdc in pills:
        pw, _ = draw_pill(d, px, 212, txt, load_font(12, True), bgc, bdc, (255, 255, 255, 255), 10, 5)
        px += pw + 8

    # Right: 3 fanned Collector Edition cards + Full Cast! (Not just Caret!)
    cards = [
        (os.path.join(SHOWCASE, "edition_lost_signal.jpg"), 534, 42, 112, 198, (56, 189, 248, 220)),
        (os.path.join(SHOWCASE, "edition_botanical.jpg"), 818, 42, 112, 198, (134, 239, 172, 220)),
        (os.path.join(SHOWCASE, "edition_last_token.jpg"), 626, 28, 118, 214, (250, 204, 21, 225)),
        (os.path.join(SHOWCASE, "edition_all_cast.jpg"), 718, 18, 126, 234, (0, 229, 255, 255)),
    ]
    for path, x, y, cw, ch, col in cards:
        paste_rounded_card(img, path, x, y, cw, ch, radius=14, border_color=col, border_w=3)

    d = ImageDraw.Draw(img)
    d.rounded_rectangle([3, 3, w - 4, h - 4], radius=16, outline=(0, 229, 255, 110), width=2)

    out = os.path.join(OUT_DIR, "01_itchio_banner_960x280.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_cover_630x500():
    w, h = 630, 500
    img = clean_circuit_canvas(w, h, dark_alpha=172)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([20, 20, 320, 320], fill=(0, 229, 255, 70))
    gd.ellipse([300, 120, 620, 480], fill=(168, 85, 247, 70))
    glow = glow.filter(ImageFilter.GaussianBlur(48))
    img = Image.alpha_composite(img, glow)

    # Top header with NeuroOS logo + title
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA")
        logo.thumbnail((84, 84), Image.Resampling.LANCZOS)
        img.alpha_composite(logo, (26, 22))

    d = ImageDraw.Draw(img)
    d.text((124, 22), "NeuroOS + P.I.C.K.Y.", font=load_font(36, True), fill=(255, 255, 255, 255))
    d.text((124, 68), "Charity's 411 World • 100% Offline Focus OS & Planner", font=load_font(16, True), fill=(165, 243, 252, 255))

    # Showcase fan of all 4 editions + center full cast poster!
    cards = [
        (os.path.join(SHOWCASE, "edition_kaiju.jpg"), 28, 134, 146, 232, (251, 146, 60, 220)),
        (os.path.join(SHOWCASE, "edition_botanical.jpg"), 456, 134, 146, 232, (134, 239, 172, 220)),
        (os.path.join(SHOWCASE, "edition_lost_signal.jpg"), 126, 120, 152, 248, (56, 189, 248, 225)),
        (os.path.join(SHOWCASE, "edition_last_token.jpg"), 352, 120, 152, 248, (250, 204, 21, 225)),
        (os.path.join(SHOWCASE, "edition_all_cast.jpg"), 225, 108, 180, 274, (0, 229, 255, 255)),
    ]
    for path, x, y, cw, ch, col in cards:
        paste_rounded_card(img, path, x, y, cw, ch, radius=14, border_color=col, border_w=3)

    d = ImageDraw.Draw(img)
    d.rounded_rectangle([24, 398, 606, 478], radius=16, fill=(10, 17, 34, 232), outline=(122, 158, 126, 215), width=2)
    d.text((44, 408), "Browser Preview + Full Windows Desktop App", font=load_font(20, True), fill=(254, 240, 138, 255))
    d.text((44, 440), "4 Collector Editions • 9 Characters • Smart Local PDF Intake • Kids Safe Mode", font=load_font(14, True), fill=(224, 242, 254, 255))

    out = os.path.join(OUT_DIR, "02_itchio_cover_630x500.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_showcase_01_editions():
    w, h = 1280, 720
    img = clean_circuit_canvas(w, h, dark_alpha=182)
    d = ImageDraw.Draw(img)
    draw_pill(d, 44, 26, "P.I.C.K.Y. PLANNER • COLLECTOR EDITIONS INCLUDED", load_font(15, True), (16, 56, 42, 235), (74, 222, 128, 240), (187, 247, 208, 255))
    d.text((44, 68), "4 Collector Planner Editions — Personalize It, Change It, Keep it You", font=load_font(34, True), fill=(255, 255, 255, 255))

    editions = [
        ("edition_kaiju.jpg", "After-School Kaiju", "Mistakes are Magic • Ren, Mina & Caret", (251, 146, 60, 235)),
        ("edition_lost_signal.jpg", "Lost Signal Club", "Find Your Signal • Micah & Kit", (56, 189, 248, 235)),
        ("edition_last_token.jpg", "Last Token League", "Level Up Your Day • Luz & Nico", (250, 204, 21, 235)),
        ("edition_botanical.jpg", "Botanical Expedition", "Nurture Your Growth • Greenhouse Studio", (74, 222, 128, 235)),
    ]
    card_w, card_h = 278, 430
    gap = 26
    start_x = (w - (card_w * 4 + gap * 3)) // 2
    for idx, (fname, title, sub, col) in enumerate(editions):
        x = start_x + idx * (card_w + gap)
        y = 132
        paste_rounded_card(img, os.path.join(SHOWCASE, fname), x, y, card_w, card_h, radius=18, border_color=col, border_w=3)
        d = ImageDraw.Draw(img)
        d.rounded_rectangle([x, y + card_h + 12, x + card_w, y + card_h + 98], radius=14, fill=(10, 17, 34, 235), outline=col, width=2)
        d.text((x + 14, y + card_h + 24), title, font=load_font(20, True), fill=(255, 255, 255, 255))
        d.text((x + 14, y + card_h + 56), sub, font=load_font(12, True), fill=(224, 242, 254, 255))

    d = ImageDraw.Draw(img)
    d.text((44, 678), "Switch covers, color palettes, stickers & paper styles anytime inside NeuroOS & P.I.C.K.Y. Planner!", font=load_font(17, True), fill=(254, 240, 138, 255))

    out = os.path.join(OUT_DIR, "03_itchio_showcase_01_editions_1280x720.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_showcase_02_crews():
    w, h = 1280, 720
    img = clean_circuit_canvas(w, h, dark_alpha=186)
    d = ImageDraw.Draw(img)
    draw_pill(d, 44, 26, "CHARITY'S 411 WORLD • ALL 9 CHARACTERS & 4 CREWS", load_font(15, True), (58, 24, 92, 235), (192, 132, 252, 240), (243, 232, 255, 255))
    d.text((44, 68), "A Welcoming Universe Built for Different Thinking Minds", font=load_font(36, True), fill=(255, 255, 255, 255))

    # Left: Full Cast Group Poster
    paste_rounded_card(img, os.path.join(SHOWCASE, "edition_all_cast.jpg"), 44, 132, 395, 535, radius=20, border_color=(0, 229, 255, 235), border_w=3)

    # Right: 4 Crew Cards with individual character portraits!
    crews = [
        ("After-School Kaiju", "P.I.C.K.Y. Planner, Stickers & Gentle Wins", ["picky_char_ren_park.png", "picky_char_mina_park.png", "picky_char_caret.png"], (251, 146, 60, 235)),
        ("Last Token League", "Focus Timers & 5 Brain Spark Mini-Games", ["picky_char_luz_ramos.png", "picky_char_nico_reyes.png"], (250, 204, 21, 235)),
        ("Lost Signal Club", "SensoryShield, Audio Calm & Safe Navigation", ["picky_char_micah_bell.png", "picky_char_kit_doyle.png"], (56, 189, 248, 235)),
        ("The Sidequest Supper Club", "Daily Routines, Accessibility & Cozy Care", ["picky_char_leela_das.png", "picky_char_ivo_vale.png"], (74, 222, 128, 235)),
    ]
    cx = 468
    cw = 768
    ch = 122
    cy = 132
    for title, desc, chars, col in crews:
        d = ImageDraw.Draw(img)
        d.rounded_rectangle([cx, cy, cx + cw, cy + ch], radius=18, fill=(10, 17, 34, 235), outline=col, width=2)
        px = cx + 14
        for cf in chars:
            paste_rounded_card(img, os.path.join(DRAWABLES, cf), px, cy + 11, 98, 100, radius=14, border_color=col, border_w=2, top_anchor=True)
            px += 108
        tx = cx + 350
        d = ImageDraw.Draw(img)
        d.text((tx, cy + 24), title, font=load_font(24, True), fill=(255, 255, 255, 255))
        d.text((tx, cy + 62), desc, font=load_font(17, True), fill=(224, 242, 254, 255))
        cy += ch + 15

    d = ImageDraw.Draw(img)
    d.text((44, 682), "Every character appears as collectible covers & page stickers across Charity's 411 World!", font=load_font(16, True), fill=(165, 243, 252, 255))

    out = os.path.join(OUT_DIR, "04_itchio_showcase_02_crews_1280x720.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_showcase_03_packs():
    w, h = 1280, 720
    img = clean_circuit_canvas(w, h, dark_alpha=184)
    d = ImageDraw.Draw(img)
    draw_pill(d, 44, 26, "EXPANSION PACKS • HOLIDAYS • RETRO AIO THEMES", load_font(15, True), (62, 42, 14, 235), (250, 204, 21, 240), (254, 240, 138, 255))
    d.text((44, 68), "Endless Personalization: Character Packs, Seasonal Worlds & Retro Sheets", font=load_font(32, True), fill=(255, 255, 255, 255))

    grid = [
        ("pack_character_sets.jpg", 44, 128, 584, 268, (0, 229, 255, 220), "Official 4 Character Expansion Packs"),
        ("pack_selfcare_spring.jpg", 652, 128, 584, 268, (74, 222, 128, 220), "Creative, Spring & Cozy Self-Care Packs"),
        ("pack_holidays_moods.jpg", 44, 420, 584, 268, (250, 204, 21, 220), "Seasonal Holidays & Neurodivergent Moods"),
        ("theme_retro_planner.jpg", 652, 420, 584, 268, (192, 132, 252, 220), "Retro 2026 AIO Dashboards & Habit Grids"),
    ]
    for fname, x, y, gw, gh, col, label in grid:
        paste_rounded_card(img, os.path.join(SHOWCASE, fname), x, y, gw, gh, radius=16, border_color=col, border_w=3, top_anchor=False)
        d = ImageDraw.Draw(img)
        d.rounded_rectangle([x + 12, y + gh - 42, x + 410, y + gh - 10], radius=10, fill=(8, 14, 30, 225), outline=col, width=2)
        d.text((x + 24, y + gh - 36), label, font=load_font(16, True), fill=(255, 255, 255, 255))

    out = os.path.join(OUT_DIR, "05_itchio_showcase_03_packs_1280x720.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_showcase_04_cyber_desktop():
    w, h = 1280, 720
    img = clean_circuit_canvas(w, h, dark_alpha=188)
    d = ImageDraw.Draw(img)
    draw_pill(d, 44, 26, "NEUROOS CYBER AESTHETIC • WHY DOWNLOAD WINDOWS DESKTOP?", load_font(15, True), (12, 48, 72, 235), (0, 229, 255, 240), (165, 243, 252, 255))
    d.text((44, 68), "Play the Browser Preview Above — Unlock Full Power on Desktop!", font=load_font(34, True), fill=(255, 255, 255, 255))

    # Left: Neon Cyber brand showcase collage
    paste_rounded_card(img, os.path.join(SHOWCASE, "theme_neon_cyber_girl.jpg"), 44, 134, 570, 315, radius=18, border_color=(0, 229, 255, 230), border_w=3, top_anchor=False)
    paste_rounded_card(img, os.path.join(SHOWCASE, "theme_neon_prisms.jpg"), 44, 468, 355, 206, radius=16, border_color=(192, 132, 252, 225), border_w=3, top_anchor=False)
    paste_rounded_card(img, os.path.join(SHOWCASE, "theme_gold_circuits.jpg"), 416, 468, 198, 206, radius=16, border_color=(250, 204, 21, 225), border_w=3, top_anchor=False)

    # Right: Desktop Superpowers Teaser Card
    rx, ry, rw, rh = 644, 134, 592, 540
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([rx, ry, rx + rw, ry + rh], radius=22, fill=(10, 17, 34, 238), outline=(0, 229, 255, 210), width=3)
    d.text((rx + 28, ry + 24), "Full Windows Desktop Exclusives", font=load_font(28, True), fill=(254, 240, 138, 255))

    perks = [
        ("Local Smart PDF Inbox Watcher", "Drop real PDFs & confirmations into a folder — instant local card reports & 1-tap planner sync!", (74, 222, 128, 255)),
        ("Offline Neural Voices & AAC", "Natural offline voices for Focus cues, Talk Board AAC & gentle reading support.", (56, 189, 248, 255)),
        ("Full-Screen Standalone P.I.C.K.Y.", "Includes dedicated full-screen P.I.C.K.Y. Planner studio + Bank CSV import.", (192, 132, 252, 255)),
        ("100% Private Forever", "Zero accounts, zero cloud uploads, zero ads. Your files never leave your computer.", (250, 204, 21, 255)),
    ]
    py = ry + 84
    for heading, desc, col in perks:
        d.rounded_rectangle([rx + 24, py, rx + rw - 24, py + 96], radius=14, fill=(15, 25, 48, 240), outline=col, width=2)
        d.text((rx + 42, py + 12), heading, font=load_font(20, True), fill=col)
        # Simple 2-line wrap
        words = desc.split()
        l1, l2 = "", ""
        f_desc = load_font(15, False)
        for wd in words:
            test = (l1 + " " + wd).strip()
            if d.textbbox((0, 0), test, font=f_desc)[2] <= rw - 92:
                l1 = test
            else:
                l2 = (l2 + " " + wd).strip()
        d.text((rx + 42, py + 44), l1, font=f_desc, fill=(235, 242, 255, 255))
        if l2:
            d.text((rx + 42, py + 66), l2, font=f_desc, fill=(235, 242, 255, 255))
        py += 110

    out = os.path.join(OUT_DIR, "06_itchio_showcase_04_cyber_desktop_1280x720.png")
    img.convert("RGB").save(out, optimize=True)
    return out


if __name__ == "__main__":
    print("Building full Charity's 411 World itch.io kit...")
    for fn in [
        build_banner_960x280,
        build_cover_630x500,
        build_showcase_01_editions,
        build_showcase_02_crews,
        build_showcase_03_packs,
        build_showcase_04_cyber_desktop,
    ]:
        p = fn()
        print("Created:", p, round(os.path.getsize(p) / 1024), "KB")
    print("ALL ITCH.IO GRAPHICS READY!")

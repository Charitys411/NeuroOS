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


def paste_contain_card(canvas, img_path, x, y, w, h, radius=16, bg_color=(12, 18, 32, 255), border_color=(0, 229, 255, 200), border_w=3):
    """Fits the ENTIRE image inside (w, h) with ZERO cropping so titles and UI edges are never cut off."""
    if not os.path.exists(img_path):
        return
    src = Image.open(img_path).convert("RGBA")
    sw, sh_img = src.size
    scale = min(w / sw, h / sh_img)
    nw, nh = max(1, int(round(sw * scale))), max(1, int(round(sh_img * scale)))
    resized = src.resize((nw, nh), Image.Resampling.LANCZOS)
    card = Image.new("RGBA", (w, h), bg_color)
    ox, oy = (w - nw) // 2, (h - nh) // 2
    card.alpha_composite(resized, (ox, oy))
    # Soft drop shadow
    sh = Image.new("RGBA", (w + 18, h + 18), (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([9, 9, w + 9, h + 9], radius=radius, fill=(0, 0, 0, 150))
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

    # Left: NeuroOS Logo + Brand Title (cleanly bounded x <= 466)
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA")
        logo.thumbnail((108, 108), Image.Resampling.LANCZOS)
        img.alpha_composite(logo, (22, 38))

    d = ImageDraw.Draw(img)
    draw_pill(d, 142, 26, "CHARITY'S 411 WORLD • 100% OFFLINE", load_font(12, True), (12, 46, 68, 235), (0, 229, 255, 230), (165, 243, 252, 255), 11, 4)
    d.text((142, 56), "NeuroOS", font=load_font(44, True), fill=(255, 255, 255, 255))
    d.text((142, 108), "+ P.I.C.K.Y. Planner", font=load_font(25, True), fill=(155, 212, 162, 255))
    d.text((22, 168), "Focus OS • SensoryShield • Kids Mode • Custom Planner", font=load_font(14, True), fill=(224, 242, 254, 255))

    pills = [
        ("TRY IN BROWSER", (22, 62, 42, 240), (74, 222, 128, 255)),
        ("WINDOWS APP", (18, 48, 86, 240), (56, 189, 248, 255)),
        ("5 COLLECTOR COVERS", (66, 28, 96, 240), (192, 132, 252, 255)),
    ]
    px = 22
    for txt, bgc, bdc in pills:
        pw, _ = draw_pill(d, px, 208, txt, load_font(11, True), bgc, bdc, (255, 255, 255, 255), 9, 5)
        px += pw + 7

    # Middle: 2 Full Uncropped Collector Edition Covers in EXACT 3:4 aspect ratio (zero P.I.C.K.Y. title cutoff!)
    # 132x176 (3:4) behind + 144x192 (3:4) in front
    paste_contain_card(
        img, os.path.join(SHOWCASE, "edition_kaiju.jpg"),
        476, 20, 132, 176,
        radius=12, bg_color=(245, 239, 225, 255), border_color=(251, 146, 60, 235), border_w=3,
    )
    paste_contain_card(
        img, os.path.join(SHOWCASE, "edition_all_cast.jpg"),
        544, 68, 144, 192,
        radius=12, bg_color=(245, 239, 225, 255), border_color=(0, 229, 255, 255), border_w=3,
    )

    # Right: 2 Crisp Live Inside-Planner Previews (Loaded Cover Studio + Opened Month Spread)
    paste_contain_card(
        img, os.path.join(SHOWCASE, "preview_picky_cover_live.jpg"),
        704, 16, 238, 118,
        radius=11, bg_color=(226, 232, 220, 255), border_color=(134, 239, 172, 245), border_w=2,
    )
    paste_contain_card(
        img, os.path.join(SHOWCASE, "preview_picky_month_live.jpg"),
        704, 146, 238, 118,
        radius=11, bg_color=(226, 232, 220, 255), border_color=(192, 132, 252, 245), border_w=2,
    )
    d = ImageDraw.Draw(img)
    # Crisp tiny labels in top-left of the 2 live inside previews
    draw_pill(d, 710, 110, "LIVE COVER STUDIO", load_font(9, True), (10, 24, 34, 230), (134, 239, 172, 235), (220, 252, 231, 255), 6, 2)
    draw_pill(d, 710, 240, "OPEN MONTH SPREAD", load_font(9, True), (24, 14, 44, 230), (192, 132, 252, 235), (243, 232, 255, 255), 6, 2)

    d.rounded_rectangle([3, 3, w - 4, h - 4], radius=16, outline=(0, 229, 255, 110), width=2)

    out = os.path.join(OUT_DIR, "01_itchio_banner_960x280.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_cover_630x500():
    """2-in-1 itch.io Cover: NeuroOS Focus OS prominently on the left/main area,
    with a spiral-bound P.I.C.K.Y. Planner (with month tabs + Collector art) tucked
    up against the right side to clearly communicate 2 apps in 1 suite."""
    w, h = 630, 500
    img = clean_circuit_canvas(w, h, dark_alpha=168)

    # Rich NeuroOS dual glow (electric cyan on left for NeuroOS, warm sage/violet on right for P.I.C.K.Y.)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-30, 10, 360, 380], fill=(0, 229, 255, 78))
    gd.ellipse([210, -40, 520, 260], fill=(168, 85, 247, 58))
    gd.ellipse([360, 140, 660, 470], fill=(122, 158, 126, 72))
    glow = glow.filter(ImageFilter.GaussianBlur(46))
    img = Image.alpha_composite(img, glow)

    # --- TOP BRAND HEADER ---
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA")
        logo.thumbnail((72, 72), Image.Resampling.LANCZOS)
        img.alpha_composite(logo, (20, 16))

    d = ImageDraw.Draw(img)
    d.text((104, 15), "NeuroOS", font=load_font(38, True), fill=(255, 255, 255, 255))
    draw_pill(
        d, 274, 24, "2-IN-1 SUITE",
        load_font(13, True),
        (16, 56, 78, 240), (0, 229, 255, 255), (165, 243, 252, 255),
        pad_x=11, pad_y=4,
    )
    draw_pill(
        d, 398, 24, "+ P.I.C.K.Y. PLANNER",
        load_font(13, True),
        (24, 62, 42, 240), (134, 239, 172, 245), (220, 252, 231, 255),
        pad_x=11, pad_y=4,
    )
    d.text((104, 62), "Charity's 411 World • Offline Focus OS & All-in-One Planner", font=load_font(15, True), fill=(186, 230, 253, 255))

    # --- LEFT / MAIN (~64%): AUTHENTIC NEUROOS DESKTOP UI MOCKUP ---
    wx, wy, ww, wh = 20, 102, 390, 318
    # Soft glow shadow behind NeuroOS window
    wsh = Image.new("RGBA", (ww + 24, wh + 24), (0, 0, 0, 0))
    ImageDraw.Draw(wsh).rounded_rectangle([12, 12, ww + 12, wh + 12], radius=18, fill=(0, 0, 0, 165))
    wsh = wsh.filter(ImageFilter.GaussianBlur(8))
    img.alpha_composite(wsh, (wx - 12, wy - 8))

    d = ImageDraw.Draw(img)
    # Main dark NeuroOS window container
    d.rounded_rectangle([wx, wy, wx + ww, wy + wh], radius=18, fill=(8, 13, 26, 245), outline=(0, 229, 255, 225), width=2)
    # Subtle window top bar
    d.rounded_rectangle([wx + 2, wy + 2, wx + ww - 2, wy + 28], radius=16, fill=(13, 21, 40, 250))
    d.rectangle([wx + 2, wy + 18, wx + ww - 2, wy + 28], fill=(13, 21, 40, 250))
    for i, dot_col in enumerate([(248, 113, 113, 230), (250, 204, 21, 230), (74, 222, 128, 230)]):
        dx = wx + 14 + i * 14
        d.ellipse([dx, wy + 10, dx + 8, wy + 18], fill=dot_col)
    d.text((wx + 60, wy + 7), "NEUROOS • ADAPTIVE FOCUS OS", font=load_font(11, True), fill=(125, 211, 252, 255))

    # Left dark icon rail (matches real NeuroOS sidebar!)
    rail_x, rail_y, rail_w = wx + 8, wy + 34, 46
    d.rounded_rectangle([rail_x, rail_y, rail_x + rail_w, wy + wh - 10], radius=12, fill=(12, 18, 34, 245), outline=(30, 58, 92, 200), width=1)
    nav_icons = [
        ("app/src/main/res/drawable/neuro_nav_home.png", True),
        ("app/src/main/res/drawable/neuro_nav_plan.png", False),
        ("app/src/main/res/drawable/neuro_nav_focus.png", False),
        ("app/src/main/res/drawable/neuro_nav_sensory.png", False),
        ("app/src/main/res/drawable/neuro_nav_rewards.png", False),
    ]
    iy = rail_y + 12
    for icon_path, active in nav_icons:
        if active:
            d = ImageDraw.Draw(img)
            d.ellipse([rail_x + 6, iy - 3, rail_x + 40, iy + 31], fill=(14, 116, 144, 220), outline=(0, 229, 255, 255), width=2)
        if os.path.exists(icon_path):
            ic = Image.open(icon_path).convert("RGBA")
            ic.thumbnail((24, 24), Image.Resampling.LANCZOS)
            img.alpha_composite(ic, (rail_x + 11, iy + 2))
        iy += 52

    # Main NeuroOS content area inside window (to the right of sidebar rail)
    cx = rail_x + rail_w + 10
    cw = wx + ww - cx - 34  # leave slight breathing space where P.I.C.K.Y. tucks up on the right
    d = ImageDraw.Draw(img)
    d.text((cx, wy + 36), "Today • Calm Default", font=load_font(18, True), fill=(255, 255, 255, 255))
    draw_pill(d, cx + 194, wy + 37, "READY", load_font(10, True), (16, 62, 56, 235), (52, 211, 153, 220), (167, 243, 208, 255), 8, 3)

    # Hero Priority Card (looks just like live NeuroOS Today card!)
    py1 = wy + 66
    d.rounded_rectangle([cx, py1, cx + cw, py1 + 88], radius=14, fill=(16, 24, 46, 245), outline=(168, 85, 247, 195), width=2)
    d.text((cx + 12, py1 + 9), "CURRENT PRIORITY", font=load_font(10, True), fill=(192, 132, 252, 255))
    d.text((cx + 12, py1 + 25), "Deep Focus Sprint • 25 min", font=load_font(15, True), fill=(255, 255, 255, 255))
    # Bright cyan NeuroOS primary CTA button inside card
    d.rounded_rectangle([cx + 12, py1 + 52, cx + cw - 12, py1 + 78], radius=12, fill=(0, 229, 255, 255))
    d.text((cx + 46, py1 + 57), "Start Focus Session", font=load_font(13, True), fill=(5, 10, 22, 255))

    # 2x2 Mini Feature Tiles (SensoryShield, Brain Spark, Smart PDF, Kids Mode)
    tiles = [
        ("SensoryShield", "Calm & Dim", (0, 229, 255, 210), (12, 42, 62, 235)),
        ("5 Spark Games", "Earn Tokens", (250, 204, 21, 210), (52, 38, 12, 235)),
        ("Local PDF Intake", "100% Private", (74, 222, 128, 210), (16, 52, 36, 235)),
        ("Kids Safe Mode", "Parent Gate", (192, 132, 252, 210), (46, 22, 68, 235)),
    ]
    tw = (cw - 10) // 2
    th = 58
    ty0 = py1 + 98
    for idx, (t_title, t_sub, bcol, bgcol) in enumerate(tiles):
        col_i = idx % 2
        row_i = idx // 2
        tx = cx + col_i * (tw + 10)
        ty = ty0 + row_i * (th + 10)
        d.rounded_rectangle([tx, ty, tx + tw, ty + th], radius=12, fill=bgcol, outline=bcol, width=2)
        d.text((tx + 10, ty + 11), t_title, font=load_font(13, True), fill=(255, 255, 255, 255))
        d.text((tx + 10, ty + 32), t_sub, font=load_font(11, False), fill=(224, 242, 254, 240))

    # Subtle Cyber Accent strip at bottom of NeuroOS window
    strip_y = ty0 + th * 2 + 18
    if strip_y + 18 < wy + wh:
        d.text((cx + 2, strip_y), "Zero Cloud • Offline Neural Voices • Sensory-Safe", font=load_font(11, True), fill=(148, 163, 184, 255))

    # --- RIGHT SIDE (~38%): P.I.C.K.Y. SPIRAL PLANNER TUCKED RIGHT UP AGAINST NEUROOS! ---
    # Subtle second collector cover peeking behind the right side of the planner
    paste_rounded_card(
        img,
        os.path.join(SHOWCASE, "edition_botanical.jpg"),
        462, 124, 140, 272,
        radius=14, border_color=(134, 239, 172, 210), border_w=2,
    )

    # Main P.I.C.K.Y. Hardcover Notebook resting slightly over the right edge of NeuroOS!
    bx, by, bw, bh = 382, 114, 210, 308
    # Drop shadow casting onto NeuroOS window (gives crisp layered 2-in-1 depth!)
    bsh = Image.new("RGBA", (bw + 28, bh + 28), (0, 0, 0, 0))
    ImageDraw.Draw(bsh).rounded_rectangle([14, 14, bw + 14, bh + 14], radius=18, fill=(0, 0, 0, 190))
    bsh = bsh.filter(ImageFilter.GaussianBlur(9))
    img.alpha_composite(bsh, (bx - 16, by - 8))

    # Rainbow pastel Month Tabs peeking out the RIGHT edge of the spiral planner!
    d = ImageDraw.Draw(img)
    tab_colors = [
        ("Jan", (165, 200, 245, 255)),
        ("Feb", (196, 181, 253, 255)),
        ("Mar", (167, 243, 208, 255)),
        ("Apr", (253, 230, 138, 255)),
        ("May", (254, 202, 202, 255)),
        ("Jun", (253, 186, 116, 255)),
    ]
    tab_y = by + 26
    for lbl, tcol in tab_colors:
        d.rounded_rectangle([bx + bw - 8, tab_y, bx + bw + 22, tab_y + 34], radius=7, fill=tcol, outline=(30, 41, 59, 180), width=1)
        d.text((bx + bw + 2, tab_y + 10), lbl, font=load_font(9, True), fill=(15, 23, 42, 255))
        tab_y += 42

    # Notebook outer sage/cream hardcover frame
    d.rounded_rectangle([bx, by, bx + bw, by + bh], radius=18, fill=(244, 247, 242, 255), outline=(122, 158, 126, 255), width=3)
    # Sage spine bar on left of book
    d.rounded_rectangle([bx + 2, by + 2, bx + 20, by + bh - 2], radius=14, fill=(104, 148, 112, 255))
    d.rectangle([bx + 12, by + 2, bx + 20, by + bh - 2], fill=(104, 148, 112, 255))

    # Collector Artwork window inside the P.I.C.K.Y. hardcover (exact 3:4 uncropped so P.I.C.K.Y. title is 100% intact!)
    paste_contain_card(
        img,
        os.path.join(SHOWCASE, "edition_all_cast.jpg"),
        bx + 44, by + 10, 136, 182,
        radius=12, bg_color=(244, 247, 242, 255), border_color=(122, 158, 126, 235), border_w=2,
    )

    # P.I.C.K.Y. Planner title plate inside the hardcover bottom
    d = ImageDraw.Draw(img)
    d.text((bx + 54, by + 198), "P.I.C.K.Y.", font=load_font(28, True), fill=(32, 54, 40, 255))
    d.text((bx + 36, by + 232), "2026 ALL-IN-ONE PLANNER", font=load_font(11, True), fill=(82, 118, 88, 255))
    # Mini sage "Open My Planner" pill on the notebook cover!
    d.rounded_rectangle([bx + 30, by + 256, bx + bw - 14, by + 286], radius=10, fill=(104, 148, 112, 255))
    d.text((bx + 50, by + 263), "5 Collector Covers", font=load_font(12, True), fill=(255, 255, 255, 255))

    # Realistic metallic silver spiral binding rings along left spine!
    for ry in range(by + 24, by + bh - 20, 34):
        d.ellipse([bx + 10, ry + 2, bx + 20, ry + 12], fill=(45, 55, 50, 220))
        d.rounded_rectangle([bx - 8, ry + 3, bx + 16, ry + 11], radius=4, fill=(215, 226, 236, 255), outline=(90, 108, 122, 255), width=1)

    # --- BOTTOM CALL-TO-ACTION BAR ---
    d.rounded_rectangle([20, 434, 610, 484], radius=14, fill=(10, 17, 34, 240), outline=(0, 229, 255, 195), width=2)
    d.text((34, 444), "Try Live in Browser + Download Full Windows Desktop", font=load_font(17, True), fill=(254, 240, 138, 255))
    d.text((34, 464), "Focus OS • SensoryShield • P.I.C.K.Y. Planner • 4 Story Worlds • 100% Offline", font=load_font(12, True), fill=(203, 213, 225, 255))

    out = os.path.join(OUT_DIR, "02_itchio_cover_630x500.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_showcase_01_editions():
    """Showcase 01: 2 Full Uncropped Collector Edition Covers + 2 Large Live Inside-Planner Previews
    (Loaded Cover Studio + Opened 2-Page Month Spread) showing instant customization right off the bat!"""
    w, h = 1280, 720
    img = clean_circuit_canvas(w, h, dark_alpha=182)
    d = ImageDraw.Draw(img)
    draw_pill(d, 44, 22, "P.I.C.K.Y. PLANNER • COLLECTOR COVERS & LIVE INSIDE PREVIEWS", load_font(15, True), (16, 56, 42, 235), (74, 222, 128, 240), (187, 247, 208, 255))
    d.text((44, 64), "Customize Covers, Colors, Tabs & Monthly Spreads — Keep it You", font=load_font(33, True), fill=(255, 255, 255, 255))

    # LEFT HALF: 2 Full-Size Exact 3:4 Collector Covers (276x368 each -> ZERO P.I.C.K.Y. title cutoff!)
    covers = [
        ("edition_all_cast.jpg", "Charity's 411 World Cast", "All 4 Crews • 9 Original Characters", (0, 229, 255, 240)),
        ("edition_kaiju.jpg", "After-School Kaiju", "Mistakes are Magic • Caret, Ren & Mina", (251, 146, 60, 240)),
    ]
    cw, ch = 276, 368
    for idx, (fname, title, sub, col) in enumerate(covers):
        x = 44 + idx * (cw + 22)
        y = 126
        paste_contain_card(img, os.path.join(SHOWCASE, fname), x, y, cw, ch, radius=16, bg_color=(245, 239, 225, 255), border_color=col, border_w=3)
        d = ImageDraw.Draw(img)
        d.rounded_rectangle([x, y + ch + 12, x + cw, y + ch + 90], radius=14, fill=(10, 17, 34, 238), outline=col, width=2)
        d.text((x + 14, y + ch + 22), title, font=load_font(19, True), fill=(255, 255, 255, 255))
        d.text((x + 14, y + ch + 52), sub, font=load_font(13, True), fill=(203, 213, 225, 255))

    # Bonus collector editions strip cleanly below the 2 covers
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([44, 598, 618, 676], radius=14, fill=(14, 24, 44, 235), outline=(122, 158, 126, 220), width=2)
    d.text((62, 608), "+ 3 More Collector Covers Included Live:", font=load_font(15, True), fill=(187, 247, 208, 255))
    d.text((62, 636), "Lost Signal Club  •  Last Token League  •  Botanical Expedition", font=load_font(15, True), fill=(254, 240, 138, 255))

    # RIGHT HALF: 2 BIG Live Inside-Planner Previews (592x262 each!)
    rx, rw = 644, 592
    # Preview 1: Loaded Cover Studio (shows color swatch dots, month tabs, Cover Art / Icon / Customize buttons!)
    paste_contain_card(
        img, os.path.join(SHOWCASE, "preview_picky_cover_live.jpg"),
        rx, 126, rw, 242,
        radius=16, bg_color=(226, 232, 220, 255), border_color=(74, 222, 128, 240), border_w=3,
    )
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([rx, 374, rx + rw, 408], radius=10, fill=(10, 26, 24, 238), outline=(74, 222, 128, 220), width=2)
    d.text((rx + 14, 381), "LIVE COVER STUDIO: 1-Tap Color Rail, Cover Art, Icon, Month Tabs & Themes", font=load_font(14, True), fill=(220, 252, 231, 255))

    # Preview 2: Opened 2-Page Month Spread (shows live interactive calendar, goals, ink & customization!)
    paste_contain_card(
        img, os.path.join(SHOWCASE, "preview_picky_month_live.jpg"),
        rx, 424, rw, 214,
        radius=16, bg_color=(226, 232, 220, 255), border_color=(192, 132, 252, 240), border_w=3,
    )
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([rx, 644, rx + rw, 676], radius=10, fill=(24, 14, 44, 238), outline=(192, 132, 252, 220), width=2)
    d.text((rx + 14, 650), "OPEN MONTH SPREAD: 2-Page Spiral Calendar, Stickers, Ink, Bills & PDF Intake", font=load_font(14, True), fill=(243, 232, 255, 255))

    d.text((44, 688), "Try all 5 Collector Covers & open every month spread right in the browser preview above!", font=load_font(15, True), fill=(165, 243, 252, 255))

    out = os.path.join(OUT_DIR, "03_itchio_showcase_01_editions_1280x720.png")
    img.convert("RGB").save(out, optimize=True)
    return out


def build_showcase_02_crews():
    w, h = 1280, 720
    img = clean_circuit_canvas(w, h, dark_alpha=186)
    d = ImageDraw.Draw(img)
    draw_pill(d, 44, 26, "CHARITY'S 411 WORLD • ALL 9 CHARACTERS & 4 CREWS", load_font(15, True), (58, 24, 92, 235), (192, 132, 252, 240), (243, 232, 255, 255))
    d.text((44, 68), "A Welcoming Universe Built for Different Thinking Minds", font=load_font(36, True), fill=(255, 255, 255, 255))

    # Left: Full Cast Group Poster (exact 3:4 = 399x532 -> ZERO cutoff on P.I.C.K.Y. title!)
    paste_contain_card(img, os.path.join(SHOWCASE, "edition_all_cast.jpg"), 44, 132, 399, 532, radius=20, bg_color=(245, 239, 225, 255), border_color=(0, 229, 255, 235), border_w=3)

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


def build_social_share_1200x630():
    """Creates a crisp 1200x630 Open Graph / SMS / Social link-preview cover for docs/index.html
    featuring Charity's 411 World brand intro alongside her 2-in-1 NeuroOS + P.I.C.K.Y. Planner cover."""
    w, h = 1200, 630
    img = clean_circuit_canvas(w, h, dark_alpha=172)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-60, -40, 500, 520], fill=(0, 229, 255, 70))
    gd.ellipse([600, 40, 1240, 620], fill=(168, 85, 247, 70))
    glow = glow.filter(ImageFilter.GaussianBlur(54))
    img = Image.alpha_composite(img, glow)

    # Left brand story column
    if os.path.exists(LOGO_PATH):
        logo = Image.open(LOGO_PATH).convert("RGBA")
        logo.thumbnail((104, 104), Image.Resampling.LANCZOS)
        img.alpha_composite(logo, (44, 48))

    d = ImageDraw.Draw(img)
    draw_pill(
        d, 44, 172, "CHARITY'S 411 WORLD OF DIFFERENT THINKING APPS",
        load_font(13, True), (12, 46, 68, 240), (0, 229, 255, 235), (165, 243, 252, 255),
        pad_x=12, pad_y=5,
    )
    d.text((44, 214), "NeuroOS", font=load_font(62, True), fill=(255, 255, 255, 255))
    d.text((44, 286), "+ P.I.C.K.Y. Planner", font=load_font(36, True), fill=(155, 212, 162, 255))
    d.text((44, 344), "Made by us, for us.", font=load_font(26, True), fill=(216, 180, 254, 255))
    d.text((44, 392), "Adaptive Focus OS • SensoryShield • 78-Button Talk Board", font=load_font(16, True), fill=(224, 242, 254, 255))
    d.text((44, 418), "5 Collector Story Covers • Kids Safe Mode • 100% Offline", font=load_font(16, True), fill=(203, 213, 225, 255))

    pills = [
        ("WEB PREVIEW", (22, 62, 42, 245), (74, 222, 128, 255)),
        ("ANDROID BETA", (66, 28, 96, 245), (192, 132, 252, 255)),
        ("WINDOWS PC", (18, 48, 86, 245), (56, 189, 248, 255)),
    ]
    px = 44
    for txt, bgc, bdc in pills:
        pw, _ = draw_pill(d, px, 474, txt, load_font(14, True), bgc, bdc, (255, 255, 255, 255), 14, 7)
        px += pw + 10

    d.text((44, 548), "charitys411.github.io/NeuroOS", font=load_font(19, True), fill=(254, 240, 138, 255))

    # Right: Her beloved 2-in-1 NeuroOS + P.I.C.K.Y. Cover framed cleanly at exact 630:500 ratio!
    cover_path = os.path.join(OUT_DIR, "02_itchio_cover_630x500.png")
    paste_contain_card(
        img, cover_path,
        542, 71, 614, 488,
        radius=22, bg_color=(8, 13, 26, 255), border_color=(0, 229, 255, 235), border_w=3,
    )

    d = ImageDraw.Draw(img)
    d.rounded_rectangle([4, 4, w - 5, h - 5], radius=18, outline=(0, 229, 255, 115), width=2)

    out = os.path.join("docs", "social_share_cover.png")
    img.convert("RGB").save(out, optimize=True)
    return out


if __name__ == "__main__":
    print("Building full Charity's 411 World itch.io + social share kit...")
    for fn in [
        build_banner_960x280,
        build_cover_630x500,
        build_showcase_01_editions,
        build_showcase_02_crews,
        build_showcase_03_packs,
        build_showcase_04_cyber_desktop,
        build_social_share_1200x630,
    ]:
        p = fn()
        print("Created:", p, round(os.path.getsize(p) / 1024), "KB")
    print("ALL GRAPHICS READY!")

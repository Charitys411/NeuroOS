import math
import os
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageOps

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import generate_itchio_graphics as g
import generate_itchio_studio_kit as kit
import generate_awakened_logo as al

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_LOGO_DIR = os.path.join(ROOT, "marketing_launch_kit", "brand_logo_evolution")
os.makedirs(OUT_LOGO_DIR, exist_ok=True)

AVATAR_BASE = os.path.join(
    r"C:\Users\grice\My Drive\Business",
    "Charity's 411 World",
    "Streaming",
    "Charity411_Avatar_Collection",
)
MEDIA_DIR = r"C:\Users\grice\.gemini\antigravity-acp\brain\c3b412ca-880a-423c-b6c6-f55ab2c7d0f8\.system_generated\logs\media"
BRAND_ASSETS = os.path.join(
    r"C:\Users\grice\My Drive\Business",
    "Charity's 411 World",
    "Business Assets",
    "Website",
    "client",
    "public",
    "assets",
)

IDENTITY_STUDY = os.path.join(MEDIA_DIR, "step_2669_media_0.png")
RPG_PURPLE_OUTFIT = os.path.join(AVATAR_BASE, "RPG_Purple_outfit.jpe")
PHOENIX_COMPANION_3D = os.path.join(AVATAR_BASE, "04_Fiery_Phoenix_RPG_Set", "Phoenix_Companion_3D_Source_v22.png")
PHOENIX_QUEEN_3D = os.path.join(AVATAR_BASE, "04_Fiery_Phoenix_RPG_Set", "Charity_Phoenix_Queen_3D_Source_Front_v22.png")
CHROME_PULSE = os.path.join(BRAND_ASSETS, "portfolio-chrome-pulse.webp")
IDYLL_TWINE = os.path.join(BRAND_ASSETS, "portfolio-idyll-twine.webp")

DOT = " \u2022 "
OUTER_BG = (5, 8, 18)


def flood_fill_bg_mask(rgb_arr, tol=24.0, seed_step=12):
    """Flood-fills connected uniform studio background from image borders so interior highlights
    (like white shirt, glasses reflections, silver armor) are NEVER accidentally punched out!"""
    from collections import deque

    h, w, _ = rgb_arr.shape
    # Sample border median color for robust background model
    top_row = rgb_arr[4, :, :]
    left_col = rgb_arr[:, 4, :]
    right_col = rgb_arr[:, w - 5, :]
    border_samples = np.vstack([top_row, left_col, right_col])
    bg_med = np.median(border_samples, axis=0)

    # Color distance from studio backdrop (also allow gentle vertical studio lighting gradient)
    # Compute local distance to nearest border color
    dist = np.linalg.norm(rgb_arr.astype(np.float32) - bg_med[None, None, :], axis=2)

    # Downsample 2x for fast, clean connected-component flood fill from borders
    dh, dw = h // 2, w // 2
    dist_small = dist[::2, ::2]
    is_bg_cand = dist_small < tol

    visited = np.zeros((dh, dw), dtype=bool)
    q = deque()
    for x in range(dw):
        if is_bg_cand[0, x]:
            visited[0, x] = True
            q.append((0, x))
        if is_bg_cand[dh - 1, x]:
            visited[dh - 1, x] = True
            q.append((dh - 1, x))
    for y in range(dh):
        if is_bg_cand[y, 0]:
            visited[y, 0] = True
            q.append((y, 0))
        if is_bg_cand[y, dw - 1]:
            visited[y, dw - 1] = True
            q.append((y, dw - 1))

    while q:
        cy, cx = q.popleft()
        for ny, nx in ((cy - 1, cx), (cy + 1, cx), (cy, cx - 1), (cy, cx + 1)):
            if 0 <= ny < dh and 0 <= nx < dw and not visited[ny, nx] and is_bg_cand[ny, nx]:
                visited[ny, nx] = True
                q.append((ny, nx))

    # Foreground mask = NOT visited
    fg_small = (~visited).astype(np.uint8) * 255
    fg_img = Image.fromarray(fg_small, mode="L").resize((w, h), Image.Resampling.BILINEAR)
    # Slight smooth edge feather (removes any 1px gray halo cleanly!)
    fg_img = fg_img.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(1.4))
    return np.array(fg_img).astype(np.float32) / 255.0


def cutout_phoenix_companion(target_h=340, flip_h=False):
    """Cuts out Charity's REAL Fiery & Purple Phoenix Companion cleanly from its flat studio gray backdrop!"""
    im = Image.open(PHOENIX_COMPANION_3D).convert("RGB")
    arr = np.array(im)
    alpha = flood_fill_bg_mask(arr, tol=26.0)
    rgba = np.dstack([arr, (alpha * 255.0).astype(np.uint8)])
    cut = Image.fromarray(rgba, mode="RGBA")
    bbox = cut.getbbox()
    if bbox:
        cut = cut.crop(bbox)
    if flip_h:
        cut = ImageOps.mirror(cut)
    w = int(round(cut.width * (target_h / cut.height)))
    return cut.resize((w, target_h), Image.Resampling.LANCZOS)


def cutout_charity_glasses_portrait(target_h=355):
    """Extracts Charity's gorgeous RPG Purple Main Avatar (With Glasses!) cleanly from the left panel
    of step_2669_media_0.png (Charity • Identity Study), keeping her hair, glasses, purple armor,
    and winged phoenix pendant razor-sharp!"""
    im = Image.open(IDENTITY_STUDY).convert("RGB")
    # Left panel ("WITH GLASSES") cleanly inside the thin gold frame border: x=14..756, y=14..942
    panel = im.crop((14, 14, 756, 942))
    arr = np.array(panel)
    # Studio lavender-gray backdrop sits around [155, 149, 165] with gentle vertical gradient -> tol=32 catches all backdrop
    alpha = flood_fill_bg_mask(arr, tol=33.0)

    # Also softly feather the bottom 12% so her armor melts seamlessly into the cinematic dark banner floor!
    h, w = alpha.shape
    yy = np.linspace(0.0, 1.0, h)[:, None]
    bottom_feather = np.clip((1.0 - yy) / 0.14, 0.0, 1.0)
    alpha = alpha * bottom_feather

    rgba = np.dstack([arr, (alpha * 255.0).astype(np.uint8)])
    cut = Image.fromarray(rgba, mode="RGBA")
    nw = int(round(cut.width * (target_h / cut.height)))
    return cut.resize((nw, target_h), Image.Resampling.LANCZOS)


def draw_bw_to_prism_bar(draw, x1, y1, x2, y2, thickness=3):
    stops = [
        (0.00, (255, 255, 255)),
        (0.24, (238, 246, 255)),
        (0.46, (0, 229, 255)),
        (0.66, (157, 78, 221)),
        (0.84, (255, 42, 133)),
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
        draw.line([(px, y1), (px, y1 + thickness - 1)], fill=col + (250,))


def draw_hero_title_shadow(canvas, x, y, text, font):
    w, h = canvas.size
    # Deep cinematic drop shadow
    sh = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sh)
    sd.text((x + 3, y + 6), text, font=font, fill=(0, 0, 0, 250))
    sd.text((x + 6, y + 9), text, font=font, fill=(0, 0, 0, 200))
    sh = sh.filter(ImageFilter.GaussianBlur(5.0))
    canvas.alpha_composite(sh)

    # Subtle cyan/gold prism back-bloom
    gl = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(gl)
    gd.text((x - 1, y + 1), text, font=font, fill=(0, 229, 255, 115))
    gd.text((x + 2, y + 2), text, font=font, fill=(250, 204, 21, 95))
    gl = gl.filter(ImageFilter.GaussianBlur(3.2))
    canvas.alpha_composite(gl)

    d = ImageDraw.Draw(canvas)
    d.text((x + 2, y + 3), text, font=font, fill=(4, 5, 10, 250))
    d.text((x, y), text, font=font, fill=(255, 255, 255, 255))


def paste_floating_angled_card(canvas, img_path, cx, cy, card_w, card_h, angle_deg, border_col, label=None, top_anchor=True):
    """Creates a crisp rounded showcase card with drop shadow + luminous edge, rotated slightly for
    a floating 3D collector-deck feel (completely escaping boxy grid templates!)."""
    if not os.path.exists(img_path):
        return
    pad = 24
    holder = Image.new("RGBA", (card_w + pad * 2, card_h + pad * 2), (0, 0, 0, 0))
    # Drop shadow
    hd = ImageDraw.Draw(holder)
    hd.rounded_rectangle([pad + 4, pad + 7, pad + card_w + 4, pad + card_h + 7], radius=12, fill=(0, 0, 0, 190))
    holder = holder.filter(ImageFilter.GaussianBlur(6))

    # Crisp image inside rounded card
    src = g.fit_cover(img_path, card_w, card_h, top_anchor=top_anchor)
    mask = Image.new("L", (card_w, card_h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, card_w - 1, card_h - 1], radius=11, fill=255)
    holder.paste(src, (pad, pad), mask)

    hd = ImageDraw.Draw(holder)
    hd.rounded_rectangle([pad, pad, pad + card_w - 1, pad + card_h - 1], radius=11, outline=border_col, width=3)

    if label:
        g.draw_pill(
            hd, pad + 7, pad + card_h - 22, label, g.load_font(8, True),
            (8, 10, 18, 242), border_col, (255, 255, 255, 255), pad_x=6, pad_y=2
        )

    rot = holder.rotate(angle_deg, resample=Image.Resampling.BICUBIC, expand=True)
    canvas.alpha_composite(rot, (cx - rot.width // 2, cy - rot.height // 2))


def build_real_phoenix_awakened_logo(size=1024):
    """Builds Charity's Awakened Brand Logo using her REAL Original Black & White C + Infinity
    AND her REAL Fiery & Purple Phoenix Companion (NOT the pink gaming emblem!) emerging in living color!"""
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    cx, cy = size // 2, int(size * 0.54)
    r_med = int(size * 0.345)

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    dx = (xx - cx) / r_med
    dy = (yy - cy) / r_med
    dist = np.sqrt(dx * dx + dy * dy)

    # Outer radiant aura (White left -> Living Prism & Phoenix Gold right/top)
    aura = np.zeros((size, size, 4), dtype=np.float32)
    halo_r = np.exp(-((dist - 1.02) / 0.24) ** 2) * (dist > 0.62)
    prism_mix = np.clip((dx + 0.28) / 0.88, 0.0, 1.0)
    t_aura = np.clip((0.55 - dy * 0.45 + dx * 0.35) * 0.88, 0.0, 1.0)
    aura_rgb = np.array([245.0, 248.0, 255.0])[None, None, :] * (1.0 - prism_mix[:, :, None]) + al.sample_prism_palette(t_aura) * prism_mix[:, :, None]
    edge_r = np.sqrt(((xx - size / 2.0) / (size * 0.46)) ** 2 + ((yy - size / 2.0) / (size * 0.46)) ** 2)
    aura[:, :, :3] = aura_rgb
    aura[:, :, 3] = halo_r * (120.0 + 95.0 * prism_mix) * np.clip((1.0 - edge_r) / 0.14, 0.0, 1.0)
    canvas = Image.alpha_composite(canvas, Image.fromarray(aura.astype(np.uint8), mode="RGBA").filter(ImageFilter.GaussianBlur(14)))

    # Black & White -> Living Prism Medallion Disc
    disc = np.zeros((size, size, 4), dtype=np.float32)
    in_disc = np.clip((1.0 - dist) * 48.0, 0.0, 1.0)
    wave = 0.07 * np.sin(dy * 5.0 + 0.5) + 0.04 * np.cos(dy * 9.0)
    color_zone = np.clip((dx + 0.10 - dy * 0.22 + wave) / 0.32, 0.0, 1.0)

    left_w = np.clip(252.0 - (dist ** 2) * 30.0, 215.0, 255.0)
    left_rgb = np.stack([left_w, left_w, np.clip(left_w + 3.0, 0, 255)], axis=2)

    t_r = np.clip(0.12 + (0.62 - dy * 0.52) * 0.75 + dx * 0.25, 0.0, 1.0)
    swirl = al.sample_prism_palette(t_r)
    band = 0.5 + 0.5 * np.sin((dx * 3.6 - dy * 4.2) * 1.9)
    right_rgb = np.array([10.0, 12.0, 24.0])[None, None, :] * (0.58 - 0.20 * band[:, :, None]) + swirl * (0.36 + 0.30 * band[:, :, None])
    seam = np.exp(-(((dx + 0.10 - dy * 0.22 + wave) / 0.085) ** 2))
    med_rgb = left_rgb * (1.0 - color_zone[:, :, None]) + right_rgb * color_zone[:, :, None]
    med_rgb = np.clip(med_rgb + seam[:, :, None] * (al.sample_prism_palette(np.clip(0.5 - dy * 0.45, 0, 1)) * 0.45 + 75.0), 0, 255)
    disc[:, :, :3] = med_rgb
    disc[:, :, 3] = in_disc * 255.0
    canvas = Image.alpha_composite(canvas, Image.fromarray(disc.astype(np.uint8), mode="RGBA"))

    # Outer Ring (White left -> Prism right)
    ring = np.zeros((size, size, 4), dtype=np.float32)
    ring_band = np.clip(1.0 - np.abs(dist - 0.995) / 0.032, 0.0, 1.0)
    outer_blk = np.clip(1.0 - np.abs(dist - 1.028) / 0.018, 0.0, 1.0)
    rmix = np.clip((dx + 0.18 - dy * 0.15) / 0.55, 0.0, 1.0)
    rrgb = np.array([250.0, 252.0, 255.0])[None, None, :] * (1.0 - rmix[:, :, None]) + al.sample_prism_palette(np.clip(0.50 - dy * 0.45 + dx * 0.22, 0, 1)) * rmix[:, :, None]
    ring[:, :, :3] = np.where((ring_band >= outer_blk)[:, :, None], rrgb, np.array([8.0, 10.0, 16.0])[None, None, :])
    ring[:, :, 3] = np.clip(np.maximum(ring_band, outer_blk * 0.95), 0.0, 1.0) * 255.0
    canvas = Image.alpha_composite(canvas, Image.fromarray(ring.astype(np.uint8), mode="RGBA"))

    # Charity's REAL Original Black & White C + Infinity (Left B&W -> Right Ignited Prism!)
    c_inf = al.extract_original_c_infinity(target_w=int(size * 0.64))
    c_layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    c_layer.paste(c_inf, (cx - c_inf.width // 2 - int(size * 0.015), cy - c_inf.height // 2 + int(size * 0.03)), c_inf)
    ca = np.array(c_layer).astype(np.float32)
    calpha = ca[:, :, 3] / 255.0
    clum = ca[:, :, 0] / 255.0
    cmix = np.clip((dx + 0.08 - dy * 0.18 + wave * 0.5) / 0.36, 0.0, 1.0)
    cprism = al.sample_prism_palette(np.clip(0.15 + (0.55 - dy * 0.55) * 0.6 + dx * 0.35, 0, 1))
    bw_s = np.where(clum[:, :, None] > 0.5, np.array([255.0, 255.0, 255.0]), np.array([10.0, 12.0, 18.0]))
    pr_s = np.where(clum[:, :, None] > 0.5, np.array([255.0, 255.0, 255.0]), cprism * 0.90 + 18.0)
    cf_rgb = bw_s * (1.0 - cmix[:, :, None]) + pr_s * cmix[:, :, None]

    cglow = np.zeros((size, size, 4), dtype=np.float32)
    cglow[:, :, :3] = cprism
    cglow[:, :, 3] = calpha * cmix * 210.0
    canvas = Image.alpha_composite(canvas, Image.fromarray(cglow.astype(np.uint8), mode="RGBA").filter(ImageFilter.GaussianBlur(11)))
    canvas = Image.alpha_composite(canvas, Image.fromarray(np.dstack([np.clip(cf_rgb, 0, 255), calpha * 255.0]).astype(np.uint8), mode="RGBA"))

    # HER REAL FIERY & PURPLE PHOENIX COMPANION SOARING RIGHT OUT OF THE C + INFINITY!
    phx = cutout_phoenix_companion(target_h=int(size * 0.56), flip_h=False)
    px_p = cx - phx.width // 2 + int(size * 0.03)
    py_p = cy - phx.height // 2 - int(size * 0.22)
    # Warm golden-magenta radiant bloom behind the real Phoenix
    pa = np.array(phx).astype(np.float32)
    pglow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pg_box = np.zeros_like(pa)
    pg_box[:, :, :3] = np.array([255.0, 145.0, 48.0])
    pg_box[:, :, 3] = np.clip(pa[:, :, 3] * 0.62, 0, 255)
    pglow.paste(Image.fromarray(pg_box.astype(np.uint8), mode="RGBA"), (px_p, py_p))
    canvas = Image.alpha_composite(canvas, pglow.filter(ImageFilter.GaussianBlur(16)))
    canvas.alpha_composite(phx, (px_p, py_p))

    out_trans = os.path.join(OUT_LOGO_DIR, "05_awakened_logo_real_phoenix_transparent_1024x1024.png")
    canvas.save(out_trans, optimize=True)
    print("Saved Real-Phoenix Awakened Logo (Transparent):", out_trans, round(os.path.getsize(out_trans) / 1024, 1), "KB")

    # Dark Avatar version
    dark = Image.new("RGBA", (size, size), (6, 8, 16, 255))
    dark = Image.alpha_composite(dark, canvas)
    out_dark = os.path.join(OUT_LOGO_DIR, "05b_awakened_logo_real_phoenix_dark_1024x1024.png")
    dark.convert("RGB").save(out_dark, optimize=True)
    print("Saved Real-Phoenix Awakened Logo (Dark):", out_dark, round(os.path.getsize(out_dark) / 1024, 1), "KB")
    return canvas


def build_charity_avatar_with_phoenix_portrait(size=1024):
    """Standalone Hero Study (1024x1024): Charity's Main RPG Purple Avatar (With Glasses)
    united with her REAL Fiery & Purple Phoenix Companion spreading its radiant wings behind her,
    with her Black & White -> Living Prism C+infinity crest softly glowing in the sky!"""
    canvas = Image.new("RGBA", (size, size), (7, 8, 16, 255))
    # Left B&W silver architectural moonlight -> Right Fiery Phoenix Gold & Royal Violet prism aura
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-120, 40, 460, 780], fill=(255, 255, 255, 28))
    gd.ellipse([240, -60, 960, 620], fill=(157, 78, 221, 95))
    gd.ellipse([420, 40, 1080, 740], fill=(255, 118, 48, 85))
    gd.ellipse([180, 480, 920, 1100], fill=(0, 229, 255, 58))
    glow = glow.filter(ImageFilter.GaussianBlur(70))
    canvas = Image.alpha_composite(canvas, glow)

    # Subtle glowing C+infinity halo watermark behind them
    c_inf = al.extract_original_c_infinity(target_w=760)
    ca = np.array(c_inf).astype(np.float32)
    chalo = np.zeros_like(ca)
    chalo[:, :, :3] = np.array([255.0, 255.0, 255.0])
    chalo[:, :, 3] = ca[:, :, 3] * 0.14
    canvas.alpha_composite(Image.fromarray(chalo.astype(np.uint8), mode="RGBA").filter(ImageFilter.GaussianBlur(2)), ((size - 760) // 2, 220))

    # Real Fiery & Purple Phoenix Companion soaring dramatically over her right shoulder!
    phx = cutout_phoenix_companion(target_h=600, flip_h=False)
    # Warm rim glow behind Phoenix
    pa = np.array(phx).astype(np.float32)
    pg = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pg_box = np.zeros_like(pa)
    pg_box[:, :, :3] = np.array([255, 130, 45])
    pg_box[:, :, 3] = np.clip(pa[:, :, 3] * 0.55, 0, 255)
    px_p, py_p = 165, 52
    pg.paste(Image.fromarray(pg_box.astype(np.uint8), mode="RGBA"), (px_p, py_p))
    canvas = Image.alpha_composite(canvas, pg.filter(ImageFilter.GaussianBlur(22)))
    canvas.alpha_composite(phx, (px_p, py_p))

    # Charity's Main RPG Purple Avatar (With Glasses!) heroically in foreground left-center!
    charity = cutout_charity_glasses_portrait(target_h=850)
    # Soft drop shadow behind Charity so she separates cleanly from the Phoenix's wings
    cha = np.array(charity).astype(np.float32)
    csh = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    csh_box = np.zeros_like(cha)
    csh_box[:, :, 3] = np.clip(cha[:, :, 3] * 0.72, 0, 255)
    px_c, py_c = 12, size - charity.height + 16
    csh.paste(Image.fromarray(csh_box.astype(np.uint8), mode="RGBA"), (px_c + 10, py_c + 6))
    canvas = Image.alpha_composite(canvas, csh.filter(ImageFilter.GaussianBlur(14)))
    canvas.alpha_composite(charity, (px_c, py_c))

    # Floating glowing embers & amethyst memory sparkles across foreground
    sp = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sp)
    embers = [
        (780, 150, 7, (250, 204, 21)), (880, 260, 5, (255, 42, 133)),
        (690, 290, 6, (0, 229, 255)), (840, 470, 8, (250, 204, 21)),
        (120, 210, 5, (255, 255, 255)), (610, 140, 6, (157, 78, 221)),
        (910, 620, 6, (255, 118, 48)), (530, 810, 5, (0, 229, 255)),
    ]
    for ex, ey, er, ecol in embers:
        sd.ellipse([ex - er * 2, ey - er * 2, ex + er * 2, ey + er * 2], fill=ecol + (95,))
        sd.ellipse([ex - er // 2, ey - er // 2, ex + er // 2, ey + er // 2], fill=(255, 255, 255, 235))
    canvas = Image.alpha_composite(canvas, sp.filter(ImageFilter.GaussianBlur(2)))
    canvas = Image.alpha_composite(canvas, sp)

    out = os.path.join(OUT_LOGO_DIR, "04_charity_main_avatar_with_phoenix_1024x1024.png")
    canvas.convert("RGB").save(out, optimize=True)
    print("Saved Charity Main Avatar + Phoenix Companion Portrait:", out, round(os.path.getsize(out) / 1024, 1), "KB")


def build_cinematic_creator_banner(real_phoenix_logo):
    """COMPLETELY REIMAGINED, CINEMATIC WIDESCREEN 960x368 CREATOR STUDIO BANNER!
    Zero boxy dashboard grid — instead:
      - LEFT STAGE: Charity's Main RPG Purple Avatar (With Glasses) framed by her soaring REAL Fiery & Purple Phoenix Companion!
      - CENTER STAGE: Original B&W C+Infinity -> Living Prism Refraction Beam + Giant Drop-Shadow 'Charity's 411 World' + Mission + Sleek Floating Craft Chips!
      - RIGHT STAGE: 3 Dynamic Floating Angled Collector Cards (RPG Purple Outfit, Live P.I.C.K.Y. Planner, Collector Cast)!"""
    w, h = 960, 368

    # 1) MONOCHROME BLACK & WHITE ARCHITECTURAL FOUNDATION -> LIVING PRISM COSMIC STAGE
    base = Image.new("RGBA", (w, h), (7, 8, 14, 255))
    if os.path.exists(g.CIRCUIT_BG):
        circ = g.fit_cover(g.CIRCUIT_BG, w, h, top_anchor=False).convert("RGB")
        gray = ImageOps.autocontrast(ImageOps.grayscale(circ), cutoff=5)
        bw_circ = Image.merge("RGBA", (gray, gray, gray, Image.new("L", (w, h), 80)))
        base = Image.alpha_composite(base, bw_circ)

    # Diagonal B&W-to-Prism light architecture sweeping smoothly across the stage!
    aura = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ad = ImageDraw.Draw(aura)
    # Crisp silver-white light behind Charity's left edge (B&W origin!)
    ad.ellipse([-40, -30, 260, 320], fill=(255, 255, 255, 42))
    # Warm Fiery Phoenix Gold & Royal Purple aura right behind Charity + her Phoenix!
    ad.ellipse([110, -40, 420, 280], fill=(157, 78, 221, 95))
    ad.ellipse([140, 10, 440, 250], fill=(255, 110, 45, 78))
    # Living Signature Prism Refraction fanning out from center across the right stage!
    ad.polygon([(270, 115), (960, -25), (960, 125), (270, 145)], fill=(0, 229, 255, 68))
    ad.polygon([(270, 138), (960, 85), (960, 245), (270, 168)], fill=(157, 78, 221, 66))
    ad.polygon([(270, 162), (960, 195), (960, 355), (270, 192)], fill=(255, 42, 133, 58))
    ad.ellipse([660, 160, 1010, 410], fill=(250, 204, 21, 56))
    aura = aura.filter(ImageFilter.GaussianBlur(36))
    base = Image.alpha_composite(base, aura)

    # Subtle crisp pure-white monochrome diagonal light streaks on the left entering center
    beams = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    bd = ImageDraw.Draw(beams)
    bd.line([(0, 32), (310, 128)], fill=(255, 255, 255, 75), width=2)
    bd.line([(0, 56), (305, 142)], fill=(255, 255, 255, 48), width=1)
    bd.line([(320, 132), (950, 44)], fill=(0, 229, 255, 58), width=2)
    bd.line([(320, 144), (950, 144)], fill=(157, 78, 221, 52), width=2)
    bd.line([(320, 156), (950, 248)], fill=(255, 42, 133, 50), width=2)
    beams = beams.filter(ImageFilter.GaussianBlur(1.5))
    base = Image.alpha_composite(base, beams)

    # 2) LEFT HERO STAGE: HER REAL FIERY & PURPLE PHOENIX COMPANION + CHARITY'S MAIN RPG PURPLE AVATAR (WITH GLASSES!)
    phx = cutout_phoenix_companion(target_h=245, flip_h=False)
    # Position Phoenix soaring visibly beside & above Charity's right shoulder!
    px_p, py_p = 54, 8
    pa = np.array(phx).astype(np.float32)
    pg = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    pg_box = np.zeros_like(pa)
    pg_box[:, :, :3] = np.array([255, 130, 50])
    pg_box[:, :, 3] = np.clip(pa[:, :, 3] * 0.50, 0, 255)
    pg.paste(Image.fromarray(pg_box.astype(np.uint8), mode="RGBA"), (px_p, py_p))
    base = Image.alpha_composite(base, pg.filter(ImageFilter.GaussianBlur(14)))
    base.alpha_composite(phx, (px_p, py_p))

    charity = cutout_charity_glasses_portrait(target_h=338)
    cha = np.array(charity).astype(np.float32)
    csh = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    csh_box = np.zeros_like(cha)
    csh_box[:, :, 3] = np.clip(cha[:, :, 3] * 0.72, 0, 255)
    px_c, py_c = 4, h - charity.height + 10
    csh.paste(Image.fromarray(csh_box.astype(np.uint8), mode="RGBA"), (px_c + 6, py_c + 4))
    base = Image.alpha_composite(base, csh.filter(ImageFilter.GaussianBlur(8)))
    base.alpha_composite(charity, (px_c, py_c))

    # 3) RIGHT STAGE: 3 DYNAMIC FLOATING ANGLED COLLECTOR CARDS (Generous breathing room from center copy!)
    paste_floating_angled_card(
        base, RPG_PURPLE_OUTFIT,
        cx=864, cy=96, card_w=122, card_h=122, angle_deg=6,
        border_col=(192, 132, 252, 245), label="RPG WORLD", top_anchor=True,
    )
    paste_floating_angled_card(
        base, os.path.join(g.SHOWCASE, "preview_picky_month_live.jpg"),
        cx=786, cy=206, card_w=126, card_h=88, angle_deg=-5,
        border_col=(0, 229, 255, 245), label="NEUROOS & PICKY", top_anchor=True,
    )
    paste_floating_angled_card(
        base, os.path.join(g.SHOWCASE, "edition_all_cast.jpg"),
        cx=878, cy=238, card_w=104, card_h=130, angle_deg=4,
        border_col=(250, 204, 21, 248), label="COLLECTOR SET", top_anchor=True,
    )

    # 4) SOFT READABILITY VIGNETTE BEHIND CENTER TEXT ZONE (Zero cluttered boxes — pure floating cinema!)
    vig = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    vd = ImageDraw.Draw(vig)
    vd.ellipse([255, 20, 725, 345], fill=(6, 8, 16, 178))
    vig = vig.filter(ImageFilter.GaussianBlur(34))
    base = Image.alpha_composite(base, vig)

    # 5) CENTER STAGE: AWAKENED ORIGINAL C+INFINITY + REAL PHOENIX EMBLEM + HERO TITLE + MISSION!
    em_mini = real_phoenix_logo.resize((72, 72), Image.Resampling.LANCZOS)
    base.alpha_composite(em_mini, (274, 28))

    d = ImageDraw.Draw(base)
    g.draw_pill(
        d, 352, 36,
        "DIFFERENT THINKER STUDIO" + DOT + "DISCOVERING TRUE ABILITIES",
        g.load_font(10, True),
        (10, 11, 20, 238), (255, 255, 255, 225), (255, 255, 255, 255),
        pad_x=11, pad_y=4,
    )
    d.text((354, 65), "From Black & White to Living Color", font=g.load_font(12, True), fill=(186, 230, 253, 250))

    # GIANT CINEMATIC HERO TITLE with Rich Multi-Layer Drop Shadow!
    draw_hero_title_shadow(base, 276, 98, "Charity's 411 World", g.load_font(44, True))

    # Sleek White-to-Prism Refraction Divider right under the Title!
    d = ImageDraw.Draw(base)
    draw_bw_to_prism_bar(d, 278, 158, 692, 158, thickness=4)

    # Clean, soulful 2-line Mission Statement (generous breathing room before right cards!)
    m1 = "Building a bridge of communication, diversity & togetherness"
    m2 = "Helping our community unlock special powers" + DOT + "Online & in person"
    f_m1 = g.load_font(13, True)
    f_m2 = g.load_font(12, False)
    d.text((279, 173), m1, font=f_m1, fill=(0, 0, 0, 230))
    d.text((278, 172), m1, font=f_m1, fill=(255, 255, 255, 255))
    d.text((279, 195), m2, font=f_m2, fill=(0, 0, 0, 230))
    d.text((278, 194), m2, font=f_m2, fill=(254, 240, 138, 250))

    # 2 Clean, Sleek Floating Glass Pill Rows of Everything Charity Loves to Create (Zero visual clutter!)
    row1 = [
        ("RPG & Adventure Games", (255, 42, 133, 235), (28, 10, 26, 230)),
        ("Planners & Focus OS", (74, 222, 128, 235), (10, 26, 20, 230)),
        ("AAC & Special Needs", (0, 229, 255, 235), (10, 24, 34, 230)),
    ]
    row2 = [
        ("Character Collector Sets", (192, 132, 252, 235), (24, 14, 38, 230)),
        ("Trading Cards & Tabletop", (250, 204, 21, 235), (30, 22, 10, 230)),
        ("411 Studios", (255, 255, 255, 215), (16, 18, 28, 230)),
    ]
    f_chip = g.load_font(10, True)
    cx_p = 278
    for txt, bcol, bgcol in row1:
        pw, _ = g.draw_pill(d, cx_p, 226, txt, f_chip, bgcol, bcol, (255, 255, 255, 255), pad_x=10, pad_y=6)
        cx_p += pw + 8
    cx_p = 278
    for txt, bcol, bgcol in row2:
        pw, _ = g.draw_pill(d, cx_p, 260, txt, f_chip, bgcol, bcol, (255, 255, 255, 255), pad_x=10, pad_y=6)
        cx_p += pw + 8

    # Subtle bottom signature bar spanning cleanly across the bottom edge
    by = 316
    d.rounded_rectangle([24, by, w - 24, h - 14], radius=12, fill=(8, 10, 18, 236), outline=(255, 255, 255, 145), width=2)
    draw_bw_to_prism_bar(d, 44, by, w - 44, by, thickness=3)
    rib = "ADULTS, TEENS & KIDS" + DOT + "NEUROOS & P.I.C.K.Y." + DOT + "MEVERSE & LUMIQUEST" + DOT + "411 STUDIOS" + DOT + "COLLECTOR WORLDS"
    f_rib = g.load_font(11, True)
    bb = d.textbbox((0, 0), rib, font=f_rib)
    tw = bb[2] - bb[0]
    d.text(((w - tw) // 2 + 1, by + 12), rib, font=f_rib, fill=(0, 0, 0, 235))
    d.text(((w - tw) // 2, by + 11), rib, font=f_rib, fill=(255, 255, 255, 255))

    # Floating glowing golden/cyan embers lifting softly across the foreground
    sp = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sp)
    for ex, ey, er, ecol in [
        (240, 42, 4, (250, 204, 21)), (264, 118, 3, (255, 42, 133)),
        (195, 24, 3, (255, 255, 255)), (705, 58, 4, (0, 229, 255)),
        (728, 145, 3, (250, 204, 21)), (678, 294, 3, (157, 78, 221)),
    ]:
        sd.ellipse([ex - er * 2, ey - er * 2, ex + er * 2, ey + er * 2], fill=ecol + (95,))
        sd.ellipse([ex - 1, ey - 1, ex + 1, ey + 1], fill=(255, 255, 255, 245))
    base = Image.alpha_composite(base, sp.filter(ImageFilter.GaussianBlur(1.5)))
    base = Image.alpha_composite(base, sp)

    # Feather outer border seamlessly into #050812 + crisp B&W-to-Prism frame!
    base = kit.feather_edges_into(base, OUTER_BG, margin_x=10, margin_y=8)
    d = ImageDraw.Draw(base)
    d.rounded_rectangle([10, 8, w - 10, h - 8], radius=20, outline=(255, 255, 255, 155), width=2)
    draw_bw_to_prism_bar(d, 36, 8, w - 36, 8, thickness=4)

    out = os.path.join(g.OUT_DIR, "09_itchio_creator_studio_banner_960x368.png")
    base.convert("RGB").save(out, optimize=True)
    print("Built COMPLETELY REIMAGINED Cinematic Creator Banner:", out, round(os.path.getsize(out) / 1024, 1), "KB")


if __name__ == "__main__":
    real_logo = build_real_phoenix_awakened_logo(1024)
    build_charity_avatar_with_phoenix_portrait(1024)
    build_cinematic_creator_banner(real_logo)

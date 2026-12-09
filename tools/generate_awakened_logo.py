import math
import os
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageEnhance

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import generate_itchio_graphics as g

MEDIA_DIR = r"C:\Users\grice\.gemini\antigravity-acp\brain\c3b412ca-880a-423c-b6c6-f55ab2c7d0f8\.system_generated\logs\media"
PHOENIX_SRC = os.path.join(MEDIA_DIR, "step_2625_media_1.png")
ORIGINAL_BW_SHEET = os.path.join(MEDIA_DIR, "step_2625_media_5.png")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "marketing_launch_kit", "brand_logo_evolution")
os.makedirs(OUT_DIR, exist_ok=True)

DOT = " \u2022 "


def sample_prism_palette(t_arr):
    """Maps a float array t in [0, 1] to Charity's Signature Prism + Phoenix Awakening palette:
    Cyan (#00E5FF) -> Royal Violet (#9D4EDD) -> Neon Magenta (#FF2A85) -> Phoenix Orange (#FF6B35) -> Sovereign Gold (#FACC15) -> Kinetic Emerald (#4ADE80)."""
    stops = [
        (0.00, np.array([0.0, 229.0, 255.0])),    # Electric Cyan
        (0.28, np.array([157.0, 78.0, 221.0])),   # Royal Violet
        (0.56, np.array([255.0, 42.0, 133.0])),   # Neon Magenta
        (0.80, np.array([255.0, 118.0, 48.0])),   # Phoenix Flame Orange
        (0.93, np.array([250.0, 204.0, 21.0])),   # Sovereign Gold
        (1.00, np.array([74.0, 222.0, 128.0])),   # Kinetic Emerald spark
    ]
    t = np.clip(t_arr, 0.0, 1.0)
    out = np.zeros(t.shape + (3,), dtype=np.float32)
    for idx in range(len(stops) - 1):
        t0, c0 = stops[idx]
        t1, c1 = stops[idx + 1]
        mask = (t >= t0) & (t <= t1)
        if np.any(mask):
            u = ((t[mask] - t0) / max(1e-6, t1 - t0))[:, None]
            out[mask] = c0 * (1.0 - u) + c1 * u
    return out


def extract_original_c_infinity(target_w=700):
    """Extracts Charity's exact original Black & White C + Infinity mark from step_2625_media_5.png
    with clean transparent alpha and preserved inner white bevel highlights."""
    im = Image.open(ORIGINAL_BW_SHEET).convert("RGBA")
    # Center giant crisp mark sits cleanly at x=230..1790, y=545..1490
    crop = im.crop((230, 545, 1790, 1490))
    arr = np.array(crop).astype(np.float32)
    rgb = arr[:, :, :3]

    # Background is flat cool gray (~197, 198, 205). The mark itself is pure black strokes + crisp white inner accent!
    bg = np.array([197.0, 198.0, 205.0], dtype=np.float32)
    dist_bg = np.linalg.norm(rgb - bg[None, None, :], axis=2)

    # Distance > 24 catches BOTH the black strokes AND the pure white inner bevel lines!
    alpha = np.clip((dist_bg - 18.0) / 26.0, 0.0, 1.0)
    # Remove any isolated tiny specks from edges outside the main mark
    # Check luminance to separate pure white inner bevel from black stroke
    lum = 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]

    # Clean monochrome RGB: near-black strokes stay pure obsidian (10,12,18), white highlights stay pure white (255,255,255)
    is_white_bevel = (lum > 225.0) & (alpha > 0.3)
    out_rgb = np.zeros_like(rgb)
    out_rgb[:, :, 0] = np.where(is_white_bevel, 255.0, 12.0)
    out_rgb[:, :, 1] = np.where(is_white_bevel, 255.0, 14.0)
    out_rgb[:, :, 2] = np.where(is_white_bevel, 255.0, 20.0)

    rgba = np.dstack([out_rgb, alpha * 255.0]).astype(np.uint8)
    mark = Image.fromarray(rgba, mode="RGBA")
    # Tight trim
    bbox = mark.getbbox()
    if bbox:
        mark = mark.crop(bbox)
    aspect = mark.height / mark.width
    target_h = int(round(target_w * aspect))
    return mark.resize((target_w, target_h), Image.Resampling.LANCZOS)


def extract_awakened_phoenix(target_size=760):
    """Extracts the sculpted 3D Rising Phoenix head & crest cleanly from step_2625_media_1.png
    (without the bottom 'RISING PHOENIX' text or background hexagons), and remaps its 3D metallic shading
    into a breathtaking Silver/Cyan -> Violet -> Magenta -> Fiery Gold awakening gradient!"""
    im = Image.open(PHOENIX_SRC).convert("RGB")
    inner = im.crop((347, 347, 1652, 1652)).resize((target_size, target_size), Image.Resampling.LANCZOS)
    arr = np.array(inner).astype(np.float32)

    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx = xx / w
    ny = yy / h

    # Luminance & saturation of original magenta metallic Phoenix
    r, gr, b = arr[:, :, 0], arr[:, :, 1], arr[:, :, 2]
    lum = (0.299 * r + 0.587 * gr + 0.114 * b) / 255.0
    maxc = np.maximum(np.maximum(r, gr), b) / 255.0
    minc = np.minimum(np.minimum(r, gr), b) / 255.0
    sat = np.where(maxc > 1e-4, (maxc - minc) / maxc, 0.0)

    # Spatial focus mask isolating ONLY the sculpted Phoenix head, neck feathers, and soaring crown
    # In media_1 (normalized 0..1):
    # - Crown crest feathers soar from (0.36..0.64, 0.05..0.46)
    # - Head + glowing eye + fierce beak sit at (0.42..0.72, 0.25..0.62)
    # - Flowing neck feathers sweep down from (0.31..0.64, 0.35..0.81)
    # We deliberately exclude the outer circle, outer infinity loops (since we use her REAL C+infinity!),
    # and the bottom "RISING PHOENIX" text (y > 0.80).
    d_crown = ((nx - 0.49) / 0.18) ** 2 + ((ny - 0.27) / 0.25) ** 2
    d_head = ((nx - 0.56) / 0.17) ** 2 + ((ny - 0.44) / 0.18) ** 2
    d_beak = ((nx - 0.65) / 0.10) ** 2 + ((ny - 0.49) / 0.11) ** 2
    d_neck = ((nx - 0.48) / 0.17) ** 2 + ((ny - 0.59) / 0.21) ** 2
    d_tailtip = ((nx - 0.51) / 0.10) ** 2 + ((ny - 0.72) / 0.11) ** 2

    region = np.minimum(np.minimum(np.minimum(d_crown, d_head), np.minimum(d_beak, d_neck)), d_tailtip)
    spatial_mask = np.clip((1.18 - region) / 0.32, 0.0, 1.0)
    # Soft fade-out toward bottom so Phoenix feathers emerge smoothly out of the C+infinity core!
    bottom_fade = np.clip((0.80 - ny) / 0.14, 0.0, 1.0)
    spatial_mask *= bottom_fade

    # Separate the bright metallic sculpted Phoenix from the dark purple hex background
    # Background hexes have low luminance (~0.14..0.24); metallic feathers have rich highlights & deep dark outlines inside the head.
    # Build a clean silhouette matte by dilating bright metallic ridges slightly so dark interior feather crevices stay solid!
    bright_ridges = ((lum > 0.26) | (maxc > 0.36)) & (spatial_mask > 0.05)
    ridge_img = Image.fromarray((bright_ridges * 255).astype(np.uint8), mode="L")
    # Morphological close via MaxFilter + MinFilter to keep internal feather shadows opaque while cutting outer background cleanly!
    from PIL import ImageFilter as IF
    closed = ridge_img.filter(IF.MaxFilter(15)).filter(IF.MinFilter(9)).filter(IF.GaussianBlur(2.5))
    body_matte = np.array(closed).astype(np.float32) / 255.0

    # Combine spatial envelope + body matte + direct bright-highlight rescue (for ultra-sharp thin crest tips!)
    direct_tip = np.clip((maxc - 0.31) / 0.18, 0.0, 1.0)
    alpha = np.clip(np.maximum(body_matte, direct_tip) * spatial_mask, 0.0, 1.0)
    # Boost alpha crispness on solid interior
    alpha = np.clip(alpha * 1.35, 0.0, 1.0)

    # --- AWAKENING PRISM COLORIZATION (Preserving 100% of 3D Metallic Bevel Shading!) ---
    # Direction of awakening:
    # - Bottom-left neck (emerging from B&W C+infinity): Silver-White & Electric Cyan
    # - Center head & cheek feathers: Royal Violet -> Vibrant Neon Magenta
    # - Upper soaring crown tips & fierce beak: Neon Magenta -> Fiery Phoenix Orange & Sovereign Gold!
    # Normalize coordinate along the upward-right emergence vector
    emerge_t = np.clip((nx - 0.30) * 1.15 + (0.76 - ny) * 0.95 - 0.10, 0.0, 1.0)
    prism_col = sample_prism_palette(emerge_t)

    # Blend subtle metallic silver/white near the very base (where it rises from Black & White)
    bw_base_blend = np.clip((ny - 0.56) / 0.22, 0.0, 0.65)[:, :, None]
    silver_col = np.array([235.0, 245.0, 255.0], dtype=np.float32)[None, None, :]
    target_hue = prism_col * (1.0 - bw_base_blend * 0.55) + silver_col * (bw_base_blend * 0.55)

    # Tone-map luminance for dramatic glossy 3D metallic pop:
    # Dark crevices stay rich obsidian-tinted; midtones saturate richly with prism color; specular highlights gleam pure white-gold!
    l_pow = np.clip((maxc - 0.10) / 0.88, 0.0, 1.0)
    mid_rgb = target_hue * (l_pow[:, :, None] ** 0.85) * 1.18
    # Specular white-hot chrome highlight on the brightest feather ridges & eye!
    spec = np.clip((lum - 0.58) / 0.34, 0.0, 1.0)[:, :, None]
    out_rgb = mid_rgb * (1.0 - spec * 0.65) + np.array([255.0, 252.0, 245.0]) * (spec * 0.95)

    # Make the glowing Phoenix eye (around nx=0.605, ny=0.425) blaze electric cyan-white with golden core!
    eye_d = ((nx - 0.605) / 0.045) ** 2 + ((ny - 0.425) / 0.035) ** 2
    eye_glow = np.clip(1.0 - eye_d, 0.0, 1.0)[:, :, None] * np.clip((lum - 0.35) / 0.4, 0.0, 1.0)[:, :, None]
    out_rgb = np.clip(out_rgb + eye_glow * np.array([120.0, 255.0, 255.0]), 0.0, 255.0)

    rgba = np.dstack([np.clip(out_rgb, 0.0, 255.0), alpha * 255.0]).astype(np.uint8)
    return Image.fromarray(rgba, mode="RGBA")


def build_awakened_emblem_layer(size=1024):
    """Builds the transparent RGBA Awakened Emblem (1024x1024):
    - Original Black & White C + Infinity circular emblem on the left/foundation
    - Living Signature Prism colors + flowing energy waves refracting outward from the core
    - Sculpted Rising Phoenix emerging dynamically upward/rightward straight out of the C + Infinity!"""
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    cx, cy = size // 2, int(size * 0.52)
    r_med = int(size * 0.355)  # 363px radius -> leaves room above/right for Phoenix crown & prism burst!

    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    dx = (xx - cx) / r_med
    dy = (yy - cy) / r_med
    dist = np.sqrt(dx * dx + dy * dy)
    angle = np.arctan2(dy, dx)  # -pi..pi

    # 1) SOFT RADIANT OUTER AURA (Subtle pure white glow on left -> Vibrant Prism Spectrum emerging on right & top!)
    aura = np.zeros((size, size, 4), dtype=np.float32)
    # Outer halo radial falloff
    halo_r = np.exp(-((dist - 1.02) / 0.24) ** 2) * (dist > 0.65)
    # Left side: crisp pure white/silver halo; Right/Top side: full Signature Prism burst!
    prism_mix = np.clip((dx + 0.32) / 0.92, 0.0, 1.0)
    # Color sweep around right & top arcs
    t_aura = np.clip((0.55 - dy * 0.45 + dx * 0.35) * 0.85, 0.0, 1.0)
    aura_prism_rgb = sample_prism_palette(t_aura)
    white_rgb = np.array([245.0, 248.0, 255.0], dtype=np.float32)[None, None, :]
    aura_rgb = white_rgb * (1.0 - prism_mix[:, :, None]) + aura_prism_rgb * prism_mix[:, :, None]
    aura_a = halo_r * (120.0 + 95.0 * prism_mix)
    # Directional prism flare bursting outward toward top-right (discovering abilities!)
    burst_ang = np.exp(-(((angle + 0.42) % (2 * math.pi) - 0.0) ** 2) / 0.55)
    burst_ang2 = np.exp(-((angle + 0.48) ** 2) / 0.45)
    burst_r = np.exp(-((dist - 1.10) / 0.32) ** 2) * (dx > -0.1)
    aura_a = np.clip(aura_a + burst_ang2 * burst_r * 135.0, 0.0, 235.0)
    # Smooth radial edge fade so transparent PNG NEVER clips glow on any side!
    edge_r = np.sqrt(((xx - size / 2.0) / (size * 0.46)) ** 2 + ((yy - size / 2.0) / (size * 0.46)) ** 2)
    aura_a *= np.clip((1.0 - edge_r) / 0.14, 0.0, 1.0)
    aura[:, :, :3] = aura_rgb
    aura[:, :, 3] = aura_a
    aura_img = Image.fromarray(aura.astype(np.uint8), mode="RGBA").filter(ImageFilter.GaussianBlur(14))
    canvas = Image.alpha_composite(canvas, aura_img)

    # 2) THE MEDALLION DISC: BLACK & WHITE ORIGIN (LEFT) -> LIVING PRISM AWAKENING (RIGHT)!
    disc = np.zeros((size, size, 4), dtype=np.float32)
    in_disc = np.clip((1.0 - dist) * 48.0, 0.0, 1.0)

    # Organic diagonal wave boundary where pure Black & White fractures into rich living Prism space!
    wave = 0.08 * np.sin(dy * 5.2 + 0.6) + 0.05 * np.cos(dy * 9.5)
    color_zone = np.clip((dx + 0.08 - dy * 0.22 + wave) / 0.32, 0.0, 1.0)

    # Left side of medallion = Classic Crisp White Face (just like Charity's original media_3 C+infinity logo!)
    # with subtle platinum radial shading so it feels sculpted and premium
    left_white_shade = np.clip(252.0 - (dist ** 2) * 32.0, 212.0, 255.0)
    left_rgb = np.stack([left_white_shade, left_white_shade, np.clip(left_white_shade + 3.0, 0, 255)], axis=2)

    # Right side of medallion = Deep Cosmic Obsidian with Vibrant Living Prism Aurora Swirl!
    t_right = np.clip(0.10 + (0.65 - dy * 0.55) * 0.72 + dx * 0.25, 0.0, 1.0)
    swirl_rgb = sample_prism_palette(t_right)
    # Swirling aurora bands inside the right half
    band = 0.5 + 0.5 * np.sin((dx * 3.8 - dy * 4.4) * 1.9)
    right_rgb = np.array([10.0, 12.0, 24.0])[None, None, :] * (0.58 - 0.22 * band[:, :, None]) + swirl_rgb * (0.34 + 0.32 * band[:, :, None])

    # Crisp glowing Prism seam right along the transition boundary where White meets Color!
    seam = np.exp(-(((dx + 0.08 - dy * 0.22 + wave) / 0.085) ** 2))
    seam_rgb = sample_prism_palette(np.clip(0.5 - dy * 0.45, 0.0, 1.0))

    med_rgb = left_rgb * (1.0 - color_zone[:, :, None]) + right_rgb * color_zone[:, :, None]
    med_rgb = np.clip(med_rgb + seam[:, :, None] * (seam_rgb * 0.45 + 75.0), 0.0, 255.0)

    disc[:, :, :3] = med_rgb
    disc[:, :, 3] = in_disc * 255.0
    canvas = Image.alpha_composite(canvas, Image.fromarray(disc.astype(np.uint8), mode="RGBA"))

    # 3) OUTER MEDALLION RING: CRISP PURE BLACK & WHITE ON LEFT -> ELECTRIC PRISM CHROME ON RIGHT!
    ring = np.zeros((size, size, 4), dtype=np.float32)
    ring_band = np.clip(1.0 - np.abs(dist - 0.995) / 0.032, 0.0, 1.0)
    outer_blk = np.clip(1.0 - np.abs(dist - 1.028) / 0.018, 0.0, 1.0)

    ring_prism_mix = np.clip((dx + 0.18 - dy * 0.15) / 0.55, 0.0, 1.0)
    ring_col = sample_prism_palette(np.clip(0.50 - dy * 0.45 + dx * 0.22, 0.0, 1.0))
    bw_ring_col = np.array([250.0, 252.0, 255.0])[None, None, :]
    ring_rgb = bw_ring_col * (1.0 - ring_prism_mix[:, :, None]) + ring_col * ring_prism_mix[:, :, None]

    # Blend dark obsidian outer border + luminous white-to-prism main ring
    ring_total_a = np.clip(np.maximum(ring_band, outer_blk * 0.95), 0.0, 1.0)
    final_ring_rgb = np.where((ring_band >= outer_blk)[:, :, None], ring_rgb, np.array([8.0, 10.0, 16.0])[None, None, :])
    ring[:, :, :3] = final_ring_rgb
    ring[:, :, 3] = ring_total_a * 255.0
    canvas = Image.alpha_composite(canvas, Image.fromarray(ring.astype(np.uint8), mode="RGBA"))

    # 4) CHARITY'S EXACT ORIGINAL BLACK & WHITE C + INFINITY MARK (Transforming Left B&W -> Right Glowing Prism!)
    c_inf_raw = extract_original_c_infinity(target_w=int(size * 0.65))
    c_layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px_c = cx - c_inf_raw.width // 2 - int(size * 0.015)
    py_c = cy - c_inf_raw.height // 2 + int(size * 0.025)
    c_layer.paste(c_inf_raw, (px_c, py_c), c_inf_raw)

    c_arr = np.array(c_layer).astype(np.float32)
    c_alpha = c_arr[:, :, 3] / 255.0
    c_lum = c_arr[:, :, 0] / 255.0  # ~0.05 on black body, 1.0 on crisp white inner bevel

    # On the left side of the C+infinity: keep her EXACT pure Black & White original look!
    # On the right side of the C+infinity: ignite the strokes into glossy obsidian-to-prism neon chrome
    # with blazing electric cyan / magenta / gold rim highlights!
    c_color_mix = np.clip((dx + 0.06 - dy * 0.18 + wave * 0.6) / 0.36, 0.0, 1.0)
    c_prism = sample_prism_palette(np.clip(0.15 + (0.55 - dy * 0.55) * 0.6 + dx * 0.35, 0.0, 1.0))

    # Left B&W stroke: pure obsidian black (10,12,18) with crisp pure white inner accent
    bw_stroke = np.where(c_lum[:, :, None] > 0.5, np.array([255.0, 255.0, 255.0]), np.array([10.0, 12.0, 18.0]))
    # Right Awakened stroke: glowing prism chrome body + radiant white-prism inner streak!
    prism_stroke = np.where(
        c_lum[:, :, None] > 0.5,
        np.array([255.0, 255.0, 255.0]),
        c_prism * 0.88 + np.array([20.0, 22.0, 32.0]) * 0.12,
    )
    c_final_rgb = bw_stroke * (1.0 - c_color_mix[:, :, None]) + prism_stroke * c_color_mix[:, :, None]

    # Add a soft luminous prism glow directly behind the right side of the C+infinity strokes!
    c_glow_arr = np.zeros((size, size, 4), dtype=np.float32)
    c_glow_arr[:, :, :3] = c_prism
    c_glow_arr[:, :, 3] = c_alpha * c_color_mix * 215.0
    c_glow_img = Image.fromarray(c_glow_arr.astype(np.uint8), mode="RGBA").filter(ImageFilter.GaussianBlur(11))
    canvas = Image.alpha_composite(canvas, c_glow_img)

    # Subtle crisp drop shadow under C+infinity for dimensional depth
    c_shad_arr = np.zeros((size, size, 4), dtype=np.float32)
    c_shad_arr[:, :, 3] = c_alpha * 145.0
    c_shad_img = Image.fromarray(c_shad_arr.astype(np.uint8), mode="RGBA").filter(ImageFilter.GaussianBlur(5))
    canvas.alpha_composite(c_shad_img, (4, 6))

    c_final_img = Image.fromarray(np.dstack([np.clip(c_final_rgb, 0, 255), c_alpha * 255.0]).astype(np.uint8), mode="RGBA")
    canvas = Image.alpha_composite(canvas, c_final_img)

    # 5) FLOWING EMERGING COLOR RIBBONS (Honoring Charity's Red/Green/Cyan Swooshes + Signature Prism!)
    ribbons = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    rd = ImageDraw.Draw(ribbons)
    # 5 graceful crescent light trails sweeping outward from the C+infinity core — cleanly inside canvas margins!
    ribbon_specs = [
        ((0, 229, 255, 200), [(cx + 25, cy - 10), (cx + 175, cy - 135), (cx + 325, cy - 185), (cx + 388, cy - 135)], 11),
        ((157, 78, 221, 185), [(cx + 40, cy + 5), (cx + 195, cy - 75), (cx + 345, cy - 90), (cx + 405, cy - 22)], 10),
        ((255, 42, 133, 200), [(cx + 45, cy + 25), (cx + 210, cy - 15), (cx + 352, cy + 8), (cx + 402, cy + 82)], 11),
        ((250, 204, 21, 190), [(cx + 20, cy - 45), (cx + 145, cy - 210), (cx + 285, cy - 270), (cx + 345, cy - 232)], 8),
        ((74, 222, 128, 180), [(cx + 35, cy + 60), (cx + 195, cy + 72), (cx + 332, cy + 120), (cx + 382, cy + 175)], 8),
    ]
    for col, pts, width in ribbon_specs:
        # Smooth cubic Bezier curve interpolation with tapered stroke width!
        p0, p1, p2, p3 = [np.array(p, dtype=np.float32) for p in pts]
        steps = 48
        prev = None
        for i in range(steps + 1):
            t = i / steps
            pt = ((1 - t) ** 3) * p0 + 3 * ((1 - t) ** 2) * t * p1 + 3 * (1 - t) * (t ** 2) * p2 + (t ** 3) * p3
            if prev is not None:
                # Taper cleanly at both start and tip
                w_seg = max(1, int(round(width * math.sin(t * math.pi))))
                a_seg = int(col[3] * math.sin(t * math.pi))
                rd.line([(prev[0], prev[1]), (pt[0], pt[1])], fill=(col[0], col[1], col[2], a_seg), width=w_seg)
            prev = pt

    ribbons_glow = ribbons.filter(ImageFilter.GaussianBlur(8))
    canvas = Image.alpha_composite(canvas, ribbons_glow)
    canvas = Image.alpha_composite(canvas, ribbons.filter(ImageFilter.GaussianBlur(1.2)))

    # 6) THE SCULPTED RISING PHOENIX EMERGING RIGHT OUT OF THE C + INFINITY CORE!
    phoenix = extract_awakened_phoenix(target_size=int(size * 0.78))
    # Position so Phoenix neck rises directly from the C+infinity heart & soaring crown breaks out top-right!
    px_p = cx - phoenix.width // 2 + int(size * 0.055)
    py_p = cy - phoenix.height // 2 - int(size * 0.095)

    # Radiant Prism Ignition Glow right behind the Phoenix as it rises!
    p_arr = np.array(phoenix).astype(np.float32)
    p_glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    p_glow_box = np.zeros_like(p_arr)
    p_glow_box[:, :, :3] = p_arr[:, :, :3]
    p_glow_box[:, :, 3] = np.clip(p_arr[:, :, 3] * 0.85, 0, 255)
    p_glow.paste(Image.fromarray(p_glow_box.astype(np.uint8), mode="RGBA"), (px_p, py_p))
    p_glow = p_glow.filter(ImageFilter.GaussianBlur(18))
    canvas = Image.alpha_composite(canvas, p_glow)

    # Crisp dark depth shadow behind Phoenix so every sculpted feather lifts off the C+infinity!
    p_shad = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    p_shad_box = np.zeros_like(p_arr)
    p_shad_box[:, :, 3] = np.clip(p_arr[:, :, 3] * 0.82, 0, 255)
    p_shad.paste(Image.fromarray(p_shad_box.astype(np.uint8), mode="RGBA"), (px_p - 4, py_p + 7))
    p_shad = p_shad.filter(ImageFilter.GaussianBlur(7))
    canvas = Image.alpha_composite(canvas, p_shad)

    # Paste the crisp Awakened Rising Phoenix!
    canvas.alpha_composite(phoenix, (px_p, py_p))

    # 7) AWAKENING STARDUST & PRISM EMBERS LIFTING FROM THE PHOENIX CREST & RIGHT INFINITY LOOP
    sparks = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sparks)
    ember_specs = [
        (0.68, 0.14, 9, (250, 204, 21)),
        (0.75, 0.21, 7, (255, 42, 133)),
        (0.83, 0.28, 10, (0, 229, 255)),
        (0.56, 0.09, 8, (255, 255, 255)),
        (0.79, 0.39, 6, (250, 204, 21)),
        (0.88, 0.45, 8, (157, 78, 221)),
        (0.86, 0.62, 7, (74, 222, 128)),
        (0.76, 0.72, 6, (255, 42, 133)),
        (0.45, 0.15, 6, (0, 229, 255)),
        (0.63, 0.19, 5, (255, 255, 255)),
        (0.91, 0.34, 5, (250, 204, 21)),
        (0.81, 0.17, 5, (0, 229, 255)),
    ]
    for sx, sy, sr, scol in ember_specs:
        ex, ey = int(sx * size), int(sy * size)
        # Soft colored bloom
        sd.ellipse([ex - sr * 2, ey - sr * 2, ex + sr * 2, ey + sr * 2], fill=scol + (95,))
        # Crisp 4-point star sparkle
        sd.polygon([(ex, ey - sr * 2), (ex + sr // 2, ey - sr // 2), (ex + sr * 2, ey),
                    (ex + sr // 2, ey + sr // 2), (ex, ey + sr * 2), (ex - sr // 2, ey + sr // 2),
                    (ex - sr * 2, ey), (ex - sr // 2, ey - sr // 2)], fill=(255, 255, 255, 240))
    canvas = Image.alpha_composite(canvas, sparks.filter(ImageFilter.GaussianBlur(2.5)))
    canvas = Image.alpha_composite(canvas, sparks)

    return canvas


def draw_bw_to_prism_bar(draw, x1, y1, x2, y2, thickness=4):
    stops = [
        (0.00, (255, 255, 255)),
        (0.26, (235, 244, 255)),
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
        draw.line([(px, y1), (px, y1 + thickness - 1)], fill=col + (248,))


def draw_shadowed_text(canvas, x, y, text, font, fill=(255, 255, 255, 255), prism_rim=True):
    w, h = canvas.size
    shad = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shad)
    sd.text((x + 4, y + 6), text, font=font, fill=(0, 0, 0, 245))
    shad = shad.filter(ImageFilter.GaussianBlur(5.0))
    canvas.alpha_composite(shad)

    if prism_rim:
        rim = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        rd = ImageDraw.Draw(rim)
        rd.text((x - 1, y + 1), text, font=font, fill=(0, 229, 255, 110))
        rd.text((x + 2, y + 2), text, font=font, fill=(255, 42, 133, 95))
        rim = rim.filter(ImageFilter.GaussianBlur(3.0))
        canvas.alpha_composite(rim)

    d = ImageDraw.Draw(canvas)
    d.text((x + 2, y + 3), text, font=font, fill=(4, 6, 12, 245))
    d.text((x, y), text, font=font, fill=fill)


def build_all_logo_variants():
    print("Building Awakened Black&White -> Prism + Rising Phoenix Logo Suite...")
    emblem = build_awakened_emblem_layer(1024)

    # 1) Pure Transparent PNG (ready for overlays, merch, banners, trading cards!)
    out_trans = os.path.join(OUT_DIR, "03_awakened_logo_transparent_1024x1024.png")
    emblem.save(out_trans, optimize=True)
    print("Saved:", out_trans, round(os.path.getsize(out_trans) / 1024, 1), "KB")

    # 2) Dark Obsidian Medallion Avatar (1024x1024 — itch.io / YouTube / Twitch / Discord profile icon!)
    bg_dark = Image.new("RGBA", (1024, 1024), (5, 7, 14, 255))
    # Subtle B&W-to-Prism ambient backdrop inside square avatar
    atm = Image.new("RGBA", (1024, 1024), (0, 0, 0, 0))
    ad = ImageDraw.Draw(atm)
    ad.ellipse([-80, 120, 480, 920], fill=(255, 255, 255, 20))
    ad.ellipse([360, -80, 1060, 620], fill=(0, 229, 255, 42))
    ad.ellipse([480, 180, 1120, 920], fill=(255, 42, 133, 44))
    ad.ellipse([420, 420, 1020, 1080], fill=(250, 204, 21, 32))
    atm = atm.filter(ImageFilter.GaussianBlur(72))
    bg_dark = Image.alpha_composite(bg_dark, atm)
    bg_dark = Image.alpha_composite(bg_dark, emblem)
    out_dark = os.path.join(OUT_DIR, "01_awakened_logo_emblem_dark_1024x1024.png")
    bg_dark.convert("RGB").save(out_dark, optimize=True)
    print("Saved:", out_dark, round(os.path.getsize(out_dark) / 1024, 1), "KB")

    # 3) Full Brand Lockup (1024x1024 — Emblem + Drop-Shadow Title + Mission Tagline!)
    lockup = Image.new("RGBA", (1024, 1024), (5, 7, 14, 255))
    lockup = Image.alpha_composite(lockup, atm)
    em_small = emblem.resize((740, 740), Image.Resampling.LANCZOS)
    lockup.alpha_composite(em_small, ((1024 - 740) // 2, 24))

    d = ImageDraw.Draw(lockup)
    title = "Charity's 411 World"
    f_title = g.load_font(76, True)
    bb = d.textbbox((0, 0), title, font=f_title)
    tw = bb[2] - bb[0]
    draw_shadowed_text(lockup, (1024 - tw) // 2, 768, title, f_title, prism_rim=True)

    d = ImageDraw.Draw(lockup)
    draw_bw_to_prism_bar(d, 152, 868, 1024 - 152, 868, thickness=5)

    sub = "DIFFERENT THINKING" + DOT + "DISCOVERING TRUE ABILITIES"
    f_sub = g.load_font(25, True)
    bb2 = d.textbbox((0, 0), sub, font=f_sub)
    sw = bb2[2] - bb2[0]
    draw_shadowed_text(lockup, (1024 - sw) // 2, 892, sub, f_sub, fill=(236, 244, 255, 255), prism_rim=False)

    sub2 = "From Black & White to Living Color" + DOT + "Communication, Diversity & Togetherness"
    f_sub2 = g.load_font(18, False)
    bb3 = d.textbbox((0, 0), sub2, font=f_sub2)
    sw2 = bb3[2] - bb3[0]
    d.text(((1024 - sw2) // 2, 936), sub2, font=f_sub2, fill=(186, 206, 228, 235))

    out_lockup = os.path.join(OUT_DIR, "02_awakened_logo_full_lockup_1024x1024.png")
    lockup.convert("RGB").save(out_lockup, optimize=True)
    print("Saved:", out_lockup, round(os.path.getsize(out_lockup) / 1024, 1), "KB")

    return out_trans


if __name__ == "__main__":
    build_all_logo_variants()

"""Generate Charity's 411 World Signature Suite featuring her newest favorites:
1. Primary itch.io Creator Hub Banner (960x368):
   - Zelda-Inspired Adventure Charity (clean largest-component cutout)
   - Real Fiery Phoenix rising behind her + Flaree (Creative Projects) collector medallion
   - Original B&W C+Infinity Awakened Logo -> Living Prism colors emerging
   - Real 4K Dark Circuit Board texture (B&W left -> Prism right) + Co-Op Crew sweeping light trails
   - Official Business Packet brand phrase ("A World of Different Thinking") & Zelda slogans
2. Alternate Co-Op Streaming Crew Creator Banner (960x368):
   - Official Co-Op Streaming Crew (Charity, Alesa, LaTisha, Kenny) cleanly feathered into
     the dark circuit + sweeping prism trail stage with B&W->Prism Awakened Logo & drop shadow title
3. Animated Dark Circuit + B&W-to-Prism itch.io Page Background (< 2.4 MB GIF) + 1920x1080 Static PNG:
   - Built directly from Charity's 4K Vecteezy moving dark circuit board video frames
   - Monochrome silver circuits on the left wing, living Signature Prism on the right wing,
     calm dark obsidian center column for Neurodivergent/low-vision readability
4. Square 1024x1024 Zelda Charity + Awakened B&W->Prism Crest + Flaree Profile Emblem
"""

import math
import os
import shutil
import sys
from collections import deque

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))

import generate_itchio_graphics as g
import generate_awakened_logo as al
import generate_cinematic_avatar_banner as cab

ITCH_DIR = os.path.join(ROOT, "marketing_launch_kit", "itchio")
LOGO_DIR = os.path.join(ROOT, "marketing_launch_kit", "brand_logo_evolution")
DOCS_SHOWCASE = os.path.join(ROOT, "docs", "showcase")

MEDIA_DIR = (
    r"C:\Users\grice\.gemini\antigravity-acp\brain"
    r"\c3b412ca-880a-423c-b6c6-f55ab2c7d0f8\.system_generated\logs\media"
)
SCRATCH_CIRCUIT_DIR = (
    r"C:\Users\grice\.gemini\antigravity-acp\brain"
    r"\c3b412ca-880a-423c-b6c6-f55ab2c7d0f8\scratch\circuit_frames"
)

ZELDA_CHARITY_PATH = os.path.join(MEDIA_DIR, "step_2699_media_2.png")
COOP_CREW_PATH = os.path.join(MEDIA_DIR, "step_2699_media_4.png")
FLAREE_SHEET_PATH = os.path.join(MEDIA_DIR, "step_2699_media_5.png")
AWAKENED_LOGO_REAL_PHOENIX = os.path.join(
    LOGO_DIR, "05_awakened_logo_real_phoenix_transparent_1024x1024.png"
)
PHOENIX_REAL_PATH = (
    r"C:\Users\grice\My Drive\Business\Charity's 411 World\Business Assets"
    r"\Website\client\public\assets\Phoenix_Companion_3D_Source_v22.png"
)
VERSENARY_BOARD_SCREENSHOT = os.path.join(MEDIA_DIR, "step_2758_media_0.png")
DEPTHBOUND_BOX_ART = (
    r"C:\Users\grice\My Drive\Business\Charity's 411 World\Games"
    r"\Depthbound\Box Art\Copilot_20260618_131220.png"
)
SPACE_FRONTIER_ART = (
    r"C:\Users\grice\My Drive\Business\Charity's 411 World\Games"
    r"\Space Frontier\public\assets\space-frontier-icon.png"
)
GAME_PREVIEWS_DIR = os.path.join(ITCH_DIR, "game_previews")

# Signature Prism stops (B&W -> Cyan -> Violet -> Magenta -> Gold -> Kinetic Green)
PRISM_STOPS = [
    (0.00, (0, 229, 255)),     # Electric Cyan
    (0.28, (157, 78, 221)),    # Deep Violet
    (0.55, (255, 42, 133)),    # Neon Magenta
    (0.80, (250, 204, 21)),    # Solar Gold
    (1.00, (74, 222, 128)),    # Kinetic Green
]


def fit_cover_img(im, tw, th):
    """Resize and center-crop a PIL Image to exactly (tw, th) preserving aspect ratio."""
    sw, sh = im.size
    scale = max(tw / sw, th / sh)
    nw, nh = max(tw, int(round(sw * scale))), max(th, int(round(sh * scale)))
    resized = im.resize((nw, nh), Image.Resampling.LANCZOS)
    x0 = (nw - tw) // 2
    y0 = (nh - th) // 2
    return resized.crop((x0, y0, x0 + tw, y0 + th))


def sample_prism_rgb(t_arr):
    """Vectorized prism color sampling for t_arr in [0, 1]. Returns (..., 3) float32."""
    t = np.clip(t_arr, 0.0, 1.0)
    out = np.zeros(t.shape + (3,), dtype=np.float32)
    for i in range(len(PRISM_STOPS) - 1):
        t0, c0 = PRISM_STOPS[i]
        t1, c1 = PRISM_STOPS[i + 1]
        mask = (t >= t0) & (t <= t1) if i == len(PRISM_STOPS) - 2 else (t >= t0) & (t < t1)
        if np.any(mask):
            f = (t[mask] - t0) / max(1e-6, (t1 - t0))
            for ch in range(3):
                out[mask, ch] = c0[ch] * (1.0 - f) + c1[ch] * f
    return out


def keep_largest_component(binary_mask):
    """Keep only the largest 4-connected foreground component (drops detached text/lines)."""
    h, w = binary_mask.shape
    visited = np.zeros((h, w), dtype=bool)
    best_count = 0
    best_coords = None
    # Downsample check or pure BFS? At ~600x920 BFS in Python can be slow; use fast row-run union-find!
    parent = {}

    def find(a):
        while parent[a] != a:
            parent[a] = parent[parent[a]]
            a = parent[a]
        return a

    def union(a, b):
        ra, rb = find(a), find(b)
        if ra != rb:
            parent[rb] = ra

    # Run-length encoding per row for ultra-fast connected components in pure Python+NumPy
    runs = []  # list of (row, c0, c1, id)
    prev_row_runs = []
    next_id = 0
    for y in range(h):
        row = binary_mask[y]
        if not row.any():
            prev_row_runs = []
            continue
        padded = np.concatenate(([False], row, [False]))
        diffs = np.diff(padded.astype(np.int8))
        starts = np.where(diffs == 1)[0]
        ends = np.where(diffs == -1)[0] - 1
        cur_runs = []
        p_idx = 0
        for s, e in zip(starts, ends):
            rid = next_id
            next_id += 1
            parent[rid] = rid
            # Overlap with previous row runs
            while p_idx < len(prev_row_runs) and prev_row_runs[p_idx][1] < s:
                p_idx += 1
            j = p_idx
            while j < len(prev_row_runs) and prev_row_runs[j][0] <= e:
                union(rid, prev_row_runs[j][2])
                j += 1
            cur_runs.append((s, e, rid))
            runs.append((y, s, e, rid))
        prev_row_runs = cur_runs

    if not runs:
        return binary_mask

    counts = {}
    for y, s, e, rid in runs:
        r = find(rid)
        counts[r] = counts.get(r, 0) + (e - s + 1)

    largest_root = max(counts, key=counts.get)
    out = np.zeros((h, w), dtype=bool)
    for y, s, e, rid in runs:
        if find(rid) == largest_root:
            out[y, s : e + 1] = True
    return out


def extract_zelda_charity_cutout(upper_body_ratio=0.72):
    """Extract Zelda-inspired Adventure Charity cleanly from step_2699_media_2.png.
    Removes BOTH outer cream background AND all trapped interior cream paper pockets
    (between hair strands, cloak, arms, belt) while strictly protecting her white bodice
    and facial highlights, then applies alpha-decontamination to eliminate any white fringe
    on dark obsidian stages.
    """
    im = Image.open(ZELDA_CHARITY_PATH).convert("RGB")
    w_full, h_full = im.size  # 1086 x 1448
    crop_w = 612
    crop_h = int(h_full * upper_body_ratio)  # ~1042px
    sub = im.crop((10, 6, crop_w, crop_h))
    arr = np.array(sub, dtype=np.float32)
    h, w, _ = arr.shape

    # Warm cream paper backdrop ~ [248, 243, 237]
    bg_ref = np.array([248.0, 243.0, 237.0], dtype=np.float32)
    dist = np.sqrt(((arr - bg_ref) ** 2).sum(axis=2))

    # 1) Outer flood-fill on paper background (slightly wider threshold catches soft edges)
    bg_cand = dist < 29.0
    visited = np.zeros((h, w), dtype=bool)
    q = deque()
    for x in range(w):
        if bg_cand[0, x]:
            visited[0, x] = True
            q.append((0, x))
        if bg_cand[h - 1, x]:
            visited[h - 1, x] = True
            q.append((h - 1, x))
    for y in range(h):
        if bg_cand[y, 0]:
            visited[y, 0] = True
            q.append((y, 0))
        if bg_cand[y, w - 1]:
            visited[y, w - 1] = True
            q.append((y, w - 1))

    while q:
        cy, cx = q.popleft()
        for ny, nx in ((cy - 1, cx), (cy + 1, cx), (cy, cx - 1), (cy, cx + 1)):
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx] and bg_cand[ny, nx]:
                visited[ny, nx] = True
                q.append((ny, nx))

    # 2) Remove ALL trapped interior paper pockets (between hair locks, arms, cloak, belt!)
    # Strictly protect ONLY her actual face/eyes and white corset blouse interior!
    yy, xx = np.mgrid[0:h, 0:w]
    protect = np.zeros((h, w), dtype=bool)
    # Face/eyes/glasses interior ellipse
    protect |= (((xx - 325.0) / 52.0) ** 2 + ((yy - 156.0) / 56.0) ** 2) <= 1.0
    # Cream/white blouse & collar interior (x=250..380, y=235..445)
    protect |= (xx >= 250) & (xx <= 382) & (yy >= 232) & (yy <= 448)
    # White sleeve cuffs (left cuff around x=145..230, y=250..365; right sleeve around x=395..485, y=260..375)
    protect |= (xx >= 150) & (xx <= 232) & (yy >= 255) & (yy <= 368)
    protect |= (xx >= 396) & (xx <= 488) & (yy >= 262) & (yy <= 378)

    trapped_paper = (dist < 26.5) & (~visited) & (~protect)
    bg_total = visited | trapped_paper

    # Dilate background by 1px into ultra-soft paper fringe (dist < 42) so ZERO white rim remains
    bg_img = Image.fromarray((bg_total.astype(np.uint8) * 255), mode="L")
    bg_dil = np.array(bg_img.filter(ImageFilter.MaxFilter(3))) > 128
    fringe_cut = bg_dil & (dist < 46.0) & (~protect)
    bg_total = bg_total | fringe_cut

    fg = ~bg_total
    # Keep ONLY the largest connected foreground component (drops detached text & lines)
    fg = keep_largest_component(fg)

    # Smooth antialiased alpha + slight shrink to guarantee zero white fringe
    alpha_img = Image.fromarray((fg.astype(np.uint8) * 255), mode="L")
    alpha_soft = alpha_img.filter(ImageFilter.GaussianBlur(radius=0.9))
    a_np = np.array(alpha_soft, dtype=np.float32)
    a_np = np.clip((a_np - 42.0) * (255.0 / 195.0), 0.0, 255.0)

    # Gently dissolve bottom 65px into the obsidian stage
    fade_h = 65
    y_grad = np.linspace(1.0, 0.0, fade_h, dtype=np.float32)[:, None]
    a_np[h - fade_h : h, :] *= y_grad

    # Color decontamination on semi-transparent edges (reverses paper cream bleed!)
    rgb = arr.copy()
    a01 = a_np / 255.0
    edge = (a01 > 0.04) & (a01 < 0.96)
    if np.any(edge):
        for ch in range(3):
            # Unmix bg_ref from edge pixels and clamp cleanly
            unmixed = (rgb[:, :, ch] - (1.0 - a01) * bg_ref[ch] * 0.72) / np.maximum(0.32, a01)
            rgb[:, :, ch] = np.where(edge, np.clip(unmixed, 0.0, 255.0), rgb[:, :, ch])

    rgba = np.dstack([np.clip(rgb, 0, 255).astype(np.uint8), a_np.astype(np.uint8)])
    out = Image.fromarray(rgba, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop(bbox)
    return out


def extract_flaree_medallion(tile="creative", size=104):
    """Create a gleaming circular collector's medallion of Flaree The Phoenix (zero cutout fringes!)."""
    sheet = Image.open(FLAREE_SHEET_PATH).convert("RGBA")
    if tile == "creative":
        # Bottom-right Creative Projects tile (838..1203, 837..1129); Flaree + beret + brush centered right-of-easel
        crop = sheet.crop((868, 845, 1192, 1122))
    elif tile == "gaming":
        # Middle-left Gaming tile (24..404, 487..782)
        crop = sheet.crop((54, 492, 374, 774))
    else:
        crop = sheet.crop((868, 845, 1192, 1122))

    # Square cover-fit into inner circle
    pad = 10
    inner = size - pad * 2
    sq = fit_cover_img(crop.convert("RGB"), inner, inner).convert("RGBA")

    # Circular mask
    mask = Image.new("L", (inner, inner), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, inner - 1, inner - 1), fill=255)
    sq.putalpha(mask)

    # Outer glowing ember-to-prism collector ring
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    # Soft warm-gold / magenta outer halo
    halo = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.ellipse((2, 2, size - 3, size - 3), fill=(250, 180, 40, 120))
    halo = halo.filter(ImageFilter.GaussianBlur(radius=6))
    canvas = Image.alpha_composite(canvas, halo)

    # Prism gradient ring border
    ring = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    yy, xx = np.mgrid[0:size, 0:size]
    cx = cy = size / 2.0
    r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
    r_in = inner / 2.0 - 1.0
    r_out = inner / 2.0 + 3.5
    ang = (np.arctan2(yy - cy, xx - cx) + math.pi) / (2.0 * math.pi)
    prism = sample_prism_rgb(ang)
    ring_a = np.clip(1.0 - np.abs(r - (r_in + r_out) / 2.0) / 2.6, 0.0, 1.0)
    ring_rgba = np.dstack([prism.astype(np.uint8), (ring_a * 255).astype(np.uint8)])
    ring = Image.fromarray(ring_rgba, mode="RGBA")

    canvas.paste(sq, (pad, pad), sq)
    canvas = Image.alpha_composite(canvas, ring)
    return canvas


def build_dark_circuit_prism_backdrop(w, h, frame_idx=0, center_calm_width=0.0):
    """Build deep obsidian backdrop infused with Charity's real 4K dark circuit board,
    graded Monochrome B&W/Silver on the left -> Living Signature Prism on the right.
    """
    frame_path = os.path.join(SCRATCH_CIRCUIT_DIR, f"f_{frame_idx:02d}.png")
    base = Image.new("RGB", (w, h), (8, 7, 15))
    arr_base = np.array(base, dtype=np.float32)

    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    xn = xx / max(1.0, w - 1.0)
    yn = yy / max(1.0, h - 1.0)

    # Subtle obsidian vignette + left monochrome steel mist -> right prism aurora mist
    # Left B&W silver sheen
    left_mist = np.exp(-(((xn - 0.14) / 0.24) ** 2 + ((yn - 0.45) / 0.55) ** 2))
    arr_base[:, :, 0] += left_mist * 16.0
    arr_base[:, :, 1] += left_mist * 18.0
    arr_base[:, :, 2] += left_mist * 22.0

    # Right Signature Prism atmospheric bloom (Cyan -> Violet -> Magenta -> Warm Gold)
    prism_t = np.clip((xn - 0.35) * 0.9 + (yn - 0.15) * 0.35, 0.0, 1.0)
    prism_col = sample_prism_rgb(prism_t)
    right_glow = np.exp(-(((xn - 0.78) / 0.34) ** 2 + ((yn - 0.48) / 0.52) ** 2))
    arr_base += prism_col * (right_glow[:, :, None] * 0.22)

    # Infuse Charity's real dark moving circuit board frame
    if os.path.exists(frame_path):
        cf = Image.open(frame_path).convert("RGB")
        cf = fit_cover_img(cf, w, h)
        cf_np = np.array(cf, dtype=np.float32)
        # Extract luminance/circuit trace energy (normalize contrast gently)
        lum = (0.299 * cf_np[:, :, 0] + 0.587 * cf_np[:, :, 1] + 0.114 * cf_np[:, :, 2]) / 255.0
        # Emphasize circuit traces cleanly without noise
        trace = np.clip((lum - 0.08) * 2.1, 0.0, 1.0) ** 1.15

        # Transition factor from Monochrome B&W (left, 0.0) -> Living Prism (right, 1.0)
        color_mix = np.clip((xn - 0.22) / 0.48, 0.0, 1.0)
        color_mix = color_mix * color_mix * (3.0 - 2.0 * color_mix)  # smoothstep

        mono_rgb = np.stack([trace * 195.0, trace * 205.0, trace * 220.0], axis=-1)
        prism_trace_rgb = prism_col * (trace[:, :, None] * 1.12)
        blended_trace = mono_rgb * (1.0 - color_mix[:, :, None]) + prism_trace_rgb * color_mix[:, :, None]

        # Optional calm dark center veil for itch.io full-page backgrounds
        if center_calm_width > 0.0:
            # Dist from center x=0.5; smooth mask = 0.14 inside center column, 0.62 on outer wings
            dx = np.abs(xn - 0.5)
            half_c = center_calm_width / 2.0
            wing = np.clip((dx - half_c * 0.72) / max(0.05, half_c * 0.55), 0.0, 1.0)
            wing = wing * wing * (3.0 - 2.0 * wing)
            intensity = 0.09 + 0.44 * wing
            # Also calm down right_glow in the center reading lane
            arr_base *= (0.58 + 0.42 * wing[:, :, None])
        else:
            # Banner mode: subtle textured dark circuit across canvas, slightly brighter behind right hero
            intensity = 0.28 + 0.16 * color_mix

        arr_base = arr_base + blended_trace * intensity[:, :, None]

    # Soft vignette around outer edges
    vig = 1.0 - 0.28 * (((xn - 0.5) * 1.35) ** 2 + ((yn - 0.5) * 1.35) ** 2)
    arr_base *= np.clip(vig, 0.65, 1.0)[:, :, None]

    return Image.fromarray(np.clip(arr_base, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")


def draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.88, y_top_anchor=0.08):
    """Draw sweeping Co-Op Crew inspired luminous B&W -> Prism light trails across the canvas."""
    w, h = canvas.size
    ribbon_layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(ribbon_layer)

    def bezier_pts(p0, p1, p2, p3, steps=90):
        pts = []
        for i in range(steps + 1):
            t = i / steps
            u = 1.0 - t
            x = u**3 * p0[0] + 3 * u**2 * t * p1[0] + 3 * u * t**2 * p2[0] + t**3 * p3[0]
            y = u**3 * p0[1] + 3 * u**2 * t * p1[1] + 3 * u * t**2 * p2[1] + t**3 * p3[1]
            pts.append((x, y, t))
        return pts

    # Sweeping lower energy trails (pure white/silver left -> blooming into cyan/magenta/gold right!)
    curves = [
        # (p0, p1, p2, p3, base_width, alpha_scale)
        (
            (-20, h * (y_bottom_anchor + 0.06)),
            (w * 0.26, h * (y_bottom_anchor - 0.05)),
            (w * 0.64, h * (y_bottom_anchor + 0.08)),
            (w + 20, h * (y_bottom_anchor - 0.18)),
            4.5,
            1.0,
        ),
        (
            (-10, h * (y_bottom_anchor + 0.11)),
            (w * 0.30, h * (y_bottom_anchor + 0.01)),
            (w * 0.68, h * (y_bottom_anchor + 0.12)),
            (w + 20, h * (y_bottom_anchor - 0.08)),
            2.6,
            0.85,
        ),
        # Upper subtle sweeping arc echoing the Co-Op Crew header swoosh
        (
            (-20, h * (y_top_anchor + 0.04)),
            (w * 0.32, h * (y_top_anchor - 0.06)),
            (w * 0.68, h * (y_top_anchor + 0.09)),
            (w + 20, h * (y_top_anchor - 0.02)),
            2.4,
            0.70,
        ),
    ]

    glow_layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gdraw = ImageDraw.Draw(glow_layer)

    for p0, p1, p2, p3, bw, ascale in curves:
        pts = bezier_pts(p0, p1, p2, p3, steps=96)
        for i in range(len(pts) - 1):
            x0, y0, t0 = pts[i]
            x1, y1, t1 = pts[i + 1]
            tm = 0.5 * (t0 + t1)
            # Left third monochrome crisp white-silver -> smooth transition to Signature Prism!
            cmix = max(0.0, min(1.0, (tm - 0.18) / 0.42))
            pc = sample_prism_rgb(np.array([tm]))[0]
            r = int(235 * (1 - cmix) + pc[0] * cmix)
            gr = int(240 * (1 - cmix) + pc[1] * cmix)
            b = int(250 * (1 - cmix) + pc[2] * cmix)
            # Outer neon glow stroke
            gdraw.line([(x0, y0), (x1, y1)], fill=(r, gr, b, int(115 * ascale)), width=int(bw * 3.0))
            # Crisp bright core
            draw.line([(x0, y0), (x1, y1)], fill=(min(255, r + 40), min(255, gr + 40), min(255, b + 40), int(210 * ascale)), width=max(1, int(bw)))

    glow_layer = glow_layer.filter(ImageFilter.GaussianBlur(radius=6))
    out = Image.alpha_composite(canvas, glow_layer)
    out = Image.alpha_composite(out, ribbon_layer)
    return out


def draw_star_sparkles(canvas, coords_and_colors):
    """Add crisp subtle 4-point star sparkles (matching Zelda & Celestial art feel)."""
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for x, y, r, col in coords_and_colors:
        d.line([(x - r, y), (x + r, y)], fill=col, width=1)
        d.line([(x, y - r), (x, y + r)], fill=col, width=1)
        d.ellipse((x - 1.5, y - 1.5, x + 1.5, y + 1.5), fill=(255, 255, 255, col[3]))
    return Image.alpha_composite(canvas, layer)


def draw_crisp_pill(canvas, x, y, text, font, border_col, text_col=(246, 248, 255)):
    """Draw a sleek translucent obsidian pill with a crisp colored rim and zero visual clutter."""
    d = ImageDraw.Draw(canvas)
    tb = d.textbbox((0, 0), text, font=font)
    tw, th = tb[2] - tb[0], tb[3] - tb[1]
    pad_x, pad_y = 11, 5
    pw = tw + pad_x * 2
    ph = th + pad_y * 2 + 2
    rect = (x, y, x + pw, y + ph)
    d.rounded_rectangle(rect, radius=ph // 2, fill=(14, 13, 24, 215), outline=border_col + (210,), width=1)
    d.text((x + pad_x - tb[0], y + pad_y - tb[1]), text, font=font, fill=text_col + (255,))
    return pw, ph


def composite_crew_stage_backdrop(canvas, target_w=585, x_right_pad=0, brightness=0.68, blur_r=0.9):
    """Composite the full Co-Op Streaming Crew (cropped cleanly to upper portraits y=118..605,
    omitting header and lower character-sheet sections) as an illuminated stage behind Charity!
    """
    W, H = canvas.size
    crew = Image.open(COOP_CREW_PATH).convert("RGB")
    crew_crop = crew.crop((14, 118, 1658, 605))
    target_h = int(crew_crop.height * (target_w / crew_crop.width))
    # Scale to comfortably fill vertical stage height (~275px) while preserving aspect ratio
    min_h = 250
    if target_h < min_h:
        target_h = min_h
        target_w = int(crew_crop.width * (target_h / crew_crop.height))
    crew_r = crew_crop.resize((target_w, target_h), Image.Resampling.LANCZOS)
    if crew_r.width > 590:
        # Center-crop horizontally to 590px so all 4 crew faces stay bold and unclipped
        x0 = (crew_r.width - 590) // 2
        crew_r = crew_r.crop((x0, 0, x0 + 590, target_h))
    if blur_r > 0:
        crew_r = crew_r.filter(ImageFilter.GaussianBlur(radius=blur_r))
    crew_r = ImageEnhance.Brightness(crew_r).enhance(brightness)
    crew_r = ImageEnhance.Contrast(crew_r).enhance(1.06).convert("RGBA")

    cw, ch = crew_r.size
    yy, xx = np.mgrid[0:ch, 0:cw].astype(np.float32)
    left_f = np.clip(xx / 115.0, 0.0, 1.0)
    right_f = np.clip((cw - 1 - xx) / 22.0, 0.0, 1.0)
    top_f = np.clip(yy / 28.0, 0.0, 1.0)
    bot_f = np.clip((ch - 1 - yy) / 42.0, 0.0, 1.0)
    mask = (left_f * right_f * top_f * bot_f) ** 0.9
    crew_r.putalpha(Image.fromarray((mask * 238).astype(np.uint8), mode="L"))

    cx = W - cw - x_right_pad
    cy = (H - ch) // 2 + 2
    out = canvas.copy()
    out.alpha_composite(crew_r, (cx, cy))
    return out


def generate_primary_zelda_banner():
    """1. Primary Creator Hub Banner (960x368):
    Spotless transparent Zelda-Inspired Adventure Charity standing proudly in front of her
    full Co-Op Streaming Crew illuminated stage + Awakened B&W->Prism C+Infinity Logo + Flaree!
    """
    W, H = 960, 368
    canvas = build_dark_circuit_prism_backdrop(W, H, frame_idx=4, center_calm_width=0.0)

    # Full Co-Op Streaming Crew glowing behind her like a concert/gaming stage!
    canvas = composite_crew_stage_backdrop(canvas, target_w=580, x_right_pad=0, brightness=0.66, blur_r=0.9)

    # Sweeping luminous prism light trails uniting the B&W left & Crew stage right
    canvas = draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.91, y_top_anchor=0.07)

    # Hero Zelda-Inspired Adventure Charity (100% blotch-free transparent cutout in front of the Crew stage!)
    zelda = extract_zelda_charity_cutout(upper_body_ratio=0.72)
    # Also export standalone spotless transparent PNG for Charity to reuse in OBS/Canva/YouTube!
    zelda_export_path = os.path.join(LOGO_DIR, "07_zelda_charity_clean_transparent.png")
    zelda.save(zelda_export_path, "PNG", optimize=True)

    z_h = 362
    z_w = int(zelda.width * (z_h / zelda.height))
    zelda_resized = zelda.resize((z_w, z_h), Image.Resampling.LANCZOS)

    # Crisp cinematic depth shadow + subtle cyan/gold edge rim behind Zelda Charity so she pops cleanly in front of the Crew stage!
    zx = 602
    zy = 6
    z_alpha = zelda_resized.split()[3]

    # Deep dark drop-shadow behind her silhouette (gives true foreground-vs-stage depth!)
    z_shadow = Image.new("RGBA", zelda_resized.size, (4, 3, 10, 230))
    z_shadow.putalpha(z_alpha)
    z_shadow = z_shadow.filter(ImageFilter.GaussianBlur(radius=11))
    canvas.alpha_composite(z_shadow, (zx - 6, zy + 4))
    canvas.alpha_composite(z_shadow, (zx + 6, zy + 4))

    # Subtle cyan-violet rim light tight to her silhouette (zero bright white blotch!)
    z_rim = Image.new("RGBA", zelda_resized.size, (0, 229, 255, 95))
    z_rim.putalpha(z_alpha)
    z_rim = z_rim.filter(ImageFilter.GaussianBlur(radius=5))
    canvas.alpha_composite(z_rim, (zx - 2, zy))

    canvas.alpha_composite(zelda_resized, (zx, zy))

    # Adorable Flaree (Creative Projects) Collector Medallion perched cleanly in bottom-right!
    flaree_med = extract_flaree_medallion(tile="creative", size=88)
    canvas.alpha_composite(flaree_med, (W - 100, H - 98))

    # Subtle dark scrim on left text lane for effortless low-vision readability
    sarr = np.zeros((H, W, 4), dtype=np.uint8)
    xx = np.linspace(0.0, 1.0, W)[None, :]
    left_mask = np.clip((0.62 - xx) / 0.18, 0.0, 1.0)
    sarr[:, :, 0] = 8
    sarr[:, :, 1] = 7
    sarr[:, :, 2] = 15
    sarr[:, :, 3] = (left_mask * 150).astype(np.uint8)
    canvas = Image.alpha_composite(canvas, Image.fromarray(sarr, mode="RGBA"))

    # --- LEFT HERO IDENTITY BLOCK (x = 26..585) ---
    f_eyebrow = g.load_font(12, bold=True)
    f_title = g.load_font(44, bold=True)
    f_tagline_fit = g.load_font(14, bold=True)
    f_mission = g.load_font(14, bold=False)
    f_pill = g.load_font(12, bold=True)

    # 1) Top Eyebrow Badge — Official Business Packet Brand Phrase
    draw_crisp_pill(
        canvas,
        28,
        22,
        "A WORLD OF DIFFERENT THINKING",
        f_eyebrow,
        border_col=(0, 229, 255),
        text_col=(218, 248, 255),
    )

    # 2) Awakened Original B&W C+Infinity -> Living Color + Real Phoenix Logo Emblem
    if os.path.exists(AWAKENED_LOGO_REAL_PHOENIX):
        logo = Image.open(AWAKENED_LOGO_REAL_PHOENIX).convert("RGBA")
        lb = logo.getbbox()
        if lb:
            logo = logo.crop(lb)
        logo_size = 104
        logo.thumbnail((logo_size, logo_size), Image.Resampling.LANCZOS)
        eh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(eh).ellipse((18, 56, 138, 176), fill=(157, 78, 221, 75))
        eh = eh.filter(ImageFilter.GaussianBlur(radius=16))
        canvas = Image.alpha_composite(canvas, eh)
        canvas.alpha_composite(logo, (26, 62 + (logo_size - logo.height) // 2))

    # 3) Hero Title with Layered Deep Drop Shadow + Crisp Rim Glow
    title_x = 138
    title_y = 66
    cab.draw_hero_title_shadow(canvas, title_x, title_y, "Charity's 411 World", f_title)

    # 4) Adventure Tagline straight from her favorite Zelda sheet!
    d = ImageDraw.Draw(canvas)
    tagline = "Adventure \u2022 Create \u2022 Connect  |  Same World, Brighter Stories"
    d.text((title_x + 1, 127), tagline, font=f_tagline_fit, fill=(4, 4, 10, 235))
    d.text((title_x, 126), tagline, font=f_tagline_fit, fill=(250, 214, 92, 255))

    # 5) Sleek B&W -> Prism Divider Rule
    rule_y = 160
    for rx in range(28, 568):
        t = (rx - 28) / 540.0
        if t < 0.28:
            c = (235, 240, 248, 220)
        else:
            pc = sample_prism_rgb(np.array([(t - 0.28) / 0.72]))[0]
            c = (int(pc[0]), int(pc[1]), int(pc[2]), 235)
        d.line([(rx, rule_y), (rx, rule_y + 2)], fill=c)

    # 6) Heartfelt Mission Copy (Two crisp, high-contrast lines)
    m1 = "Bridging communication, diversity & togetherness \u2014 online and in person."
    m2 = "Helping neurodivergent & different thinkers discover their special powers."
    d.text((29, 179), m1, font=f_mission, fill=(4, 4, 10, 230))
    d.text((28, 178), m1, font=f_mission, fill=(242, 245, 255, 255))
    d.text((29, 203), m2, font=f_mission, fill=(4, 4, 10, 230))
    d.text((28, 202), m2, font=f_mission, fill=(208, 222, 246, 255))

    # 7) Clean Creator Pillar Pills (trade-name-safe across VERSENARY/VERSENARIES & Depthbound!)
    pillars = [
        ("Games & Apps", (0, 229, 255)),
        ("P.I.C.K.Y. Planner", (168, 85, 247)),
        ("Tabletop & Card RPGs", (255, 42, 133)),
        ("Characters & IP", (250, 204, 21)),
    ]
    px = 28
    py = 246
    for label, col in pillars:
        pw, _ = draw_crisp_pill(canvas, px, py, label, f_pill, border_col=col)
        px += pw + 10

    # 8) Bottom-left B&W -> Color Origin Accent Note + Official Hub URL
    f_foot = g.load_font(12, bold=True)
    foot_txt = "From Black & White into Living Color  \u2022  charitys411world.itch.io"
    d.text((29, 319), foot_txt, font=f_foot, fill=(4, 4, 10, 230))
    d.text((28, 318), foot_txt, font=f_foot, fill=(185, 202, 232, 245))

    # Subtle 4-point starlight sparkles
    canvas = draw_star_sparkles(
        canvas,
        [
            (552, 44, 7, (255, 245, 210, 220)),
            (580, 128, 5, (0, 229, 255, 210)),
            (922, 42, 6, (250, 204, 21, 220)),
            (468, 32, 5, (255, 255, 255, 200)),
        ],
    )

    out = canvas.convert("RGB")
    out_path = os.path.join(ITCH_DIR, "09_itchio_creator_studio_banner_960x368.png")
    out.save(out_path, "PNG", optimize=True)
    os.makedirs(DOCS_SHOWCASE, exist_ok=True)
    shutil.copy2(out_path, os.path.join(DOCS_SHOWCASE, "creator_universe_banner.png"))
    return out_path, zelda_resized.size


def generate_coop_crew_banner():
    """2. Alternate Co-Op Streaming Crew Gaming Banner (960x368) — clean upper portraits only!"""
    W, H = 960, 368
    canvas = build_dark_circuit_prism_backdrop(W, H, frame_idx=8, center_calm_width=0.0)

    # Crop Co-Op Crew cleanly to upper portraits (y=118..595) — ZERO header and ZERO bottom sheet parts!
    crew = Image.open(COOP_CREW_PATH).convert("RGB")
    crew_crop = crew.crop((14, 118, 1658, 595))
    target_w = 550
    target_h = int(crew_crop.height * (target_w / crew_crop.width))
    crew_resized = crew_crop.resize((target_w, target_h), Image.Resampling.LANCZOS).convert("RGBA")

    # Soft feathered mask on all 4 edges so the obsidian Crew melts seamlessly into our backdrop!
    cw, ch = crew_resized.size
    yy, xx = np.mgrid[0:ch, 0:cw].astype(np.float32)
    left_f = np.clip(xx / 62.0, 0.0, 1.0)
    right_f = np.clip((cw - 1 - xx) / 24.0, 0.0, 1.0)
    top_f = np.clip(yy / 22.0, 0.0, 1.0)
    bot_f = np.clip((ch - 1 - yy) / 36.0, 0.0, 1.0)
    mask = (left_f * right_f * top_f * bot_f) ** 0.85
    crew_resized.putalpha(Image.fromarray((mask * 255).astype(np.uint8), mode="L"))

    cx = W - cw - 6
    cy = (H - ch) // 2 + 2
    canvas.alpha_composite(crew_resized, (cx, cy))

    # Sweeping prism trails over top and bottom tying both halves together
    canvas = draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.91, y_top_anchor=0.07)

    # Left identity scrim
    sarr = np.zeros((H, W, 4), dtype=np.uint8)
    xx_w = np.linspace(0.0, 1.0, W)[None, :]
    lmask = np.clip((0.50 - xx_w) / 0.14, 0.0, 1.0)
    sarr[:, :, :3] = [8, 7, 15]
    sarr[:, :, 3] = (lmask * 135).astype(np.uint8)
    canvas = Image.alpha_composite(canvas, Image.fromarray(sarr, mode="RGBA"))

    f_eyebrow = g.load_font(12, bold=True)
    f_title = g.load_font(36, bold=True)
    f_sub = g.load_font(15, bold=True)
    f_body = g.load_font(13, bold=False)
    f_pill = g.load_font(11, bold=True)

    draw_crisp_pill(
        canvas,
        24,
        24,
        "A WORLD OF DIFFERENT THINKING",
        f_eyebrow,
        border_col=(255, 130, 45),
        text_col=(255, 232, 200),
    )

    if os.path.exists(AWAKENED_LOGO_REAL_PHOENIX):
        logo = Image.open(AWAKENED_LOGO_REAL_PHOENIX).convert("RGBA")
        lb = logo.getbbox()
        if lb:
            logo = logo.crop(lb)
        logo.thumbnail((84, 84), Image.Resampling.LANCZOS)
        canvas.alpha_composite(logo, (24, 62))

    cab.draw_hero_title_shadow(canvas, 116, 62, "Charity's 411", f_title)
    cab.draw_hero_title_shadow(canvas, 116, 102, "World", f_title)

    d = ImageDraw.Draw(canvas)
    sub = "Co-Op Streaming Crew & Creator Studio"
    d.text((25, 162), sub, font=f_sub, fill=(4, 4, 10, 235))
    d.text((24, 161), sub, font=f_sub, fill=(0, 229, 255, 255))

    b1 = "Diversity with togetherness \u2014 gaming, apps,"
    b2 = "planners, board games & brighter stories."
    d.text((25, 193), b1, font=f_body, fill=(4, 4, 10, 230))
    d.text((24, 192), b1, font=f_body, fill=(238, 242, 252, 255))
    d.text((25, 214), b2, font=f_body, fill=(4, 4, 10, 230))
    d.text((24, 213), b2, font=f_body, fill=(208, 222, 245, 255))

    px = 24
    py = 252
    for label, col in [
        ("Games & Apps", (0, 229, 255)),
        ("P.I.C.K.Y.", (168, 85, 247)),
        ("Card RPGs", (255, 42, 133)),
        ("Co-Op Streams", (250, 204, 21)),
    ]:
        pw, _ = draw_crisp_pill(canvas, px, py, label, f_pill, border_col=col)
        px += pw + 8

    f_foot = g.load_font(12, bold=True)
    foot = "Adventure \u2022 Create \u2022 Connect  \u2022  charitys411world.itch.io"
    d.text((25, 319), foot, font=f_foot, fill=(4, 4, 10, 230))
    d.text((24, 318), foot, font=f_foot, fill=(185, 202, 232, 245))

    out_path = os.path.join(ITCH_DIR, "12_itchio_creator_banner_coop_crew_960x368.png")
    canvas.convert("RGB").save(out_path, "PNG", optimize=True)
    return out_path


def generate_dark_circuit_prism_backgrounds():
    """3. Generate Static (1920x1080 PNG) + Animated (< 2.4 MB GIF) Dark Circuit B&W->Prism backgrounds
    from Charity's actual 4K Vecteezy moving dark circuit board video frames!
    """
    # A) High-res 1920x1080 static PNG
    static_img = build_dark_circuit_prism_backdrop(1920, 1080, frame_idx=4, center_calm_width=0.52)
    static_path = os.path.join(ITCH_DIR, "14_itchio_bg_dark_circuit_prism_static_1920x1080.png")
    static_img.convert("RGB").save(static_path, "PNG", optimize=True)

    # B) Calm, sensory-safe smooth ping-pong GIF (< 2.4 MB) at 800x450 for itch.io (3 MB limit)
    gw, gh = 800, 450
    avail = sorted(
        f for f in os.listdir(SCRATCH_CIRCUIT_DIR) if f.startswith("f_") and f.endswith(".png")
    )
    # Use 8 evenly spaced frames forward + reverse (14 total frames, 180ms/frame = ~2.5s calm slow breathing pulse)
    idxs = [0, 2, 4, 6, 8, 10, 12, 14]
    idxs = [i for i in idxs if i < len(avail)]
    loop_idxs = idxs + list(reversed(idxs[1:-1]))

    frames_rgb = []
    for k, fi in enumerate(loop_idxs):
        im = build_dark_circuit_prism_backdrop(gw, gh, frame_idx=fi, center_calm_width=0.52).convert("RGB")
        # Gentle breathing luminosity modulation on prism wing for extra smoothness
        phase = 0.5 - 0.5 * math.cos(2.0 * math.pi * k / max(1, len(loop_idxs)))
        enh = ImageEnhance.Brightness(im).enhance(0.96 + 0.08 * phase)
        frames_rgb.append(enh)

    # Build a single shared 80-color palette from the middle frame so there's ZERO palette flicker & <2MB size
    ref_pal = frames_rgb[len(frames_rgb) // 2].quantize(colors=80, method=Image.Quantize.MEDIANCUT)
    pal_frames = [f.quantize(palette=ref_pal, dither=Image.Dither.FLOYDSTEINBERG) for f in frames_rgb]

    gif_path = os.path.join(ITCH_DIR, "13_itchio_bg_dark_circuit_prism_animated.gif")
    pal_frames[0].save(
        gif_path,
        save_all=True,
        append_images=pal_frames[1:],
        duration=180,
        loop=0,
        optimize=True,
    )
    return static_path, gif_path


def generate_zelda_flaree_profile_emblem():
    """4. Square 1024x1024 Creator Profile Emblem: Zelda Charity + Flaree + Awakened B&W->Prism Crest."""
    S = 1024
    canvas = build_dark_circuit_prism_backdrop(S, S, frame_idx=6, center_calm_width=0.0)
    canvas = draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.88, y_top_anchor=0.10)

    # Radiant halo behind portrait
    halo = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.ellipse((140, 80, 884, 824), fill=(0, 210, 255, 52))
    hd.ellipse((230, 150, 840, 790), fill=(168, 85, 247, 50))
    hd.ellipse((310, 120, 820, 620), fill=(250, 190, 50, 40))
    halo = halo.filter(ImageFilter.GaussianBlur(radius=48))
    canvas = Image.alpha_composite(canvas, halo)

    # Real Fiery Phoenix rising behind right shoulder
    if os.path.exists(PHOENIX_REAL_PATH):
        phx = cab.cutout_phoenix_companion(target_h=560, flip_h=False)
        phx_w, phx_h = phx.size
        canvas.alpha_composite(phx, (S - phx_w + 40, 36))

    # Zelda-Inspired Adventure Charity centered proudly
    zelda = extract_zelda_charity_cutout(upper_body_ratio=0.68)
    z_h = 910
    z_w = int(zelda.width * (z_h / zelda.height))
    zelda_r = zelda.resize((z_w, z_h), Image.Resampling.LANCZOS)
    zx = (S - z_w) // 2 - 42
    zy = 58
    canvas.alpha_composite(zelda_r, (zx, zy))

    # Awakened B&W -> Living Color C+Infinity Crest in top-left corner
    if os.path.exists(AWAKENED_LOGO_REAL_PHOENIX):
        logo = Image.open(AWAKENED_LOGO_REAL_PHOENIX).convert("RGBA")
        lb = logo.getbbox()
        if lb:
            logo = logo.crop(lb)
        logo.thumbnail((220, 220), Image.Resampling.LANCZOS)
        canvas.alpha_composite(logo, (42, 42))

    # Flaree Collector Medallion in bottom-right corner
    flaree_med = extract_flaree_medallion(tile="creative", size=220)
    canvas.alpha_composite(flaree_med, (S - 252, S - 256))

    # Bottom clean title lockup scrim
    sarr = np.zeros((S, S, 4), dtype=np.uint8)
    yy = np.linspace(0.0, 1.0, S)[:, None]
    bmask = np.clip((yy - 0.72) / 0.22, 0.0, 1.0)
    sarr[:, :, :3] = [8, 7, 15]
    sarr[:, :, 3] = (bmask * 215).astype(np.uint8)
    canvas = Image.alpha_composite(canvas, Image.fromarray(sarr, mode="RGBA"))

    f_t = g.load_font(60, bold=True)
    f_s = g.load_font(22, bold=True)
    cab.draw_hero_title_shadow(canvas, 50, S - 146, "Charity's 411 World", f_t)
    d = ImageDraw.Draw(canvas)
    d.text((52, S - 74), "A World of Different Thinking  \u2022  Adventure \u2022 Create \u2022 Connect", font=f_s, fill=(250, 214, 92, 255))

    out_path = os.path.join(LOGO_DIR, "06_zelda_charity_and_flaree_awakened_1024x1024.png")
    canvas.convert("RGB").save(out_path, "PNG", optimize=True)
    return out_path


def make_widescreen_game_card(src_img, tw=800, th=500, mode="contain_glow", accent=(0, 229, 255)):
    """Frame a square or 3:2 game artwork cleanly into a crisp 16:10 widescreen preview card."""
    if mode == "cover":
        card = fit_cover_img(src_img.convert("RGB"), tw, th).convert("RGBA")
    else:
        # Blurred deep cosmic wing backdrop + full uncropped glowing board/cover centered cleanly!
        bg = fit_cover_img(src_img.convert("RGB"), tw, th).filter(ImageFilter.GaussianBlur(radius=22))
        bg = ImageEnhance.Brightness(bg).enhance(0.36).convert("RGBA")
        # Subtle obsidian tint
        veil = Image.new("RGBA", (tw, th), (8, 7, 16, 110))
        card = Image.alpha_composite(bg, veil)
        # Fit uncropped artwork with clean vertical breathing room
        pad = 18
        inner_h = th - pad * 2
        inner_w = int(round(src_img.width * (inner_h / src_img.height)))
        if inner_w > tw - pad * 2:
            inner_w = tw - pad * 2
            inner_h = int(round(src_img.height * (inner_w / src_img.width)))
        fg = src_img.convert("RGB").resize((inner_w, inner_h), Image.Resampling.LANCZOS).convert("RGBA")
        # Round corners of inset artwork cleanly
        rmask = Image.new("L", (inner_w, inner_h), 0)
        ImageDraw.Draw(rmask).rounded_rectangle((0, 0, inner_w - 1, inner_h - 1), radius=16, fill=255)
        fg.putalpha(rmask)
        fx = (tw - inner_w) // 2
        fy = (th - inner_h) // 2
        # Soft drop glow behind inset artwork
        glow = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
        ImageDraw.Draw(glow).rounded_rectangle(
            (fx - 4, fy - 4, fx + inner_w + 4, fy + inner_h + 4),
            radius=18,
            fill=accent + (115,),
        )
        glow = glow.filter(ImageFilter.GaussianBlur(radius=10))
        card = Image.alpha_composite(card, glow)
        card.alpha_composite(fg, (fx, fy))
        # Crisp subtle rim around inset artwork
        d = ImageDraw.Draw(card)
        d.rounded_rectangle(
            (fx, fy, fx + inner_w - 1, fy + inner_h - 1),
            radius=16,
            outline=accent + (190,),
            width=2,
        )
    return card.convert("RGB")


def make_space_frontier_card(src_img, tw=800, th=500):
    """Build a cohesive cosmic starfield + nebula + orbital star-chart backdrop for Space Frontier
    with the rounded-icon white corners 100% removed so ZERO white appears anywhere!
    """
    # 1) Strip the 4 white rounded-icon corners from space-frontier-icon.png cleanly
    rgb = np.array(src_img.convert("RGB"), dtype=np.float32)
    sh, sw, _ = rgb.shape
    white_cand = rgb.min(axis=2) > 195.0
    visited = np.zeros((sh, sw), dtype=bool)
    q = deque()
    for x in range(sw):
        if white_cand[0, x]:
            visited[0, x] = True; q.append((0, x))
        if white_cand[sh - 1, x]:
            visited[sh - 1, x] = True; q.append((sh - 1, x))
    for y in range(sh):
        if white_cand[y, 0]:
            visited[y, 0] = True; q.append((y, 0))
        if white_cand[y, sw - 1]:
            visited[y, sw - 1] = True; q.append((y, sw - 1))
    while q:
        cy, cx = q.popleft()
        for ny, nx in ((cy - 1, cx), (cy + 1, cx), (cy, cx - 1), (cy, cx + 1)):
            if 0 <= ny < sh and 0 <= nx < sw and not visited[ny, nx] and white_cand[ny, nx]:
                visited[ny, nx] = True
                q.append((ny, nx))

    # Dilate corner mask slightly (4px) so any bright anti-aliased edge around the rounded icon vanishes
    mask_bg = Image.fromarray((visited.astype(np.uint8) * 255), mode="L").filter(ImageFilter.MaxFilter(9))
    fg_alpha = 255 - np.array(mask_bg, dtype=np.uint8)
    fg_alpha_soft = Image.fromarray(fg_alpha, mode="L").filter(ImageFilter.GaussianBlur(radius=1.2))
    a_np = np.clip((np.array(fg_alpha_soft, dtype=np.float32) - 30.0) * (255.0 / 210.0), 0.0, 255.0).astype(np.uint8)
    icon_rgba = Image.fromarray(np.dstack([rgb.astype(np.uint8), a_np]), mode="RGBA")

    # 2) Build rich deep-space nebula + orbital star-chart backdrop (800x500)
    yy, xx = np.mgrid[0:th, 0:tw].astype(np.float32)
    xn = xx / max(1.0, tw - 1.0)
    yn = yy / max(1.0, th - 1.0)

    # Deep space obsidian-navy base
    bg = np.zeros((th, tw, 3), dtype=np.float32)
    bg[:, :, 0] = 6.0 + 10.0 * (1.0 - yn)
    bg[:, :, 1] = 10.0 + 16.0 * np.exp(-((xn - 0.5) / 0.55) ** 2)
    bg[:, :, 2] = 22.0 + 28.0 * np.exp(-((xn - 0.5) / 0.55) ** 2)

    # Nebula blooms matching Space Frontier's sapphire, cyan, violet & warm starlight gold
    neb_left = np.exp(-(((xn - 0.14) / 0.24) ** 2 + ((yn - 0.36) / 0.42) ** 2))
    neb_right = np.exp(-(((xn - 0.86) / 0.24) ** 2 + ((yn - 0.62) / 0.42) ** 2))
    neb_center = np.exp(-(((xn - 0.50) / 0.32) ** 2 + ((yn - 0.50) / 0.48) ** 2))
    bg += neb_left[:, :, None] * np.array([20.0, 125.0, 185.0]) * 0.45
    bg += neb_right[:, :, None] * np.array([145.0, 62.0, 210.0]) * 0.48
    bg += neb_center[:, :, None] * np.array([50.0, 130.0, 220.0]) * 0.32

    # Subtle radial vignette
    vig = 1.0 - 0.36 * (((xn - 0.5) * 1.45) ** 2 + ((yn - 0.5) * 1.45) ** 2)
    bg *= np.clip(vig, 0.52, 1.0)[:, :, None]
    canvas = Image.fromarray(np.clip(bg, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")

    # 3) Add crisp starfield + subtle Wayfarer orbital navigation arcs & 4 outpost waypoints!
    astro = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
    ad = ImageDraw.Draw(astro)
    cx, cy = tw // 2, th // 2
    # Subtle concentric star-chart rings behind the cover
    for rad, col in [
        (258, (0, 229, 255, 42)),
        (312, (168, 85, 247, 36)),
        (372, (250, 204, 21, 26)),
    ]:
        ad.ellipse((cx - rad, cy - rad, cx + rad, cy + rad), outline=col, width=1)

    # Diagonal Wayfarer star-route line + 4 glowing outpost nodes (left & right wings)
    ad.line([(36, 390), (210, 295), (595, 210), (762, 118)], fill=(0, 229, 255, 62), width=2)
    for ox, oy, ocol in [
        (72, 370, (0, 229, 255, 215)),
        (162, 321, (168, 85, 247, 215)),
        (640, 186, (250, 204, 21, 220)),
        (726, 138, (74, 222, 128, 220)),
    ]:
        ad.ellipse((ox - 7, oy - 7, ox + 7, oy + 7), outline=ocol, width=1)
        ad.ellipse((ox - 3, oy - 3, ox + 3, oy + 3), fill=(255, 255, 255, 235))

    # Deterministic crisp starfield (no random flicker across runs)
    rng = np.random.default_rng(411)
    star_xs = rng.integers(8, tw - 8, size=140)
    star_ys = rng.integers(8, th - 8, size=140)
    star_rs = rng.choice([1, 1, 1, 2], size=140)
    star_al = rng.integers(95, 235, size=140)
    star_cols = [(255, 255, 255), (190, 238, 255), (225, 205, 255), (255, 238, 190)]
    for i in range(140):
        sc = star_cols[i % len(star_cols)] + (int(star_al[i]),)
        sx, sy, sr = int(star_xs[i]), int(star_ys[i]), int(star_rs[i])
        ad.ellipse((sx - sr, sy - sr, sx + sr, sy + sr), fill=sc)
        if i % 16 == 0:
            ad.line([(sx - 5, sy), (sx + 5, sy)], fill=sc, width=1)
            ad.line([(sx, sy - 5), (sx, sy + 5)], fill=sc, width=1)

    canvas = Image.alpha_composite(canvas, astro)

    # 4) Center the spotless Space Frontier cover art with soft sapphire-violet rim glow
    pad = 18
    inner = th - pad * 2  # 464x464
    icon_r = icon_rgba.resize((inner, inner), Image.Resampling.LANCZOS)
    ix = (tw - inner) // 2
    iy = (th - inner) // 2

    glow = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.rounded_rectangle((ix - 6, iy - 6, ix + inner + 6, iy + inner + 6), radius=68, fill=(0, 210, 255, 95))
    gd.rounded_rectangle((ix - 14, iy - 14, ix + inner + 14, iy + inner + 14), radius=76, fill=(157, 78, 221, 65))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=16))
    canvas = Image.alpha_composite(canvas, glow)
    canvas.alpha_composite(icon_r, (ix, iy))

    return canvas.convert("RGB")


def generate_upcoming_games_preview_kit():
    """5. Generate clean web + itch.io previews for VERSENARY, Depthbound, and Space Frontier,
    plus a cohesive 960x360 3-Game Showcase Banner matching the B&W->Prism dark circuit aesthetic.
    """
    os.makedirs(GAME_PREVIEWS_DIR, exist_ok=True)
    os.makedirs(DOCS_SHOWCASE, exist_ok=True)

    # 1) VERSENARY (cleanly cropped 4-realm tactical board from attached screenshot — ZERO old MEVERSE text!)
    v_raw = Image.open(VERSENARY_BOARD_SCREENSHOT).convert("RGB").crop((292, 118, 1184, 1001))
    v_card = make_widescreen_game_card(v_raw, 800, 500, mode="contain_glow", accent=(255, 42, 133))
    v_path = os.path.join(GAME_PREVIEWS_DIR, "preview_versenary_800x500.png")
    v_card.save(v_path, "PNG", optimize=True)
    shutil.copy2(v_path, os.path.join(DOCS_SHOWCASE, "preview_versenary.png"))

    # 2) Depthbound (Official Box Art, 1536x1024 -> crisp 800x500)
    d_raw = Image.open(DEPTHBOUND_BOX_ART).convert("RGB")
    d_card = make_widescreen_game_card(d_raw, 800, 500, mode="cover", accent=(0, 229, 255))
    d_path = os.path.join(GAME_PREVIEWS_DIR, "preview_depthbound_800x500.png")
    d_card.save(d_path, "PNG", optimize=True)
    shutil.copy2(d_path, os.path.join(DOCS_SHOWCASE, "preview_depthbound.png"))

    # 3) Space Frontier (White icon corners 100% stripped + cohesive deep-space starfield & orbital chart!)
    s_raw = Image.open(SPACE_FRONTIER_ART).convert("RGB")
    s_card = make_space_frontier_card(s_raw, 800, 500)
    s_path = os.path.join(GAME_PREVIEWS_DIR, "preview_space_frontier_800x500.png")
    s_card.save(s_path, "PNG", optimize=True)
    shutil.copy2(s_path, os.path.join(DOCS_SHOWCASE, "preview_space_frontier.png"))

    # 4) Cohesive 3-Game Preview Banner (960x360) for itch.io Creator Hub & socials!
    W, H = 960, 360
    canvas = build_dark_circuit_prism_backdrop(W, H, frame_idx=10, center_calm_width=0.0)
    canvas = draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.95, y_top_anchor=0.05)

    # Subtle scrim for razor-sharp titles
    sarr = np.zeros((H, W, 4), dtype=np.uint8)
    sarr[:, :, :3] = [8, 7, 15]
    sarr[:, :, 3] = 105
    canvas = Image.alpha_composite(canvas, Image.fromarray(sarr, mode="RGBA"))

    f_eyebrow = g.load_font(11, bold=True)
    f_hdr = g.load_font(24, bold=True)
    f_card_t = g.load_font(17, bold=True)
    f_card_s = g.load_font(12, bold=False)
    f_tag = g.load_font(10, bold=True)

    draw_crisp_pill(canvas, 28, 18, "GAMES IN DEVELOPMENT", f_eyebrow, border_col=(250, 204, 21), text_col=(255, 240, 185))
    cab.draw_hero_title_shadow(canvas, 208, 13, "Upcoming Worlds from Charity's 411 World", f_hdr)

    games = [
        (
            "VERSENARY / VERSENARIES",
            "4-Realm Tactical Board & Card RPG",
            "TABLETOPIA + DIGITAL",
            v_card,
            (255, 42, 133),
        ),
        (
            "Depthbound",
            "Strategic Tabletop Tile & Card Adventure",
            "BOARD GAME + CARDS",
            d_card,
            (0, 229, 255),
        ),
        (
            "Space Frontier",
            "Turn-Based Sci-Fi Expedition RPG",
            "HTML5 WEB v0.2.0",
            s_card,
            (168, 85, 247),
        ),
    ]

    card_w = 290
    card_h = 266
    img_h = 172
    gap = 17
    start_x = (W - (card_w * 3 + gap * 2)) // 2
    card_y = 66

    d = ImageDraw.Draw(canvas)
    for idx, (title, subtitle, status_tag, thumb_img, accent) in enumerate(games):
        cx = start_x + idx * (card_w + gap)
        # Card glass body
        d.rounded_rectangle(
            (cx, card_y, cx + card_w, card_y + card_h),
            radius=16,
            fill=(14, 13, 25, 232),
            outline=accent + (195,),
            width=2,
        )
        # Rounded preview thumbnail inside top of card
        t_w = card_w - 16
        t_resized = fit_cover_img(thumb_img, t_w, img_h).convert("RGBA")
        rm = Image.new("L", (t_w, img_h), 0)
        ImageDraw.Draw(rm).rounded_rectangle((0, 0, t_w - 1, img_h - 1), radius=11, fill=255)
        t_resized.putalpha(rm)
        canvas.alpha_composite(t_resized, (cx + 8, card_y + 8))

        # Status badge on bottom-left of thumbnail
        draw_crisp_pill(canvas, cx + 14, card_y + img_h - 18, status_tag, f_tag, border_col=accent)

        # Card Title + Subtitle
        d = ImageDraw.Draw(canvas)
        d.text((cx + 14, card_y + img_h + 18), title, font=f_card_t, fill=(250, 252, 255, 255))
        d.text((cx + 14, card_y + img_h + 44), subtitle, font=f_card_s, fill=(196, 212, 240, 255))

    banner_path = os.path.join(ITCH_DIR, "15_itchio_upcoming_games_showcase_960x360.png")
    canvas.convert("RGB").save(banner_path, "PNG", optimize=True)
    return v_path, d_path, s_path, banner_path


def audit_text_bounds():
    """Verify every text string stays strictly within its non-overlapping zone."""
    img = Image.new("RGB", (1024, 1024))
    d = ImageDraw.Draw(img)
    checks = [
        ("Primary Title (<595)", 44, True, 138, "Charity's 411 World", 595),
        ("Primary Tagline (<595)", 14, True, 138, "Adventure \u2022 Create \u2022 Connect  |  Same World, Brighter Stories", 595),
        ("Primary Mission1 (<595)", 14, False, 28, "Bridging communication, diversity & togetherness \u2014 online and in person.", 595),
        ("Primary Mission2 (<595)", 14, False, 28, "Helping neurodivergent & different thinkers discover their special powers.", 595),
        ("Crew Title1 (<420)", 36, True, 116, "Charity's 411", 420),
        ("Crew Sub (<420)", 15, True, 24, "Co-Op Streaming Crew & Creator Studio", 420),
        ("Crew Body1 (<420)", 13, False, 24, "Diversity with togetherness \u2014 gaming, apps,", 420),
        ("Crew Foot (<420)", 12, True, 24, "Adventure \u2022 Create \u2022 Connect  \u2022  charitys411world.itch.io", 420),
        ("Square Title (<770)", 60, True, 50, "Charity's 411 World", 770),
        ("Square Sub (<770)", 22, True, 52, "A World of Different Thinking  \u2022  Adventure \u2022 Create \u2022 Connect", 770),
    ]
    all_ok = True
    for label, sz, bold, x, txt, limit in checks:
        f = g.load_font(sz, bold=bold)
        bb = d.textbbox((x, 0), txt, font=f)
        ok = bb[2] <= limit
        all_ok = all_ok and ok
        status = "OK" if ok else "OVERFLOW!"
        print(f"  [{status:9s}] {label:26s}: x={bb[0]}..{bb[2]} (limit {limit})")
    return all_ok


def main():
    os.makedirs(ITCH_DIR, exist_ok=True)
    os.makedirs(LOGO_DIR, exist_ok=True)

    print("=== LAYOUT BOUNDS AUDIT ===")
    ok = audit_text_bounds()
    if not ok:
        print("WARNING: Some text lines exceeded their target zone!")

    p1, zsz = generate_primary_zelda_banner()
    print(f"[1/4] Primary Zelda+Flaree+B&W->Prism Banner: {p1} ({os.path.getsize(p1)/1024:.1f} KB), zelda_cutout={zsz}")

    p2 = generate_coop_crew_banner()
    print(f"[2/4] Alternate Co-Op Crew Banner: {p2} ({os.path.getsize(p2)/1024:.1f} KB)")

    p3s, p3g = generate_dark_circuit_prism_backgrounds()
    print(f"[3/4] Dark Circuit Prism Static: {p3s} ({os.path.getsize(p3s)/1024:.1f} KB)")
    print(f"      Dark Circuit Prism Animated GIF: {p3g} ({os.path.getsize(p3g)/1024/1024:.2f} MB)")

    p4 = generate_zelda_flaree_profile_emblem()
    print(f"[4/5] Square Zelda+Flaree Awakened Emblem: {p4} ({os.path.getsize(p4)/1024:.1f} KB)")

    vp, dp, sp, gp = generate_upcoming_games_preview_kit()
    print(f"[5/5] Upcoming Games Showcase Banner: {gp} ({os.path.getsize(gp)/1024:.1f} KB)")
    print(f"      Previews synced to docs/showcase/: versenary={os.path.getsize(vp)/1024:.0f}KB, depthbound={os.path.getsize(dp)/1024:.0f}KB, space_frontier={os.path.getsize(sp)/1024:.0f}KB")


if __name__ == "__main__":
    main()

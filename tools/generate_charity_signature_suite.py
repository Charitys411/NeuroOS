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
CREW_MODEL_SHEET_PATH = r"C:\Users\grice\Downloads\Neon Co-Op Crew Model Sheet.png"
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


def extract_main_bw_charity_cutout():
    """Extract Charity's MAIN Black & White Crew-outfit avatar cleanly onto transparent alpha
    from Neon Co-Op Crew Model Sheet.png (with automatic fallback to Neon Co-Op Crew Concept Board).
    Preserves 100% of her black-and-white C+Infinity jacket, glasses, headphones & golden-blonde hair
    while removing the dark studio backdrop and outer amber glow streaks cleanly.
    """
    src_path = CREW_MODEL_SHEET_PATH if os.path.exists(CREW_MODEL_SHEET_PATH) else COOP_CREW_PATH
    im = Image.open(src_path).convert("RGB")
    if src_path == CREW_MODEL_SHEET_PATH:
        crop = im.crop((152, 108, 378, 446))
    else:
        crop = im.crop((152, 118, 355, 430))

    arr = np.array(crop, dtype=np.float32)
    h, w, _ = arr.shape
    lum = arr.mean(axis=2)
    r, g_ch, b = arr[:, :, 0], arr[:, :, 1], arr[:, :, 2]
    yy, xx = np.mgrid[0:h, 0:w]

    # Outer backdrop candidates: dark obsidian charcoal + outer amber/reddish halo streaks
    dark_bg = lum < 52.0
    amber_bg = (b < 48.0) & (r - b > 32.0) & (lum < 118.0) & ((r - g_ch > 28.0) | (lum < 72.0))
    top_corner_bg = (yy < 38) & (lum < 88.0)
    # Trim the thin horizontal neon divider streak protruding at far left/right mid-elbow (y ~ 158..206)
    side_streak = ((xx < 22) | (xx > w - 22)) & (yy >= 158) & (yy <= 206)
    bg_cand = dark_bg | amber_bg | top_corner_bg | side_streak

    # Strictly protect her core head, glasses, hair, and black-and-white Crew jacket interior
    cx_h, cy_h = w * 0.51, h * 0.26
    cx_t, cy_t = w * 0.48, h * 0.65
    core = (
        (((xx - cx_h) / (w * 0.22)) ** 2 + ((yy - cy_h) / (h * 0.17)) ** 2 <= 1.0)
        | (((xx - cx_t) / (w * 0.25)) ** 2 + ((yy - cy_t) / (h * 0.26)) ** 2 <= 1.0)
    )
    bg_cand = bg_cand & (~core)

    visited = np.zeros((h, w), dtype=bool)
    q = deque()
    for x in range(w):
        if bg_cand[0, x]:
            visited[0, x] = True
            q.append((0, x))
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

    fg = keep_largest_component(~visited)

    fg_img = Image.fromarray((fg.astype(np.uint8) * 255), mode="L")
    fg_closed = fg_img.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.MinFilter(5))
    alpha_soft = fg_closed.filter(ImageFilter.GaussianBlur(radius=1.1))
    a_np = np.clip((np.array(alpha_soft, dtype=np.float32) - 34.0) * (255.0 / 205.0), 0.0, 255.0)

    # Gently dissolve bottom 34px into the obsidian stage
    fade_h = 34
    y_grad = np.linspace(1.0, 0.0, fade_h, dtype=np.float32)[:, None]
    a_np[h - fade_h : h, :] *= y_grad

    clean_rgb = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB")
    clean_rgb = ImageEnhance.Contrast(clean_rgb).enhance(1.05)
    clean_rgb = ImageEnhance.Sharpness(clean_rgb).enhance(1.12)

    rgba = np.dstack([np.array(clean_rgb, dtype=np.uint8), a_np.astype(np.uint8)])
    out = Image.fromarray(rgba, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop(bbox)
    return out


def build_seamless_velvet_backdrop(w, h, phase=0.0, wing_strength=1.0, include_stars=True):
    """Build a truly seamless, zero-clash velvety obsidian (#0D0C14) backdrop designed specifically
    for itch.io pages:
    - Central reading lane (x = 22%..78%, >1075px on 1920w) is pure calm #0D0C14 so itch.io's
      content blocks melt seamlessly with ZERO clashing stripes, grids, or hard borders.
    - Far Left Wing: whisper-soft monochrome silver-white silk mist (honoring B&W roots).
    - Far Right Wing: whisper-soft muted Signature Prism mist (violet/cyan/rose emerging gently).
    - Smooth top & bottom fade into #0D0C14 for infinite scroll continuity.
    """
    base_rgb = np.array([13.0, 12.0, 20.0], dtype=np.float32)  # exact #0D0C14
    arr = np.broadcast_to(base_rgb, (h, w, 3)).copy()

    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    xn = xx / max(1.0, w - 1.0)
    yn = yy / max(1.0, h - 1.0)

    v_env = np.maximum(0.0, np.sin(np.clip(yn, 0.0, 1.0) * math.pi)) ** 0.55

    left_wing = np.clip((0.24 - xn) / 0.24, 0.0, 1.0)
    left_wing = (left_wing * left_wing * (3.0 - 2.0 * left_wing)) * v_env

    right_wing = np.clip((xn - 0.76) / 0.24, 0.0, 1.0)
    right_wing = (right_wing * right_wing * (3.0 - 2.0 * right_wing)) * v_env

    breath_l = (0.94 + 0.12 * math.sin(phase)) * wing_strength
    breath_r = (0.94 + 0.12 * math.cos(phase)) * wing_strength

    l_cloud1 = np.exp(-(((xn - 0.04) / 0.16) ** 2 + ((yn - 0.36 + 0.03 * math.sin(phase)) / 0.36) ** 2))
    l_cloud2 = np.exp(-(((xn - 0.10) / 0.14) ** 2 + ((yn - 0.70 - 0.02 * math.sin(phase)) / 0.34) ** 2))
    l_mist = (0.72 * l_cloud1 + 0.48 * l_cloud2) * left_wing * breath_l
    arr[:, :, 0] += l_mist * 16.0
    arr[:, :, 1] += l_mist * 17.0
    arr[:, :, 2] += l_mist * 21.0

    r_violet = np.exp(-(((xn - 0.94) / 0.17) ** 2 + ((yn - 0.34 - 0.03 * math.cos(phase)) / 0.34) ** 2)) * right_wing * breath_r
    r_cyan = np.exp(-(((xn - 0.91) / 0.15) ** 2 + ((yn - 0.64 + 0.03 * math.sin(phase)) / 0.32) ** 2)) * right_wing * breath_r
    r_rose = np.exp(-(((xn - 0.97) / 0.12) ** 2 + ((yn - 0.50) / 0.24) ** 2)) * right_wing * breath_r

    arr += r_violet[:, :, None] * np.array([157.0, 78.0, 221.0]) * 0.11
    arr += r_cyan[:, :, None] * np.array([0.0, 229.0, 255.0]) * 0.08
    arr += r_rose[:, :, None] * np.array([255.0, 72.0, 155.0]) * 0.06

    canvas = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")

    if include_stars:
        dust = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        dd = ImageDraw.Draw(dust)
        rng = np.random.default_rng(41109)
        n_stars = 76 if w >= 1200 else 44
        for i in range(n_stars):
            is_left = (i % 2 == 0)
            sx = int(rng.uniform(0.015, 0.175) * w) if is_left else int(rng.uniform(0.825, 0.985) * w)
            sy = int(rng.uniform(0.06, 0.94) * h)
            edge_w = max(0.0, (0.18 - sx / w) / 0.16) if is_left else max(0.0, (sx / w - 0.82) / 0.16)
            twinkle = 0.72 + 0.28 * math.sin(phase + i * 0.9)
            al = int(np.clip(rng.uniform(32, 88) * edge_w * twinkle, 12, 88))
            if is_left:
                col = (232, 236, 248, al)
            else:
                palette = [(180, 240, 255), (210, 175, 255), (255, 190, 225), (255, 235, 185)]
                col = palette[i % len(palette)] + (al,)
            r_px = 1 if (i % 5 != 0) else 2
            dd.ellipse((sx - r_px, sy - r_px, sx + r_px, sy + r_px), fill=col)
        canvas = Image.alpha_composite(canvas, dust)

    return canvas


def build_crew_portraits_strip(strip_w=565, tile_h=256, brightness=1.0, blur_r=0.0, include_charity=True):
    """Extract Co-Op Crew upper hero portraits (y=116..430, strictly ABOVE the y=436 horizontal
    divider — ZERO bio text and ZERO lower character-sheet turnaround parts!) and cross-fade
    them seamlessly side-by-side into a crisp stage strip.
    When include_charity=False, renders the 3 Crew mates (Alesa, LaTisha, Kenny) cleanly without
    duplicating foreground Charity so every single face is 100% unobstructed.
    """
    crew = Image.open(COOP_CREW_PATH).convert("RGB")
    portrait_boxes = [
        (572, 116, 836, 430),   # Alesa (Partner)
        (962, 116, 1256, 430),  # LaTisha (Sister)
        (1394, 116, 1666, 430), # Kenny (Brother)
    ]
    if include_charity:
        portrait_boxes.insert(0, (148, 116, 438, 430))  # Charity (B&W + Phoenix glow)

    n = len(portrait_boxes)
    slot_w = strip_w // n
    tile_w = slot_w + (18 if n == 3 else 22)
    strip = Image.new("RGBA", (strip_w, tile_h), (0, 0, 0, 0))
    for i, bx in enumerate(portrait_boxes):
        p = crew.crop(bx)
        t_cov = fit_cover_img(p, tile_w, tile_h)
        if blur_r > 0:
            t_cov = t_cov.filter(ImageFilter.GaussianBlur(radius=blur_r))
        if brightness != 1.0:
            t_cov = ImageEnhance.Brightness(t_cov).enhance(brightness)
        t_cov = ImageEnhance.Contrast(t_cov).enhance(1.06).convert("RGBA")
        ty, tx = np.mgrid[0:tile_h, 0:tile_w].astype(np.float32)
        fl = np.clip(tx / (18.0 if i > 0 else 38.0), 0.0, 1.0)
        fr = np.clip((tile_w - 1 - tx) / (18.0 if i < n - 1 else 22.0), 0.0, 1.0)
        ft = np.clip(ty / 20.0, 0.0, 1.0)
        fb = np.clip((tile_h - 1 - ty) / 34.0, 0.0, 1.0)
        t_cov.putalpha(Image.fromarray((((fl * fr * ft * fb) ** 0.85) * 250).astype(np.uint8), mode="L"))
        px_i = max(0, min(strip_w - tile_w, i * slot_w - (6 if i > 0 else 0)))
        strip.alpha_composite(t_cov, (px_i, 0))
    return strip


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


def composite_crew_stage_backdrop(
    canvas,
    target_w=324,
    tile_h=242,
    x_right_pad=2,
    y_top=30,
    brightness=0.84,
    blur_r=0.35,
    include_charity=False,
):
    """Composite the Co-Op Streaming Crew upper hero portraits (STRICTLY y=116..430 —
    ZERO bio text and ZERO lower character-sheet parts!) as a clean illuminated stage.
    """
    W, H = canvas.size
    strip = build_crew_portraits_strip(
        strip_w=target_w,
        tile_h=tile_h,
        brightness=brightness,
        blur_r=blur_r,
        include_charity=include_charity,
    )
    cx = W - strip.width - x_right_pad
    cy = y_top
    out = canvas.copy()
    out.alpha_composite(strip, (cx, cy))
    return out


def generate_primary_main_bw_banner():
    """1. Primary Creator Hub Banner (960x368):
    Charity's MAIN White & Black Crew-outfit Avatar standing proudly as a spotless transparent
    hero in front-center-right, with ALL 3 Crew mates (Alesa, Sister LaTisha, Brother Kenny)
    100% visible, unobstructed, and cleanly separated on the illuminated stage to her right,
    harmonized onto the exact #0D0C14 seamless obsidian velvet palette!
    """
    W, H = 960, 368
    base_rgb = np.array([13.0, 12.0, 20.0], dtype=np.float32)  # exact #0D0C14
    arr = np.broadcast_to(base_rgb, (H, W, 3)).copy()
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    xn = xx / max(1.0, W - 1.0)
    yn = yy / max(1.0, H - 1.0)

    # Subtle B&W silver silk mist on far left -> soft muted prism glow behind the right Crew stage
    left_silk = np.exp(-(((xn - 0.14) / 0.24) ** 2 + ((yn - 0.45) / 0.55) ** 2))
    arr[:, :, 0] += left_silk * 13.0
    arr[:, :, 1] += left_silk * 14.0
    arr[:, :, 2] += left_silk * 18.0

    prism_t = np.clip((xn - 0.42) * 0.95 + (yn - 0.15) * 0.30, 0.0, 1.0)
    prism_col = sample_prism_rgb(prism_t)
    right_aura = np.exp(-(((xn - 0.78) / 0.28) ** 2 + ((yn - 0.44) / 0.48) ** 2))
    arr += prism_col * (right_aura[:, :, None] * 0.15)

    canvas = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")

    # ALL 3 Crew Mates (Alesa, LaTisha/Sister, Kenny/Brother) cleanly displayed side-by-side
    # on the right stage (x = 634..958, y = 30..272) — ZERO duplicate Charity, ZERO covered faces!
    canvas = composite_crew_stage_backdrop(
        canvas,
        target_w=324,
        tile_h=242,
        x_right_pad=2,
        y_top=30,
        brightness=0.84,
        blur_r=0.35,
        include_charity=False,
    )

    # Whisper-soft sweeping B&W -> Prism light trails uniting the left & Crew stage right
    canvas = draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.92, y_top_anchor=0.06)

    # Hero MAIN Black & White Crew-outfit Charity (spotless transparent cutout standing proudly!)
    bw_charity = extract_main_bw_charity_cutout()
    bw_export_path = os.path.join(LOGO_DIR, "08_main_bw_charity_clean_transparent.png")
    bw_charity.save(bw_export_path, "PNG", optimize=True)

    # Preserve Zelda Adventure Console cutout export too
    if not os.path.exists(os.path.join(LOGO_DIR, "07_zelda_charity_clean_transparent.png")):
        extract_zelda_charity_cutout(upper_body_ratio=0.72).save(
            os.path.join(LOGO_DIR, "07_zelda_charity_clean_transparent.png"), "PNG", optimize=True
        )

    c_h = 330
    c_w = int(bw_charity.width * (c_h / bw_charity.height))
    bw_resized = bw_charity.resize((c_w, c_h), Image.Resampling.LANCZOS)

    # Position Main B&W Charity cleanly at x = 434..655 (facing slightly right toward her Crew stage!)
    # Completely separated from Alesa (640..750), Sister LaTisha (746..856), and Brother Kenny (850..958)!
    cx_hero = 434
    cy_hero = H - c_h
    c_alpha = bw_resized.split()[3]

    # Deep dark cinematic drop-shadow behind her silhouette for crisp foreground-vs-stage separation
    c_shadow = Image.new("RGBA", bw_resized.size, (5, 4, 11, 240))
    c_shadow.putalpha(c_alpha)
    c_shadow = c_shadow.filter(ImageFilter.GaussianBlur(radius=12))
    canvas.alpha_composite(c_shadow, (cx_hero - 7, cy_hero + 4))
    canvas.alpha_composite(c_shadow, (cx_hero + 8, cy_hero + 4))

    # Crisp subtle silver-cyan rim light tight to her silhouette (honoring B&W -> Color!)
    c_rim = Image.new("RGBA", bw_resized.size, (215, 240, 255, 86))
    c_rim.putalpha(c_alpha)
    c_rim = c_rim.filter(ImageFilter.GaussianBlur(radius=4))
    canvas.alpha_composite(c_rim, (cx_hero - 2, cy_hero))

    canvas.alpha_composite(bw_resized, (cx_hero, cy_hero))

    # Adorable Flaree (Creative Projects) Collector Medallion perched cleanly below Kenny in bottom-right
    flaree_med = extract_flaree_medallion(tile="creative", size=78)
    canvas.alpha_composite(flaree_med, (W - 90, H - 86))

    # Soft #0D0C14 left reading scrim for effortless low-vision contrast & seamless page blend
    sarr = np.zeros((H, W, 4), dtype=np.uint8)
    xx_1 = np.linspace(0.0, 1.0, W)[None, :]
    left_mask = np.clip((0.46 - xx_1) / 0.12, 0.0, 1.0)
    sarr[:, :, 0] = 13
    sarr[:, :, 1] = 12
    sarr[:, :, 2] = 20
    sarr[:, :, 3] = (left_mask * 130).astype(np.uint8)
    canvas = Image.alpha_composite(canvas, Image.fromarray(sarr, mode="RGBA"))

    # --- LEFT HERO IDENTITY BLOCK (strictly x = 22..434, ZERO overlap with Charity at x = 434!) ---
    f_eyebrow = g.load_font(11, bold=True)
    f_title = g.load_font(33, bold=True)
    f_tagline_1 = g.load_font(13, bold=True)
    f_tagline_2 = g.load_font(12, bold=True)
    f_mission = g.load_font(13, bold=False)
    f_pill = g.load_font(11, bold=True)

    draw_crisp_pill(
        canvas,
        24,
        20,
        "A WORLD OF DIFFERENT THINKING",
        f_eyebrow,
        border_col=(0, 229, 255),
        text_col=(218, 248, 255),
    )

    if os.path.exists(AWAKENED_LOGO_REAL_PHOENIX):
        logo = Image.open(AWAKENED_LOGO_REAL_PHOENIX).convert("RGBA")
        lb = logo.getbbox()
        if lb:
            logo = logo.crop(lb)
        logo_size = 88
        logo.thumbnail((logo_size, logo_size), Image.Resampling.LANCZOS)
        eh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(eh).ellipse((14, 52, 118, 156), fill=(157, 78, 221, 70))
        eh = eh.filter(ImageFilter.GaussianBlur(radius=14))
        canvas = Image.alpha_composite(canvas, eh)
        canvas.alpha_composite(logo, (22, 56 + (logo_size - logo.height) // 2))

    title_x = 116
    title_y = 62
    cab.draw_hero_title_shadow(canvas, title_x, title_y, "Charity's 411 World", f_title)

    d = ImageDraw.Draw(canvas)
    tag1 = "Adventure \u2022 Create \u2022 Connect"
    tag2 = "Same World, Brighter Stories"
    d.text((title_x + 1, 108), tag1, font=f_tagline_1, fill=(4, 4, 10, 235))
    d.text((title_x, 107), tag1, font=f_tagline_1, fill=(250, 214, 92, 255))
    d.text((title_x + 1, 127), tag2, font=f_tagline_2, fill=(4, 4, 10, 235))
    d.text((title_x, 126), tag2, font=f_tagline_2, fill=(140, 238, 255, 255))

    rule_y = 154
    for rx in range(24, 428):
        t = (rx - 24) / 404.0
        if t < 0.28:
            c = (235, 240, 248, 220)
        else:
            pc = sample_prism_rgb(np.array([(t - 0.28) / 0.72]))[0]
            c = (int(pc[0]), int(pc[1]), int(pc[2]), 235)
        d.line([(rx, rule_y), (rx, rule_y + 2)], fill=c)

    m1 = "Bridging communication, diversity & togetherness"
    m2 = "\u2014 online and in person. Helping neurodivergent"
    m3 = "& different thinkers discover their special powers."
    d.text((25, 169), m1, font=f_mission, fill=(4, 4, 10, 230))
    d.text((24, 168), m1, font=f_mission, fill=(242, 245, 255, 255))
    d.text((25, 189), m2, font=f_mission, fill=(4, 4, 10, 230))
    d.text((24, 188), m2, font=f_mission, fill=(224, 234, 252, 255))
    d.text((25, 209), m3, font=f_mission, fill=(4, 4, 10, 230))
    d.text((24, 208), m3, font=f_mission, fill=(208, 222, 246, 255))

    # Crisp 2x2 pillar pills (neat, balanced, zero crowding against Charity)
    row1 = [("Games & Apps", (0, 229, 255)), ("P.I.C.K.Y. Planner", (168, 85, 247))]
    row2 = [("Tabletop & Card RPGs", (255, 42, 133)), ("Characters & IP", (250, 204, 21))]
    px = 24
    for label, col in row1:
        pw, _ = draw_crisp_pill(canvas, px, 242, label, f_pill, border_col=col)
        px += pw + 10
    px = 24
    for label, col in row2:
        pw, _ = draw_crisp_pill(canvas, px, 276, label, f_pill, border_col=col)
        px += pw + 10

    f_foot = g.load_font(11, bold=True)
    foot_txt = "From Black & White into Living Color  \u2022  charitys411world.itch.io"
    d.text((25, 323), foot_txt, font=f_foot, fill=(4, 4, 10, 230))
    d.text((24, 322), foot_txt, font=f_foot, fill=(185, 202, 232, 245))

    # Subtle stage caption beneath the Crew trio (centered cleanly to left of Flaree)
    f_stage = g.load_font(11, bold=True)
    stage_lbl = "WITH THE CO-OP STREAMING CREW"
    d.text((667, 294), stage_lbl, font=f_stage, fill=(4, 4, 10, 230))
    d.text((666, 293), stage_lbl, font=f_stage, fill=(195, 212, 242, 225))

    canvas = draw_star_sparkles(
        canvas,
        [
            (416, 36, 5, (255, 245, 210, 210)),
            (634, 26, 5, (0, 229, 255, 200)),
            (932, 22, 6, (250, 204, 21, 210)),
            (368, 24, 4, (255, 255, 255, 190)),
        ],
    )

    out = canvas.convert("RGB")
    out_path = os.path.join(ITCH_DIR, "09_itchio_creator_studio_banner_960x368.png")
    out.save(out_path, "PNG", optimize=True)
    os.makedirs(DOCS_SHOWCASE, exist_ok=True)
    shutil.copy2(out_path, os.path.join(DOCS_SHOWCASE, "creator_universe_banner.png"))
    return out_path, bw_resized.size


def generate_coop_crew_banner():
    """2. Alternate Co-Op Streaming Crew Gaming Banner (960x368) — STRICT upper portraits ONLY!"""
    W, H = 960, 368
    base_rgb = np.array([13.0, 12.0, 20.0], dtype=np.float32)  # unified #0D0C14 velvet base
    arr = np.broadcast_to(base_rgb, (H, W, 3)).copy()
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    xn = xx / max(1.0, W - 1.0)
    yn = yy / max(1.0, H - 1.0)
    left_silk = np.exp(-(((xn - 0.14) / 0.24) ** 2 + ((yn - 0.45) / 0.55) ** 2))
    arr[:, :, 0] += left_silk * 13.0
    arr[:, :, 1] += left_silk * 14.0
    arr[:, :, 2] += left_silk * 18.0
    canvas = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")

    # All 4 Crew upper portraits side-by-side (strictly y=116..430 — ZERO bottom character-sheet parts!)
    strip = build_crew_portraits_strip(strip_w=556, tile_h=254, brightness=1.0, blur_r=0.0)
    cx = W - strip.width - 8
    cy = (H - strip.height) // 2 + 2
    canvas.alpha_composite(strip, (cx, cy))

    # Sweeping prism trails over top and bottom tying both halves together
    canvas = draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.91, y_top_anchor=0.07)

    # Left identity scrim (unified #0D0C14)
    sarr = np.zeros((H, W, 4), dtype=np.uint8)
    xx_w = np.linspace(0.0, 1.0, W)[None, :]
    lmask = np.clip((0.50 - xx_w) / 0.14, 0.0, 1.0)
    sarr[:, :, :3] = [13, 12, 20]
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


def generate_seamless_velvet_backgrounds():
    """3. Generate truly seamless, zero-clash Static (1920x1080 PNG) + Animated (< 1.2 MB GIF)
    Velvet Obsidian (#0D0C14) itch.io backgrounds:
    - Pure solid #0D0C14 across the entire central reading column (x = 22%..78%) so itch.io's
      content blocks melt in smoothly with ZERO clashing grids, stripes, or hard borders.
    - Far-left edge: whisper-soft monochrome silver-white silk mist (honoring B&W roots).
    - Far-right edge: whisper-soft muted Signature Prism violet/cyan/rose mist emerging gently.
    """
    # A) High-res 1920x1080 static PNG
    static_img = build_seamless_velvet_backdrop(1920, 1080, phase=0.4, wing_strength=1.0, include_stars=True)
    static_path = os.path.join(ITCH_DIR, "16_itchio_bg_seamless_velvet_static_1920x1080.png")
    static_img.convert("RGB").save(static_path, "PNG", optimize=True)

    # B) Ultra-calm, sensory-safe 4-second breathing GIF (< 1.2 MB, well under itch.io's 3 MB limit)
    gw, gh = 960, 540
    n_frames = 16
    frames_rgb = []
    for k in range(n_frames):
        ph = 2.0 * math.pi * k / n_frames
        im = build_seamless_velvet_backdrop(gw, gh, phase=ph, wing_strength=1.0, include_stars=True).convert("RGB")
        frames_rgb.append(im)

    # Shared 64-color palette with NO dither across the solid #0D0C14 center so center stays dead-flat #0D0C14
    ref_pal = frames_rgb[0].quantize(colors=64, method=Image.Quantize.MEDIANCUT)
    pal_frames = [f.quantize(palette=ref_pal, dither=Image.Dither.NONE) for f in frames_rgb]

    gif_path = os.path.join(ITCH_DIR, "17_itchio_bg_seamless_velvet_animated.gif")
    pal_frames[0].save(
        gif_path,
        save_all=True,
        append_images=pal_frames[1:],
        duration=250,
        loop=0,
        optimize=True,
    )
    return static_path, gif_path


def generate_main_bw_profile_emblem():
    """4. Square 1024x1024 Creator Profile Emblem: Main Black & White Crew Charity + Fiery Phoenix
    + Awakened B&W->Prism Crest + Flaree on unified Velvet Obsidian (#0D0C14).
    """
    S = 1024
    canvas = build_seamless_velvet_backdrop(S, S, phase=0.5, wing_strength=1.35, include_stars=True)

    # Subtle B&W -> Living Color studio aura behind main portrait
    halo = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.ellipse((110, 120, 620, 760), fill=(225, 232, 248, 34))
    hd.ellipse((340, 100, 910, 780), fill=(157, 78, 221, 52))
    hd.ellipse((420, 180, 920, 760), fill=(0, 229, 255, 38))
    hd.ellipse((320, 140, 820, 620), fill=(250, 190, 55, 32))
    halo = halo.filter(ImageFilter.GaussianBlur(radius=56))
    canvas = Image.alpha_composite(canvas, halo)

    canvas = draw_crew_style_prism_ribbons(canvas, y_bottom_anchor=0.87, y_top_anchor=0.10)

    # Real Fiery Phoenix rising behind right shoulder
    if os.path.exists(PHOENIX_REAL_PATH):
        phx = cab.cutout_phoenix_companion(target_h=540, flip_h=False)
        phx_w, phx_h = phx.size
        canvas.alpha_composite(phx, (S - phx_w + 46, 56))

    # Main Black & White Crew Charity centered proudly
    hero = extract_main_bw_charity_cutout()
    h_h = 840
    h_w = int(round(hero.width * (h_h / hero.height)))
    hero_r = hero.resize((h_w, h_h), Image.Resampling.LANCZOS)
    hx = (S - h_w) // 2 - 24
    hy = 88

    # Soft studio edge rim behind Main B&W Charity
    alpha_h = hero_r.split()[3]
    rim_img = Image.new("RGBA", (h_w + 48, h_h + 48), (0, 0, 0, 0))
    rim_mask = Image.new("L", (h_w + 48, h_h + 48), 0)
    rim_mask.paste(alpha_h, (24, 24))
    rim_mask = rim_mask.filter(ImageFilter.MaxFilter(7)).filter(ImageFilter.GaussianBlur(radius=14))
    rim_img.paste((220, 210, 255, 110), (0, 0), rim_mask)
    canvas.alpha_composite(rim_img, (hx - 24, hy - 24))
    canvas.alpha_composite(hero_r, (hx, hy))

    # Awakened B&W -> Living Color C+Infinity Crest in top-left corner
    if os.path.exists(AWAKENED_LOGO_REAL_PHOENIX):
        logo = Image.open(AWAKENED_LOGO_REAL_PHOENIX).convert("RGBA")
        lb = logo.getbbox()
        if lb:
            logo = logo.crop(lb)
        logo.thumbnail((220, 220), Image.Resampling.LANCZOS)
        canvas.alpha_composite(logo, (42, 42))

    # Flaree Collector Medallion in bottom-right corner
    flaree_med = extract_flaree_medallion(tile="creative", size=214)
    canvas.alpha_composite(flaree_med, (S - 248, S - 252))

    # Bottom clean obsidian title lockup scrim
    sarr = np.zeros((S, S, 4), dtype=np.uint8)
    yy = np.linspace(0.0, 1.0, S)[:, None]
    bmask = np.clip((yy - 0.72) / 0.22, 0.0, 1.0)
    sarr[:, :, :3] = [13, 12, 20]
    sarr[:, :, 3] = (bmask * 228).astype(np.uint8)
    canvas = Image.alpha_composite(canvas, Image.fromarray(sarr, mode="RGBA"))

    f_t = g.load_font(60, bold=True)
    f_s = g.load_font(22, bold=True)
    cab.draw_hero_title_shadow(canvas, 50, S - 146, "Charity's 411 World", f_t)
    d = ImageDraw.Draw(canvas)
    d.text((52, S - 74), "A World of Different Thinking  \u2022  Adventure \u2022 Create \u2022 Connect", font=f_s, fill=(250, 214, 92, 255))

    out_path = os.path.join(LOGO_DIR, "06_main_bw_charity_awakened_1024x1024.png")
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
        ("Primary Title (<434)", 33, True, 116, "Charity's 411 World", 434),
        ("Primary Tag1 (<434)", 13, True, 116, "Adventure \u2022 Create \u2022 Connect", 434),
        ("Primary Mission1 (<434)", 13, False, 24, "Bridging communication, diversity & togetherness", 434),
        ("Primary Mission3 (<434)", 13, False, 24, "& different thinkers discover their special powers.", 434),
        ("Primary Foot (<434)", 11, True, 24, "From Black & White into Living Color  \u2022  charitys411world.itch.io", 434),
        ("Primary StageLbl (<865)", 11, True, 666, "WITH THE CO-OP STREAMING CREW", 865),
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

    p1, bwsz = generate_primary_main_bw_banner()
    print(f"[1/5] Primary Main B&W Crew Charity + Stage Banner: {p1} ({os.path.getsize(p1)/1024:.1f} KB), bw_cutout={bwsz}")

    p2 = generate_coop_crew_banner()
    print(f"[2/5] Alternate Co-Op Crew Banner (Upper Portraits Only): {p2} ({os.path.getsize(p2)/1024:.1f} KB)")

    p3s, p3g = generate_seamless_velvet_backgrounds()
    print(f"[3/5] Seamless Velvet Static BG: {p3s} ({os.path.getsize(p3s)/1024:.1f} KB)")
    print(f"      Seamless Velvet Animated GIF: {p3g} ({os.path.getsize(p3g)/1024/1024:.2f} MB)")

    p4 = generate_main_bw_profile_emblem()
    print(f"[4/5] Square Main B&W Charity Awakened Emblem: {p4} ({os.path.getsize(p4)/1024:.1f} KB)")

    vp, dp, sp, gp = generate_upcoming_games_preview_kit()
    print(f"[5/5] Upcoming Games Showcase Banner: {gp} ({os.path.getsize(gp)/1024:.1f} KB)")
    print(f"      Previews synced to docs/showcase/: versenary={os.path.getsize(vp)/1024:.0f}KB, depthbound={os.path.getsize(dp)/1024:.0f}KB, space_frontier={os.path.getsize(sp)/1024:.0f}KB")


if __name__ == "__main__":
    main()

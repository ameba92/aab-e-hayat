import math
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageOps

ART_DIR = Path(r"C:\Users\Abdul\.gemini\antigravity\brain\459b323a-b81f-4733-a480-f2aec6114201")
ROOT = Path(r"c:\Users\Abdul\Documents\antigravity\Development\quran-100-ahkam")
OUT_DIR = ROOT / "frontend" / "public" / "backgrounds" / "cards"
OUT_DIR.mkdir(parents=True, exist_ok=True)
ANDROID_RES = ROOT / "mobile-android" / "src-tauri" / "gen" / "android" / "app" / "src" / "main" / "res"

MASTERS = {
    "lake": ART_DIR / "cmd_002_1798198168903.jpg",
    "sunrise": ART_DIR / "cmd_003_1798198183534.jpg",
    "door": ART_DIR / "cmd_011_1798198185566.jpg",
    "mountain": ART_DIR / "cmd_021_1798198173652.jpg",
    "fountain": ART_DIR / "cmd_022_1798198202401.jpg",
    "rain": ART_DIR / "cmd_031_1798198171796.jpg",
    "lantern": ART_DIR / "cmd_032_1798198183750.jpg",
    "bronze": ART_DIR / "cmd_041_1798198166364.jpg",
    "cypress": ART_DIR / "cmd_042_1798198177631.jpg",
    "colonnade": ART_DIR / "cmd_043_1798198198248.jpg",
    "sanctuary": ART_DIR / "bg_emerald_sanctuary_1798186458484.jpg",
    "courtyard": ART_DIR / "bg_fajr_courtyard_1798186470059.jpg",
    "ottoman": ART_DIR / "bg_ottoman_night_1798186482936.jpg",
}

SEMANTIC_MAP = {
    1: "lantern", 2: "lake", 3: "sunrise", 4: "mountain", 5: "rain",
    6: "lake", 7: "ottoman", 8: "colonnade", 9: "courtyard", 10: "door",
    11: "door", 12: "bronze", 13: "sanctuary", 14: "lantern", 15: "ottoman",
    16: "bronze", 17: "colonnade", 18: "courtyard", 19: "sunrise", 20: "colonnade",
    21: "mountain", 22: "fountain", 23: "ottoman", 24: "cypress", 25: "lantern",
    26: "bronze", 27: "lake", 28: "sunrise", 29: "lake", 30: "door",
    31: "rain", 32: "lantern", 33: "courtyard", 34: "fountain", 35: "lake",
    36: "lantern", 37: "sunrise", 38: "cypress", 39: "courtyard", 40: "mountain",
    41: "bronze", 42: "cypress", 43: "colonnade", 44: "courtyard", 45: "ottoman",
    46: "rain", 47: "fountain", 48: "bronze", 49: "mountain", 50: "sanctuary",
    51: "ottoman", 52: "fountain", 53: "sanctuary", 54: "door", 55: "rain",
    56: "lake", 57: "sunrise", 58: "colonnade", 59: "mountain", 60: "courtyard",
    61: "cypress", 62: "colonnade", 63: "bronze", 64: "mountain", 65: "lantern",
    66: "fountain", 67: "bronze", 68: "sunrise", 69: "lake", 70: "lantern",
    71: "sanctuary", 72: "courtyard", 73: "fountain", 74: "rain", 75: "sunrise",
    76: "lantern", 77: "mountain", 78: "cypress", 79: "ottoman", 80: "door",
    81: "door", 82: "sanctuary", 83: "cypress", 84: "bronze", 85: "sanctuary",
    86: "fountain", 87: "sunrise", 88: "mountain", 89: "ottoman", 90: "rain",
    91: "sunrise", 92: "lantern", 93: "colonnade", 94: "ottoman", 95: "courtyard",
    96: "sanctuary", 97: "cypress", 98: "fountain", 99: "rain", 100: "courtyard",
}

PALETTES = [
    (16, 72, 60),   # luminous emerald
    (22, 52, 92),   # vibrant sapphire
    (74, 54, 22),   # warm golden amber
    (14, 68, 76),   # turquoise night
    (54, 34, 78),   # royal twilight violet
    (34, 74, 46),   # garden jade
    (68, 46, 30),   # warm copper
    (22, 46, 72),   # fajr blue
]

TARGET_W, TARGET_H = 720, 1280

def fit_portrait(img: Image.Image, crop_shift: float, flip: bool) -> Image.Image:
    if flip:
        img = ImageOps.mirror(img)
    w, h = img.size
    target_ratio = TARGET_W / TARGET_H
    cur_ratio = w / h
    if cur_ratio > target_ratio:
        new_w = int(h * target_ratio)
        max_x = max(0, w - new_w)
        x0 = int(max_x * crop_shift)
        img = img.crop((x0, 0, x0 + new_w, h))
    else:
        new_h = int(w / target_ratio)
        max_y = max(0, h - new_h)
        y0 = int(max_y * crop_shift)
        img = img.crop((0, y0, w, y0 + new_h))
    return img.resize((TARGET_W, TARGET_H), Image.Resampling.LANCZOS)

def enhance_vibrant_scene(base: Image.Image, cmd_id: int, tint_rgb: tuple) -> Image.Image:
    rng = random.Random(cmd_id * 7919 + 1337)
    # Boost brightness, vibrancy, and clarity so every card visibly showcases its background art!
    img = ImageEnhance.Brightness(base).enhance(1.24)
    img = ImageEnhance.Color(img).enhance(1.22 + ((cmd_id * 11) % 18) / 100.0)
    img = ImageEnhance.Contrast(img).enhance(1.08)
    rgba = img.convert("RGBA")

    # Light atmospheric color tint (very subtle, keeps scenery vivid)
    tint_layer = Image.new("RGBA", (TARGET_W, TARGET_H), (*tint_rgb, 28))
    rgba = Image.alpha_composite(rgba, tint_layer)

    # Warm glowing lantern/sunbeam orb near top or bottom for rich ambient depth
    glow = Image.new("RGBA", (TARGET_W, TARGET_H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gx = rng.randint(120, TARGET_W - 120)
    gy = rng.choice([rng.randint(120, 320), rng.randint(TARGET_H - 320, TARGET_H - 120)])
    glow_color = (248, 220, 134) if cmd_id % 3 != 0 else (110, 238, 216)
    for r in range(280, 24, -24):
        alpha = int(26 * (1 - r / 300))
        gd.ellipse((gx - r, gy - r, gx + r, gy + r), fill=(*glow_color, alpha))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=30))
    rgba = Image.alpha_composite(rgba, glow)

    # Crisp golden stardust motes
    motes = Image.new("RGBA", (TARGET_W, TARGET_H), (0, 0, 0, 0))
    md = ImageDraw.Draw(motes)
    count = 42 if cmd_id in (4, 51, 61, 77, 82, 85, 87) else 20
    for _ in range(count):
        mx = rng.randint(24, TARGET_W - 24)
        my = rng.choice([rng.randint(24, 380), rng.randint(TARGET_H - 380, TARGET_H - 24)])
        mr = rng.choice([1, 2, 2, 3])
        ma = rng.randint(70, 185)
        md.ellipse((mx - mr, my - mr, mx + mr, my + mr), fill=(255, 244, 206, ma))
    rgba = Image.alpha_composite(rgba, motes)

    return rgba.convert("RGB")

# 1. Regenerate all 100 vivid WebP backgrounds
loaded_masters = {k: Image.open(p).convert("RGB") for k, p in MASTERS.items()}
total_bytes = 0
for cmd_id in range(1, 101):
    key = SEMANTIC_MAP[cmd_id]
    src = loaded_masters[key]
    crop_shift = ((cmd_id * 37) % 100) / 100.0
    flip = (cmd_id % 2 == 0) and key not in ("door", "lantern")
    img = fit_portrait(src, crop_shift, flip)
    palette = PALETTES[(cmd_id * 3 + len(key)) % len(PALETTES)]
    final_img = enhance_vibrant_scene(img, cmd_id, palette)
    out_path = OUT_DIR / f"bg-{cmd_id:03d}.webp"
    final_img.save(out_path, "WEBP", quality=78, method=4)
    total_bytes += out_path.stat().st_size

print(f"Regenerated 100 vivid WebP backgrounds -> {total_bytes / (1024*1024):.2f} MB")

# 2. Properly generate ALL Android Launcher & Adaptive Icons directly into gen/android/res!
icon_raw = Image.open(ART_DIR / "aab_e_hayat_app_icon_1798198178566.jpg").convert("RGBA")
icon_raw.resize((1024, 1024), Image.Resampling.LANCZOS).save(ROOT / "app-icon-source.png", "PNG")
icon_raw.resize((512, 512), Image.Resampling.LANCZOS).save(ROOT / "frontend" / "public" / "app-icon.png", "PNG")

# Adaptive foreground needs 108dp canvas with icon safely centered inside inner 72dp (66%)
def make_adaptive_foreground(src_img: Image.Image, size: int) -> Image.Image:
    canvas = Image.new("RGBA", (size, size), (4, 27, 22, 255))
    inner = int(size * 0.72)
    resized = src_img.resize((inner, inner), Image.Resampling.LANCZOS)
    offset = (size - inner) // 2
    canvas.paste(resized, (offset, offset), resized)
    return canvas

def make_round_icon(src_img: Image.Image, size: int) -> Image.Image:
    sq = src_img.resize((size, size), Image.Resampling.LANCZOS)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(sq, (0, 0), mask)
    return out

DENSITIES = {
    "mipmap-mdpi": (48, 108),
    "mipmap-hdpi": (72, 162),
    "mipmap-xhdpi": (96, 216),
    "mipmap-xxhdpi": (144, 324),
    "mipmap-xxxhdpi": (192, 432),
}

for folder, (legacy_sz, fg_sz) in DENSITIES.items():
    d = ANDROID_RES / folder
    if d.exists():
        icon_raw.resize((legacy_sz, legacy_sz), Image.Resampling.LANCZOS).save(d / "ic_launcher.png", "PNG")
        make_round_icon(icon_raw, legacy_sz).save(d / "ic_launcher_round.png", "PNG")
        make_adaptive_foreground(icon_raw, fg_sz).save(d / "ic_launcher_foreground.png", "PNG")
        print(f"Updated Android icons in {folder}: legacy={legacy_sz}px, fg={fg_sz}px")

# Also update ic_launcher_background color to deep midnight emerald (#041B16)
bg_xml = ANDROID_RES / "values" / "ic_launcher_background.xml"
bg_xml.write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#041B16</color>\n</resources>\n',
    encoding="utf-8",
)
print("Updated ic_launcher_background.xml -> #041B16")

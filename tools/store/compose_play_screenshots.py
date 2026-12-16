"""Builds the English Play phone screenshots from raw emulator captures.

    python -X utf8 tools/store/compose_play_screenshots.py

Sources: store/screenshots-raw-play/NN_name.png (1080x2400 emulator captures, light theme).
Headings: the "en-US" list in store/screenshot-captions.json, one per screenshot in file order.
Output: store/screenshots-play/en-US/NN.png (1440x3088), the images Play shows in English and the
source that tools/store/localize_screenshots.py repaints for every other language.

Layout: a left-to-right blue-to-lilac gradient, the heading in the top band (rendered by headless
Edge, so every script shapes properly), and the capture inside a black rounded phone frame. The
status bar is cut off, except for captures whose name contains "notif" (the notification shade).
"""
import json
import pathlib
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from localize_screenshots import render_text  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
RAW = ROOT / "store" / "screenshots-raw-play"
OUT = ROOT / "store" / "screenshots-play" / "en-US"
CAPTIONS = ROOT / "store" / "screenshot-captions.json"

W, H = 1440, 3088
LEFT, RIGHT = (142, 172, 252), (224, 195, 252)
FRAME_X, FRAME_TOP, FRAME_BOTTOM = 95, 655, 3060
BEZEL, RADIUS = 22, 150
STATUS_BAR = 92  # px of a 1080x2400 capture at 420 dpi
NAV_BAR = 60


def gradient():
    row = Image.new("RGB", (W, 1))
    for x in range(W):
        t = x / (W - 1)
        row.putpixel((x, 0), tuple(round(a + (b - a) * t) for a, b in zip(LEFT, RIGHT)))
    return row.resize((W, H))


def compose(src, heading):
    img = gradient().convert("RGBA")
    fw, fh = W - 2 * FRAME_X, FRAME_BOTTOM - FRAME_TOP
    sw, sh = fw - 2 * BEZEL, fh - 2 * BEZEL

    cap = Image.open(src).convert("RGB")
    top = 0 if "notif" in src.stem else STATUS_BAR
    scale = sw / cap.width
    cap = cap.crop((0, top, cap.width, cap.height - NAV_BAR))
    cap = cap.resize((sw, round(cap.height * scale)), Image.LANCZOS).crop((0, 0, sw, sh))

    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [FRAME_X, FRAME_TOP + 24, FRAME_X + fw, FRAME_BOTTOM + 24], RADIUS, fill=(40, 30, 90, 90))
    img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(30)))

    frame = Image.new("RGBA", (fw, fh), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle([0, 0, fw - 1, fh - 1], RADIUS, fill=(12, 12, 14, 255))
    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sw - 1, sh - 1], RADIUS - BEZEL, fill=255)
    frame.paste(cap, (BEZEL, BEZEL), mask)
    img.alpha_composite(frame, (FRAME_X, FRAME_TOP))

    band = FRAME_TOP - 26
    img.alpha_composite(render_text(W, band, "en-US", heading, "", "gradient", (90, band - 150, 80, "center")))
    return img.convert("RGB")


def main():
    heads = json.loads(CAPTIONS.read_text(encoding="utf-8"))["en-US"]
    sources = sorted(RAW.glob("*.png"))
    if len(sources) != len(heads):
        sys.exit(f"{len(sources)} captures for {len(heads)} headings")
    OUT.mkdir(parents=True, exist_ok=True)
    for i, (src, heading) in enumerate(zip(sources, heads), 1):
        compose(src, heading).save(OUT / f"{i:02d}.png", optimize=True)
        print(f"{i:02d}.png  <- {src.name}")


if __name__ == "__main__":
    main()

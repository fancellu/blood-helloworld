"""Draws the pictures in docs/ from the web pages next to them: `python tools/draw_docs.py [CHROME]`, from the repo root.

It photographs each page with headless Chrome. The cat is the output of kitty.blood. The code in the other banners is
photographed first and then printed in dots of white and red, as blood-lang.org does with its pictures. Needs Blood and
Pillow. Adapted from Bloodwarden's script.
"""
import io, pathlib, shutil, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from PIL import Image

DOCS = pathlib.Path(__file__).resolve().parent.parent / "docs"
WHITE, RED, GROUND = (242, 242, 242), (220, 31, 58), (12, 12, 12)
BAYER = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5]

# Page, and its height in CSS pixels. Scenes are 800 wide and pages 1200.
SCENES = {"style/scene-guide": 130, "style/scene-versus": 145}
PAGES = {"banner": 500, "guide": 400, "versus": 400, "size": 545, "layers": 640, "failure-or-trap": 830, "timeout": 550}


def photograph(chrome, page, width, height, scale):
    # Each has its own profile, so that they can run at once.
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profile:
        subprocess.run([chrome, "--headless=new", "--hide-scrollbars", "--disable-lcd-text", "--no-first-run",
                        "--allow-file-access-from-files", f"--user-data-dir={profile}", "--virtual-time-budget=4000", f"--force-device-scale-factor={scale}",
                        f"--window-size={width},{height}", f"--screenshot={DOCS / (page + '.png')}",
                        (DOCS / (page + ".html")).as_uri()], check=True, capture_output=True, timeout=60)
    return Image.open(DOCS / f"{page}.png").convert("RGB")


def draw_kitty():
    picture = subprocess.run(["blood", "run", "blood_helloworld.kitty.main", "--", "260"], cwd=DOCS.parent, check=True,
                             capture_output=True).stdout
    Image.open(io.BytesIO(picture)).quantize(4).save(DOCS / "style" / "scene-kitty.png", optimize=True)


def draw_scene(chrome, page, height):
    image = photograph(chrome, page, 800, height, 1)
    cells = image.load()
    for y in range(image.height):
        for x in range(image.width):
            r, g, b = cells[x, y]
            threshold = (BAYER[y % 4 * 4 + x % 4] + 0.5) / 16
            red = r > g * 1.7
            amount = r / 255 * 1.2 - 0.1
            cells[x, y] = (RED if red else WHITE) if amount > threshold else GROUND
    image.quantize(4).save(DOCS / f"{page}.png", optimize=True)


def draw_page(chrome, page, height):
    # Few colours, so a palette loses nothing you can see and makes the files much smaller.
    picture = photograph(chrome, page, 1200, height, 2)
    picture.quantize(128, dither=Image.Dither.NONE).save(DOCS / f"{page}.png", optimize=True)


def main():
    usual = "C:/Program Files/Google/Chrome/Application/chrome.exe"
    chrome = sys.argv[1] if len(sys.argv) > 1 else shutil.which("google-chrome") or shutil.which("chrome") or usual
    draw_kitty()
    with ThreadPoolExecutor(3) as pool:
        list(pool.map(lambda scene: draw_scene(chrome, *scene), SCENES.items()))
        list(pool.map(lambda page: draw_page(chrome, *page), PAGES.items()))


main()

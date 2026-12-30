"""Adds a caption bar to the showcase screenshots for the CurseForge gallery (made with AI assistance)."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

CAPTIONS = {
    "brassanchor-scene.png": "In-game: a standing Brass Anchor and one riding a Create bearing",
    "brassanchor-closeup.png": "In-game: the chain drum turns while the anchor keeps chunks loaded",
    "brassanchor-goggles.png": "In-game: Engineer's Goggles and /brassanchor list show what is loaded",
    "brassanchor-area.png": "In-game: hold the Wrench or wear Goggles to see the loaded chunks",
    "brassanchor-chart-block.png": "In-game: the Chart Anchor",
    "brassanchor-chart-map.png": "In-game: pick single chunks on the Chart Anchor's map, in any shape",
    "brassanchor-ponder-1.png": "In-game: the Brass Anchor has its own Ponder scene (hold W)",
    "brassanchor-ponder-2.png": "In-game: Ponder explains radius, status and redstone",
    "brassanchor-ponder-3.png": "In-game: Ponder scene of the Brass Anchor",
}

src, dst = Path(sys.argv[1]), Path(sys.argv[2])
dst.mkdir(parents=True, exist_ok=True)
font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 28)
for png in sorted(src.glob("*.png")):
    img = Image.open(png).convert("RGB")
    caption = CAPTIONS.get(png.name)
    if caption:
        draw = ImageDraw.Draw(img, "RGBA")
        draw.rectangle([0, 0, img.width, 64], fill=(20, 20, 24, 200))
        draw.text((img.width // 2, 32), caption, font=font, fill=(242, 196, 106), anchor="mm")
    img.save(dst / png.name)
    print("captioned", png.name)

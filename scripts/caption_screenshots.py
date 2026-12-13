"""Adds a caption bar to the showcase screenshots for the CurseForge gallery (made with AI assistance)."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

CAPTIONS = {
    "brassanchor-scene.png": "In-game: a standing Brass Anchor and one riding a Create bearing",
    "brassanchor-closeup.png": "In-game: the chain drum turns while the anchor keeps chunks loaded",
    "brassanchor-goggles.png": "In-game: Engineer's Goggles and /brassanchor list show what is loaded",
}

src, dst = Path(sys.argv[1]), Path(sys.argv[2])
dst.mkdir(parents=True, exist_ok=True)
font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 28)
for png in sorted(src.glob("*.png")):
    img = Image.open(png).convert("RGB")
    caption = CAPTIONS.get(png.name)
    if caption:
        draw = ImageDraw.Draw(img, "RGBA")
        draw.rectangle([0, img.height - 64, img.width, img.height], fill=(20, 20, 24, 200))
        draw.text((img.width // 2, img.height - 32), caption, font=font, fill=(242, 196, 106), anchor="mm")
    img.save(dst / png.name)
    print("captioned", png.name)

"""Makes the launcher icons from assets-src/icon.png (orb on a transparent background)."""
import pathlib
from PIL import Image

root = pathlib.Path(__file__).resolve().parent.parent
src = Image.open(root / "assets-src/icon.png").convert("RGBA")
orb = src.crop(src.getchannel("A").point(lambda v: 255 if v > 8 else 0).getbbox())
side = max(orb.size)

for name, size in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
    d = root / f"res/mipmap-{name}"
    d.mkdir(parents=True, exist_ok=True)
    o = round(size * 0.96)
    # premultiplied resize, so invisible white pixels cannot leave a halo at the edge
    small = orb.convert("RGBa").resize((round(o * orb.width / side), round(o * orb.height / side)),
                                       Image.LANCZOS).convert("RGBA")
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(small, ((size - small.width) // 2, (size - small.height) // 2))
    out.save(d / "ic_launcher.png")

(root / "build").mkdir(exist_ok=True)
big = Image.open(root / "res/mipmap-xxxhdpi/ic_launcher.png")
preview = Image.new("RGBA", (512, 256), (30, 90, 160, 255))
preview.paste((235, 235, 235, 255), (256, 0, 512, 256))
for x in (32, 288):
    preview.alpha_composite(big, (x, 32))
preview.save(root / "build/icon_preview.png")

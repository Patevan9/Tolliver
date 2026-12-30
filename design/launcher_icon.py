"""Makes the launcher icon files from Patrick's original, design/icon/tolliver_icon_1024.png.

The picture fills the middle 72 of Android's 108 units, so every launcher shape shows it as drawn.
It is split into a blue background and the face, and the two together give back the original.
Run from the repository folder: python3 design/launcher_icon.py
"""
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

RES = "app/src/main/res"
N, PAD = 1024, 256
im = np.asarray(Image.open("design/icon/tolliver_icon_1024.png").convert("RGB")).astype(float)

# Everything that belongs to the face, with room for its soft shadows.
m = Image.new("L", (N, N), 0); d = ImageDraw.Draw(m)
for cx in (298, 725):
    d.ellipse((cx - 225, 285, cx + 225, 705), fill=255)
for box in ((115, 225, 470, 335), (555, 225, 910, 335), (390, 665, 635, 780)):
    d.rounded_rectangle(box, 40, fill=255)
face = np.asarray(m.filter(ImageFilter.GaussianBlur(12))).astype(float) / 255

# The blue behind the face: a smooth surface through the blue around it.
y, x = np.mgrid[0:N, 0:N] / (N / 2) - 1
terms = np.stack([x**i * y**j for i in range(7) for j in range(7 - i)], -1)
ok = face < 0.01; pick = np.flatnonzero(ok)[::37]
blue = np.stack([terms @ np.linalg.lstsq(terms.reshape(-1, terms.shape[-1])[pick], im[..., c].ravel()[pick], rcond=None)[0]
                 for c in range(3)], -1)
back = np.clip(blue * face[..., None] + im * (1 - face[..., None]), 1, 254)

# The face: just enough cover to turn the blue back into the original; the eyes are solid.
diff = im - back
need = np.where(diff > 0, diff / (255 - back), -diff / back).max(-1)
eyes = Image.new("L", (N, N), 0); d = ImageDraw.Draw(eyes)
for cx in (298, 725):
    d.ellipse((cx - 166, 372, cx + 166, 644), fill=255)
a = np.clip(np.maximum(need, np.asarray(eyes) / 255), 0, 1)
a[(face < 0.01) | (np.abs(diff).max(-1) < 2)] = 0
rgb = np.where(a[..., None] > 0, back + diff / np.maximum(a, 1e-6)[..., None], 0)
front = np.dstack([np.clip(rgb, 0, 255), a * 255]).round().astype(np.uint8)

# Past the picture's edge the blue goes on, softened so that no streaks show.
wide = Image.fromarray(np.pad(back, ((PAD, PAD), (PAD, PAD), (0, 0)), mode="edge").round().astype(np.uint8))
soft = wide.filter(ImageFilter.GaussianBlur(30))
soft.paste(wide.crop((PAD, PAD, PAD + N, PAD + N)), (PAD, PAD)); wide = soft
full = Image.new("RGBA", (N + 2 * PAD,) * 2, (0, 0, 0, 0)); full.paste(Image.fromarray(front, "RGBA"), (PAD, PAD))

whole = Image.open("design/icon/tolliver_icon_1024.png").convert("RGB")
def cut(round_):
    k = Image.new("L", (N, N), 0); d = ImageDraw.Draw(k)
    d.ellipse((0, 0, N - 1, N - 1), fill=255) if round_ else d.rounded_rectangle((0, 0, N - 1, N - 1), 200, fill=255)
    o = whole.convert("RGBA"); o.putalpha(k); return o

def premul(im, px):  # so the see-through parts leave no dark edge when shrunk
    return im.convert("RGBa").resize((px, px), Image.LANCZOS).convert("RGBA")

for name, s in (("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)):
    p = f"{RES}/mipmap-{name}/ic_launcher"
    wide.resize((int(108 * s),) * 2, Image.LANCZOS).save(p + "_background.webp", quality=95, method=6)
    premul(full, int(108 * s)).save(p + "_foreground.webp", lossless=True, method=6)
    premul(cut(False), int(48 * s)).save(p + ".webp", quality=95, method=6)
    premul(cut(True), int(48 * s)).save(p + "_round.webp", quality=95, method=6)

both = Image.alpha_composite(wide.convert("RGBA"), full).convert("RGB").crop((PAD, PAD, PAD + N, PAD + N))
e = np.abs(np.asarray(both).astype(int) - im); print("differs from the original: average %.3f, most %d of 255" % (e.mean(), e.max()))

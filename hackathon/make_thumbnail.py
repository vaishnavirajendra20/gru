"""The 3:2 project thumbnail: name, small slogan, and the app's home screen. Writes thumbnail.png (1800x1200)."""
import os, subprocess
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from make_clip import HERE, BLUE, CROP, font, rounded, shadow, text

W, H = 1800, 1200
SHOT = os.path.join(HERE, "_home.png")


def background():
    w, h = 450, 300
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    img = np.empty((h, w, 3), np.float32)
    img[:] = BLUE
    for x, y, r, col, k in [(70, 30, 170, (96, 165, 250), .6), (420, 280, 200, (29, 56, 170), .85), (400, 0, 120, (125, 120, 255), .45)]:
        a = (np.exp(-((xx - x) ** 2 + (yy - y) ** 2) / (r * r) * 2) * k)[..., None]
        img = img * (1 - a) + np.array(col, np.float32) * a
    return Image.fromarray(img.astype(np.uint8)).resize((W, H), Image.BICUBIC).convert("RGBA")


def main():
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", os.path.join(HERE, "raw", "clip1.mp4"),
                    "-frames:v", "1", "-vf", f"crop={CROP}", SHOT], check=True)
    img = background()

    rings = Image.new("RGBA", (W * 2, H * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(rings)
    for r, a in ((520, 40), (680, 28), (840, 18)):
        d.ellipse((2700 - r * 2, 1200 - r * 2, 2700 + r * 2, 1200 + r * 2), outline=(255, 255, 255, a), width=5)
    img.alpha_composite(rings.resize((W, H), Image.LANCZOS))

    # the tablet, running off the bottom edge
    sw = 660
    shot = Image.open(SHOT).convert("RGBA")
    shot = shot.resize((sw, round(sw * shot.height / shot.width)), Image.LANCZOS)
    bw, bh = sw + 44, shot.height + 44
    tablet = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    tablet.paste((13, 18, 32, 255), (0, 0), rounded((bw, bh), 56))
    tablet.paste(shot, (22, 22), rounded(shot.size, 36))
    x, y = 990, 230
    soft, pad = shadow((bw, bh), 56, 46, 150)
    img.alpha_composite(soft, (x - pad, y - pad + 30))
    img.alpha_composite(tablet, (x, y))

    left = 130
    img.alpha_composite(text("Gru", font(330, "ExtraBold")), (left - 14, 300))
    ImageDraw.Draw(img).rounded_rectangle((left, 720, left + 110, 732), 6, fill=(147, 197, 253, 255))
    img.alpha_composite(text("Think BETTER. Learn BETTER. Become BETTER.", font(34, "SemiBold")), (left, 770))
    img.alpha_composite(text("Your on-device AI study companion", font(34, "Medium"), (191, 213, 255, 255)), (left, 828))

    img.convert("RGB").save(os.path.join(HERE, "thumbnail.png"), optimize=True)
    os.remove(SHOT)


if __name__ == "__main__":
    main()

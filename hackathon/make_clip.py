"""Compose one 16:9 clip: screen recording on the left, animated feature square on the right.

Usage: python make_clip.py clip.json
"""
import json, math, os, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
FONT = os.path.join(HERE, "..", "ui", "common", "src", "main", "res", "font", "inter.ttf")
W, H, FPS = 1920, 1080, 30
PHONE = (94, 40, 678, 1000)          # x, y, width, height
CARD = (866, 60, 960, 960)
CROP = "1200:1770:0:105"             # drops the status and gesture bars
BLUE = (37, 99, 235)                 # the app's primary, #2563EB


def font(size, weight):
    f = ImageFont.truetype(FONT, size)
    f.set_variation_by_name(weight)
    return f


def clamp(x):
    return max(0.0, min(1.0, x))


def ease(x):
    return 1 - (1 - clamp(x)) ** 3


def back(x):
    x = clamp(x) - 1
    return 1 + 2.4 * x ** 3 + 1.4 * x ** 2


def rounded(size, radius, fill=255):
    big = Image.new("L", (size[0] * 3, size[1] * 3), 0)
    ImageDraw.Draw(big).rounded_rectangle((0, 0, size[0] * 3 - 1, size[1] * 3 - 1), radius * 3, fill=fill)
    return big.resize(size, Image.LANCZOS)


def shadow(size, radius, blur, alpha):
    pad = blur * 3
    s = Image.new("L", (size[0] + pad * 2, size[1] + pad * 2), 0)
    ImageDraw.Draw(s).rounded_rectangle((pad, pad, pad + size[0], pad + size[1]), radius, fill=alpha)
    out = Image.new("RGBA", s.size, (6, 18, 60, 0))
    out.putalpha(s.filter(ImageFilter.GaussianBlur(blur)))
    return out, pad


# ---- background: the app blue with slowly drifting light ----
SW, SH = 240, 135
YY, XX = np.mgrid[0:SH, 0:SW].astype(np.float32)
BLOBS = [  # x, y, radius, colour, strength, speed, phase
    (30, 20, 60, (96, 165, 250), .75, .35, 0.0),
    (200, 115, 70, (29, 56, 170), .85, .27, 2.0),
    (170, 10, 45, (125, 120, 255), .55, .42, 4.0),
    (60, 125, 55, (30, 75, 200), .70, .31, 1.0),
    (125, 65, 40, (56, 189, 248), .28, .50, 3.0),
]


def background(t):
    img = np.empty((SH, SW, 3), np.float32)
    img[:] = BLUE
    for x, y, r, col, k, sp, ph in BLOBS:
        cx, cy = x + 18 * math.sin(t * sp + ph), y + 12 * math.cos(t * sp * 1.3 + ph)
        a = (np.exp(-((XX - cx) ** 2 + (YY - cy) ** 2) / (r * r) * 2) * k)[..., None]
        img = img * (1 - a) + np.array(col, np.float32) * a
    return Image.fromarray(img.astype(np.uint8)).resize((W, H), Image.BICUBIC).convert("RGBA")


def rings(base, t):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for i, (x, y, r) in enumerate([(1750, 130, 150), (900, 970, 110), (1880, 880, 210), (820, 110, 60), (40, 1040, 170)]):
        yy = y + 22 * math.sin(t * .7 + i * 1.7)
        d.ellipse((x - r, yy - r, x + r, yy + r), outline=(255, 255, 255, 46), width=3)
    for i in range(26):
        x = (i * 397) % W
        y = (H - (t * (14 + i % 5 * 6) + i * 173)) % H
        r = 2 + i % 3
        d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 255, 255, 70))
    base.alpha_composite(layer)


def icon(kind, size=88):
    s = size * 4
    im = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, s - 1, s - 1), fill=(255, 255, 255, 255))
    c, w, u = BLUE + (255,), s // 17, s / 24
    P = lambda *p: [(a * u, b * u) for a, b in p]
    if kind == "file":
        d.line(P((8, 6), (13.5, 6), (17, 9.5), (17, 18), (8, 18), (8, 6)), c, w, "curve")
        for y in (11.5, 14.5):
            d.line(P((10.2, y), (14.8, y)), c, w)
    elif kind == "folder":
        d.line(P((5.5, 7.5), (10, 7.5), (12, 9.5), (18.5, 9.5), (18.5, 17), (5.5, 17), (5.5, 7.5)), c, w, "curve")
    elif kind == "search":
        d.ellipse((6 * u, 6 * u, 15 * u, 15 * u), outline=c, width=w)
        d.line(P((13.8, 13.8), (18, 18)), c, int(w * 1.3))
    elif kind == "check":
        d.line(P((6.5, 12.5), (10.5, 16.5), (17.5, 8)), c, int(w * 1.4), "curve")
    elif kind == "pen":
        d.line(P((7, 17), (8, 13.5), (15.5, 6), (18, 8.5), (10.5, 16), (7, 17)), c, w, "curve")
    elif kind == "lock":
        d.rounded_rectangle((7 * u, 11 * u, 17 * u, 18 * u), u, outline=c, width=w)
        d.arc((8.8 * u, 5.5 * u, 15.2 * u, 14 * u), 180, 360, c, w)
    elif kind == "moon":
        d.ellipse((6 * u, 6 * u, 18 * u, 18 * u), fill=c)
        d.ellipse((10 * u, 3.5 * u, 21 * u, 14.5 * u), fill=(255, 255, 255, 255))
    elif kind == "chart":
        for x, y in ((8, 13), (12, 8), (16, 11)):
            d.line(P((x, 17.5), (x, y)), c, int(w * 1.6))
    else:  # target
        for r, fill in ((6.5, None), (3.2, None), (1.1, c)):
            d.ellipse(((12 - r) * u, (12 - r) * u, (12 + r) * u, (12 + r) * u), outline=c, width=w, fill=fill)
    return im.resize((size, size), Image.LANCZOS)


def faded(layer, alpha):
    if alpha >= 1:
        return layer
    out = layer.copy()
    out.putalpha(layer.getchannel("A").point(lambda v: int(v * clamp(alpha))))
    return out


def text(s, f, fill=(255, 255, 255, 255)):
    box = f.getbbox(s)
    asc, desc = f.getmetrics()
    im = Image.new("RGBA", (box[2] + 8, asc + desc + 8), (0, 0, 0, 0))
    ImageDraw.Draw(im).text((2, 2), s, font=f, fill=fill)
    return im


def fit(s, size, weight, width, fill=(255, 255, 255, 255)):
    while font(size, weight).getlength(s) > width:
        size -= 2
    return text(s, font(size, weight), fill)


def put(base, layer, x, y, alpha=1.0, blur=0.0):
    if alpha <= 0.004:
        return
    if blur > 0.4:
        layer = layer.filter(ImageFilter.GaussianBlur(blur))
    base.alpha_composite(faded(layer, alpha), (int(round(x)), int(round(y))))


def main(path):
    cfg = json.load(open(path, encoding="utf-8"))
    here = os.path.dirname(os.path.abspath(path))
    rec = os.path.join(here, cfg["recording"])
    out = os.path.join(here, cfg["out"])
    speed = cfg.get("speed", 1.0)
    dur = cfg["seconds"]
    cuts = [c / speed for c in cfg.get("cuts", []) if c / speed < dur - 1]
    badge = text("wait shortened", font(26, "SemiBold"))
    cx, cy, cw, ch = CARD
    px, py, pw, ph = PHONE

    title = fit(cfg["title"], 96, "ExtraBold", cw - 130)
    tag = text(f"FEATURE  {cfg['number']:02d}", font(28, "Bold"), BLUE + (255,))
    sub = fit(cfg["subtitle"], 36, "Medium", cw - 132, (219, 231, 255, 255))
    points = [(fit(p["text"], 44, "SemiBold", cw - 132 - 170), icon(p["icon"]), p["at"]) for p in cfg["points"]]
    card_mask = rounded((cw, ch), 56)
    card_shadow, cpad = shadow((cw, ch), 56, 34, 120)
    phone_shadow, ppad = shadow((pw + 20, ph + 20), 40, 30, 150)

    mask_path = os.path.join(here, f"_mask{cfg['number']}.png")
    badge_path = os.path.join(here, f"_badge{cfg['number']}.png")
    pill = Image.new("RGBA", (badge.width + 40, 52), (0, 0, 0, 0))
    ImageDraw.Draw(pill).rounded_rectangle((0, 0, pill.width - 1, 51), 26, fill=(15, 23, 42, 225))
    pill.alpha_composite(badge, (20, (52 - badge.height) // 2 + 1))
    pill.save(badge_path)
    when = "+".join(f"between(t,{c:.2f},{c + 1.8:.2f})" for c in cuts) or "0"
    rounded((pw, ph), 30).save(mask_path)
    cmd = ["ffmpeg", "-y", "-v", "error",
           "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
           "-i", rec, "-loop", "1", "-i", mask_path, "-loop", "1", "-i", badge_path,
           "-filter_complex",
           f"[1:v]setpts=PTS/{speed},fps={FPS},crop={CROP},scale={pw}:{ph}:flags=lanczos,tpad=stop_mode=clone:stop_duration={dur},format=rgba[v];"
           f"[2:v]format=gray[m];[v][m]alphamerge[p];[0:v][p]overlay={px}:{py}:shortest=0[b];"
           f"[b][3:v]overlay={px}+({pw}-w)/2:{py + ph - 76}:enable='{when}':shortest=0,"
           f"fade=t=in:d=0.5,fade=t=out:st={dur - 0.5}:d=0.5,format=yuv420p[o]",
           "-map", "[o]", "-t", str(dur), "-c:v", "libx264", "-crf", "18", "-preset", "medium", out]
    enc = subprocess.Popen(cmd, stdin=subprocess.PIPE)

    for n in range(int(dur * FPS)):
        t = n / FPS
        frame = background(t)
        rings(frame, t)

        # phone body
        frame.alpha_composite(phone_shadow, (px - 10 - ppad, py - 10 - ppad + 14))
        ImageDraw.Draw(frame).rounded_rectangle((px - 10, py - 10, px + pw + 10, py + ph + 10), 40, fill=(15, 23, 42, 255))

        # glass card, rising into place
        rise = (1 - ease(t / 0.9)) * 70
        a = ease(t / 0.7)
        y0 = int(cy + rise)
        frame.alpha_composite(faded(card_shadow, a), (cx - cpad, y0 - cpad + 18))
        glass = frame.crop((cx, y0, cx + cw, y0 + ch)).filter(ImageFilter.GaussianBlur(26))
        glass.alpha_composite(Image.new("RGBA", (cw, ch), (255, 255, 255, 30)))
        d = ImageDraw.Draw(glass)
        # one sweep of light across the card
        sweep = -300 + (t - 0.8) * 1100
        if -300 < sweep < cw + 700:
            light = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
            ImageDraw.Draw(light).polygon([(sweep, 0), (sweep + 150, 0), (sweep - 250, ch), (sweep - 400, ch)], fill=(255, 255, 255, 38))
            glass.alpha_composite(light.filter(ImageFilter.GaussianBlur(30)))
        edge = Image.new("RGBA", (cw * 2, ch * 2), (0, 0, 0, 0))
        ImageDraw.Draw(edge).rounded_rectangle((1, 1, cw * 2 - 2, ch * 2 - 2), 112, outline=(255, 255, 255, 110), width=4)
        glass.alpha_composite(edge.resize((cw, ch), Image.LANCZOS))
        panel = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
        panel.paste(glass, (0, 0), card_mask)
        frame.alpha_composite(faded(panel, a), (cx, y0))

        # heading
        k = ease((t - 0.35) / 0.6)
        pill = Image.new("RGBA", (tag.width + 48, 58), (0, 0, 0, 0))
        ImageDraw.Draw(pill).rounded_rectangle((0, 0, pill.width - 1, 57), 29, fill=(255, 255, 255, 255))
        pill.alpha_composite(tag, (24, (58 - tag.height) // 2 + 1))
        put(frame, pill, cx + 66 - (1 - k) * 40, y0 + 62, k)
        k = ease((t - 0.55) / 0.7)
        put(frame, title, cx + 62, y0 + 142 + (1 - k) * 46, k, (1 - k) * 12)
        k = ease((t - 0.9) / 0.7)
        put(frame, sub, cx + 66, y0 + 272 + (1 - k) * 24, k)
        bar = int(170 * ease((t - 1.0) / 0.8))
        if bar > 8:
            ImageDraw.Draw(frame).rounded_rectangle((cx + 66, y0 + 340, cx + 66 + bar, y0 + 350), 5, fill=(147, 197, 253, 255))

        # points, one by one
        for i, (label, ico, at) in enumerate(points):
            q = (t - at) / 0.65
            if q <= 0:
                continue
            k = ease(q)
            row = Image.new("RGBA", (cw - 132, 120), (0, 0, 0, 0))
            next_at = points[i + 1][2] if i + 1 < len(points) else 1e9
            lit = ease((t - at) / 0.3) * (1 - ease((t - next_at) / 0.4))
            ImageDraw.Draw(row).rounded_rectangle((0, 0, row.width - 1, 119), 34,
                                                  fill=(255, 255, 255, int(26 + 40 * lit)),
                                                  outline=(255, 255, 255, int(45 + 120 * lit)), width=2)
            row.alpha_composite(label, (142, (120 - label.height) // 2 + 1))
            x = cx + 66 + (1 - k) * 130
            y = y0 + 388 + i * 136
            put(frame, row, x, y, k, (1 - k) * 6)
            s = max(1, int(84 * back((t - at - 0.1) / 0.55)))
            put(frame, ico.resize((s, s), Image.LANCZOS), x + 66 - s / 2, y + 60 - s / 2, k)
            ripple = (t - at - 0.25) / 0.7
            if 0 < ripple < 1:
                r = 42 + 34 * ease(ripple)
                ring = Image.new("RGBA", (180, 180), (0, 0, 0, 0))
                ImageDraw.Draw(ring).ellipse((90 - r, 90 - r, 90 + r, 90 + r), outline=(255, 255, 255, int(190 * (1 - ripple))), width=3)
                frame.alpha_composite(ring, (int(x + 66 - 90), int(y + 60 - 90)))

        # where this clip sits among all of them
        d = ImageDraw.Draw(frame)
        x = cx + cw / 2 - (cfg["total"] * 26 + 26) / 2
        for i in range(1, cfg["total"] + 1):
            wdt = 40 if i == cfg["number"] else 14
            d.rounded_rectangle((x, y0 + ch - 34, x + wdt, y0 + ch - 20), 7,
                                fill=(255, 255, 255, 255) if i == cfg["number"] else (170, 195, 250, 255))
            x += wdt + 12

        frame_done = frame.convert("RGB")
        enc.stdin.write(frame_done.tobytes())
    enc.stdin.close()
    if enc.wait():
        sys.exit("ffmpeg failed")
    os.remove(mask_path)
    os.remove(badge_path)
    square = out.replace(".mp4", "_square.mp4")
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", out, "-vf", f"crop={cw}:{ch}:{cx}:{cy}",
                    "-c:v", "libx264", "-crf", "18", square], check=True)
    print(out, square)


if __name__ == "__main__":
    main(sys.argv[1])

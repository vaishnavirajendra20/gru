"""The opening video: the problem, then the name. No app footage. Writes clips/clip0_intro.mp4."""
import os, subprocess, sys
from PIL import Image, ImageDraw, ImageFilter
from make_clip import (W, H, FPS, BLUE, HERE, font, ease, back, rounded, shadow, background, rings, icon, faded,
                       text, put)

DUR = 24.0
OUT = os.path.join(HERE, "clips", "clip0_intro.mp4")
WHITE, SOFT = (255, 255, 255, 255), (219, 231, 255, 255)


def centred(frame, layer, y, t, start, end, rise=46):
    """Rises and sharpens in at `start`, lifts away at `end`."""
    i, o = ease((t - start) / 0.7), ease((t - end) / 0.45)
    a = i * (1 - o)
    put(frame, layer, (W - layer.width) / 2, y + (1 - i) * rise - o * rise, a, (1 - i) * 12 + o * 8)


def words(lines, width, size, weight, fill):
    f = font(size, weight)
    out = Image.new("RGBA", (width, int(size * 1.35) * len(lines) + 16), (0, 0, 0, 0))
    for n, line in enumerate(lines):
        im = text(line, f, fill)
        out.alpha_composite(im, ((width - im.width) // 2, int(size * 1.35) * n))
    return out


def card(kind, head, body):
    w, h = 520, 520
    mask = rounded((w, h), 48)
    face = Image.new("RGBA", (w, h), (255, 255, 255, 34))
    edge = Image.new("RGBA", (w * 2, h * 2), (0, 0, 0, 0))
    ImageDraw.Draw(edge).rounded_rectangle((1, 1, w * 2 - 2, h * 2 - 2), 96, outline=(255, 255, 255, 120), width=4)
    face.alpha_composite(edge.resize((w, h), Image.LANCZOS))
    face.alpha_composite(icon(kind, 120), ((w - 120) // 2, 62))
    face.alpha_composite(words(head, w, 46, "Bold", WHITE), (0, 226))
    face.alpha_composite(words(body, w, 30, "Medium", SOFT), (0, 372))
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    out.paste(face, (0, 0), mask)
    return out


def main():
    a1 = text("Students now study with AI.", font(82, "ExtraBold"))
    a2 = text("But too often, it does the thinking for them.", font(52, "Medium"), SOFT)
    head = text("The problem", font(72, "ExtraBold"))
    cards = [
        (card("chat" if False else "target", ["Answers,", "not learning"], ["Copying a reply teaches", "very little."]), 3.4),
        (card("lock", ["Online, and", "out of your hands"], ["Needs internet, and your", "work leaves the device."]), 7.0),
        (card("file", ["It doesn't know", "your notes"], ["General answers, hard", "to check."]), 12.0),
    ]
    q1 = text("So we built an AI that helps", font(76, "ExtraBold"))
    q2 = text("you actually learn.", font(76, "ExtraBold"), (147, 197, 253, 255))
    name = text("Gru", font(240, "ExtraBold"))
    tag = text("Your books. Your tutor. Your device.", font(56, "SemiBold"), SOFT)
    pills = []
    for s in ("Learn, don't copy", "Your own material", "Works offline"):
        label = text(s, font(34, "Bold"), BLUE + (255,))
        pill = Image.new("RGBA", (label.width + 60, 76), (0, 0, 0, 0))
        ImageDraw.Draw(pill).rounded_rectangle((0, 0, pill.width - 1, 75), 38, fill=WHITE)
        pill.alpha_composite(label, (30, (76 - label.height) // 2 + 1))
        pills.append(pill)
    drop, pad = shadow((520, 520), 48, 30, 120)

    enc = subprocess.Popen(
        ["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
         "-vf", f"fade=t=in:d=0.6,fade=t=out:st={DUR - 0.5}:d=0.5,format=yuv420p",
         "-c:v", "libx264", "-crf", "18", "-preset", "medium", OUT], stdin=subprocess.PIPE)
    for n in range(int(DUR * FPS)):
        t = n / FPS
        frame = background(t)
        rings(frame, t)

        if t < 3.6:
            centred(frame, a1, 400, t, 0.3, 2.8)
            centred(frame, a2, 560, t, 1.0, 2.9)
        if 2.9 < t < 16.6:
            centred(frame, head, 120, t, 3.0, 15.4)
            for i, (c, at) in enumerate(cards):
                q = (t - at) / 0.75
                if q <= 0:
                    continue
                k, o = ease(q), ease((t - 15.3 - i * 0.12) / 0.5)
                x, y = 130 + i * 570, 330 + (1 - back(q)) * 120 - o * 90
                a = k * (1 - o)
                glass = frame.crop((x, int(y), x + 520, int(y) + 520)).filter(ImageFilter.GaussianBlur(24))
                under = Image.new("RGBA", (520, 520), (0, 0, 0, 0))
                under.paste(glass, (0, 0), rounded((520, 520), 48))
                frame.alpha_composite(faded(drop, a), (x - pad, int(y) - pad + 18))
                put(frame, under, x, y, a)
                put(frame, c, x, y, a)
        if 15.8 < t < 19.2:
            centred(frame, q1, 405, t, 16.0, 18.3)
            centred(frame, q2, 525, t, 16.5, 18.4)
        if t > 18.6:
            q = (t - 18.7) / 0.8
            if q > 0:
                s = 0.6 + 0.4 * back(q)
                big = name.resize((int(name.width * s), int(name.height * s)), Image.LANCZOS)
                put(frame, big, (W - big.width) / 2, 390 - big.height / 2, ease(q), (1 - ease(q)) * 10)
                ring = Image.new("RGBA", (W, H), (0, 0, 0, 0))
                p = ease((t - 18.9) / 1.4)
                r = 120 + 520 * p
                ImageDraw.Draw(ring).ellipse((W / 2 - r, 390 - r, W / 2 + r, 390 + r), outline=(255, 255, 255, int(120 * (1 - p))), width=4)
                frame.alpha_composite(ring)
            centred(frame, tag, 560, t, 19.6, 99)
            x = (W - sum(p.width for p in pills) - 36 * 2) / 2
            for i, p in enumerate(pills):
                k = ease((t - 20.4 - i * 0.3) / 0.6)
                put(frame, p, x, 700 + (1 - k) * 40, k)
                x += p.width + 36
        enc.stdin.write(frame.convert("RGB").tobytes())
    enc.stdin.close()
    if enc.wait():
        sys.exit("ffmpeg failed")
    print(OUT)


if __name__ == "__main__":
    main()

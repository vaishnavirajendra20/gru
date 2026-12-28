"""The ending video: the slogan, then the name. Writes clips/clip10_ending_long.mp4."""
import os, subprocess, sys
from PIL import Image, ImageDraw, ImageFilter
from make_clip import W, H, FPS, BLUE, HERE, font, ease, back, background, rings, text, put

DUR = 16.0
OUT = os.path.join(HERE, "clips", "clip10_ending_long.mp4")
WHITE, SOFT, LIGHT = (255, 255, 255, 255), (219, 231, 255, 255), (147, 197, 253, 255)


def burst(frame, cx, cy, p, reach):
    """A ring that opens out and fades."""
    if not 0 < p < 1:
        return
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    r = 60 + reach * ease(p)
    ImageDraw.Draw(layer).ellipse((cx - r, cy - r, cx + r, cy + r), outline=(255, 255, 255, int(130 * (1 - p))), width=4)
    frame.alpha_composite(layer)


def main():
    lines = []
    for verb, at in (("Think", 3.0), ("Learn", 4.4), ("Become", 5.8)):
        a = text(verb + " ", font(124, "SemiBold"), SOFT)
        b = text("BETTER.", font(124, "ExtraBold"))
        lines.append((a, b, at))
    name = text("Gru", font(230, "ExtraBold"))
    slogan = text("Think BETTER.  Learn BETTER.  Become BETTER.", font(52, "Bold"), LIGHT)
    thanks = text("Thank you", font(40, "Medium"), SOFT)

    lead = text("Studying should leave you sharper.", font(72, "ExtraBold"))
    tag = text("Your books. Your tutor. Your device.", font(44, "SemiBold"), SOFT)

    enc = subprocess.Popen(
        ["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
         "-vf", f"fade=t=in:d=1.0,fade=t=out:st={DUR - 2.2}:d=2.2,format=yuv420p",
         "-c:v", "libx264", "-crf", "18", "-preset", "medium", OUT], stdin=subprocess.PIPE)
    for n in range(int(DUR * FPS)):
        t = n / FPS
        frame = background(t)
        rings(frame, t)
        if t < 3.2:
            k, o = ease((t - 0.6) / 0.8), ease((t - 2.4) / 0.6)
            put(frame, lead, (W - lead.width) / 2, 480 + (1 - k) * 40 - o * 60, k * (1 - o), (1 - k) * 10 + o * 8)
        if t < 9.2:
            o = ease((t - 8.3) / 0.8)
            for i, (a, b, at) in enumerate(lines):
                k = ease((t - at) / 0.6)
                if k <= 0:
                    continue
                y = 250 + i * 190 - o * 70
                x = (W - a.width - b.width) / 2
                put(frame, a, x - (1 - k) * 90, y, k * (1 - o), (1 - k) * 10 + o * 8)
                pop = (t - at - 0.25) / 0.55
                if pop > 0:
                    s = 0.7 + 0.3 * back(pop)
                    big = b.resize((int(b.width * s), int(b.height * s)), Image.LANCZOS)
                    put(frame, big, x + a.width + (b.width - big.width) / 2, y + (b.height - big.height) / 2,
                        ease(pop) * (1 - o), o * 8)
                    bar = int(b.width * ease((t - at - 0.45) / 0.5))
                    if bar > 8 and o < 1:
                        line = Image.new("RGBA", (bar, 10), (0, 0, 0, 0))
                        ImageDraw.Draw(line).rounded_rectangle((0, 0, bar - 1, 9), 5, fill=LIGHT)
                        put(frame, line, x + a.width + 2, y + 158, 1 - o)
        q = (t - 8.9) / 1.0
        if q > 0:
            s = 0.6 + 0.4 * back(q)
            big = name.resize((int(name.width * s), int(name.height * s)), Image.LANCZOS)
            burst(frame, W / 2, 390, (t - 9.2) / 2.2, 640)
            burst(frame, W / 2, 390, (t - 9.8) / 2.2, 520)
            put(frame, big, (W - big.width) / 2, 390 - big.height / 2, ease(q), (1 - ease(q)) * 10)
            k = ease((t - 10.0) / 0.8)
            put(frame, slogan, (W - slogan.width) / 2, 580 + (1 - k) * 40, k, (1 - k) * 8)
            k = ease((t - 11.0) / 0.8)
            put(frame, tag, (W - tag.width) / 2, 680 + (1 - k) * 30, k)
            k = ease((t - 12.2) / 0.9)
            put(frame, thanks, (W - thanks.width) / 2, 820 + (1 - k) * 30, k)
        enc.stdin.write(frame.convert("RGB").tobytes())
    enc.stdin.close()
    if enc.wait():
        sys.exit("ffmpeg failed")
    print(OUT)


if __name__ == "__main__":
    main()

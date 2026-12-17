#!/usr/bin/env python3
"""Regenerates the logo exports in docs/brand/ and the Android launcher/splash vectors.

Run from the repository root:  python3 docs/brand/build_assets.py
PNG export needs `rsvg-convert` (librsvg2-bin).
"""
import math
import pathlib
import subprocess

ROOT = pathlib.Path(__file__).resolve().parents[2]
BRAND = ROOT / "docs" / "brand"
RES = ROOT / "android" / "app" / "src" / "main" / "res"

PINE, PINE_LIFT, EMBER, EMBER_LIFT, SAND, NIGHT = "#1F4D3A", "#8FCBA6", "#E8743B", "#F2915F", "#F6F1E7", "#0E1411"
RING_ON_PINE = "#2D6650"

# The mark in a 100x100 box: a zig-zag trail climbing to a summit dot.
POINTS = [(22, 84), (78, 70), (24, 56), (76, 42), (34, 28), (56, 14)]
SUMMIT, SUMMIT_R, STROKE = (56, 14), 7, 8


def rings(cx, cy, n, first, step, seed=3, wobble=0.13, squash=0.82, pts=64):
    """Closed wobbly contour rings as SVG path data."""
    out = []
    for k in range(n):
        r = first + step * k
        d = []
        for i in range(pts + 1):
            a = 2 * math.pi * i / pts
            bump = wobble * (0.8 * math.sin(2 * a + seed + k * 0.07) + 0.5 * math.sin(3 * a + seed * 1.7 - k * 0.07) + 0.3 * math.sin(5 * a + seed * 2.3))
            rr = r * (1 + bump)
            d.append(f"{'M' if i == 0 else 'L'}{cx + rr * math.cos(a):.1f},{cy + rr * math.sin(a) * squash:.1f}")
        out.append("".join(d) + "Z")
    return out


def trail_d(scale=1.0, ox=0.0, oy=0.0):
    pts = [(ox + x * scale, oy + y * scale) for x, y in POINTS]
    return "M" + " L".join(f"{x:.2f},{y:.2f}" for x, y in pts)


def svg(w, h, body, bg=None):
    rect = f'<rect width="{w}" height="{h}" fill="{bg}"/>' if bg else ""
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">{rect}{body}</svg>\n'


def mark_body(trail, summit, scale=1.0, ox=0.0, oy=0.0):
    sx, sy = ox + SUMMIT[0] * scale, oy + SUMMIT[1] * scale
    return (
        f'<path d="{trail_d(scale, ox, oy)}" fill="none" stroke="{trail}" stroke-width="{STROKE * scale:.2f}" stroke-linecap="round" stroke-linejoin="round"/>'
        f'<circle cx="{sx:.2f}" cy="{sy:.2f}" r="{SUMMIT_R * scale:.2f}" fill="{summit}"/>'
    )


def tile(size=512):
    s = size / 100
    contour = "".join(f'<path d="{d}" fill="none" stroke="{RING_ON_PINE}" stroke-width="{0.5 * s:.1f}"/>' for d in rings(56 * s, 14 * s, 9, 9 * s, 8.5 * s))
    clip = f'<clipPath id="r"><rect width="{size}" height="{size}" rx="{size * 0.22:.0f}"/></clipPath>'
    return svg(size, size, f"<defs>{clip}</defs><g clip-path=\"url(#r)\"><rect width=\"{size}\" height=\"{size}\" fill=\"{PINE}\"/>{contour}{mark_body(SAND, EMBER, s * 0.8, size * 0.1, size * 0.12)}</g>")


def write_png(svg_path, png_path, width):
    subprocess.run(["rsvg-convert", "-w", str(width), "-o", str(png_path), str(svg_path)], check=True)


def vector(w, h, vw, vh, paths):
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{w}dp" android:height="{h}dp"\n'
        f'    android:viewportWidth="{vw}" android:viewportHeight="{vh}">\n' + "".join(paths) + "</vector>\n"
    )


def vpath(d, stroke=None, fill=None, width=0, alpha=None):
    attrs = [f'android:pathData="{d}"']
    if stroke:
        attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{width:.2f}"', 'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
    attrs.append(f'android:fillColor="{fill or "#00000000"}"')
    return "    <path " + "\n          ".join(attrs) + " />\n"


def circle_d(cx, cy, r):
    return f"M{cx - r:.2f},{cy:.2f} a{r:.2f},{r:.2f} 0 1,0 {2 * r:.2f},0 a{r:.2f},{r:.2f} 0 1,0 {-2 * r:.2f},0 Z"


def main():
    # Exports.
    (BRAND / "logo.svg").write_text(tile())
    write_png(BRAND / "logo.svg", BRAND / "logo.png", 1024)
    (BRAND / "logo-mark.svg").write_text(svg(100, 100, mark_body(PINE, EMBER)))
    write_png(BRAND / "logo-mark.svg", BRAND / "logo-mark.png", 512)
    (BRAND / "logo-mark-dark.svg").write_text(svg(100, 100, mark_body(PINE_LIFT, EMBER_LIFT)))
    write_png(BRAND / "logo-mark-dark.svg", BRAND / "logo-mark-dark.png", 512)

    # Adaptive icon, 108dp canvas, mark kept inside the 66dp safe zone.
    sc, ox, oy = 0.55, 54 - 50 * 0.55, 54 - 49 * 0.55
    trail = trail_d(sc, ox, oy)
    sx, sy = ox + SUMMIT[0] * sc, oy + SUMMIT[1] * sc
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(
        vector(108, 108, 108, 108, [vpath(trail, SAND, width=STROKE * sc), vpath(circle_d(sx, sy, SUMMIT_R * sc), fill=EMBER)])
    )
    (RES / "drawable" / "ic_launcher_monochrome.xml").write_text(
        vector(108, 108, 108, 108, [vpath(trail, "#FF000000", width=STROKE * sc), vpath(circle_d(sx, sy, SUMMIT_R * sc), fill="#FF000000")])
    )
    ring_paths = [vpath(d, RING_ON_PINE, width=0.5) for d in rings(sx, sy, 9, 9, 8.5, pts=48)]
    (RES / "drawable" / "ic_launcher_background.xml").write_text(
        vector(108, 108, 108, 108, [vpath("M0,0 H108 V108 H0 Z", fill=PINE)] + ring_paths)
    )

    # Splash icon: the mark inside faint contours, in the 288dp splash frame (mark within the central 192dp circle).
    for folder, trail_c, summit_c, ring_c in (("drawable", PINE, EMBER, "#1F4D3A33"), ("drawable-night", PINE_LIFT, EMBER_LIFT, "#8FCBA633")):
        sc, ox, oy = 1.1, 144 - 50 * 1.1, 144 - 49 * 1.1
        sx, sy = ox + SUMMIT[0] * sc, oy + SUMMIT[1] * sc
        paths = [vpath(d, ring_c, width=1.2) for d in rings(sx, sy, 5, 18, 14, pts=48)]
        paths += [vpath(trail_d(sc, ox, oy), trail_c, width=STROKE * sc), vpath(circle_d(sx, sy, SUMMIT_R * sc), fill=summit_c)]
        (RES / folder).mkdir(exist_ok=True)
        (RES / folder / "ic_splash.xml").write_text(vector(288, 288, 288, 288, paths))


if __name__ == "__main__":
    main()

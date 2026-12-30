"""Build InkFolio's original bundled Gaussian sample (no third-party artwork).

The file is a standard binary little-endian 3DGS PLY: xyz + normals + degree-0 SH
colour + logit opacity + log scales + rotation, with the 45 higher-order SH terms
zeroed.  It is a small ink-ripple sculpture: three teal spiral arms, a warm amber
heart and a dusting of cream sparks.  Regenerate from the repository root with
`python InkFolio/tools/generate_gallery_splats.py`.
"""
from pathlib import Path
import math
import random
import struct

random.seed(7351)
splats = []


def add(x, y, z, r, g, b, size, alpha=0.84):
    splats.append((x, y, z, r / 255.0, g / 255.0, b / 255.0, math.log(size), alpha))


def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


# Three sweeping ribbons, lightly tilted in depth so they have a real 3D profile.
for arm in range(3):
    for i in range(470):
        t = i / 469.0
        theta = arm * (2 * math.pi / 3) + 0.22 + t * 3.9 * math.pi + random.uniform(-0.04, 0.04)
        radius = 0.045 + 0.61 * (t ** 0.90)
        ribbon = math.sin(theta * 2.2 + arm) * 0.032 + random.gauss(0, 0.015)
        x = radius * math.cos(theta) + random.gauss(0, 0.012) + ribbon * 0.3
        y = radius * math.sin(theta) * 0.60 + random.gauss(0, 0.012) - ribbon * 0.2
        z = 0.115 * math.sin(theta * 1.15 + 0.4 * arm) + random.gauss(0, 0.026)
        base = mix((255, 183, 105), (82, 204, 194), min(1.0, t * 1.15))
        base = mix(base, (155, 126, 226), 0.22 * t * t)
        lift = random.uniform(0.72, 1.12)
        add(x, y, z, *(min(255.0, c * lift) for c in base), random.uniform(0.010, 0.025), random.uniform(0.62, 0.92))

# Luminous heart of the ripple.
for i in range(210):
    r = abs(random.gauss(0, 0.060))
    angle = random.uniform(0, 2 * math.pi)
    x, y = r * math.cos(angle), r * math.sin(angle) * 0.74
    z = random.gauss(0, 0.065)
    color = mix((255, 232, 174), (255, 154, 84), min(1.0, r / 0.2))
    add(x, y, z, *color, random.uniform(0.010, 0.026), random.uniform(0.55, 0.95))

# Floating dust that catches the light beyond the main sculpture.
for i in range(280):
    angle = random.uniform(0, 2 * math.pi)
    radius = random.uniform(0.20, 0.82)
    x = radius * math.cos(angle)
    y = radius * math.sin(angle) * 0.64
    z = random.uniform(-0.23, 0.23)
    color = random.choice([(141, 225, 211), (255, 213, 156), (186, 161, 235), (102, 177, 214)])
    add(x, y, z, *color, random.uniform(0.004, 0.012), random.uniform(0.42, 0.82))

header = [
    "ply", "format binary_little_endian 1.0", f"element vertex {len(splats)}",
    "property float x", "property float y", "property float z",
    "property float nx", "property float ny", "property float nz",
    "property float f_dc_0", "property float f_dc_1", "property float f_dc_2",
]
header += [f"property float f_rest_{i}" for i in range(45)]
header += [
    "property float opacity", "property float scale_0", "property float scale_1", "property float scale_2",
    "property float rot_0", "property float rot_1", "property float rot_2", "property float rot_3",
]
header += ["end_header", ""]
out = Path(__file__).resolve().parents[1] / "app/src/main/assets/gaussian/inkwisp.ply"
out.parent.mkdir(parents=True, exist_ok=True)
SH_C0 = 0.28209479177387814
with out.open("wb") as f:
    f.write("\n".join(header).encode("ascii"))
    for x, y, z, r, g, b, log_size, alpha in splats:
        dc = [(c - 0.5) / SH_C0 for c in (r, g, b)]
        opacity = math.log(alpha / (1.0 - alpha))
        row = [x, y, z, 0.0, 0.0, 0.0, *dc]
        row += [0.0] * 45
        row += [opacity, log_size, log_size * 1.08, log_size * 0.82, 1.0, 0.0, 0.0, 0.0]
        f.write(struct.pack("<62f", *row))
print(f"wrote {out} ({out.stat().st_size} bytes, {len(splats)} splats)")

"""Pixel textures for the ability effects. 'add' textures use black as see-through because they are drawn as light."""
import math, os, sys
import numpy as np
from PIL import Image
OUT = sys.argv[1] + '/src/main/resources/assets/lastrite/textures/fx'; os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(7)
def grid(n): a = (np.arange(n) + .5) / n; return np.meshgrid(a, a)
def noise(n, cells, seed):
    """Tileable smooth noise."""
    r = np.random.default_rng(seed); out = np.zeros((n, n)); amp = 1
    for cx, cy in cells:
        g = r.random((cy, cx)); U, V = grid(n); x, y = U * cx, V * cy; x0, y0 = x.astype(int), y.astype(int); fx, fy = x - x0, y - y0
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy); s = lambda i, j: g[(y0 + j) % cy, (x0 + i) % cx]
        out += amp * ((s(0, 0) * (1 - fx) + s(1, 0) * fx) * (1 - fy) + (s(0, 1) * (1 - fx) + s(1, 1) * fx) * fy); amp *= .5
    return (out - out.min()) / (out.max() - out.min())
def ramp(v, cols):
    c = np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in cols]); return c[np.clip((v * len(c)).astype(int), 0, len(c) - 1)]
def save(name, rgb, a=None):
    a = np.full(rgb.shape[:2], 255) if a is None else np.clip(a * 255, 0, 255); Image.fromarray(np.dstack([rgb, a]).astype(np.uint8), 'RGBA').save(f'{OUT}/{name}.png')
def step(v, n): return np.floor(np.clip(v, 0, .9999) * n) / (n - 1)

save('white', np.full((4, 4, 3), 255))
# wind: long torn streaks
w = noise(64, [(3, 14), (6, 28)], 1); s = np.clip((w - .42) * 2.4, 0, 1); save('wind', ramp(s, ['9fd2ee', 'c4e9fb', 'e6f8ff', 'ffffff']), step(s, 5) * .95)
e = noise(64, [(4, 16), (8, 32)], 2); e = np.clip((e - .45) * 2.3, 0, 1); save('energy', ramp(step(e, 6), ['000000', '2e2e2e', '6a6a6a', 'a8a8a8', 'e0e0e0', 'ffffff']))
# fire: tongues that burn upward (v goes down the texture)
U, V = grid(64); f = noise(64, [(6, 5), (12, 9), (24, 16)], 3); save('fire', ramp(f, ['7a1204', 'b32406', 'e24a0c', 'ff8420', 'ffc14a', 'fff3b0']), step(np.clip((f - .3) * 2.6, 0, 1), 4))
save('fire_glow', ramp(np.clip((f - .25) * 1.4, 0, 1), ['000000', '2a0500', '6a1400', 'b83a04', 'ff8a24', 'ffe08a']))
v = noise(64, [(5, 12), (10, 24)], 4); save('void', ramp(v, ['05000c', '12022a', '2a0a58', '5a1ca6', '9a4af0', 'e0b4ff']), step(np.clip((v - .25) * 2.2, 0, 1), 4))
d = noise(64, [(4, 10), (9, 20)], 5); band = .55 + .45 * np.sin(V * math.pi * 9 + d * 2); k = np.clip(d * .7 + band * .45 - .25, 0, 1) * (1 - V) ** .7 * np.clip(V * 14, 0, 1)
save('disk', ramp(k, ['000000', '1a0630', '3f1078', '7a2ad0', 'b66cff', 'e6c4ff', 'ffffff']))
c = noise(64, [(4, 5), (8, 10), (16, 20)], 6); save('cloud', ramp(c, ['14161f', '20242f', '303747', '48536a', '6a7a96']), step(np.clip((c - .25) * 1.9, 0, 1), 5) * .9)
# solid things
r = noise(32, [(5, 5), (11, 11)], 8) * .7 + rng.random((32, 32)) * .3; save('rock', ramp(r, ['4e4740', '665d54', '82776c', '9e9286', 'bdb1a3']))
p = noise(32, [(4, 4), (9, 9)], 9) * .5 + .25; y, x = np.mgrid[0:32, 0:32]; p[(x < 2) | (y < 2)] = .95; p[(x > 29) | (y > 29)] = .05; p[((x == 5) | (x == 26)) & ((y == 5) | (y == 26))] = .99
P = ramp(p, ['2c1214', '4a2226', '6e3a3c', '97605c', 'c99a8c', 'ffe2cc']); P[(abs(x - 16) + abs(y - 16) < 7) & (abs(x - 16) + abs(y - 16) > 4)] = [255, 70, 60]; save('plate', P)
def rock_planet():
    h = noise(64, [(4, 4), (9, 9), (19, 19)], 10); col = ramp(h, ['343b3c', '465152', '5a6866', '72827a', '8d9c8e', 'acb8a4']); q = noise(64, [(5, 5), (11, 11)], 11); crack = np.abs(q - .5); glow = np.zeros((64, 64))
    for t, g in ((.050, .35), (.030, .7), (.014, 1)): glow[crack < t] = g
    for _ in range(9):  # craters
        cx, cy, rad = rng.integers(6, 58), rng.integers(6, 58), rng.integers(3, 7); dd = np.hypot(x2 - cx, y2 - cy); col[(dd < rad)] = (col[dd < rad] * .6).astype(int); col[(dd >= rad) & (dd < rad + 1)] = [122, 138, 120]
    col[glow > .6] = [20, 60, 24]; return col, glow
y2, x2 = np.mgrid[0:64, 0:64]; col, glow = rock_planet(); save('planet', col); save('planet_glow', ramp(glow, ['000000', '0c5a1c', '2fd24e', 'c8ffce']))
# sigils, drawn as light
def sigil(name, rings, spokes, star, glyphs, tint, seed):
    n = 64; yy, xx = np.mgrid[0:n, 0:n] + .5; X, Y = xx - 32, yy - 32; R = np.hypot(X, Y); A = np.arctan2(Y, X); I = np.zeros((n, n)); g = np.random.default_rng(seed)
    for rr, wd, b in rings: I[np.abs(R - rr) < wd] = np.maximum(I[np.abs(R - rr) < wd], b)
    for i in range(spokes): t = i * 2 * math.pi / spokes; d = np.abs(X * math.sin(t) - Y * math.cos(t)); m = (d < .7) & (X * math.cos(t) + Y * math.sin(t) > 0) & (R > rings[-1][0]) & (R < rings[0][0]); I[m] = np.maximum(I[m], .55)
    if star:
        k, skip, rad = star; pts = [(rad * math.cos(i * 2 * math.pi / k - math.pi / 2), rad * math.sin(i * 2 * math.pi / k - math.pi / 2)) for i in range(k)]
        for i in range(k):
            a, b = pts[i], pts[(i + skip) % k]; L = math.hypot(b[0] - a[0], b[1] - a[1]); t = ((X - a[0]) * (b[0] - a[0]) + (Y - a[1]) * (b[1] - a[1])) / L ** 2; d = np.abs((X - a[0]) * (b[1] - a[1]) - (Y - a[1]) * (b[0] - a[0])) / L; I[(d < .8) & (t > 0) & (t < 1)] = .9
    for i in range(glyphs):
        t = i * 2 * math.pi / glyphs; cx, cy = 32 + 25.5 * math.cos(t), 32 + 25.5 * math.sin(t); bits = g.random((5, 3)) < .6
        for a in range(5):
            for b in range(3):
                if bits[a, b]: I[int(cy) - 2 + a, int(cx) - 1 + b] = 1
    save(name, (np.array([int(tint[i:i + 2], 16) for i in (0, 2, 4)]) * step(I, 5)[..., None]).astype(int))
sigil('sigil_void', [(31, .7, 1), (28.5, .5, .5), (21, .7, .8), (9, .7, .9)], 6, (6, 2, 21), 12, 'ffffff', 1)
sigil('sigil_thunder', [(31, .8, 1), (21.5, .6, .8), (12, .6, .8)], 8, (8, 3, 21), 16, 'ffffff', 2)
sigil('sigil_doom', [(31, .9, 1), (29, .5, .5), (21.5, .7, .8), (6, .7, 1)], 0, (5, 2, 21.5), 15, 'ffffff', 3)
sigil('sigil_war', [(31, 1, 1), (20, .7, .7)], 12, (4, 1, 20), 8, 'ffffff', 4)
# a band of runes to wrap around things
g = np.random.default_rng(12); B = np.zeros((16, 64)); B[0] = B[15] = .8; B[1] = B[14] = .3
for i in range(9):
    for a in range(9):
        for b in range(2):
            if g.random() < .55: B[3 + a, 2 + i * 7 + b] = B[3 + a, 5 + i * 7 - b] = 1
save('runes', (255 * B[..., None]).repeat(3, 2).astype(int))
# cracked ground, as light
C = np.zeros((64, 64)); g = np.random.default_rng(21)
for i in range(13):
    a = i * 2 * math.pi / 13 + g.random() * .3; px, py = 32., 32.; L = g.uniform(20, 31)
    for t in np.arange(0, L, .5):
        a += g.normal() * .16; px += math.cos(a) * .5; py += math.sin(a) * .5
        if 0 <= px < 64 and 0 <= py < 64: C[int(py), int(px)] = max(C[int(py), int(px)], 1 - t / 40)
        if t < L * .5 and 0 <= px + 1 < 64: C[int(py), min(63, int(px + 1))] = max(C[int(py), min(63, int(px + 1))], .6 - t / 60)
save('crack', (255 * step(C, 6)[..., None]).repeat(3, 2).astype(int))
R = np.hypot(*(np.array(grid(32)) - .5)) * 2; save('star', (255 * step(np.clip(1 - R, 0, 1) ** 1.6, 8)[..., None]).repeat(3, 2).astype(int))
# the headsman's axe for Executor: one solid sprite, and one of only the parts that glow
from PIL import Image as _I
ax, gl = np.zeros((64, 64, 4), np.uint8), np.zeros((64, 64, 4), np.uint8); gl[..., 3] = 255
def rgb(h): return [int(h[i:i + 2], 16) for i in (0, 2, 4)] + [255]
for y in range(64):
    for x in range(64):
        n = (x * 7 + y * 13 + x * y) % 5; d = x - 34; q = np.hypot(x - 29, y - 19)
        if 30 <= x <= 33 and y >= 4: ax[y, x] = rgb(['2a1414', '4a2420', '6a342a', '341a18'][x - 30] if (y // 3 + x) % 4 else '8a6a3a')
        if 0 <= d and abs(y - 19) < 5 + (d / 20) ** 1.7 * 15 and q < 26:
            edge = 26 - q; ax[y, x] = rgb('fff0dc' if edge < 1.3 else 'd8c8c0' if edge < 3 else 'a89898' if edge < 5 else ['4a4248', '544a50', '5e5258', '443c42', '4e464c'][n])
            if edge < 3: gl[y, x] = rgb('ff7a58' if edge < 1.3 else 'a02820')
            if 8 <= d <= 14 and (abs(abs(y - 19) - (d - 8)) < 1 or (d == 11 and abs(y - 19) < 9)): ax[y, x] = rgb('e02a24'); gl[y, x] = rgb('ff3a2a')
        if 19 <= x < 30 and abs(y - 19) < (x - 18) * .5: ax[y, x] = rgb(['6a5e64', '5a5056', '7a6c70', '564c52', '62585e'][n])
        if 28 <= x <= 35 and 12 <= y <= 26: ax[y, x] = rgb('b08a48' if y in (12, 26) or x in (28, 35) else '3a3036')
        if 30 <= x <= 33 and 17 <= y <= 21: ax[y, x] = rgb('ff4a34'); gl[y, x] = rgb('ff5a3a')
_I.fromarray(ax).save(os.path.join(OUT, 'axe.png')); _I.fromarray(gl).save(os.path.join(OUT, 'axe_glow.png'))
# light textures: the brighter the pixel, the more it covers what is behind it
for n in ('energy', 'fire_glow', 'disk', 'planet_glow', 'sigil_void', 'sigil_thunder', 'sigil_doom', 'sigil_war', 'runes', 'crack', 'star', 'axe_glow'):
    a = np.array(Image.open(f'{OUT}/{n}.png').convert('RGBA')); a[..., 3] = a[..., :3].max(-1) * .85; Image.fromarray(a, 'RGBA').save(f'{OUT}/{n}.png')
print('textures:', len(os.listdir(OUT)))

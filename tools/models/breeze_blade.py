import math, sys
import numpy as np
from kit import *

M = Model('breeze_blade')
M.texture('blade', 64); M.texture('hilt', 64); M.texture('glow', 32, 8, 2); M.texture('wind', 64, 8, 2); M.tex['wind']['soft'] = True

STEEL = ['6c9cc6', '86b6db', '9fcbe9', 'b7dcf3', 'cdeafa', 'e3f6fe', 'f7fdff']
def blade(pos, n, i, j, u, w, h, face, box, **_):
    """Deeper blue near the guard, almost white at the tip."""
    along = (pos[1] - 6) / 26; k = .16 + .5 * along + box.tag.get('lift', 0)
    if face in ('east', 'west'): k += .12 if box.tag.get('side') == 'edge' else -.16
    g = noise(round(pos[0] * 2), round(pos[1] * 2), round(pos[2] * 2)); k += (g - .5) * .07 + (.16 if (u > .6) == (face == 'south') else -.06) * (face in ('north', 'south'))
    if noise(round(pos[1] * 2), 3.3, box.tag.get('id', 0)) > .93: k += .14  # bright scratches across the steel
    if noise(round(pos[1] * 2), 9.1, 4) > .95: k -= .12
    return rgba(ramp(STEEL, k))
def edge(pos, n, i, j, w, h, face, box, **_):
    k = .78 + .16 * noise(round(pos[1] * 2), 5.7)
    if noise(round(pos[1] * 2), 1.9) > .86: k -= .34  # small nicks from use
    return rgba(ramp(STEEL, k))
def spine(pos, face, **_): return rgba(ramp(['2f4c70', '3d628b', '4f7aa5', '6491bb'], .2 + .5 * (pos[1] - 6) / 26 + .4 * (noise(round(pos[1] * 2), round(pos[2] * 2)) - .3)))

SILVER = ['4d6688', '6d8bb0', '93b0d0', 'b9d2e8', 'dcecf8', 'fafeff']
def silver(pos, n, i, j, w, h, face, box, **_):
    k = .5 + .2 * n[1] + .16 * (noise(round(pos[0] * 2), round(pos[1] * 2), round(pos[2] * 2)) - .5)
    if j == 0 or (i == 0 and w > 2): k += .24
    if j == h - 1 and h > 1: k -= .2
    return rgba(ramp(SILVER, k + box.tag.get('lift', 0)))
def leather(pos, n, i, j, w, h, face, box, **_):
    d = (pos[1] * 2 + (pos[0] - 8) * 1.2 + (pos[2] - 8) * 1.2) % 5  # slanted wrap
    return rgba(ramp(['141c2e', '1e2a44', '2a3a5b', '384d75'], (.05 if d < 1 else .45 if d < 3.6 else .85) + .18 * (noise(round(pos[0] * 2), round(pos[1] * 2), 8) - .5)))
def band(pos, n, i, j, w, h, **_): return rgba(ramp(['8ea6bd', 'b4c8da', 'd9e7f2', 'f4fbff'], .3 + .5 * (j == 0) + .2 * noise(i, j, pos[0])))

ICE = ['3aa9e8', '62c8f7', '92e0fd', 'c4f2ff', 'f4feff']
def fuller(pos, t, **_):
    """Light runs up the groove toward the tip."""
    return rgba(ramp(ICE, .22 + .7 * max(0, math.sin((pos[1] / 13 - t) * 2 * math.pi)) ** 2))
def core(pos, u, v, t, n, box, **_):
    d = math.hypot(u - .5, v - .5); return rgba(ramp(ICE, .95 - d * 1.1 + .18 * math.sin(2 * math.pi * (t + d * 1.3))))
def halo(pos, u, v, t, **_):
    a = math.atan2(v - .5, u - .5) / (2 * math.pi); s = (a * 3 - t) % 1; return rgba(ramp(ICE, .3 + .6 * s), 255 if s > .35 else 0)
def wind(pos, u, v, j, h, t, box, **_):
    """A gust with soft ends, torn into streaks, always flowing along the ribbon."""
    p = box.tag['p'] + u / box.tag['n']; fade = min(1, p * 9, (1 - p) * 7)
    s = .5 + .5 * math.sin((p * 3.2 - t) * 2 * math.pi + j * 1.1); a = fade * (.35 + .65 * s)
    if j in (0, h - 1): a *= .55
    a = round(a * 4) / 4
    return rgba(ramp(['8fd4f7', 'b9e8fd', 'e2f8ff', 'ffffff'], s), 225 * a)

# ---- blade: 11 overlapping pieces that lean back a little more each time ----
x, y, ang, L = 8.25, 7.0, -2.0, 2.3
WID = [2.5, 2.5, 2.5, 2.5, 2.5, 2.5, 2.5, 2, 1.5, 1]
path = []
for k, w in enumerate(WID):
    a = math.radians(ang); d = np.array([-math.sin(a), math.cos(a), 0]); r = np.array([math.cos(a), math.sin(a), 0])
    c = np.array([x, y, 8]) + d * L / 2; path.append((c, d, r, ang, w))
    thick = (1.5 if k < 5 else 1.25 if k < 9 else 1) + (.03 if k % 2 else 0)
    shift = (2.5 - w) / 2  # the tip narrows toward the cutting edge
    M.add(f'blade_{k}', 'blade', c + r * shift, (w, L + .5, thick), (0, 0, ang), blade, 'blade', tag={'id': k}, faces=['north', 'south', 'west', 'east'] + (['up'] if k > 5 else []))
    M.add(f'edge_{k}', 'edge', c + r * 1.75, (1.5, L + .42, .5 + (.02 if k % 2 else 0)), (0, 0, ang), edge, 'blade', tag={'side': 'edge'}, faces=['north', 'south', 'west', 'east'] + (['down'] if k == 0 else []))
    if k < 10: M.add(f'spine_{k}', 'spine', c + r * (shift - w / 2 - .2), (.5, L + .34, .9 + (.03 if k % 2 else 0)), (0, 0, ang), spine, 'blade', faces=['north', 'south', 'west', 'east'] + (['up'] if k == 9 else []))
    if k < 9: M.add(f'fuller_{k}', 'fuller', c + r * (shift - .15), (.5, L + .5, thick + .16 + (.02 if k % 2 else 0)), (0, 0, ang), fuller, 'glow', glow=15, faces=['north', 'south'])
    x, y = x + d[0] * L, y + d[1] * L; ang += 1.0 + k * .55
for k, (w, off, ln) in enumerate([(1.5, 1.4, 1.8), (1, 1.45, 1.6), (.5, 1.5, 1.5)]):  # the point, one thinner sliver at a time
    a = math.radians(ang); d = np.array([-math.sin(a), math.cos(a), 0]); r = np.array([math.cos(a), math.sin(a), 0]); c = np.array([x, y, 8]) + d * ln / 2
    M.add(f'tip_{k}', 'edge', c + r * off, (w, ln + .5, [.62, .5, .4][k]), (0, 0, ang), edge, 'blade'); x, y = x + d[0] * ln, y + d[1] * ln; ang += 4
for i, (k, o) in enumerate([(2, 0), (4, .3), (6, .2)]):  # feather notches on the back
    c, d, r, a, _ = path[k]; M.add(f'feather_{i}', 'spine', c - r * (1.75 + o * .2) + d * .2, (.5, 3 - i * .5, .6), (0, 0, a + 14), spine, 'blade')

# ---- guard: an open ring with the wind core floating inside, and two wings ----
CX, CY = 8, 3.5
for k in range(8):
    a = k * 45 + 22.5; t = math.radians(a)
    M.add(f'ring_{k}', 'guard', (CX + math.cos(t) * 3.1, CY + math.sin(t) * 3.1, 8), (1, 3, 1.68 + (.03 if k % 2 else 0)), (0, 0, a), silver, 'hilt', tag={'lift': .1 if k % 2 else 0})
M.add('throat', 'guard', (8.25, 7.2, 8), (3.5, 1.5, 2), (0, 0, 0), silver, 'hilt', tag={'lift': .12})
M.add('throat_gem', 'guard', (8.25, 7.2, 8), (1, 1, 2.3), (0, 0, 45), core, 'glow', glow=15, faces=['north', 'south'])
for s, name in ((1, 'front'), (-1, 'back')):  # the front wing sweeps up, the back wing sweeps down
    px, py, a = CX + s * 3.4, CY + .2 * s, 8.0
    for k in range(4):
        ln, hh = 2, [2.5, 2, 1.5, 1][k]; t = math.radians(a); dx = np.array([math.cos(t) * s, math.sin(t) * s, 0]); up = np.array([-math.sin(t) * s, math.cos(t) * s, 0])
        c = np.array([px, py, 8]) + dx * ln / 2
        M.add(f'wing_{name}_{k}', 'guard', c, (ln + .5, hh, [1.42, 1.2, 1, .75][k]), (0, 0, a), silver, 'hilt', tag={'lift': k * .06})
        M.add(f'inlay_{name}_{k}', 'guard', c, (ln + .5, .5, [1.56, 1.34, 1.14, .89][k]), (0, 0, a), fuller, 'glow', glow=15, faces=['north', 'south'])
        if k < 3: M.add(f'feather_{name}_{k}', 'guard', c - up * (hh / 2 + .25) + dx * .6, (3 - k * .5, 1, [.9, .74, .58][k]), (0, 0, a - 16), silver, 'hilt', tag={'lift': -.14 + k * .08})
        px, py = px + dx[0] * ln, py + dx[1] * ln; a += 15
    M.add(f'wing_tip_{name}', 'guard', np.array([px, py, 8]) + np.array([math.cos(math.radians(a)), math.sin(math.radians(a)), 0]) * s * .7, (2, .5, .5), (0, 0, a), silver, 'hilt', tag={'lift': .25})
M.add('core', 'wind_core', (CX, CY, 8), (1.5, 1.5, 1.5), (35.26, 0, 45), core, 'glow', glow=15)
for k in range(4):  # slivers of wind orbiting the core, with open air all around
    a = k * 90 + 20; q = math.radians(a)
    M.add(f'orbit_{k}', 'wind_core', (CX + math.cos(q) * 1.75, CY + math.sin(q) * 1.75, 8 + (.5 if k % 2 else -.5)), (.5, 1.5, .5), (0, 0, a + 16), core, 'glow', glow=15)

# ---- grip and pommel ----
M.add('grip', 'grip', (8, -4.5, 8), (1.5, 9, 1.5), (0, 0, 0), leather, 'hilt')
M.add('grip_turned', 'grip', (8, -4.5, 8), (1.5, 8.9, 1.5), (0, 45, 0), leather, 'hilt')
for k, (yy, s) in enumerate([(-.4, 2.5), (-3.2, 2.2), (-6, 2.2), (-8.8, 2.5)]): M.add(f'band_{k}', 'grip', (8, yy, 8), (s, .5, s), (0, 22.5 if k in (1, 2) else 0, 0), band, 'hilt')
M.add('pommel', 'pommel', (8, -10, 8), (2, 2, 2), (0, 45, 0), silver, 'hilt')
M.add('pommel_gem', 'pommel', (8, -11.6, 8), (1, 2, 1), (0, 45, 0), core, 'glow', glow=15)
for s in (1, -1):  # four claws closing around the gem
    M.add(f'claw_{s}', 'pommel', (8 + s * 1.15, -11.4, 8), (.5, 2.5, 1), (0, 0, -s * 12), silver, 'hilt', tag={'lift': .12})
    M.add(f'claw_side_{s}', 'pommel', (8, -11.4, 8 + s * 1.15), (1, 2.5, .5), (s * 12, 0, 0), silver, 'hilt', tag={'lift': .06})

# ---- two ribbons of wind wound around the blade ----
def spot(h):
    k = min(len(path) - 1, int(h)); c, d, r, a, _ = path[k]; return c + d * L * (h - k - .5), d, r
N = 40
for s in range(2):
    pts = []
    for i in range(N + 1):
        f = i / N; c, d, r = spot(.1 + f * 9.2); th = f * math.pi * 4.2 + s * math.pi; R = 2.9 - .9 * f
        pts.append(c + r * .3 + r * math.cos(th) * R + np.array([0, 0, 1]) * math.sin(th) * R)
    for i in range(N):
        A, B = pts[i], pts[i + 1]; X = (B - A); ln = np.linalg.norm(X); X /= ln; c, d, r = spot(.1 + (i + .5) / N * 9.2)
        Z = (A + B) / 2 - c - r * .3; Z -= X * (Z @ X); Z /= np.linalg.norm(Z); Y = np.cross(Z, X)
        M.add(f'wind_{s}_{i}', 'wind', (A + B) / 2, (round(ln * 2 + .9) / 2, 1.5 if 5 < i < 30 else 1, .02), euler(np.array([X, Y, Z]).T), wind, 'wind', glow=12, faces=['north', 'south'], tag={'p': i / N, 'n': N})

GRIP = (8, -7.5, 8)
import os
FPV = eval(os.environ.get('FPV', '(-22, 222, 26, 3, -3, -4, .46)'))  # lean, twist, roll, position, size
TPT = 180  # cutting edge forward
FPR, FPL = hands(GRIP, FPV[3:6], -90, FPV[0], FPV[1], FPV[2], FPV[6])
TPR, TPL = hands(GRIP, (0, .5, -3.4), -90, 10, TPT, 0, .62)
M.display = {
    'thirdperson_righthand': TPR, 'thirdperson_lefthand': TPL, 'firstperson_righthand': FPR, 'firstperson_lefthand': FPL,
    'gui': {'rotation': [12, -20, -45], 'translation': [-.8, -.8, 0], 'scale': [.47] * 3}, 'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [.45] * 3},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, .5, 0], 'scale': [.5] * 3}, 'head': {'rotation': [0, 0, 0], 'translation': [0, 12, 0], 'scale': [.6] * 3}}
for b in M.boxes: b.c[1] -= 3; b.f[1] -= 3; b.t[1] -= 3  # keep everything inside Minecraft's size limit
if __name__ == '__main__':
    M.unwrap(); bad = M.check(); print(len(M.boxes), 'parts;', {k: f"{T['used']}/{T['size']}" for k, T in M.tex.items()}); print('\n'.join(bad) or 'no problems found')
    M.write(sys.argv[1]); sheet([('front', M.render(0)), ('side', M.render(90)), ('back', M.render(180)), ('three-quarter', M.render(38, 14))], sys.argv[2])

"""Ignis: a bow made of two burning wings. Built once per drawing stage, with the limbs bending further each time."""
import sys
from kit import *
CHAR = ['0d0a09', '17110f', '231a17', '32251f', '46342b', '604839', '83644c']; HORN = ['3a1d10', '5a2c14', '80431c', 'a8622a', 'd08c44', 'f0bc78']
LAVA = ['8a1a02', 'c23a04', 'f06a0c', 'ff9c22', 'ffd05a', 'fff4c0']; HIDE = ['1a0e0a', '2b1710', '45241a', '653628']
def build(stage):
    name = 'ignis' if stage is None else f'ignis_pulling_{stage}'; M = Model(name); p = 0 if stage is None else (.4, .72, 1)[stage]
    M.texture('char', 64); M.texture('horn', 64); M.texture('lava', 64, 8, 3); M.texture('fire', 64, 8, 2)
    char, horn = metal(CHAR, .36, .26, .3), metal(HORN, .5, .2, .28); veins = cracks(LAVA, .55, .055, 2); hide = wrap(HIDE); ember = gem(LAVA)
    def quill(pos, u, v, i, j, w, h, t, **_):
        """A feather of fire: white-hot spine, orange vanes, torn flickering tip."""
        d = abs(u - .5) * 2; torn = d > .15 + v * 2.6 or (v < .5 and d > .5 and noise(i, j // 2, round(t * 8)) > .5 + v) or (v > .55 and d > .7 and j % 4 == 3); return rgba(ramp(LAVA, .95 - .55 * d - .35 * (1 - v) + .2 * math.sin(2 * math.pi * (t + v))), 0 if torn else 255)
    def tongue(pos, v, i, j, t, **_): return rgba(ramp(LAVA, .25 + .7 * v + .2 * math.sin(2 * math.pi * (t + i * .3 + v))), 0 if v < .45 * noise(i, round(t * 8)) else 255)
    # ---- heart of the bow ----
    M.add('grip', 'grip', (8, 8, 8), (1.8, 6, 1.8), (0, 0, 0), hide, 'horn'); M.add('grip_turned', 'grip', (8, 8, 8), (1.7, 5.9, 1.7), (0, 45, 0), hide, 'horn')
    M.add('breast', 'grip', (9.5, 8, 8), (1.5, 5, 2.2), (0, 0, 0), char, 'char', tag={'lift': .1}); M.add('beak', 'grip', (10.7, 8, 8), (1.6, 1.6, 1.6), (0, 0, 45), horn, 'horn', tag={'lift': .15}); M.add('heart', 'grip', (9.6, 8, 8), (1.5, 1.5, 2.7), (0, 0, 45), ember, 'lava', glow=15)
    for s in (1, -1): M.add(f'grip_band_{s}', 'grip', (8, 8 + s * 2.9, 8), (2.9, 1, 2.9), (0, 0, 0), horn, 'horn', tag={'lift': .1, 'share': 'gb'}); M.add(f'grip_glow_{s}', 'grip', (8, 8 + s * 2.9, 8), (3.05, .5, 3.05), (0, 0, 0), ember, 'lava', glow=15, faces=['north', 'south', 'east', 'west'], tag={'share': 'gg'})
    # ---- wings ----
    tips = {}
    for s in (1, -1):
        N = 'upper' if s > 0 else 'lower'; x, y = 8.2, 8 + s * 3.0
        ang = [-34, -24, -6, 14, 32, 44, 34, 8]; LN = [2.8, 2.8, 2.8, 2.8, 2.6, 2.4, 2, 1.6]; W = [3, 3, 2.7, 2.4, 2.1, 1.8, 1.4, 1]
        for k in range(8):
            a = ang[k] + p * (3 + 2.6 * k if k < 6 else 15); d, r = dirs(a); d, r = d * [1, s, 1], r * [1, s, 1]; c = np.array([x, y, 8]) + d * LN[k] / 2; z = 2.3 - .2 * k
            M.add(f'{N}_bone_{k}', N, c, (W[k], LN[k] + .7, z), (0, 0, s * a), char, 'char', tag={'share': f'b{k}', 'lift': .02 * k})
            if k < 7: M.add(f'{N}_vein_{k}', N, c, (W[k] + .1, LN[k] + .6, z + .1), (0, 0, s * a), veins, 'lava', glow=15, tag={'share': f'v{k}'}, faces=['north', 'south', 'east', 'west'])
            if k in (1, 3, 5): M.add(f'{N}_plate_{k}', N, c - r * W[k] * .25, (W[k] * .8, 1.5, z + .7), (0, 0, s * (a + 12)), horn, 'horn', tag={'share': f'p{k}', 'lift': .1})
            if k < 7:  # feathers fan out from the front of the wing: a charred quill under a blade of fire
                fl = [5, 7.5, 9.5, 10.5, 8, 6.5, 3.5][k]
                for q in range(2 if 0 < k < 6 else 1):
                    fa = a * .7 - 54 + k * 5 + q * 9 + (4 if q else 0); fd, fr = dirs(fa); fd = fd * [1, s, 1]; base = c + r * W[k] * .3 + d * (1.1 * q - .5); z2 = 8 + (.45 if q else -.45) * (1 if k % 2 else .8); L2 = fl * (.8 if q else 1)
                    M.add(f'{N}_quill_{k}_{q}', N, np.array([*(base + fd * L2 * .26)[:2], z2]), (1, L2 * .5, .6), (0, 0, s * fa), char, 'char', tag={'share': f'q{k}{q}', 'lift': .12})
                    M.add(f'{N}_feather_{k}_{q}', N, np.array([*(base + fd * L2 * .55)[:2], z2]), (2.5, L2, .12), (0, 0, s * fa + (180 if s < 0 else 0)), quill, 'fire', glow=15, faces=['north', 'south'] if s > 0 else ['north', 'south'], tag={'share': f'f{k}{q}', 'same_sides': True})
            x, y = x + d[0] * LN[k], y + d[1] * LN[k]
        M.add(f'{N}_tip', N, (x, y, 8), (1.2, 1.2, 1.2), (0, 0, 45), horn, 'horn', tag={'share': 'tip', 'lift': .2}); M.add(f'{N}_tip_fire', N, (x, y + s * 1, 8), (1.5, 2, .1), (0, 0, 0 if s > 0 else 180), tongue, 'fire', glow=15, faces=['north', 'south'], tag={'share': 'tf'}); M.add(f'{N}_tip_fire_side', N, (x, y + s * 1, 8), (1.5, 2, .1), (0, 90, 0 if s > 0 else 180), tongue, 'fire', glow=15, faces=['north', 'south'], tag={'share': 'tf'})
        tips[s] = np.array([x, y, 8])
    # ---- string of light, and a burning arrow once it is drawn ----
    nock = np.array([tips[1][0] - .1 - 9.5 * p, 8, 8])
    for s in (1, -1):
        v = tips[s] - nock; ln = np.linalg.norm(v); a = math.degrees(math.atan2(-v[0] * s, abs(v[1]))); M.add(f'string_{s}', 'string', (tips[s] + nock) / 2, (.5, ln, .5), (0, 0, a), flow(LAVA, 9, .55, .45), 'lava', glow=15, tag={'share': f's{s}', 'same_sides': True}, faces=['north', 'south', 'east', 'west'])
    if stage is not None:
        L = 19; c = nock + np.array([L / 2, 0, 0]); M.add('arrow', 'arrow', c, (L, .6, .6), (0, 0, 0), flow(LAVA, 8, .3, .6, 0), 'lava', glow=15, tag={'share': 'arrow', 'same_sides': True}); M.add('arrow_head', 'arrow', nock + np.array([L + .6, 0, 0]), (1.8, 1.8, .7), (0, 0, 45), ember, 'lava', glow=15); M.add('arrow_point', 'arrow', nock + np.array([L + 2, 0, 0]), (1, 1, .5), (0, 0, 45), ember, 'lava', glow=15)
        M.add('fletch', 'arrow', nock + np.array([1.8, 0, 0]), (2.5, 2, .1), (0, 0, 0), tongue, 'fire', glow=15, faces=['north', 'south']); M.add('fletch_flat', 'arrow', nock + np.array([1.8, 0, 0]), (2.5, .1, 2), (0, 0, 0), tongue, 'fire', glow=15, faces=['up', 'down'])
        for k in range(stage + 1): M.add(f'arrow_fire_{k}', 'arrow', nock + np.array([L - 1 - 3 * k, 0, 0]), (.1, 2.2 - .3 * k, 2.2 - .3 * k), (0, 0, 0), ember, 'lava', glow=15, faces=['east', 'west'])
    # ---- held exactly where Minecraft holds its own bow, so the draw animation lines up ----
    def like(v, t, sc, vs):
        """v, t, vs: the vanilla bow's turn, movement and size. Its grip sits up-left of center and its arrow points up-left."""
        V = rxyz(v); off = V @ (np.array([-3.2, 3.2, 0]) * vs); R = V @ rot([0, 0, 135]); right = place((8, 8, 8), np.array(t) + off, xyz(R), sc); m = (np.array(t) + off) * [-1, 1, 1]; e = place((8, 8, 8), m, xyz(R), sc); r = e['rotation']
        return right, {'rotation': [r[0], -r[1], -r[2]], 'translation': [-e['translation'][0], *e['translation'][1:]], 'scale': e['scale']}
    FR, FL = like((0, -90, 25), (1.13, 3.2, 1.13), .4, .68); TR, TL = like((-80, 260, -40), (-1, -2, 2.5), .62, .9)
    M.display = {'thirdperson_righthand': TR, 'thirdperson_lefthand': TL, 'firstperson_righthand': FR, 'firstperson_lefthand': FL, 'gui': place((9, 8, 8), (0, 0, 0), (0, 0, 45), .36), 'ground': place((8, 8, 8), (0, 5, 0), (0, 0, 0), .4), 'fixed': place((8, 8, 8), (0, 0, 0), (0, 180, 0), .45), 'head': place((8, 8, 8), (0, 14, 0), (0, 0, 0), .6)}
    return M
for st in (None, 0, 1, 2): finish(build(st), sys.argv[1], sys.argv[2].replace('.png', '' if st is None else f'_{st}') + ('.png'), zoom=20, size=(560, 1000), hand=True)

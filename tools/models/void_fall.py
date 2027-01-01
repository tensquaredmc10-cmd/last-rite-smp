"""Void Fall: a shattered black mace head held together by the void burning inside it."""
import sys
from kit import *
M = Model('void_fall')
M.texture('stone', 64); M.texture('debris', 64); M.texture('haft', 64); M.texture('void', 64, 8, 3); M.texture('cracks', 64, 8, 3)
ROCK = ['08070c', '100e17', '191622', '252031', '342d45', '4b4163', '6d6090']
IRON = ['17141f', '262131', '3a3349', '564c69', '7c7096', 'aba0c6']
VOID = ['2a0a5c', '4a14a0', '7a2ae0', 'a958ff', 'd29bff', 'f6e6ff']
rock, iron = metal(ROCK, .36, .3, .3), metal(IRON, .42, .2, .3)
grip = wrap(['0d0a14', '1a1426', '2b2140', '43335f'])
def void(pos, t, **_):
    """Slow swirls deep inside the head."""
    p = [v * .62 for v in pos]; a = 2 * math.pi * t
    s = vnoise([p[0] + .5 * math.cos(a), p[1] + .5 * math.sin(a), p[2]], 2); return rgba(ramp(VOID, -.12 + 1.15 * s))
crack = cracks(VOID, .36, .05, 4)

# ---- the head: 26 broken blocks around a core of void ----
C = np.array([8, 20.5, 8]); S = [5, 4.5, 5]; GAP = .75; rnd = np.random.default_rng(12)
M.add('core', 'head', C, (12, 12, 12), (0, 0, 0), void, 'void', glow=15, tag={'share': 'core', 'same_sides': True})
loose = {(1, 1, 1): (2.4, 2.6, 1.2), (-1, 1, -1): (-2.2, 2.2, -1.4), (1, -1, -1): (2.4, -1.2, -1.6), (-1, 0, 1): (-2.6, .4, 1.8)}
n = 0
for x in (-1, 0, 1):
    for y in (-1, 0, 1):
        for z in (-1, 0, 1):
            if (x, y, z) == (0, 0, 0): continue
            g = np.array([x, y, z]); far = np.abs(g).sum(); c = C + g * [S[i] + GAP for i in range(3)] * np.array([1 - .03 * far] * 3)
            out = loose.get((x, y, z)); size = np.array(S); turn = rnd.uniform(-5, 5, 3)
            if out: c, size, turn = c + np.array(out), np.array([3, 3, 3.]), rnd.uniform(-35, 35, 3)
            elif far == 1: c = c + g * .55; turn *= .3
            M.add(f'block_{n}', 'floating' if out else 'head', c, size, turn, rock, 'debris' if out else 'stone', tag={'share': n % 3, 'lift': .05 * (n % 3) - .05})
            f = [q for q, (ax, sg) in FACES.items() if g[ax] == sg] if not out else list(FACES)
            M.add(f'crack_{n}', 'floating' if out else 'head', c, size + .08, turn, crack, 'cracks', glow=15, faces=f, tag={'share': n % 3})
            n += 1
# heavy flanges on the four sides and a broken crown on top
for k in range(4):
    a = k * 90; q = math.radians(a); d = np.array([math.cos(q), 0, -math.sin(q)])
    for j, (hh, r, w) in enumerate([(8, 9.1, 3), (5, 10.1, 2.5), (2.5, 10.9, 2)]): M.add(f'flange_{k}_{j}', 'head', C + d * r, (1.5, hh, w), (0, a, 0), iron, 'haft', tag={'share': f'f{j}', 'lift': .06 * j})
    M.add(f'flange_gem_{k}', 'head', C + d * 11.55, (.6, 3.5, .5), (0, a, 0), gem(VOID), 'void', glow=15, tag={'share': 'fg'})
for k, (dx, dz, h, t) in enumerate([(-2.6, -2.2, 4.5, 14), (2.8, 1.8, 4.8, -12), (2.4, -2.6, 3, -16), (-2.8, 2.4, 4, 12)]):
    M.add(f'crown_{k}', 'head', C + np.array([dx, 8 + h / 2 - 1.6, dz]), (2, h, 2), (dz * 4, 20 * k, t), rock, 'debris', tag={'lift': .1}); M.add(f'crown_tip_{k}', 'head', C + np.array([dx - math.sin(math.radians(t)) * (h / 2 + .6), 8 + h - 1.1, dz + dz * .07 * (h / 2)]), (1, 2, 1), (dz * 4, 20 * k, t), rock, 'debris', tag={'lift': .22, 'share': 'ct'})
# ---- haft ----
M.add('collar', 'haft', (8, 11.4, 8), (5, 2, 5), (0, 45, 0), iron, 'haft'); M.add('collar_low', 'haft', (8, 9.8, 8), (3.5, 1.5, 3.5), (0, 0, 0), iron, 'haft', tag={'lift': .1}); M.add('collar_glow', 'haft', (8, 10.6, 8), (4, .5, 4), (0, 22.5, 0), gem(VOID), 'void', glow=15, faces=['north', 'south', 'east', 'west'])
for k in range(4):  # claws that hold the broken head
    q = math.radians(k * 90 + 45); d = np.array([math.cos(q), 0, -math.sin(q)]); M.add(f'claw_{k}', 'haft', np.array([8, 12.3, 8]) + d * 3.6, (1, 4, 1.5), (0, k * 90 + 45, 0), iron, 'haft', tag={'share': 'claw', 'lift': .08})
for s, yy in enumerate((4.5, -4)):
    M.add(f'haft_{s}', 'haft', (8, yy, 8), (2, 9, 2), (0, 0, 0), [metal(ROCK, .46, .22, .2), grip][s], 'haft'); M.add(f'haft_turned_{s}', 'haft', (8, yy, 8), (2, 8.9, 2), (0, 45, 0), [metal(ROCK, .46, .22, .2), grip][s], 'haft')
M.add('vein', 'haft', (8, 4.5, 8), (.5, 8.6, 2.95), (0, 0, 0), flow(VOID, 9), 'void', glow=15, faces=['north', 'south']); M.add('vein_side', 'haft', (8, 4.5, 8), (2.95, 8.6, .5), (0, 0, 0), flow(VOID, 9), 'void', glow=15, faces=['east', 'west'])
for k, yy in enumerate((8.6, .2, -4, -8.4)): M.add(f'band_{k}', 'haft', (8, yy, 8), (3.3 if k != 2 else 3, 1 if k != 2 else .5, 3.3 if k != 2 else 3), (0, 0 if k % 2 else 22.5, 0), iron, 'haft', tag={'lift': .14})
M.add('pommel', 'pommel', (8, -10.3, 8), (3, 2.5, 3), (0, 45, 0), iron, 'haft'); M.add('pommel_shard', 'pommel', (8, -12.9, 8), (1.5, 3.5, 1.5), (0, 45, 0), void, 'void', glow=15)
for s in (1, -1):
    M.add(f'fang_{s}', 'pommel', (8 + s * 1.5, -12.2, 8), (.5, 3, 1), (0, 0, -s * 10), iron, 'haft', tag={'lift': .1}); M.add(f'fang_side_{s}', 'pommel', (8, -12.2, 8 + s * 1.5), (1, 3, .5), (s * 10, 0, 0), iron, 'haft', tag={'lift': .1})
# ---- splinters drifting around it ----
for k in range(9):
    q = k * 2.4; r = 11.5 + 1.5 * (k % 3); y = C[1] - 6 + 15 * ((k * .37) % 1); s = [1, 1.5, 1][k % 3]
    M.add(f'splinter_{k}', 'floating', (8 + math.cos(q) * r, min(y, 29), 8 + math.sin(q) * r), (s, s + .5, s), (20 * k, 47 * k, 31 * k), rock if k % 3 else void, 'debris' if k % 3 else 'void', glow=0 if k % 3 else 15, tag={'share': f's{s}', 'lift': .15})
for b in M.boxes: b.c[1] -= 1.2; b.f[1] -= 1.2; b.t[1] -= 1.2
poses(M, (8, -6, 8), fp=(-20, 205, 20, 4, -4.5, -5, .36), tp=(8, 180, .6), gui=.31, ground=.35, fixed=.4)
finish(M, sys.argv[1], sys.argv[2], zoom=18)

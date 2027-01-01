"""War Lord: a great axe far too big for one person, scarred iron with dried-blood red."""
import sys
from kit import *
M = Model('war_lord')
M.texture('iron', 64); M.texture('heart', 64); M.texture('edge', 64); M.texture('haft', 64); M.texture('ember', 32, 8, 3)
IRON = ['16151a', '232228', '33323a', '46454f', '5d5c68', '7b7a88', 'a3a2b0']; EDGE = ['6a6a78', '8c8c9a', 'b0b0bd', 'd0d0da', 'eeeef4']
RED = ['25060a', '3f0a10', '5e1018', '821a22', 'a82a2e', 'd0503f']; HIDE = ['1c110c', '2e1c13', '452b1c', '5f3d28', '7d5437']; EMBER = ['5c0a0a', '9c1414', 'e02a20', 'ff6040', 'ffc090']
iron = metal(IRON, .42, .2, .3, .3); dark = metal(IRON, .26, .18, .26); edge = metal(EDGE, .6, .24, .2, .25); red = metal(RED, .5, .2, .3); studs = metal(IRON, .7, .2, .3)
hide = wrap(HIDE, 6, 1.5); cloth_c = ['2c070b', '4a0c13', '6d131c', '8f1f26']
def cloth(pos, u, v, j, h, i, w, **_):
    ragged = v > 1 - .28 * noise(i, 4.4); return rgba(ramp(cloth_c, .55 + .35 * math.sin(pos[1] * 1.7 + i) - .2 * (i in (0, w - 1))), 0 if ragged else 255)
def painted(pos, n, i, j, w, h, face, box, **k):
    """Iron with a worn red war stripe across it."""
    a, b = round(pos[0] * 2), round(pos[1] * 2); s = abs(abs(pos[0] - 8) - 5.6 - .25 * (pos[1] - CY)) < 1.1 and noise(a, b, 9) > .22
    return red(pos=pos, n=n, i=i, j=j, w=w, h=h, face=face, box=box) if s and face in ('north', 'south') else iron(pos=pos, n=n, i=i, j=j, w=w, h=h, face=face, box=box)
CY = 18.0
# ---- two blades, each a stack of iron that fans out to a long curved edge ----
for s in (1, -1):
    N = 'right' if s > 0 else 'left'
    for k, (x, w, h, th) in enumerate([(2.6, 2.5, 7, 2.6), (4.6, 2.5, 8, 2.3), (6.6, 2.5, 11, 2.0), (8.4, 2.5, 15, 1.7)]):
        M.add(f'{N}_plate_{k}', 'blades', (8 + s * x, CY, 8), (w, h, th), (0, 0, 0), painted, 'iron', tag={'share': f'pl{k}', 'id': k, 'lift': .03 * k})
    R = 15.5; ox = 8 - s * 4.2
    for k in range(9):  # the edge follows a circle, ending in two hooked horns
        a = (k - 4) * 11; q = math.radians(a); d = np.array([math.cos(q) * s, math.sin(q), 0]); c = np.array([ox, CY, 8])
        long = abs(k - 4) == 4; M.add(f'{N}_rim_{k}', 'blades', c + d * (R - 1.7), (3.5 if not long else 2.5, 3.3, 1.3 + .05 * (k % 2)), (0, 0, s * a), iron, 'iron', tag={'share': f'r{abs(k - 4)}', 'id': k, 'lift': .08})
        M.add(f'{N}_edge_{k}', 'blades', c + d * (R + .55), (1.5, 3.55, .7 + .05 * (k % 2)), (0, 0, s * a), edge, 'edge', tag={'share': f'e{k % 5}', 'id': k * 1.7})
        if k not in (2, 5, 7): M.add(f'{N}_bright_{k}', 'blades', c + d * (R + 1.4), (.5, 3.2, .36), (0, 0, s * a), edge, 'edge', tag={'lift': .3})  # gaps are chips knocked out in battle
    for v in (1, -1):
        q = math.radians(v * 50); d = np.array([math.cos(q) * s, math.sin(q), 0]); M.add(f'{N}_horn_{v}', 'blades', np.array([ox, CY, 8]) + d * (R + .9), (1, 2.5, .8), (0, 0, s * v * 30), edge, 'edge', tag={'lift': .1})
        M.add(f'{N}_rib_{v}', 'blades', (8 + s * 5.6, CY + v * 2.7, 8), (7.5, 1, 2.7), (0, 0, s * v * 20), dark, 'heart', tag={'share': 'rib', 'lift': .1})
        M.add(f'{N}_rivet_{v}', 'blades', (8 + s * 8.6, CY + v * 4.2, 8), (1, 1, 2.3), (0, 0, 45), studs, 'edge', tag={'share': 'rivet'})
    M.add(f'{N}_groove', 'blades', (8 + s * 5.8, CY, 8), (6, .5, 2.72), (0, 0, 0), flow(EMBER, 9, .2, .6, 0), 'ember', glow=13, faces=['north', 'south'])
# ---- iron heart where both blades meet ----
M.add('heart', 'heart', (8, CY, 8), (4, 8.5, 4), (0, 0, 0), dark, 'heart', tag={'lift': .08}); M.add('heart_turned', 'heart', (8, CY, 8), (3.6, 7, 3.6), (0, 45, 0), dark, 'heart')
for f in (1, -1):
    M.add(f'seal_{f}', 'heart', (8, CY, 8 + f * 2.3), (3, 3, .8), (0, 0, 45), red, 'haft', tag={'lift': .05}); M.add(f'eye_{f}', 'heart', (8, CY, 8 + f * 2.65), (1.5, 1.5, .6), (0, 0, 45), gem(EMBER), 'ember', glow=15)
    for v in (1, -1): M.add(f'heart_bolt_{f}_{v}', 'heart', (8, CY + v * 3.4, 8 + f * 2.1), (1, 1, .7), (0, 0, 0), studs, 'edge', tag={'share': 'bolt'})
for k, (yy, w, h) in enumerate([(CY + 4.8, 4.6, 1), (CY - 4.8, 4.6, 1)]): M.add(f'heart_band_{k}', 'heart', (8, yy, 8), (w, h, w), (0, 0, 0), red, 'haft', tag={'lift': .1})
for k, (yy, w, h) in enumerate([(25.8, 2.5, 2.5), (27.8, 1.8, 2), (29.6, 1.1, 2), (30.9, .5, 1.4)]): M.add(f'spike_{k}', 'spike', (8, yy, 8), (w, h, w), (0, 45 * (k % 2), 0), edge if k > 1 else iron, 'edge', tag={'lift': .05 * k})
# ---- haft ----
for k, (yy, h, m) in enumerate([(9.6, 10.5, dark), (-.8, 10.5, hide), (-9.4, 7, hide)]):
    M.add(f'haft_{k}', 'haft', (8, yy, 8), (2, h, 2), (0, 0, 0), m, 'haft'); M.add(f'haft_turned_{k}', 'haft', (8, yy, 8), (1.9, h - .1, 1.9), (0, 45, 0), m, 'haft')
for k, yy in enumerate((13.2, 4.4, -5.9)): M.add(f'band_{k}', 'haft', (8, yy, 8), (3.2, 1.5 if k < 2 else 1, 3.2), (0, 0, 0), studs if k else red, 'edge' if k else 'haft', tag={'share': f'b{k}'})
for k in range(4):  # studs down the iron part
    for f in (1, -1): M.add(f'stud_{k}_{f}', 'haft', (8, 11.3 - k * 1.7, 8 + f * 1.25), (.5, .5, .5), (0, 0, 45), studs, 'edge', tag={'share': 'stud', 'lift': .2})
for k, (x, z, t, h) in enumerate([(9.5, 9.2, 7, 7), (6.8, 9.5, -5, 5.5), (9.1, 6.5, 4, 6)]): M.add(f'cloth_{k}', 'cloth', (x, 12.6 - h / 2, z), (2, h, .25), (3 * (-1) ** k, 25 * k, t), cloth, 'haft')  # torn banner
M.add('pommel', 'pommel', (8, -13.4, 8), (3.2, 2, 3.2), (0, 45, 0), iron, 'edge', tag={'lift': .1}); M.add('pommel_band', 'pommel', (8, -12.3, 8), (2.8, .5, 2.8), (0, 0, 0), red, 'haft'); M.add('pommel_spike', 'pommel', (8, -15, 8), (1.2, 1.8, 1.2), (0, 45, 0), edge, 'edge')
poses(M, (8, -4, 8), fp=(-24, 205, 22, 4.5, -4, -6, .36), tp=(6, 180, .7), gui=.33, ground=.38, fixed=.42)
finish(M, sys.argv[1], sys.argv[2], zoom=20, size=(620, 1000))

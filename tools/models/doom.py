"""Doom: the king's sword. Black steel, tarnished royal gold, and runes that still burn green."""
import sys
from kit import *
M = Model('doom')
M.texture('steel', 64); M.texture('edge', 64); M.texture('royal', 64); M.texture('grip', 64); M.texture('runes', 64, 8, 3); M.texture('aura', 64, 8, 2); M.tex['aura']['soft'] = True
STEEL = ['0b0e10', '141a1c', '1f282a', '2d393a', '3e4d4c', '556763', '748a83']; EDGE = ['40504e', '5c706b', '7d958d', 'a3bbb0', 'cfe3d8', 'f2fff8']
GOLD = ['241c0d', '3f3216', '5f4d20', '85702e', 'ad9543', 'd6c06a', 'f5e9a8']; GREEN = ['06401c', '0b7a34', '16b850', '3bf07a', '97ffb6', 'eafff0']; CLOTH = ['0c1210', '14211b', '1f332a', '2e4a3c']
steel = metal(STEEL, .4, .2, .3, .2); dark = metal(STEEL, .22, .18, .28); edge = metal(EDGE, .6, .22, .16, .2); gold = metal(GOLD, .48, .2, .3); grip = wrap(CLOTH, 5)
glow = flow(GREEN, 15, .2, .7); stone = gem(GREEN); leak = cracks(GREEN, .62, .03, 11)
def crack(pos, **k):  # only beside the rune channel, so the runes stay easy to read
    return leak(pos=pos, **k) if 1.5 < abs(pos[0] - 8) else [0, 0, 0, 0]
# ---- blade: wide shoulders, a narrow waist, then a long swelling point ----
Y0, H = 5.5, 2.0; WID = [5, 5.5, 5, 4.5, 4.2, 4.2, 4.5, 5, 5.2, 4.6, 3.6, 2.4]
for k, w in enumerate(WID):
    y = Y0 + H * (k + .5); nxt = WID[k + 1] if k < 11 else .8; th = 1.9 - .07 * k; tilt = math.degrees(math.atan2((w - nxt) / 2, H)); ln = H / math.cos(math.radians(tilt)) + .35
    M.add(f'blade_{k}', 'blade', (8, y, 8), (max(1, w - 1.4), H + .4, th), (0, 0, 0), steel, 'steel', tag={'id': k, 'lift': .015 * k})
    for s in (1, -1):
        m = (w + nxt) / 4; M.add(f'bevel_{k}_{s}', 'blade', (8 + s * (m - .55), y, 8), (1.5, ln, th * .68), (0, 0, s * tilt), dark, 'steel', tag={'share': f'bv{k // 2}', 'id': k + 20, 'lift': .12})
        M.add(f'edge_{k}_{s}', 'blade', (8 + s * (m + .35), y, 8), (.8, ln, .55), (0, 0, s * tilt), edge, 'edge', tag={'id': k + 2 * s, 'share': f'e{k}{s}'})
    if k < 10: M.add(f'frame_{k}', 'blade', (8, y, 8), (2.6 - .07 * k, H + .3, th + .3), (0, 0, 0), dark, 'steel', tag={'share': f'fr{k % 3}', 'id': k + 9, 'lift': .1})
    if k in (1, 3, 5, 7, 9):
        for f, z in (('south', 1), ('north', -1)): M.add(f'rune_{k}_{f}', 'runes', (8, y - .4, 8 + z * (th / 2 + .21)), (1.5, 2.5, .02), (0, 0, 0), rune(GREEN), 'runes', glow=15, faces=[f], tag={'g': k})
    elif k < 10:
        M.add(f'line_{k}', 'runes', (8, y - .1, 8), (.5, 1, th + .42), (0, 0, 45), stone, 'runes', glow=15, faces=['north', 'south'], tag={'share': 'line'})
M.add('tip', 'blade', (8, Y0 + H * 12 + .5, 8), (1, 1.5, .8), (0, 0, 0), edge, 'edge'); M.add('tip_point', 'blade', (8, Y0 + H * 12 + 1.4, 8), (.5, 1.2, .5), (0, 0, 0), edge, 'edge', tag={'lift': .2})
M.add('scar', 'runes', (8, Y0 + 14, 8), (4.2, 18, 1.62), (0, 0, 0), crack, 'aura', glow=15, faces=['north', 'south'])  # green light leaking through the steel
for s in (1, -1):  # barbs on the shoulders and at the swell of the point
    for k, (y, x, a, l) in enumerate([(8.8, 3.3, 50, 3), (11.4, 2.7, 42, 2.2), (20.2, 2.8, -36, 2.4)]):
        M.add(f'barb_{k}_{s}', 'blade', (8 + s * x, y, 8), (1, l, 1.05 - .1 * k), (0, 0, -s * a), steel, 'steel', tag={'share': f'bb{k}', 'lift': .2, 'id': k}); d, r = dirs(-s * a); c = np.array([8 + s * x, y, 8]) + d * (l / 2 + .3) * (1 if k < 2 else -1)
        M.add(f'barb_tip_{k}_{s}', 'blade', c if k < 2 else np.array([8 + s * x, y, 8]) + d * (l / 2 + .3), (.5, 1, .6), (0, 0, -s * a), edge, 'edge', tag={'share': 'bt', 'lift': .2})
# ---- guard: a fallen crown with a green stone ----
M.add('crown_base', 'guard', (8, 3.4, 8), (6, 2, 3), (0, 0, 0), gold, 'royal'); M.add('crown_core', 'guard', (8, 4.9, 8), (4.5, 2, 2.6), (0, 0, 0), dark, 'steel', tag={'lift': .1}); M.add('crown_lip', 'guard', (8, 2.3, 8), (4.8, .8, 3.4), (0, 0, 0), gold, 'royal', tag={'lift': .18})
M.add('royal_stone', 'guard', (8, 4, 8), (2, 2, 3.9), (0, 0, 45), stone, 'runes', glow=15); 
for f in (1, -1):
    for k, (x, h) in enumerate([(-1.9, 2.5), (1.9, 2.5), (0, 3.2)]): M.add(f'prong_{f}_{k}', 'guard', (8 + x, 6 + h / 2 - .6, 8 + f * 1.45), (1, h, .6), (-f * 4, 0, -x * 4), gold, 'royal', tag={'lift': .1, 'share': f'p{k}'}); M.add(f'prong_tip_{f}_{k}', 'guard', (8 + x * 1.08, 6 + h - .4, 8 + f * 1.5), (.7, .7, .7), (0, 0, 45), stone if k == 2 else gold, 'runes' if k == 2 else 'royal', glow=15 if k == 2 else 0, tag={'share': f'pt{k == 2}'})
for s in (1, -1):  # arms that droop, then rise into crown points
    px, py, a = 8 + s * 2.6, 3.2, 8.0
    for k in range(5):
        t = math.radians(a); dx = np.array([math.cos(t) * s, -math.sin(t), 0]); ln = [2, 2, 2, 1.8, 1.6][k]; c = np.array([px, py, 8]) + dx * ln / 2; hh = [2.4, 2, 1.7, 1.4, 1][k]
        M.add(f'arm_{s}_{k}', 'guard', c, (ln + .5, hh, [2.4, 2.1, 1.8, 1.5, 1.1][k]), (0, 0, -s * a), dark if k % 2 else gold, 'steel' if k % 2 else 'royal', tag={'share': f'arm{k}', 'lift': .06 * k, 'id': k})
        M.add(f'arm_glow_{s}_{k}', 'guard', c, (ln + .4, .5, [2.55, 2.25, 1.95, 1.65, 1.25][k]), (0, 0, -s * a), flow(GREEN, 7, .15, .7, 0), 'runes', glow=15, faces=['north', 'south'], tag={'share': f'ag{k}'})
        if k in (1, 2, 3): M.add(f'point_{s}_{k}', 'guard', c + np.array([0, hh / 2 + .9, 0]), (1, 2.5 - .3 * k, 1), (0, 0, -s * (a * .3 + 6)), gold, 'royal', tag={'lift': .15, 'share': f'pp{k}'}); M.add(f'point_tip_{s}_{k}', 'guard', c + np.array([s * .2, hh / 2 + 2.2 - .15 * k, 0]), (.5, 1, .5), (0, 0, -s * 8), edge, 'edge', tag={'share': 'ppt', 'lift': .1})
        px, py = px + dx[0] * ln, py + dx[1] * ln; a += [10, 4, -26, -44, 0][k]
    M.add(f'arm_claw_{s}', 'guard', (px + s * .2, py + .9, 8), (.9, 2.5, .9), (0, 0, -s * 14), edge, 'edge', tag={'lift': -.05})
# ---- grip ----
M.add('grip', 'grip', (8, -4.2, 8), (1.6, 12, 1.6), (0, 0, 0), grip, 'grip'); M.add('grip_turned', 'grip', (8, -4.2, 8), (1.6, 11.9, 1.6), (0, 45, 0), grip, 'grip')
for k, (yy, w) in enumerate([(1.4, 2.9), (-2.1, 2.5), (-5.6, 2.5), (-9.4, 2.9)]):
    M.add(f'band_{k}', 'grip', (8, yy, 8), (w, .8, w), (0, 0 if k in (0, 3) else 22.5, 0), gold, 'royal', tag={'lift': .1})
    if k in (1, 2): M.add(f'band_glow_{k}', 'grip', (8, yy, 8), (w + .15, .5, w + .15), (0, 22.5, 0), stone, 'runes', glow=15, faces=['north', 'south', 'east', 'west'], tag={'share': 'bg'})
# ---- pommel: an orb in a little crown ----
M.add('pommel_cup', 'pommel', (8, -10.5, 8), (3, 1.5, 3), (0, 45, 0), gold, 'royal', tag={'lift': .05}); M.add('orb', 'pommel', (8, -12.4, 8), (2, 2, 2), (0, 45, 0), stone, 'runes', glow=15)
for k in range(4):
    q = math.radians(k * 90); d = np.array([math.cos(q), 0, -math.sin(q)]); M.add(f'orb_claw_{k}', 'pommel', np.array([8, -12.4, 8]) + d * 1.5, (.6, 3, 1), (0, k * 90, 0), gold, 'royal', tag={'lift': .12, 'share': 'oc'})
M.add('pommel_point', 'pommel', (8, -14.2, 8), (1.5, 1, 1.5), (0, 0, 0), dark, 'steel', tag={'lift': .2}); M.add('pommel_tip', 'pommel', (8, -15, 8), (.7, 1.2, .7), (0, 45, 0), edge, 'edge')
# ---- broken rune stones circling the blade, and a cold green flame ----
for k in range(6):
    q = k * 1.05 + .4; y = 10 + 3.2 * k; c = np.array([8 + math.cos(q * 2) * (4.6 - .15 * k), y, 8 + math.sin(q * 2) * 3.4]); M.add(f'relic_{k}', 'relics', c, (1, 1.5, .6), (12 * k, 40 * k, 20 - 9 * k), steel, 'steel', tag={'share': 'relic', 'lift': .15}); M.add(f'relic_glow_{k}', 'relics', c, (.5, 1, .75), (12 * k, 40 * k, 20 - 9 * k), stone, 'runes', glow=15, faces=['north', 'south'], tag={'share': 'rl'})
def flame(pos, u, v, j, h, t, box, **_):
    p = box.tag['p'] + u / box.tag['n']; s = .5 + .5 * math.sin((p * 3 - t) * 2 * math.pi + j); a = min(1, p * 6, (1 - p) * 5) * (.2 + .65 * s); return rgba(ramp(GREEN, .3 + .6 * s), round(a * 4) / 4 * 210)
for b in range(2):
    pts, ns = [], []
    for i in range(31): f = i / 30; q = f * 9 + b * math.pi; o = np.array([math.cos(q), 0, math.sin(q) * .8]); pts.append(np.array([8, 7 + 22 * f, 8]) + o * (3.5 - .9 * f)); ns.append(o)
    ribbon(M, f'flame_{b}', pts, ns, .5, flame, 'aura', 'aura', 13)
poses(M, (8, -4.5, 8), fp=(-22, 222, 26, 3, -3, -4.5, .44), tp=(10, 180, .72), gui=.33, ground=.4, fixed=.45)
finish(M, sys.argv[1], sys.argv[2], zoom=20, size=(480, 1000))

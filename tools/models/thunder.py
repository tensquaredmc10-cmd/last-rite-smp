"""Thunder: a long silver spear trimmed in gold, with lightning crawling along its shaft."""
import sys
from kit import *
M = Model('thunder')
M.texture('silver', 64); M.texture('shaft', 64); M.texture('runes', 32, 8, 2); M.texture('lightning', 64, 8, 1); M.tex['lightning']['soft'] = True
SILVER = ['3d4a60', '5d6d87', '8595ae', 'adbbd0', 'd2dcea', 'eef4fc', 'ffffff']; GOLD = ['6b3f0c', '9a6213', 'c98a20', 'e9b43a', 'fbd968', 'fff4b8']
NAVY = ['0e1526', '17213a', '233154', '34476f', '4c6391']; BOLT = ['1f6df0', '3f97ff', '78c2ff', 'bfe6ff', 'ffffff']
silver, gold, navy = metal(SILVER, .52, .14, .2, .12), metal(GOLD, .46, .16, .26), metal(NAVY, .4, .25, .3)
bright = metal(SILVER, .84, .14, .1); blue = flow(BOLT, 11, .15, .8)
# ---- spearhead: leaf shaped, 17 long ----
WID = [3, 4, 5, 5.5, 5.5, 5, 4.5, 4, 3, 2, 1]; y = 13.5; H = 1.55
for k, w in enumerate(WID):
    c = np.array([8, y + H * (k + .5), 8]); th = [1.6, 1.6, 1.5, 1.5, 1.4, 1.4, 1.3, 1.2, 1.1, 1, .8][k] + (.03 if k % 2 else 0)
    M.add(f'head_{k}', 'spearhead', c, (max(1, w - 1.5), H + .4, th), (0, 0, 0), silver, 'silver', tag={'id': k, 'lift': .02 * k})
    M.add(f'ridge_{k}', 'spearhead', c, (1.5 if k < 9 else .5, H + .44, th + .7 - k * .04), (0, 0, 0), silver, 'silver', tag={'lift': .2, 'id': k})
    nxt = WID[k + 1] if k + 1 < len(WID) else 0; tilt = math.degrees(math.atan2((w - nxt) / 2, H))
    for s in (1, -1):
        if k < 10: M.add(f'edge_{k}_{s}', 'spearhead', c + np.array([s * (w / 2 - .25 - (w - nxt) / 4), 0, 0]), (1.25, H / max(.5, math.cos(math.radians(tilt))) + .4, .6 + (.02 if k % 2 else 0)), (0, 0, s * tilt), bright, 'silver', tag={'id': k, 'share': f'e{k}'})
    if k < 8: M.add(f'vein_{k}', 'spearhead', c, (.5, H + .2, th + .9 - k * .04), (0, 0, 0), blue, 'runes', glow=15, faces=['north', 'south'])
M.add('point', 'spearhead', (8, y + H * 11 - .1, 8), (.5, 1.5, .5), (0, 45, 0), bright, 'silver')
# gold trim hugging the base of the head, then two lightning shaped lugs
for s in (1, -1):
    M.add(f'trim_{s}', 'trim', (8 + s * 1.75, 14.6, 8), (1, 4, 2), (0, 0, -s * 24), gold, 'shaft', tag={'lift': .05}); M.add(f'trim_up_{s}', 'trim', (8 + s * 2.2, 17.4, 8), (.5, 3.5, 1.9), (0, 0, s * 6), gold, 'shaft', tag={'lift': .15})
    px, py = 8 + s * 1.6, 12.2
    for k, (a, ln, w, th) in enumerate([(-68, 4, 2, 1.8), (18, 2.5, 1.5, 1.5), (-72, 3.5, 1.5, 1.3), (-8, 3.5, 1, 1.05), (4, 1.5, .5, .8)]):
        d, r = dirs(s * a); c = np.array([px, py, 8]) + d * ln / 2; M.add(f'lug_{s}_{k}', 'guard', c, (w, ln + .6, th), (0, 0, s * a), gold if k < 3 else silver, 'shaft' if k < 3 else 'silver', tag={'lift': .06 * k})
        if k < 3: M.add(f'lug_glow_{s}_{k}', 'guard', c, (.5, ln + .3, th + .15), (0, 0, s * a), blue, 'runes', glow=15, faces=['north', 'south'])
        px, py = px + d[0] * ln, py + d[1] * ln
# ---- collar with the storm stone ----
M.add('socket', 'collar', (8, 12, 8), (3.5, 3.5, 3), (0, 0, 0), gold, 'shaft'); M.add('socket_top', 'collar', (8, 14, 8), (2.5, 1, 2.6), (0, 0, 0), silver, 'silver', tag={'lift': .2})
M.add('stone', 'collar', (8, 12, 8), (1.5, 1.5, 3.7), (0, 0, 45), gem(BOLT), 'runes', glow=15, faces=['north', 'south', 'up', 'down', 'east', 'west'])
for k, (yy, w, h) in enumerate([(9.7, 3, 1), (8.9, 2.4, .5)]): M.add(f'collar_{k}', 'collar', (8, yy, 8), (w, h, w), (0, 45 * k, 0), gold, 'shaft', tag={'lift': .1})
# ---- shaft ----
leather = wrap(['10182c', '1b2742', '2b3d63', '45608f'])
for k, (yy, h, m) in enumerate([(5.2, 7.5, navy), (-2.3, 7.5, leather), (-9, 6, navy)]):
    M.add(f'shaft_{k}', 'shaft', (8, yy, 8), (1.5, h, 1.5), (0, 0, 0), m, 'shaft'); M.add(f'shaft_turned_{k}', 'shaft', (8, yy, 8), (1.5, h - .1, 1.5), (0, 45, 0), m, 'shaft')
for k, yy in enumerate((1.4, -6)): M.add(f'ring_{k}', 'shaft', (8, yy, 8), (2.6, 1, 2.6), (0, 22.5, 0), gold, 'shaft', tag={'lift': .08}); M.add(f'ring_glow_{k}', 'shaft', (8, yy, 8), (2.8, .5, 2.8), (0, 22.5, 0), gem(BOLT), 'runes', glow=15, faces=['north', 'south', 'east', 'west'], tag={'share': 'rg'})
for k in range(3):
    for s, f in ((1, 'south'), (-1, 'north')): M.add(f'rune_{k}_{f}', 'runes', (8, 7.4 - k * 2.2, 8 + s * 1.12), (1.5, 2, .02), (0, 0, 0), rune(BOLT), 'runes', glow=15, faces=[f], tag={'g': k})
for k in range(2):
    for s, f in ((1, 'south'), (-1, 'north')): M.add(f'rune_low_{k}_{f}', 'runes', (8, -8 - k * 2.4, 8 + s * 1.12), (1.5, 2, .02), (0, 0, 0), rune(BOLT), 'runes', glow=15, faces=[f], tag={'g': k + 4})
M.add('butt', 'pommel', (8, -12.3, 8), (2.5, 1.5, 2.5), (0, 45, 0), gold, 'shaft', tag={'lift': .1}); M.add('butt_spike', 'pommel', (8, -14, 8), (1, 3, 1), (0, 45, 0), silver, 'silver', tag={'lift': .15})
for s in (1, -1): M.add(f'butt_fin_{s}', 'pommel', (8 + s * 1.3, -13.2, 8), (.5, 2.5, 1), (0, 0, -s * 14), gold, 'shaft', tag={'lift': .2})
# ---- lightning crawling up the shaft in jagged steps ----
def arc(pos, u, v, j, h, t, box, **_):
    p = box.tag['p'] + u / box.tag['n']; s = (p * 2 - t * 2 + box.tag.get('id', 0) * .0) % 1; a = 1 if s < .55 else .35 if s < .7 else 0
    return rgba(ramp(BOLT, 1 if s < .2 else .7 if s < .4 else .35), 255 * a)
for b in range(3):
    pts, ns = [], []; r0 = np.random.default_rng(b + 3)
    for i in range(23):
        f = i / 22; q = f * 9 + b * 2.1 + r0.uniform(-.45, .45); R = 1.75 + r0.uniform(0, .75); o = np.array([math.cos(q), 0, math.sin(q)]); pts.append(np.array([8, -11 + 22 * f + r0.uniform(-.4, .4), 8]) + o * R); ns.append(o)
    ribbon(M, f'lightning_{b}', pts, ns, .5, arc, 'lightning', 'lightning')
for s in (1, -1):  # and sparks jumping around the head
    pts = [np.array([8 + s * x, yy, 8 + z]) for x, yy, z in ((3.2, 15.5, .8), (3.6, 18, -.5), (3, 20, .9), (3.5, 22.4, -.3), (2.4, 24.6, .7), (2.5, 27, -.2), (1, 29.5, .4))]; ribbon(M, f'spark_{s}', pts, [np.array([0, 0, 1.])] * 7, .5, arc, 'lightning', 'lightning')
poses(M, (8, -2, 8), fp=(-34, 222, 26, 3, -2, -5, .42), tp=(-30, 180, .8), gui=.33, ground=.4, fixed=.45)
finish(M, sys.argv[1], sys.argv[2], zoom=20)

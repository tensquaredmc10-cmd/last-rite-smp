"""Small toolkit: describe a weapon as boxes, paint it texel by texel, check it, render it,
and write both the Blockbench project and the Minecraft item model."""
import base64, io, json, math, os, uuid
import numpy as np
from PIL import Image, ImageDraw

DENS = 2  # texels per model unit, the same on every face so no pixel is stretched
FACES = {  # normal axis, sign, corners are built so u runs right and v runs down when looking at the face
    'north': (2, -1), 'south': (2, 1), 'west': (0, -1), 'east': (0, 1), 'up': (1, 1), 'down': (1, -1)}

def rot(r):
    x, y, z = (math.radians(a) for a in r)
    X = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    Y = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    Z = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return Z @ Y @ X

def euler(M):
    """Angles for Z*Y*X order."""
    y = math.asin(max(-1, min(1, -M[2, 0])))
    return [math.degrees(math.atan2(M[2, 1], M[2, 2])), math.degrees(y), math.degrees(math.atan2(M[1, 0], M[0, 0]))]

def corners(f, t, face):
    (x0, y0, z0), (x1, y1, z1) = f, t
    return np.array({
        'north': [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        'south': [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        'west': [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        'east': [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        'up': [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        'down': [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}[face], float)

class Box:
    def __init__(s, name, group, center, size, angles, mat, tex, glow=0, faces=None, tag=None):
        s.name, s.group, s.c, s.size, s.r = name, group, np.array(center, float), np.array(size, float), list(angles)
        s.mat, s.tex, s.glow, s.tag = mat, tex, glow, tag or {}
        s.f, s.t = s.c - s.size / 2, s.c + s.size / 2
        s.faces = faces or list(FACES); s.uv = {}
    def world(s, face): return (corners(s.f, s.t, face) - s.c) @ rot(s.r).T + s.c

class Model:
    def __init__(s, name): s.name, s.boxes, s.tex, s.frames, s.display = name, [], {}, {}, {}
    def texture(s, key, size, frames=1, time=2): s.tex[key] = dict(size=size, frames=frames, time=time)
    def add(s, *a, **k): b = Box(*a, **k); s.boxes.append(b); return b

    def unwrap(s):
        """Gives every face its own patch of texture, except tiled materials, which share one patch."""
        for key, T in s.tex.items():
            T['img'] = np.zeros((T['frames'], T['size'], T['size'], 4), np.uint8)
            todo = []
            for b in s.boxes:
                if b.tex != key: continue
                for face in b.faces:
                    p = corners(b.f, b.t, face)
                    todo.append((b, face, max(1, round(np.linalg.norm(p[1] - p[0]) * DENS)), max(1, round(np.linalg.norm(p[3] - p[0]) * DENS))))
            todo.sort(key=lambda q: (-q[3], -q[2]))
            x = y = row = 0; N = T['size']; shared = {}
            for b, face, w, h in todo:
                k = 'share' in b.tag and (b.tag['share'], '' if b.tag.get('same_sides') else face, w, h)
                if k and k in shared: b.uv[face] = shared[k]; continue
                if x + w > N: x, y, row = 0, y + row, 0
                if y + h > N: raise SystemExit(f'{s.name}: texture {key} is full at {b.name} {w}x{h}, {len(todo)} faces')
                b.uv[face] = (x, y, w, h)
                if k: shared[k] = b.uv[face]
                P = b.world(face); n = rot(b.r)[:, FACES[face][0]] * FACES[face][1]
                for fr in range(T['frames']):
                    for j in range(h):
                        for i in range(w):
                            u, v = (i + .5) / w, (j + .5) / h
                            pos = P[0] + (P[1] - P[0]) * u + (P[3] - P[0]) * v
                            T['img'][fr, y + j, x + i] = b.mat(pos=pos, n=n, u=u, v=v, i=i, j=j, w=w, h=h, face=face, box=b, t=fr / T['frames'])
                x += w; row = max(row, h)
            T['used'] = y + row

    def check(s):
        """Looks for z-fighting, out-of-range boxes and bad UVs."""
        bad = []; s.fights = []
        for b in s.boxes:
            if (b.f < -16).any() or (b.t > 32).any(): bad.append(f'{b.name} leaves the allowed space')
            if (b.size <= 0).any() and len(b.faces) > 2: bad.append(f'{b.name} is flat')
            for f, (x, y, w, h) in b.uv.items():
                if x + w > s.tex[b.tex]['size'] or y + h > s.tex[b.tex]['size']: bad.append(f'{b.name} UV outside texture')
        q = [(b, f, b.world(f), rot(b.r)[:, FACES[f][0]] * FACES[f][1]) for b in s.boxes for f in b.faces]
        for i in range(len(q)):
            for j in range(i + 1, len(q)):
                A, B = q[i], q[j]
                if A[0] is B[0] or abs(np.dot(A[3], B[3])) < .99995 or np.dot(A[3], B[3]) < 0: continue
                if abs(np.dot(B[2][0] - A[2][0], A[3])) > .004: continue
                ax = (A[2][1] - A[2][0]) / np.linalg.norm(A[2][1] - A[2][0]); ay = np.cross(A[3], ax)
                if overlap([(p @ ax, p @ ay) for p in A[2]], [(p @ ax, p @ ay) for p in B[2]]) > .02:
                    bad.append(f'z-fighting: {A[0].name}/{A[1]} and {B[0].name}/{B[1]}')
                    if B[0] not in s.fights and A[0] not in s.fights: s.fights.append(B[0] if B[0].size.max() > .1 else A[0])
        return bad

    # ---- files ----
    def write(s, root):
        res = f'{root}/src/main/resources/assets/lastrite'; d = f'{res}/textures/item/{s.name}'; os.makedirs(d, exist_ok=True); os.makedirs(f'{res}/models/item', exist_ok=True)
        for k, T in s.tex.items():
            Image.fromarray(T['img'].reshape(-1, T['size'], 4)).save(f'{d}/{k}.png')
            meta = f'{d}/{k}.png.mcmeta'
            if T['frames'] > 1: json.dump({'animation': {'frametime': T['time'], 'interpolate': True}}, open(meta, 'w'), indent=2)
        els = []
        for b in s.boxes:
            N = 16 / s.tex[b.tex]['size']
            e = {'name': b.name, 'from': [round(v, 4) for v in b.f], 'to': [round(v, 4) for v in b.t]}
            r = [round(v, 3) for v in b.r]
            if any(r):
                o = [round(v, 4) for v in b.c]
                nz = [i for i in range(3) if r[i]]
                e['rotation'] = {'angle': r[nz[0]], 'axis': 'xyz'[nz[0]], 'origin': o} if len(nz) == 1 else {'x': r[0], 'y': r[1], 'z': r[2], 'origin': o}
            if b.glow: e['light_emission'] = b.glow; e['shade'] = False
            e['faces'] = {f: {'uv': [round(x * N, 4), round(y * N, 4), round((x + w) * N, 4), round((y + h) * N, 4)], 'texture': '#' + b.tex} for f, (x, y, w, h) in b.uv.items()}
            els.append(e)
        first = next(iter(s.tex))
        json.dump({'texture_size': [s.tex[first]['size']] * 2, 'textures': {**{k: f'lastrite:item/{s.name}/{k}' for k in s.tex}, 'particle': f'lastrite:item/{s.name}/{first}'}, 'elements': els, 'display': s.display},
                  open(f'{res}/models/item/{s.name}.json', 'w'), indent=1)
        s.blockbench(root)

    def blockbench(s, root):
        os.makedirs(f'{root}/blockbench', exist_ok=True)
        uid = lambda x: str(uuid.uuid5(uuid.NAMESPACE_URL, f'lastrite/{s.name}/{x}'))
        tex = []
        for i, (k, T) in enumerate(s.tex.items()):
            buf = io.BytesIO(); Image.fromarray(T['img'].reshape(-1, T['size'], 4)).save(buf, 'PNG')
            tex.append({'name': f'{k}.png', 'folder': f'item/{s.name}', 'namespace': 'lastrite', 'id': k, 'width': T['size'], 'height': T['size'] * T['frames'], 'uv_width': T['size'], 'uv_height': T['size'],
                        'particle': i == 0, 'frame_time': T['time'], 'frame_interpolate': T['frames'] > 1, 'visible': True, 'internal': True, 'saved': False, 'uuid': uid('tex' + k), 'source': 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()})
        keys = list(s.tex); els = []; groups = {}
        for i, b in enumerate(s.boxes):
            u = uid(f'{i}{b.name}'); groups.setdefault(b.group, []).append(u)
            els.append({'name': b.name, 'box_uv': False, 'rescale': False, 'locked': False, 'light_emission': b.glow, 'shade': not b.glow, 'from': [round(v, 4) for v in b.f], 'to': [round(v, 4) for v in b.t], 'autouv': 0, 'color': len(groups) % 8,
                        'rotation': [round(v, 3) for v in b.r], 'origin': [round(v, 4) for v in b.c], 'type': 'cube', 'uuid': u,
                        'faces': {f: ({'uv': [b.uv[f][0], b.uv[f][1], b.uv[f][0] + b.uv[f][2], b.uv[f][1] + b.uv[f][3]], 'texture': keys.index(b.tex)} if f in b.uv else {'uv': [0, 0, 0, 0], 'texture': None}) for f in FACES}})
        first = s.tex[keys[0]]['size']
        json.dump({'meta': {'format_version': '4.10', 'model_format': 'java_block', 'box_uv': False}, 'name': s.name, 'parent': '', 'ambientocclusion': False, 'front_gui_light': True, 'java_block_version': '1.21.11',
                   'visible_box': [1, 1, 0], 'variable_placeholders': '', 'resolution': {'width': first, 'height': first}, 'elements': els,
                   'outliner': [{'name': g, 'origin': [8, 8, 8], 'color': i % 8, 'uuid': uid('g' + g), 'export': True, 'isOpen': False, 'visibility': True, 'autouv': 0, 'children': c} for i, (g, c) in enumerate(groups.items())],
                   'textures': tex, 'display': s.display}, open(f'{root}/blockbench/{s.name}.bbmodel', 'w'))

    # ---- preview ----
    def render(s, yaw, pitch=0, size=(420, 1000), zoom=19, center=(8, 6.5, 8), frame=0, bg=(38, 42, 54)):
        ss = 2; W, H = size[0] * ss, size[1] * ss; z = zoom * ss
        img = np.zeros((H, W, 3)); img[:] = bg; dep = np.full((H, W), -1e9)
        V = rot([pitch, 0, 0]) @ rot([0, yaw, 0]); L = np.array([.35, .8, .5]); L /= np.linalg.norm(L)
        quads = [(b, f) for b in s.boxes for f in b.faces]
        def soft(b): return s.tex[b.tex].get('soft')
        for b, f in sorted(quads, key=lambda q: (bool(soft(q[0])), (V @ (q[0].world(q[1]).mean(0) - center))[2])):
            P = (b.world(f) - center) @ V.T; n = V @ (rot(b.r)[:, FACES[f][0]] * FACES[f][1])
            if n[2] <= 1e-4: continue
            x, y = P[:, 0] * z + W / 2, -P[:, 1] * z + H / 2
            x0, x1, y0, y1 = int(max(0, x.min())), int(min(W - 1, x.max() + 1)), int(max(0, y.min())), int(min(H - 1, y.max() + 1))
            if x1 <= x0 or y1 <= y0: continue
            gx, gy = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
            M = np.array([[x[1] - x[0], x[3] - x[0]], [y[1] - y[0], y[3] - y[0]]])
            if abs(np.linalg.det(M)) < 1e-6: continue
            I = np.linalg.inv(M); u = I[0, 0] * (gx - x[0]) + I[0, 1] * (gy - y[0]); v = I[1, 0] * (gx - x[0]) + I[1, 1] * (gy - y[0])
            dz = P[0, 2] + u * (P[1, 2] - P[0, 2]) + v * (P[3, 2] - P[0, 2])
            ok = (u >= 0) & (u < 1) & (v >= 0) & (v < 1) & (dz > dep[y0:y1, x0:x1] + 1e-5)
            X, Y, w, h = b.uv[f]; T = s.tex[b.tex]['img'][frame % s.tex[b.tex]['frames']]
            c = T[np.clip((Y + v * h).astype(int), Y, Y + h - 1), np.clip((X + u * w).astype(int), X, X + w - 1)].astype(float)
            a = c[..., 3:] / 255 * ok[..., None]
            k = 1 if b.glow else .62 + .45 * max(0, n @ L)
            sl = img[y0:y1, x0:x1]; sl[:] = sl * (1 - a) + np.minimum(255, c[..., :3] * k) * a
            if not soft(b): d = dep[y0:y1, x0:x1]; m = ok & (c[..., 3] > 127); d[m] = dz[m]
        return Image.fromarray(img.clip(0, 255).astype(np.uint8)).resize(size, Image.LANCZOS)

def overlap(A, B):
    """Area shared by two convex polygons."""
    def area(p): return sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p))) / 2
    if area(A) < 0: A = A[::-1]
    if area(B) < 0: B = B[::-1]
    out = A
    for i in range(len(B)):
        a, b = B[i], B[(i + 1) % len(B)]; side = lambda p: (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])
        new = []
        for k in range(len(out)):
            p, q = out[k], out[(k + 1) % len(out)]; sp, sq = side(p), side(q)
            if sp >= 0: new.append(p)
            if sp * sq < 0: t = sp / (sp - sq); new.append((p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])))
        out = new
        if not out: return 0
    return abs(area(out))

def sheet(pics, path, pad=14, bg=(24, 27, 36)):
    W = sum(p.width for _, p in pics) + pad * (len(pics) + 1); H = max(p.height for _, p in pics) + pad * 2 + 22
    im = Image.new('RGB', (W, H), bg); d = ImageDraw.Draw(im); x = pad
    for n, p in pics: d.text((x + 4, 8), n, fill=(230, 226, 214)); im.paste(p, (x, pad + 18)); x += p.width + pad
    im.save(path)

def hexc(h): return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)
def ramp(cols, t):
    cols = [hexc(c) for c in cols]; t = max(0, min(.9999, t)) * (len(cols) - 1); i = int(t); return cols[i]  # hard steps, like hand-placed pixels
def noise(*k):
    v = math.sin(sum(a * b for a, b in zip(k, (127.1, 311.7, 74.7, 53.3)))) * 43758.5453; return v - math.floor(v)
def rgba(c, a=255): return [int(max(0, min(255, v))) for v in c] + [int(a)]
def rxyz(r): return rot([r[0], 0, 0]) @ rot([0, r[1], 0]) @ rot([0, 0, r[2]])  # Minecraft's order for display settings

def place(grip, at, r, scale):
    """Display settings that put the grip point at a given spot (in 1/16 blocks from the hand)."""
    t = np.array(at, float) - rxyz(r) @ ((np.array(grip, float) - 8) * scale)
    return {'rotation': [round(float(v), 2) for v in r], 'translation': [round(float(v), 3) for v in t], 'scale': [scale] * 3}

def xyz(M):
    y = math.asin(max(-1, min(1, M[0, 2]))); return [math.degrees(math.atan2(-M[1, 2], M[2, 2])), math.degrees(y), math.degrees(math.atan2(-M[0, 1], M[0, 0]))]

def hands(grip, at, yaw, lean, twist, roll, scale):
    """Right and left hand settings for one pose: the left is a true mirror image of the right."""
    R = rot([0, 0, roll]) @ rot([0, yaw, 0]) @ rot([0, 0, lean]) @ rot([0, twist, 0])
    right = place(grip, at, xyz(R), scale)
    L = np.diag([-1, 1, 1]) @ R @ np.diag([1, 1, -1]); e = place(grip, (-at[0], at[1], at[2]), xyz(L), scale)
    # Minecraft flips x movement and y/z turning for the left hand by itself, so undo that here
    return right, {'rotation': [e['rotation'][0], -e['rotation'][1], -e['rotation'][2]], 'translation': [-e['translation'][0], *e['translation'][1:]], 'scale': e['scale']}

def first_person(m, d, leftside=False, size=(854, 480)):
    """What the player sees, using Minecraft's own hand position and 70 degree view."""
    r, t, s = list(d['rotation']), np.array(d['translation'], float), d['scale'][0]
    if leftside: r = [r[0], -r[1], -r[2]]; t = t * [-1, 1, 1]
    R = rxyz(r); base = np.array([-.56 if leftside else .56, -.52, -.72]) + t / 16
    W, H = size; f = H / 2 / math.tan(math.radians(35)); img = np.zeros((H, W, 3)); img[:] = (120, 150, 190); img[H // 2:] = (88, 120, 70); dep = np.full((H, W), 1e9)
    q = []
    for b in m.boxes:
        for face in b.faces:
            P = base + ((b.world(face) - 8) * s / 16) @ R.T; n = R @ (rot(b.r)[:, FACES[face][0]] * FACES[face][1])
            if (P[:, 2] > -.05).any() or n @ P.mean(0) >= 0: continue
            q.append((b, face, P))
    for b, face, P in sorted(q, key=lambda k: (bool(m.tex[k[0].tex].get('soft')), k[2].mean(0)[2])):
        x, y = W / 2 + P[:, 0] / -P[:, 2] * f, H / 2 - P[:, 1] / -P[:, 2] * f
        x0, x1, y0, y1 = int(max(0, x.min())), int(min(W - 1, x.max() + 1)), int(max(0, y.min())), int(min(H - 1, y.max() + 1))
        if x1 <= x0 or y1 <= y0: continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5); M = np.array([[x[1] - x[0], x[3] - x[0]], [y[1] - y[0], y[3] - y[0]]])
        if abs(np.linalg.det(M)) < 1e-6: continue
        I = np.linalg.inv(M); u = I[0, 0] * (gx - x[0]) + I[0, 1] * (gy - y[0]); v = I[1, 0] * (gx - x[0]) + I[1, 1] * (gy - y[0])
        z = -(P[0, 2] + u * (P[1, 2] - P[0, 2]) + v * (P[3, 2] - P[0, 2])); ok = (u >= -.02) & (u < 1.02) & (v >= -.02) & (v < 1.02) & (z < dep[y0:y1, x0:x1])
        X, Y, w, h = b.uv[face]; c = m.tex[b.tex]['img'][0][np.clip((Y + v * h).astype(int), Y, Y + h - 1), np.clip((X + u * w).astype(int), X, X + w - 1)].astype(float)
        al = c[..., 3:] / 255 * ok[..., None]; sl = img[y0:y1, x0:x1]; sl[:] = sl * (1 - al) + c[..., :3] * (1 if b.glow else .85) * al
        if not m.tex[b.tex].get('soft'): dd = dep[y0:y1, x0:x1]; k = ok & (c[..., 3] > 127); dd[k] = z[k]
    im = Image.fromarray(img.clip(0, 255).astype(np.uint8)); ImageDraw.Draw(im).text((W / 2 - 3, H / 2 - 6), '+', fill='white'); return im


# ---- shared materials and poses for the other weapons ----
def vnoise(p, seed=0):
    """Smooth 3D noise, for cracks that carry on from one face to the next."""
    q = [math.floor(v) for v in p]; f = [v - a for v, a in zip(p, q)]; f = [v * v * (3 - 2 * v) for v in f]; out = 0
    for i in (0, 1):
        for j in (0, 1):
            for k in (0, 1): out += noise(q[0] + i, q[1] + j, q[2] + k, seed) * (f[0] if i else 1 - f[0]) * (f[1] if j else 1 - f[1]) * (f[2] if k else 1 - f[2])
    return out

def metal(cols, k=.45, rough=.2, wear=.24, scratch=0, up=.16):
    """Hand-shaded metal or stone: lit from above, pale worn rims, dark undersides, optional scratches."""
    def paint(pos, n, i, j, w, h, face, box, **_):
        a, b, c = (round(v * 2) for v in pos); v = k + up * n[1] + rough * (noise(a, b, c) - .5) + box.tag.get('lift', 0)
        if w > 2 and h > 2:
            if (j == 0 or i == 0) and noise(a, b, c, 5) > .25: v += wear
            elif (j == h - 1 or i == w - 1) and noise(a, b, c, 6) > .35: v -= wear * .7
        elif j == 0: v += wear * .6
        if scratch:
            d = (pos[0] * 1.3 + pos[1] * 2 + box.tag.get('id', 0) * 3.1) % 7
            if d < .5 and noise(round(pos[1]), box.tag.get('id', 0), 7) > .45: v += scratch
            elif d < 1: v -= scratch * .5
        return rgba(ramp(cols, v))
    return paint

def flow(cols, length=13, lo=.22, hi=.7, axis=1):
    """Light that runs along a part."""
    return lambda pos, t, **_: rgba(ramp(cols, lo + hi * max(0, math.sin((pos[axis] / length - t) * 2 * math.pi)) ** 2))

def gem(cols):
    def paint(u, v, t, i, j, **_):
        d = math.hypot(u - .5, v - .5); return rgba(ramp(cols, .95 - d * 1.1 + .18 * math.sin(2 * math.pi * (t + d * 1.3))))
    return paint

def cracks(cols, freq=.42, width=.035, seed=0):
    """Only the cracks are painted; everything between them is see-through."""
    def paint(pos, t, **_):
        d = abs(vnoise([v * freq for v in pos], seed) - .5); beat = .5 + .5 * math.sin(2 * math.pi * (t + vnoise([v * .2 for v in pos], seed + 3) * 2))
        return rgba(ramp(cols, .35 + .6 * beat - d / width * .3), 255 if d < width else 0)
    return paint

GLYPHS = ['101 101 111 010 010', '110 101 110 100 100', '010 111 101 101 010', '100 110 011 001 111', '111 001 010 100 111', '011 100 010 001 110', '101 111 010 111 101', '010 101 010 010 111', '111 101 001 010 010']
def rune(cols):
    def paint(i, j, t, w, h, box, face, **_):
        if face == 'south' and box.tag.get('flip'): i = w - 1 - i
        g = GLYPHS[box.tag['g'] % len(GLYPHS)].split(); on = g[min(4, j * 5 // h)][min(2, i * 3 // w)] == '1'
        return rgba(ramp(cols, .45 + .5 * max(0, math.sin(2 * math.pi * (t - box.tag['g'] * .17)))), 255 if on else 0)
    return paint

def wrap(cols, step=5, slant=1.2):
    def paint(pos, **_):
        d = (pos[1] * 2 + (pos[0] - 8) * slant + (pos[2] - 8) * slant) % step
        return rgba(ramp(cols, (.05 if d < 1 else .45 if d < step * .7 else .85) + .18 * (noise(round(pos[0] * 2), round(pos[1] * 2), round(pos[2] * 2)) - .5)))
    return paint

def dirs(a):
    """Along and across for a part tilted by a degrees in the front plane."""
    t = math.radians(a); return np.array([-math.sin(t), math.cos(t), 0]), np.array([math.cos(t), math.sin(t), 0])

def ribbon(m, name, pts, normals, width, mat, tex, group, glow=15):
    """A thin strip of light through a list of points."""
    for i in range(len(pts) - 1):
        A, B = pts[i], pts[i + 1]; X = B - A; ln = np.linalg.norm(X); X = X / ln
        Z = normals[i] - X * (normals[i] @ X); Z = Z / np.linalg.norm(Z); Y = np.cross(Z, X)
        m.add(f'{name}_{i}', group, (A + B) / 2, (round(ln * 2 + .9) / 2, width, .02), euler(np.array([X, Y, Z]).T), mat, tex, glow=glow, faces=['north', 'south'], tag={'p': i / (len(pts) - 1), 'n': len(pts) - 1, 'id': i})

def poses(m, grip, fp=(-22, 222, 26, 3, -3, -4, .46), tp=(10, 180, .62), at=(0, .5, -3.4), gui=.34, ground=.4, fixed=.45, mid=(8, 8, 8), gui_rot=(12, -20, -45)):
    FPR, FPL = hands(grip, fp[3:6], -90, fp[0], fp[1], fp[2], fp[6]); TPR, TPL = hands(grip, at, -90, tp[0], tp[1], 0, tp[2])
    m.display = {'thirdperson_righthand': TPR, 'thirdperson_lefthand': TPL, 'firstperson_righthand': FPR, 'firstperson_lefthand': FPL,
                 'gui': place(mid, (0, 0, 0), gui_rot, gui), 'ground': place(mid, (0, 5, 0), (0, 0, 0), ground), 'fixed': place(mid, (0, 0, 0), (0, 180, 0), fixed), 'head': place(mid, (0, 14, 0), (0, 0, 0), .6)}

def finish(m, root, pic, zoom=19, size=(420, 1000), center=(8, 8, 8), hand=True):
    m.unwrap()
    for turn in range(14):  # hair-thin size differences, so overlapping parts never share a surface
        bad = m.check()
        if not m.fights: break
        for k, b in enumerate(m.fights):
            for a in range(3):
                if b.size[a] > .1: b.size[a] += .012 + .03 * noise(k, a, turn)
            b.f, b.t = b.c - b.size / 2, b.c + b.size / 2
    bad = m.check(); print(m.name, len(m.boxes), 'parts;', {k: f"{T['used']}/{T['size']}" for k, T in m.tex.items()}); print('\n'.join(bad[:12]) or 'no problems found')
    m.write(root); v = [(n, m.render(y, p, size=size, zoom=zoom, center=center)) for n, y, p in (('front', 0, 0), ('side', 90, 0), ('back', 180, 0), ('three-quarter', 38, 14))]
    if hand: v.append(('first person', first_person(m, m.display['firstperson_righthand'])))
    sheet(v, pic)

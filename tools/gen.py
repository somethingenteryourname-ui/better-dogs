"""Generates Better Dogs model code + textures + previews from dogspec.py.

usage: python3 tools/gen.py [--preview]
"""
import math, os, sys, json
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from dogspec import PARTS, CUBES, order

ROOT = os.path.join(os.path.dirname(__file__), "..")
TEX_DIR = os.path.join(ROOT, "src/main/resources/assets/betterdogs/textures/entity/dog")
JAVA_OUT = os.path.join(ROOT, "src/main/java/dev/betterdogs/client/model/DogModelData.java")

ATLAS = {"main": (256, 256), "collar": (64, 64), "armor": (256, 128)}

# ----------------------------------------------------------------- math

def rot_matrix(pitch, yaw, roll):
    cx, sx = math.cos(pitch), math.sin(pitch)
    cy, sy = math.cos(yaw), math.sin(yaw)
    cz, sz = math.cos(roll), math.sin(roll)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def world_transforms(pose=None):
    """part -> 4x4 matrix in dog-local units (ground-relative)."""
    pose = pose or {}
    mats = {}
    for name in order():
        p = PARTS[name]
        pivot = pose.get(name, {}).get("pivot", p["pivot"])
        rot = pose.get(name, {}).get("rot", p["rot"])
        m = np.eye(4)
        m[:3, 3] = pivot
        m[:3, :3] = rot_matrix(*rot)
        if name == "dog":
            mats[name] = np.eye(4)  # dog-local space is our reference
            continue
        mats[name] = mats[p["parent"]] @ m
    return mats

# ----------------------------------------------------------------- uv packing

def uv_box(c):
    dx, dy, dz = c["size"]
    return math.ceil(2 * (dx + dz)) + 1, math.ceil(dz + dy) + 1


def pack(layer):
    W, H = ATLAS[layer]
    cubes = [c for c in CUBES if c["layer"] == layer]
    cubes.sort(key=lambda c: -uv_box(c)[1])
    x = y = shelf = 0
    for c in cubes:
        w, h = uv_box(c)
        if x + w > W:
            x, y, shelf = 0, y + shelf, 0
        c["uv"] = (x, y)
        x += w
        shelf = max(shelf, h)
    used = y + shelf
    assert used <= H, f"atlas {layer} overflow {used}>{H}"
    return used


def faces(c):
    """Yields (dir, verts[4] (part-local, dilated), (u1,v1,u2,v2), local normal)."""
    x, y, z = c["origin"]
    dx, dy, dz = c["size"]
    d = c["dil"]
    u, v = c["uv"]
    f, g, h = x + dx + d, y + dy + d, z + dz + d
    x, y, z = x - d, y - d, z - d
    V1 = (x, y, z); V2 = (f, y, z); V3 = (f, g, z); V4 = (x, g, z)
    V5 = (x, y, h); V6 = (f, y, h); V7 = (f, g, h); V8 = (x, g, h)
    j = u; k = u + dz; l = u + dz + dx; m = u + dz + dx + dx; n = u + dz + dx + dz; o = n + dx
    p = v; q = v + dz; r = v + dz + dy
    yield "down", (V6, V5, V1, V2), (k, p, l, q), (0, -1, 0)   # visual TOP (min y)
    yield "up", (V3, V4, V8, V7), (l, q, m, p), (0, 1, 0)      # visual BOTTOM
    yield "west", (V1, V5, V8, V4), (j, q, k, r), (-1, 0, 0)
    yield "north", (V2, V1, V4, V3), (k, q, l, r), (0, 0, -1)
    yield "east", (V7, V6, V2, V3), (l, q, n, r), (1, 0, 0)
    yield "south", (V8, V7, V6, V5), (n, q, o, r), (0, 0, 1)


def face_point(verts, uv, s, t):
    """Quad vertex order: [0]->(u2,v1) [1]->(u1,v1) [2]->(u1,v2) [3]->(u2,v2)."""
    a = np.array(verts[1]); b = np.array(verts[0]); cc = np.array(verts[2])
    return a + s * (b - a) + t * (cc - a)

# ----------------------------------------------------------------- noise

def hash2(ix, iy, seed):
    n = (np.asarray(ix, dtype=np.int64) * 374761393 + np.asarray(iy, dtype=np.int64) * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFF) / 65535.0


def vnoise(x, y, seed):
    x0 = np.floor(x); y0 = np.floor(y)
    fx = x - x0; fy = y - y0
    fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy)
    a = hash2(x0, y0, seed); b = hash2(x0 + 1, y0, seed)
    c = hash2(x0, y0 + 1, seed); d = hash2(x0 + 1, y0 + 1, seed)
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def noise3(p, scale, seed):
    x, y, z = p
    return (vnoise(x * scale + z * 0.37 * scale, y * scale, seed) * 0.5
            + vnoise(z * scale + 11.3, y * scale * 0.9 + x * 0.21 * scale, seed + 7) * 0.5)


def smooth(e0, e1, x):
    t = min(1.0, max(0.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))

# ----------------------------------------------------------------- variants

def C(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))

VARIANTS = {
    # base, back(saddle), belly/chest, muzzle, legs, tail tip, marking style
    "pale":     dict(base=C("dcd8cf"), back=C("bdb6ac"), belly=C("efede8"), muzzle=C("e9e5dd"), legs=C("e4e0d8"), tip=C("cfc9bf"), ear=C("b9b1a6"), saddle=0.55),
    "woods":    dict(base=C("7c5e43"), back=C("4b3a2c"), belly=C("dccab0"), muzzle=C("cdb79a"), legs=C("a48565"), tip=C("2f251d"), ear=C("3f3126"), saddle=0.8),
    "ashen":    dict(base=C("98989b"), back=C("5d5d62"), belly=C("dcdcdc"), muzzle=C("d2d2d2"), legs=C("b5b5b7"), tip=C("4a4a4e"), ear=C("55555a"), saddle=0.8),
    "black":    dict(base=C("2b292b"), back=C("1b1a1c"), belly=C("4a4645"), muzzle=C("3d3938"), legs=C("2f2d2e"), tip=C("1a191b"), ear=C("1f1e20"), saddle=0.6),
    "chestnut": dict(base=C("8e5232"), back=C("6a3c24"), belly=C("d4a57c"), muzzle=C("c49168"), legs=C("a2663f"), tip=C("5a3220"), ear=C("6e3f26"), saddle=0.6),
    "rusty":    dict(base=C("bb6a34"), back=C("774526"), belly=C("eed6ae"), muzzle=C("e8cfa4"), legs=C("cf8a4f"), tip=C("2e2420"), ear=C("6e3f22"), saddle=0.75),
    "spotted":  dict(base=C("e9e2d4"), back=C("ddd5c6"), belly=C("f3efe6"), muzzle=C("efe9dd"), legs=C("ece6da"), tip=C("efe9dd"), ear=C("9b5f33"), saddle=0.2,
                     spots=(C("a8673a"), C("5a4033"))),
    "striped":  dict(base=C("b28c5d"), back=C("927146"), belly=C("e2cfab"), muzzle=C("d8c39c"), legs=C("c6a374"), tip=C("4a3626"), ear=C("5a4230"), saddle=0.5,
                     stripes=C("5b4230")),
    "snowy":    dict(base=C("f3f3f4"), back=C("e5e7eb"), belly=C("fbfbfb"), muzzle=C("f6f6f6"), legs=C("f1f1f2"), tip=C("e8eaee"), ear=C("e1e3e8"), saddle=0.35),
}

SPOT_CENTERS = [(-6, -24, -6, 5.5), (5, -22, 4, 6.5), (0, -28, 12, 5), (-5, -20, 12, 4.5), (6, -26, -10, 4),
                (-3, -36, -18, 3.5), (5, -12, -9, 3), (-4, -10, 12, 3.5), (0, -24, 20, 3)]


def fur_color(var, P, N, partname, cubename, angry, mat=""):
    """P,N in dog space; returns rgb."""
    x, y, z = P
    up = -N[1]
    down = N[1]
    h = (-y - 14.0) / 14.0  # 0 belly line .. 1 back top (torso)

    col = var["base"]
    is_leg = partname.startswith("leg_")
    is_head = partname in ("head", "ear_l", "ear_r", "jaw", "muzzle")
    is_tail = partname.startswith("tail")

    # saddle / dorsal darkening
    dorsal = max(smooth(0.55, 1.0, h), smooth(0.2, 0.95, up) * smooth(0.2, 0.7, h))
    if is_leg:
        dorsal *= 0.35
    if is_head:
        dorsal = smooth(-35.5, -38.0, y) * 0.9 + smooth(0.3, 1.0, up) * 0.5
    col = mix(col, var["back"], min(1.0, dorsal) * var["saddle"])

    # belly / underside / chest
    ventral = 0.0
    if not is_head and not is_tail:
        ventral = max(smooth(0.25, -0.05, h), smooth(0.3, 0.9, down))
        if z < -9 and N[2] < -0.4 and y > -27:  # chest front
            ventral = max(ventral, 0.85)
        if cubename == "chest_ruff":
            ventral = 0.9
    if partname == "neck" and (N[2] < -0.3 or down > 0.3):
        ventral = max(ventral, 0.75)
    col = mix(col, var["belly"], ventral)

    # legs: socks
    if is_leg:
        sock = smooth(-12, -4, y)
        col = mix(col, var["legs"], 0.5 + 0.5 * sock)
        if partname.startswith("leg_h") and N[2] > 0.5 and y < -12:
            col = mix(col, var["back"], 0.25)

    # head: muzzle mask, cheeks, brows
    if is_head:
        muzzle = 0.0
        if mat in ("snout", "jaw") or cubename == "chin_fur":
            muzzle = 0.85 if mat != "snout" else smooth(-0.2, 0.6, 1 - up) * 0.8 + 0.15
        if cubename.startswith("skull") or cubename == "brow":
            # lower front of skull and cheeks
            muzzle = smooth(-31.5, -28.5, y) * 0.7
        if cubename.startswith("cheek"):
            muzzle = 0.65
        col = mix(col, var["muzzle"], muzzle)
        if partname.startswith("ear"):
            col = mix(col, var["ear"], 0.7)

    # tail: lighter under, tip colour
    if is_tail:
        col = mix(col, var["back"], 0.35 * var["saddle"])
        if down > 0.5 or N[2] < -0.5:
            col = mix(col, var["belly"], 0.35)
        if partname == "tail4":
            col = mix(col, var["tip"], 0.9)
        elif partname == "tail3":
            col = mix(col, var["tip"], 0.4)
        elif partname in ("tail2",):
            col = mix(col, var["tip"], 0.15)

    # markings
    if "spots" in var:
        for (cx, cy, cz, r) in SPOT_CENTERS:
            d = math.sqrt((x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2)
            wob = noise3(P, 0.35, 99) * 2.2
            if d < r + wob - 1.0:
                spot = var["spots"][0] if (cx + cz) % 2 == 0 else var["spots"][1]
                col = mix(col, spot, 0.92)
        if partname.startswith("ear"):
            col = mix(col, var["spots"][0], 0.85)
        if partname == "head" and x < 0 and y < -31:  # eye patch
            col = mix(col, var["spots"][0], 0.8)

    if "stripes" in var and not is_head:
        band = math.sin(z * 0.78 + noise3(P, 0.25, 5) * 3.0 + abs(x) * 0.15)
        reach = smooth(0.15, 0.6, h) if not is_leg else smooth(-24, -14, y) * 0.0
        if is_tail:
            band = math.sin((-y) * 1.2 + noise3(P, 0.3, 6) * 2.0)
            reach = 0.8
        if band > 0.55 and reach > 0:
            col = mix(col, var["stripes"], 0.85 * reach)

    return col


def strand(i, j, seed):
    """Directional fur streak noise in texture space (streaks along v)."""
    a = vnoise(i * 0.95, j * 0.2, seed)
    b = vnoise(i * 2.1 + 5, j * 0.45, seed + 3)
    return a * 0.65 + b * 0.35


def shade(col, k):
    return tuple(max(0, min(255, int(round(c * k)))) for c in col)

# ----------------------------------------------------------------- painting

PINK_INNER = C("b98a86")
GUM = C("7a3940")
PALATE = C("8e4a50")
TOOTH = C("efe9d6")
TONGUE = C("d2616f")
NOSE = C("201d1d")
PAD = C("2c2626")
WOOD = C("7a5634")
WOOD_END = C("b38c5a")


def paint_main(variant, angry):
    var = VARIANTS[variant]
    W, H = ATLAS["main"]
    img = np.zeros((H, W, 4), dtype=np.uint8)
    mats = world_transforms()
    seed = sum(map(ord, variant))

    for c in CUBES:
        if c["layer"] != "main":
            continue
        M = mats[c["part"]]
        R = M[:3, :3]
        for fdir, verts, (u1, v1, u2, v2), nloc in faces(c):
            umin, umax = sorted((u1, u2)); vmin, vmax = sorted((v1, v2))
            if umax - umin < 1e-6 or vmax - vmin < 1e-6:
                continue
            N = R @ np.array(nloc, dtype=float)
            for j in range(int(math.floor(vmin)), int(math.ceil(vmax))):
                for i in range(int(math.floor(umin)), int(math.ceil(umax))):
                    cu = min(max(i + 0.5, umin + 0.01), umax - 0.01)
                    cv = min(max(j + 0.5, vmin + 0.01), vmax - 0.01)
                    s = (cu - u1) / (u2 - u1); t = (cv - v1) / (v2 - v1)
                    L = face_point(verts, None, s, t)
                    P = (M @ np.append(L, 1.0))[:3]
                    rgba = texel(var, c, fdir, L, P, N, s, t, i, j, seed, angry)
                    if rgba is not None:
                        img[j, i] = rgba
    return Image.fromarray(img, "RGBA")


def bevel(fdir, s, t):
    """Baked lighting so each box reads as a rounded surface."""
    if fdir == "down":      # visual top
        return 1.07 - 0.07 * (abs(s - 0.5) + abs(t - 0.5))
    if fdir == "up":        # visual bottom
        return 0.74 + 0.06 * math.sin(math.pi * s)
    # sides: lighter toward the top, soft roll-off toward the vertical edges
    return (1.06 - 0.2 * t) * (0.9 + 0.1 * math.sin(math.pi * s) ** 0.6)


FUR_MATS = ("fur", "fur_leg", "fur_tail", "snout", "jaw", "ear")


def texel(var, c, fdir, L, P, N, s, t, i, j, seed, angry):
    mat = c["mat"]; name = c["name"]; pn = c["part"]
    st = float(strand(i, j, seed))
    grain = 0.9 + 0.18 * st
    hair = float(hash2(i, j, seed + 41))
    ox, oy, oz = c["origin"]; sx, sy, sz = c["size"]

    if mat in FUR_MATS:
        col = fur_color(var, P, N, pn, name, angry, mat)
        if mat == "jaw" and fdir == "down":
            return (*shade(GUM, 0.9 + 0.15 * st), 255)
        if mat == "snout" and fdir == "up":
            ridge = 0.85 if int(L[2] * 1.3) % 2 == 0 else 1.0
            return (*shade(PALATE, ridge), 255)
        if mat == "snout" and fdir in ("west", "east", "north") and L[1] > oy + sy - 0.5:
            col = mix(col, NOSE, 0.85)  # black upper lip
        if mat == "jaw" and fdir in ("west", "east", "north") and L[1] < oy + 0.4:
            col = mix(col, NOSE, 0.85)  # lower lip
        if mat == "snout" and fdir == "north":
            col = mix(col, NOSE, 0.15)
        if mat == "ear" and fdir == "north":
            edge = min(s, 1 - s)
            if edge > 0.18 and t > 0.1:
                return (*shade(PINK_INNER, 0.85 + 0.2 * st), 255)
        if name == "skull" and fdir == "north":
            # eye sockets / tear marks around the eye cubes
            dx = abs(L[0]) - 3.15
            dy = L[1] + 2.4
            if abs(dx) < 1.35 and abs(dy) < 1.0:
                col = shade(col, 0.72)
            elif 0.0 < dy < 2.2 and abs(dx + 0.9) < 0.45:
                col = shade(col, 0.85)
        k = grain * bevel(fdir, s, t)
        if hair > 0.975:
            k *= 0.85
        elif hair < 0.02:
            k *= 1.1
        return (*shade(col, k), 255)

    if mat == "eye":
        iris = C("d2442c") if angry else C("b9822f")
        if fdir != "north":
            return (*C("1c1816"), 255)
        if t < 0.18 or t > 0.85 or s < 0.08 or s > 0.92:
            return (*C("1c1816"), 255)          # dark lid rim
        if abs(s - 0.5) < 0.18:
            return (*C("080707"), 255)          # pupil
        if s < 0.32 and t < 0.45:
            return (*C("fbf6ea"), 255)          # catchlight
        k = 1.1 - 0.35 * t
        return (*shade(iris, k), 255)

    if mat == "shell":
        base_name = name.replace("_shell", "")
        if base_name.startswith("skull") and fdir in ("north", "down"):
            return None
        if fdir == "up" and not name.startswith("tail"):
            if min(s, 1 - s, t, 1 - t) > 0.18:
                return None
        cov = float(vnoise(i * 1.3, j * 0.12, seed + 21)) * 0.8 + hair * 0.2
        thresh = 0.55 if not name.startswith("tail") else 0.4
        if cov < thresh:
            return None
        col = fur_color(var, P, N, pn, base_name, angry)
        k = (1.0 + 0.12 * (float(vnoise(i * 1.3, j * 0.12, seed + 22)) - 0.4)) * (0.5 + 0.5 * bevel(fdir, s, t))
        return (*shade(col, k), 255)

    if mat.startswith("fringe"):
        if mat == "fringe_down":
            free = 1 - t if False else t
        elif mat == "fringe_up":
            free = 1 - t
        elif mat == "fringe_cheek":
            free = max(abs(s - 0.5) * 2, 1 - t) if False else abs(s - 0.5) * 2
        elif mat == "fringe_side":
            free = max(t, s) if fdir == "west" else max(t, 1 - s)
            free = max(free * 0.9, abs(t - 0.5) * 2 * 0.6)
        elif mat == "fringe_ear":
            free = max(abs(s - 0.5) * 2, 1 - t) * 0.8
        else:  # ruff
            free = max(abs(s - 0.5) * 2, t)
        length = 0.35 + 0.65 * float(vnoise(i * 0.9, 3.0, seed + 13))
        if free > length:
            return None
        if mat in ("fringe_ruff", "fringe_side") and free > 0.25 and st < 0.35:
            return None
        col = fur_color(var, P, N, pn, name, angry)
        if mat == "fringe_down":
            col = mix(col, var["belly"], 0.5)
        if mat == "fringe_ear":
            col = mix(var["ear"], var["belly"], 0.55)
        k = (0.9 + 0.22 * st) * (1.04 - 0.12 * free)
        return (*shade(col, k), 255)

    if mat == "nose":
        k = 1.0
        if fdir == "north" and t > 0.35 and (0.18 < s < 0.38 or 0.62 < s < 0.82):
            return (*shade(NOSE, 0.55), 255)   # nostrils
        if fdir == "down" and 0.25 < s < 0.7:
            k = 2.3  # wet shine on top
        if fdir == "north" and t < 0.25:
            k = 1.7
        return (*shade(NOSE, k * (0.92 + 0.12 * st)), 255)

    if mat == "tooth":
        k = 0.92 + 0.1 * st
        if fdir == "up" or t > 0.75:
            k *= 1.04
        return (*shade(TOOTH, k), 255)

    if mat == "tongue":
        k = 0.9 + 0.15 * st
        if fdir == "down" and abs(s - 0.5) < 0.08:
            k *= 0.8
        return (*shade(TONGUE, k * bevel(fdir, s, t)), 255)

    if mat in ("paw", "toe"):
        col = fur_color(var, P, N, pn, name, angry)
        col = mix(col, var["legs"], 0.6)
        if fdir == "up":
            return (*shade(PAD, 0.9 + 0.2 * st), 255)
        if mat == "toe" and fdir == "north" and t > 0.72:
            return (*shade(C("3a3330"), 0.9 + 0.2 * st), 255)   # claw
        k = (0.9 + 0.2 * st) * bevel(fdir, s, t)
        if mat == "toe" and fdir in ("west", "east"):
            k *= 0.8   # gaps between toes
        return (*shade(col, k), 255)

    if mat == "stick":
        if fdir in ("west", "east"):
            ring = math.hypot(s - 0.5, t - 0.5)
            return (*shade(WOOD_END, 0.85 if ring > 0.3 else 1.0), 255)
        k = 0.8 + 0.3 * float(vnoise(i * 0.3, j * 1.7, 5))
        return (*shade(WOOD, k * bevel(fdir, s, t)), 255)

    return (255, 0, 255, 255)


def eye_texel(L, angry):
    """Eyes painted on the front of the skull (head-local L)."""
    ex, ey = 3.1, -2.3
    dx = abs(L[0]) - ex
    dy = L[1] - ey
    if abs(dx) <= 1.15 and abs(dy) <= 0.8:
        iris = C("d2442c") if angry else C("b9822f")
        if abs(dy) > 0.55 or abs(dx) > 1.0:
            return C("2a2220")  # rim
        if abs(dx) < 0.35:
            return C("0b0a0a")  # pupil
        if dx < -0.5 and dy < -0.2:
            return C("f6f1e6")  # catchlight
        return iris
    return None


def side_eye_texel(L, angry):
    # a hint of the eye visible from the side (front corner of skull side faces)
    if L[2] < -6.2 and -2.9 < L[1] < -1.5:
        return C("d2442c") if angry else C("8c6326")
    return None


def paint_collar():
    W, H = ATLAS["collar"]
    img = np.zeros((H, W, 4), dtype=np.uint8)
    for c in CUBES:
        if c["layer"] != "collar":
            continue
        for fdir, verts, (u1, v1, u2, v2), nloc in faces(c):
            umin, umax = sorted((u1, u2)); vmin, vmax = sorted((v1, v2))
            if umax - umin < 1e-6 or vmax - vmin < 1e-6:
                continue
            for j in range(int(math.floor(vmin)), int(math.ceil(vmax))):
                for i in range(int(math.floor(umin)), int(math.ceil(umax))):
                    t = ((j + 0.5) - vmin) / (vmax - vmin)
                    k = 0.92 + 0.1 * float(hash2(i, j, 3))
                    if c["mat"] == "collar_tag":
                        k = 1.1
                    elif fdir in ("west", "east", "north", "south") and (t < 0.2 or t > 0.8):
                        k *= 0.75  # stitched edges
                    elif fdir in ("west", "east", "north", "south") and (i % 3 == 0) and (0.25 < t < 0.35 or 0.65 < t < 0.75):
                        k *= 0.8
                    v = int(min(255, 236 * k))
                    img[j, i] = (v, v, v, 255)
    return Image.fromarray(img, "RGBA")


def paint_armor(overlay):
    W, H = ATLAS["armor"]
    img = np.zeros((H, W, 4), dtype=np.uint8)
    base = C("b08f74"); dark = C("6f5646")
    for c in CUBES:
        if c["layer"] != "armor":
            continue
        for fdir, verts, (u1, v1, u2, v2), nloc in faces(c):
            umin, umax = sorted((u1, u2)); vmin, vmax = sorted((v1, v2))
            if umax - umin < 1e-6 or vmax - vmin < 1e-6:
                continue
            for j in range(int(math.floor(vmin)), int(math.ceil(vmax))):
                for i in range(int(math.floor(umin)), int(math.ceil(umax))):
                    s = ((i + 0.5) - umin) / (umax - umin)
                    t = ((j + 0.5) - vmin) / (vmax - vmin)
                    plate_edge = (j % 5 == 0) or ((i + (j // 5) * 3) % 7 == 0)
                    if overlay:
                        # dyeable straps along plate edges
                        if (j % 5 == 0) or min(s, 1 - s, t, 1 - t) < 0.08:
                            img[j, i] = (235, 235, 235, 255)
                        continue
                    k = 0.9 + 0.15 * float(hash2(i, j, 9))
                    col = dark if plate_edge else base
                    img[j, i] = (*shade(col, k), 255)
    return Image.fromarray(img, "RGBA")

# ----------------------------------------------------------------- java

def jf(v):
    s = f"{v:.4f}".rstrip("0").rstrip(".")
    if s in ("-0", ""):
        s = "0"
    return s + "F"


def emit_java(atlas_h):
    lines = []
    lines.append("package dev.betterdogs.client.model;")
    lines.append("")
    lines.append("import net.minecraft.client.model.*;")
    lines.append("")
    lines.append("/** GENERATED by tools/gen.py from tools/dogspec.py - do not edit by hand. */")
    lines.append("public final class DogModelData {")
    lines.append("    private DogModelData() {}")
    lines.append("")
    for layer in ("main", "collar", "armor"):
        W, H = ATLAS[layer]
        lines.append(f"    public static TexturedModelData {layer}() {{")
        lines.append("        ModelData data = new ModelData();")
        lines.append("        ModelPartData root = data.getRoot();")
        for name in order():
            p = PARTS[name]
            parent = "root" if p["parent"] == "root" else f"p_{p['parent']}"
            builder = "ModelPartBuilder.create()"
            for c in CUBES:
                if c["part"] != name or c["layer"] != layer:
                    continue
                (x, y, z), (dx, dy, dz) = c["origin"], c["size"]
                u, v = c["uv"]
                dil = c["dil"]
                builder += f".uv({u}, {v}).cuboid({jf(x)}, {jf(y)}, {jf(z)}, {jf(dx)}, {jf(dy)}, {jf(dz)}"
                builder += f", new Dilation({jf(dil)}))" if dil else ")"
            px, py, pz = p["pivot"]
            pitch, yaw, roll = p["rot"]
            if pitch or yaw or roll:
                tr = f"ModelTransform.of({jf(px)}, {jf(py)}, {jf(pz)}, {jf(pitch)}, {jf(yaw)}, {jf(roll)})"
            else:
                tr = f"ModelTransform.origin({jf(px)}, {jf(py)}, {jf(pz)})"
            lines.append(f"        ModelPartData p_{name} = {parent}.addChild(\"{name}\", {builder}, {tr});")
        lines.append(f"        return TexturedModelData.of(data, {W}, {H});")
        lines.append("    }")
        lines.append("")
    lines.append("}")
    os.makedirs(os.path.dirname(JAVA_OUT), exist_ok=True)
    open(JAVA_OUT, "w").write("\n".join(lines) + "\n")


# ----------------------------------------------------------------- main

if __name__ == "__main__":
    used = {l: pack(l) for l in ATLAS}
    print("atlas usage", used)
    emit_java(used)
    os.makedirs(TEX_DIR, exist_ok=True)
    only = [a for a in sys.argv[1:] if not a.startswith("--")]
    for v in VARIANTS:
        if only and v not in only:
            continue
        paint_main(v, False).save(os.path.join(TEX_DIR, f"{v}.png"))
        paint_main(v, True).save(os.path.join(TEX_DIR, f"{v}_angry.png"))
        print("painted", v)
    paint_collar().save(os.path.join(TEX_DIR, "collar.png"))
    paint_armor(False).save(os.path.join(TEX_DIR, "armor.png"))
    paint_armor(True).save(os.path.join(TEX_DIR, "armor_overlay.png"))

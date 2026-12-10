"""Single source of truth for the Better Dogs model (v2: rounded + detailed).

Everything is in "2x units": 1 unit = 1/32 of a block. The `dog` part sits at
vanilla y=24 (the ground) and is scaled by 0.5 at render time, so all children
here use ground-relative coordinates (y negative = up, -z = the dog's front).

Rounded sections are built from two crossing boxes (a wide one and a tall one
that is shorter front-to-back), which chamfers every edge so the body reads as
round instead of as one hard cuboid.
"""

PARTS = {}
CUBES = []


def part(name, parent, pivot, rot=(0.0, 0.0, 0.0)):
    PARTS[name] = dict(parent=parent, pivot=pivot, rot=rot)


def cube(p, name, origin, size, mat, dil=0.0, layer="main"):
    CUBES.append(dict(part=p, name=name, origin=origin, size=size, mat=mat, dil=dil, layer=layer))


def rounded(p, name, origin, size, mat, i=2.0, shell=0.0, layer="main", zi=None):
    """Two crossing boxes -> chamfered edges. Optional fur shell on both."""
    x, y, z = origin
    dx, dy, dz = size
    zi = i * 0.6 if zi is None else zi
    a_o, a_s = (x, y + i, z), (dx, dy - 2 * i, dz)
    b_o, b_s = (x + i, y, z + zi), (dx - 2 * i, dy, dz - 2 * zi)
    cube(p, name, a_o, a_s, mat, layer=layer)
    cube(p, name + "_b", b_o, b_s, mat, layer=layer)
    if shell:
        cube(p, name + "_shell", a_o, a_s, "shell", dil=shell, layer=layer)
        cube(p, name + "_b_shell", b_o, b_s, "shell", dil=shell, layer=layer)


part("dog", "root", (0.0, 24.0, 0.0))
part("torso", "dog", (0.0, -22.0, 0.0))

# ---------------------------------------------------------------- torso
rounded("torso", "chest", (-6.5, -6, -14), (13, 14, 13), "fur", i=2.2, shell=0.8)
rounded("torso", "waist", (-5.5, -5.5, -2), (11, 11, 11), "fur", i=2.0, shell=0.7, zi=0.0)
rounded("torso", "hips", (-6, -6.5, 8), (12, 12, 8.5), "fur", i=2.2, shell=0.8)
part("belly", "torso", (0.0, 5.5, -3.0), (0.22, 0.0, 0.0))
rounded("belly", "belly", (-4.5, -3, 0), (9, 4, 10), "fur", i=1.2, zi=0.0)
part("rump", "torso", (0.0, -6.5, 13.5), (-0.5, 0.0, 0.0))
rounded("rump", "rump", (-5.2, 0, 0), (10.4, 7, 5), "fur", i=1.6, shell=0.8)
cube("torso", "belly_fringe_l", (-4.0, 7.5, -12), (0, 3.2, 13), "fringe_down")
cube("torso", "belly_fringe_r", (4.0, 7.5, -12), (0, 3.2, 13), "fringe_down")
cube("torso", "chest_ruff", (-5.5, -3, -14.95), (11, 13.5, 0), "fringe_ruff")

# ---------------------------------------------------------------- neck
part("neck", "torso", (0.0, -3.0, -11.0), (0.55, 0.0, 0.0))
rounded("neck", "neck", (-4, -11, -4.5), (8, 11, 9), "fur", i=1.6, shell=1.0)
cube("neck", "neck_ruff_l", (-5.0, -10, -4), (0, 9, 8), "fringe_side")
cube("neck", "neck_ruff_r", (5.0, -10, -4), (0, 9, 8), "fringe_side")
cube("neck", "collar", (-4, -5, -4.5), (8, 2.6, 9), "collar", dil=1.35, layer="collar")
cube("neck", "collar_tag", (-0.9, -2.5, -6.6), (1.8, 2.0, 0.6), "collar_tag", layer="collar")
cube("neck", "neck_armor", (-4, -8, -4.5), (8, 8, 9), "armor", dil=1.6, layer="armor")

# ---------------------------------------------------------------- head
part("head", "torso", (0.0, -10.0, -17.0))
rounded("head", "skull", (-5.5, -5, -7), (11, 10, 9), "fur", i=2.0, shell=0.6, zi=0.6)
cube("head", "brow", (-4.6, -3.9, -7.5), (9.2, 1.3, 1.6), "fur")
cube("head", "cheek_l", (-6.4, -1.2, -6.2), (2.2, 4.2, 5.2), "fur")
cube("head", "cheek_r", (4.2, -1.2, -6.2), (2.2, 4.2, 5.2), "fur")
cube("head", "eye_l", (-4.0, -3.0, -7.3), (1.7, 1.2, 0.4), "eye")
cube("head", "eye_r", (2.3, -3.0, -7.3), (1.7, 1.2, 0.4), "eye")
cube("head", "head_armor", (-5.5, -5, -7), (11, 5, 9), "armor", dil=0.9, layer="armor")

part("muzzle", "head", (0.0, -1.3, -6.6), (0.12, 0.0, 0.0))
rounded("muzzle", "muzzle_base", (-3.0, 0, -4.6), (6, 4.6, 4.8), "snout", i=0.8, zi=0.0)
rounded("muzzle", "muzzle_tip", (-2.5, 0.25, -8.8), (5, 4.25, 4.4), "snout", i=0.7, zi=0.3)
cube("muzzle", "lip_base", (-2.95, 3.55, -4.6), (5.9, 0.95, 4.8), "snout")
cube("muzzle", "lip_tip", (-2.45, 3.6, -8.65), (4.9, 0.9, 4.2), "snout")
cube("muzzle", "nose", (-1.5, -0.4, -9.4), (3, 2.0, 1.5), "nose")
cube("muzzle", "nose_bridge", (-1.0, -0.2, -8.2), (2, 0.6, 2.0), "nose")
cube("muzzle", "tooth_uc_l", (-1.95, 4.5, -7.9), (0.75, 1.5, 0.75), "tooth")
cube("muzzle", "tooth_uc_r", (1.2, 4.5, -7.9), (0.75, 1.5, 0.75), "tooth")
cube("muzzle", "teeth_ui", (-1.4, 4.5, -8.5), (2.8, 0.7, 0.6), "tooth")
cube("muzzle", "teeth_um_l", (-1.95, 4.5, -6.8), (0.45, 0.6, 5.5), "tooth")
cube("muzzle", "teeth_um_r", (1.5, 4.5, -6.8), (0.45, 0.6, 5.5), "tooth")

part("jaw", "muzzle", (0.0, 4.5, 0.4))
rounded("jaw", "jaw", (-2.5, 0, -9.0), (5, 2.1, 9.0), "jaw", i=0.3, zi=0.2)
cube("jaw", "chin_fur", (-2.0, 1.6, -6.0), (4, 1.2, 5.5), "fur")
cube("jaw", "tooth_lc_l", (-2.0, -1.2, -8.3), (0.8, 1.2, 0.8), "tooth")
cube("jaw", "tooth_lc_r", (1.2, -1.2, -8.3), (0.8, 1.2, 0.8), "tooth")
cube("jaw", "teeth_li", (-1.3, -0.6, -8.7), (2.6, 0.6, 0.6), "tooth")
cube("jaw", "teeth_lm_l", (-2.2, -0.55, -7.2), (0.5, 0.55, 5.5), "tooth")
cube("jaw", "teeth_lm_r", (1.7, -0.55, -7.2), (0.5, 0.55, 5.5), "tooth")
cube("jaw", "tongue", (-1.4, -0.35, -8.0), (2.8, 0.5, 7.2), "tongue")

part("tongue_tip", "jaw", (0.0, -0.1, -7.8))
cube("tongue_tip", "tongue_tip", (-1.2, -0.25, -4.2), (2.4, 0.45, 4.2), "tongue")

part("stick", "jaw", (0.0, -0.4, -5.2))
cube("stick", "stick", (-8, -0.7, -0.7), (16, 1.4, 1.4), "stick")

for side, sx in (("l", -1.0), ("r", 1.0)):
    e = f"ear_{side}"
    part(e, "head", (3.4 * sx, -4.4, -2.0), (-0.12, 0.0, 0.3 * sx))
    cube(e, f"{e}_base", (-1.8, -4, -0.75), (3.6, 4, 1.4), "ear")
    cube(e, f"{e}_mid", (-1.3, -5.7, -0.6), (2.6, 1.75, 1.15), "ear")
    cube(e, f"{e}_tip", (-0.65, -7.1, -0.45), (1.3, 1.45, 0.9), "ear")
    cube(e, f"{e}_tuft", (-1.35, -5.2, -0.85), (2.7, 5.0, 0), "fringe_ear")

# ---------------------------------------------------------------- legs
def paw(p, name):
    rounded(p, name, (-1.9, 0, -3.2), (3.8, 1.9, 4.4), "paw", i=0.5, zi=0.4)
    for k, tx in enumerate((-1.9, -0.95, 0.0, 0.95)):
        cube(p, f"{name}_toe{k}", (tx, 0.35, -3.9), (0.95, 1.55, 1.3), "toe")


for side, sx in (("l", -1.0), ("r", 1.0)):
    fl = f"leg_f{side}"
    part(fl, "torso", (3.8 * sx, 2.0, -9.0))
    rounded(fl, f"{fl}_upper", (-2, -3, -2.2), (4, 11, 4.4), "fur_leg", i=0.8, shell=0.5)
    cube(fl, f"{fl}_elbow", (-1.5, 4.5, 2.25), (3, 4.5, 0), "fringe_down")
    cube(fl, f"{fl}_armor", (-2, -3, -2.2), (4, 7, 4.4), "armor", dil=0.9, layer="armor")
    part(f"{fl}_lower", fl, (0.0, 8.0, 0.0))
    rounded(f"{fl}_lower", f"{fl}_lower", (-1.5, 0, -1.5), (3, 8, 3), "fur_leg", i=0.6)
    part(f"{fl}_pastern", f"{fl}_lower", (0.0, 8.0, 0.0), (-0.12, 0.0, 0.0))
    cube(f"{fl}_pastern", f"{fl}_pastern", (-1.3, 0, -1.3), (2.6, 2.3, 2.6), "fur_leg")
    part(f"{fl}_paw", f"{fl}_pastern", (0.0, 2.1, 0.0), (0.12, 0.0, 0.0))
    paw(f"{fl}_paw", f"{fl}_paw")

    hl = f"leg_h{side}"
    part(hl, "torso", (3.6 * sx, -0.2, 12.0), (-0.3, 0.0, 0.0))
    rounded(hl, f"{hl}_thigh", (-2.75, -3, -3.5), (5.5, 11, 7), "fur_leg", i=1.5, shell=0.6)
    cube(hl, f"{hl}_britches", (-2.3, 0, 3.7), (4.6, 8, 0), "fringe_down")
    cube(hl, f"{hl}_armor", (-2.75, -3, -3.5), (5.5, 7, 7), "armor", dil=0.9, layer="armor")
    part(f"{hl}_hock", hl, (0.0, 8.0, 0.5), (0.65, 0.0, 0.0))
    rounded(f"{hl}_hock", f"{hl}_hock", (-1.6, 0, -1.8), (3.2, 7, 3.6), "fur_leg", i=0.6)
    part(f"{hl}_meta", f"{hl}_hock", (0.0, 7.0, 0.0), (-0.35, 0.0, 0.0))
    rounded(f"{hl}_meta", f"{hl}_meta", (-1.3, 0, -1.3), (2.6, 6, 2.6), "fur_leg", i=0.5)
    cube(f"{hl}_meta", f"{hl}_heel", (-1.0, -0.6, 0.9), (2, 1.6, 1.0), "fur_leg")
    part(f"{hl}_paw", f"{hl}_meta", (0.0, 6.0, 0.0))
    paw(f"{hl}_paw", f"{hl}_paw")

# ---------------------------------------------------------------- tail
part("tail", "torso", (0.0, -4.5, 16.0), (0.6, 0.0, 0.0))
rounded("tail", "tail1", (-1.5, 0, -1.5), (3, 5, 3), "fur_tail", i=0.5, shell=0.8, zi=0.0)
part("tail2", "tail", (0.0, 4.6, 0.0), (-0.1, 0.0, 0.0))
rounded("tail2", "tail2", (-2, 0, -2), (4, 5, 4), "fur_tail", i=0.7, shell=1.1, zi=0.0)
part("tail3", "tail2", (0.0, 4.6, 0.0), (-0.1, 0.0, 0.0))
rounded("tail3", "tail3", (-2.2, 0, -2.2), (4.4, 5, 4.4), "fur_tail", i=0.8, shell=1.2, zi=0.0)
part("tail4", "tail3", (0.0, 4.6, 0.0), (-0.05, 0.0, 0.0))
rounded("tail4", "tail4", (-1.6, 0, -1.6), (3.2, 4.6, 3.2), "fur_tail", i=0.6, shell=0.9, zi=0.0)

# armor body plates
cube("torso", "chest_armor", (-6.5, -6, -14), (13, 12, 13), "armor", dil=1.6, layer="armor")
cube("torso", "waist_armor", (-5.5, -5.5, -2), (11, 9, 11), "armor", dil=1.5, layer="armor")
cube("torso", "hips_armor", (-6, -6.5, 8), (12, 10, 8.5), "armor", dil=1.6, layer="armor")


def children(name):
    return [n for n, p in PARTS.items() if p["parent"] == name]


def order():
    out = []

    def visit(n):
        out.append(n)
        for c in children(n):
            visit(c)

    for n, p in PARTS.items():
        if p["parent"] == "root":
            visit(n)
    return out

"""Single source of truth for the Better Dogs model.

Everything is in "2x units": 1 unit = 1/32 of a block. The `dog` part sits at
vanilla y=24 (the ground) and is scaled by 0.5 at render time, so all children
here use ground-relative coordinates (y negative = up, -z = the dog's front).

The generator turns this into:
  * Java model-part definitions (main / collar / armor layers)
  * box-UV texture atlases painted procedurally for each variant
"""

import math

# part name -> (parent, pivot, (pitch, yaw, roll))
PARTS = {}
# list of cubes: dict(part, name, origin, size, dil, mat, layer)
CUBES = []


def part(name, parent, pivot, rot=(0.0, 0.0, 0.0)):
    PARTS[name] = dict(parent=parent, pivot=pivot, rot=rot)


def cube(p, name, origin, size, mat, dil=0.0, layer="main"):
    CUBES.append(dict(part=p, name=name, origin=origin, size=size, mat=mat, dil=dil, layer=layer))


TORSO_PIVOT = (0.0, -22.0, 0.0)

part("dog", "root", (0.0, 24.0, 0.0))
part("torso", "dog", TORSO_PIVOT)

# ---- torso (relative to torso pivot) ----
cube("torso", "chest", (-6.5, -6, -14), (13, 14, 13), "fur")
cube("torso", "chest_shell", (-6.5, -6, -14), (13, 14, 13), "shell", dil=0.8)
cube("torso", "waist", (-5.5, -5.5, -2), (11, 11, 11), "fur")
cube("torso", "waist_shell", (-5.5, -5.5, -2), (11, 11, 11), "shell", dil=0.7)
cube("torso", "hips", (-6, -6.5, 8), (12, 12, 8), "fur")
cube("torso", "hips_shell", (-6, -6.5, 8), (12, 12, 8), "shell", dil=0.8)
cube("torso", "belly_fringe_l", (-4.5, 7.5, -12), (0, 3, 13), "fringe_down")
cube("torso", "belly_fringe_r", (4.5, 7.5, -12), (0, 3, 13), "fringe_down")
cube("torso", "chest_ruff", (-6, -3, -14.95), (12, 13, 0), "fringe_ruff")


# ---- neck ----
part("neck", "torso", (0.0, -3.0, -11.0), (0.55, 0.0, 0.0))
cube("neck", "neck", (-4, -11, -4.5), (8, 11, 9), "fur")
cube("neck", "neck_shell", (-4, -11, -4.5), (8, 11, 9), "shell", dil=1.0)
cube("neck", "collar", (-4, -5, -4.5), (8, 2.6, 9), "collar", dil=1.25, layer="collar")
cube("neck", "collar_tag", (-0.9, -2.6, -6.4), (1.8, 2.0, 0.6), "collar_tag", layer="collar")
cube("neck", "neck_armor", (-4, -8, -4.5), (8, 8, 9), "armor", dil=1.5, layer="armor")

# ---- head ----
part("head", "torso", (0.0, -10.0, -17.0))
cube("head", "skull", (-5.5, -5, -7), (11, 10, 9), "fur")
cube("head", "skull_shell", (-5.5, -5, -7), (11, 10, 9), "shell", dil=0.6)
cube("head", "snout", (-3, -1, -15), (6, 4.5, 8), "snout")
cube("head", "nose", (-1.5, -1.6, -15.8), (3, 2, 1.5), "nose")
cube("head", "tooth_uc_l", (-2.35, 3.5, -14.3), (0.9, 1.6, 0.9), "tooth")
cube("head", "tooth_uc_r", (1.45, 3.5, -14.3), (0.9, 1.6, 0.9), "tooth")
cube("head", "teeth_ui", (-1.6, 3.5, -14.9), (3.2, 0.8, 0.8), "tooth")
cube("head", "teeth_um_l", (-2.4, 3.5, -13.0), (0.6, 0.7, 5.5), "tooth")
cube("head", "teeth_um_r", (1.8, 3.5, -13.0), (0.6, 0.7, 5.5), "tooth")
cube("head", "cheek_l", (-5.9, 0, -6.5), (0, 4, 6), "fringe_cheek")
cube("head", "cheek_r", (5.9, 0, -6.5), (0, 4, 6), "fringe_cheek")
cube("head", "head_armor", (-5.5, -5, -7), (11, 5, 9), "armor", dil=0.9, layer="armor")

part("ear_l", "head", (-3.3, -4.5, -2.0), (-0.12, 0.0, -0.24))
cube("ear_l", "ear_l_base", (-1.75, -6, -0.75), (3.5, 6, 1.5), "ear")
cube("ear_l", "ear_l_tip", (-1.0, -8, -0.6), (2, 2, 1.2), "ear")
part("ear_r", "head", (3.3, -4.5, -2.0), (-0.12, 0.0, 0.24))
cube("ear_r", "ear_r_base", (-1.75, -6, -0.75), (3.5, 6, 1.5), "ear")
cube("ear_r", "ear_r_tip", (-1.0, -8, -0.6), (2, 2, 1.2), "ear")

part("jaw", "head", (0.0, 3.5, -7.0))
cube("jaw", "jaw", (-2.6, 0, -8), (5.2, 2.2, 8), "jaw")
cube("jaw", "tooth_lc_l", (-2.2, -1.3, -7.6), (0.9, 1.3, 0.9), "tooth")
cube("jaw", "tooth_lc_r", (1.3, -1.3, -7.6), (0.9, 1.3, 0.9), "tooth")
cube("jaw", "teeth_li", (-1.4, -0.7, -7.9), (2.8, 0.7, 0.7), "tooth")
cube("jaw", "teeth_lm_l", (-2.5, -0.6, -6.5), (0.7, 0.6, 5.5), "tooth")
cube("jaw", "teeth_lm_r", (1.8, -0.6, -6.5), (0.7, 0.6, 5.5), "tooth")
cube("jaw", "tongue", (-1.5, -0.35, -7.2), (3, 0.5, 6.8), "tongue")

part("tongue_tip", "jaw", (0.0, -0.1, -7.0))
cube("tongue_tip", "tongue_tip", (-1.3, -0.25, -4.2), (2.6, 0.45, 4.2), "tongue")

part("stick", "jaw", (0.0, -0.4, -4.6))
cube("stick", "stick", (-8, -0.7, -0.7), (16, 1.4, 1.4), "stick")

# ---- legs ----
for side, sx in (("l", -1.0), ("r", 1.0)):
    fl = f"leg_f{side}"
    part(fl, "torso", (3.8 * sx, 2.0, -9.0))
    cube(fl, f"{fl}_upper", (-2, -2, -2), (4, 11, 4), "fur_leg")
    cube(fl, f"{fl}_upper_shell", (-2, -2, -2), (4, 11, 4), "shell", dil=0.5)
    cube(fl, f"{fl}_armor", (-2, -2, -2), (4, 7, 4), "armor", dil=0.9, layer="armor")
    part(f"{fl}_lower", fl, (0.0, 9.0, 0.0))
    cube(f"{fl}_lower", f"{fl}_lower", (-1.5, 0, -1.5), (3, 9, 3), "fur_leg")
    part(f"{fl}_paw", f"{fl}_lower", (0.0, 9.0, 0.0))
    cube(f"{fl}_paw", f"{fl}_paw", (-2, 0, -3.6), (4, 2, 5), "paw")

    hl = f"leg_h{side}"
    part(hl, "torso", (3.6 * sx, -0.2, 12.0), (-0.3, 0.0, 0.0))
    cube(hl, f"{hl}_thigh", (-2.75, -3, -3.5), (5.5, 11, 7), "fur_leg")
    cube(hl, f"{hl}_thigh_shell", (-2.75, -3, -3.5), (5.5, 11, 7), "shell", dil=0.6)
    cube(hl, f"{hl}_armor", (-2.75, -3, -3.5), (5.5, 7, 7), "armor", dil=0.9, layer="armor")
    part(f"{hl}_hock", hl, (0.0, 8.0, 0.5), (0.65, 0.0, 0.0))
    cube(f"{hl}_hock", f"{hl}_hock", (-1.6, 0, -1.6), (3.2, 7, 3.2), "fur_leg")
    part(f"{hl}_meta", f"{hl}_hock", (0.0, 7.0, 0.0), (-0.35, 0.0, 0.0))
    cube(f"{hl}_meta", f"{hl}_meta", (-1.3, 0, -1.3), (2.6, 6, 2.6), "fur_leg")
    part(f"{hl}_paw", f"{hl}_meta", (0.0, 6.0, 0.0))
    cube(f"{hl}_paw", f"{hl}_paw", (-2, 0, -3.4), (4, 2, 5), "paw")

# ---- tail ----
part("tail", "torso", (0.0, -4.5, 16.0), (0.6, 0.0, 0.0))
cube("tail", "tail1", (-1.5, 0, -1.5), (3, 7, 3), "fur_tail")
cube("tail", "tail1_shell", (-1.5, 0, -1.5), (3, 7, 3), "shell", dil=0.8)
part("tail2", "tail", (0.0, 6.5, 0.0), (-0.15, 0.0, 0.0))
cube("tail2", "tail2", (-2, 0, -2), (4, 7, 4), "fur_tail")
cube("tail2", "tail2_shell", (-2, 0, -2), (4, 7, 4), "shell", dil=1.0)
part("tail3", "tail2", (0.0, 6.5, 0.0), (-0.1, 0.0, 0.0))
cube("tail3", "tail3", (-1.5, 0, -1.5), (3, 6, 3), "fur_tail")
cube("tail3", "tail3_shell", (-1.5, 0, -1.5), (3, 6, 3), "shell", dil=0.8)

# armor body plates
cube("torso", "chest_armor", (-6.5, -6, -14), (13, 12, 13), "armor", dil=1.6, layer="armor")
cube("torso", "waist_armor", (-5.5, -5.5, -2), (11, 9, 11), "armor", dil=1.5, layer="armor")
cube("torso", "hips_armor", (-6, -6.5, 8), (12, 10, 8), "armor", dil=1.6, layer="armor")


def children(name):
    return [n for n, p in PARTS.items() if p["parent"] == name]


def order():
    """Parts parent-first."""
    out = []

    def visit(n):
        out.append(n)
        for c in children(n):
            visit(c)

    for n, p in PARTS.items():
        if p["parent"] == "root":
            visit(n)
    return out

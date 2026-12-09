"""Software preview of the dog model (orthographic, z-buffered, textured)."""
import math, os, sys
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
import gen
from dogspec import CUBES, PARTS

def render(tex, layer_tex=None, pose=None, yaw=35, pitch=-15, size=420, scale=7.0, hidden=('stick','tongue_tip'), bg=(120,150,110)):
    for l in gen.ATLAS: gen.pack(l)
    mats = gen.world_transforms(pose)
    img = np.zeros((size, size, 3), dtype=np.float64); img[:] = bg
    zb = np.full((size, size), 1e9)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    # view: world(x right, y down, z forward) -> camera
    ry = np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]])
    rx = np.array([[1,0,0],[0,cp,-sp],[0,sp,cp]])
    V = rx @ ry
    light = np.array([0.4,-0.8,-0.45]); light/=np.linalg.norm(light)
    layers = [("main", tex)] + ([("collar", layer_tex)] if layer_tex else [])
    for layer, T in layers:
        T = np.asarray(T.convert("RGBA"), dtype=np.float64)
        H, W = T.shape[:2]
        for c in CUBES:
            if c["layer"] != layer or c["part"] in hidden or c["name"] in hidden: continue
            M = mats[c["part"]]
            for fdir, verts, (u1,v1,u2,v2), nloc in gen.faces(c):
                if abs(u2-u1)<1e-6 or abs(v2-v1)<1e-6: continue
                P = [ (M @ np.append(np.array(v),1.0))[:3] for v in verts ]
                # mirror x like the game (scale -1,-1,1): keep y down screen-wise
                Q = [V @ np.array([-p[0], p[1], p[2]]) for p in P]
                N = V @ (np.array([-1,1,1]) * (M[:3,:3] @ np.array(nloc,float)))
                a, b, cc = Q[1], Q[0], Q[2]
                e1, e2 = b-a, cc-a
                pts = np.array([q[:2] for q in Q])*scale + np.array([size/2, size*0.78])
                x0,y0 = np.floor(pts.min(0)).astype(int); x1,y1 = np.ceil(pts.max(0)).astype(int)
                x0=max(x0,0); y0=max(y0,0); x1=min(x1,size-1); y1=min(y1,size-1)
                if x1<x0 or y1<y0: continue
                A = np.array([[e1[0],e2[0]],[e1[1],e2[1]]])*scale
                if abs(np.linalg.det(A))<1e-9: continue
                Ai = np.linalg.inv(A)
                xs, ys = np.meshgrid(np.arange(x0,x1+1)+0.5, np.arange(y0,y1+1)+0.5)
                o = a[:2]*scale + np.array([size/2, size*0.78])
                d = np.stack([xs-o[0], ys-o[1]],-1)
                st = d @ Ai.T
                s, t = st[...,0], st[...,1]
                inside = (s>=0)&(s<=1)&(t>=0)&(t<=1)
                if not inside.any(): continue
                z = a[2] + s*e1[2] + t*e2[2]
                u = u1 + s*(u2-u1); v = v1 + t*(v2-v1)
                ui = np.clip(np.floor(u).astype(int),0,W-1); vi = np.clip(np.floor(v).astype(int),0,H-1)
                col = T[vi,ui]
                ok = inside & (col[...,3]>25)
                yy, xx = np.nonzero(ok)
                for yy_, xx_ in zip(yy, xx):
                    pass
                Y = yy+y0; X = xx+x0
                zz = z[yy,xx]
                closer = zz < zb[Y,X]
                Y,X,zz = Y[closer],X[closer],zz[closer]
                cc_ = col[yy[closer],xx[closer],:3]
                lam = 0.55 + 0.45*max(0.0, float(-np.dot(N/np.linalg.norm(N), light)))
                if layer=="collar": cc_ = cc_*np.array([0.85,0.2,0.2])
                img[Y,X] = cc_*lam
                zb[Y,X] = zz
    return Image.fromarray(np.clip(img,0,255).astype(np.uint8))

if __name__ == "__main__":
    v = sys.argv[1] if len(sys.argv)>1 else "woods"
    texdir = gen.TEX_DIR
    tex = Image.open(os.path.join(texdir, f"{v}.png"))
    col = Image.open(os.path.join(texdir, "collar.png"))
    views = [render(tex, col, yaw=a, pitch=p) for a,p in ((35,-15),(90,0),(-150,-20),(0,-5))]
    big = render(tex, col, yaw=40, pitch=-12, size=700, scale=13); big.save(f"/tmp/prev/{v}_big.png")
    w = sum(i.width for i in views); out = Image.new("RGB",(w,views[0].height))
    x=0
    for i in views: out.paste(i,(x,0)); x+=i.width
    os.makedirs("/tmp/prev", exist_ok=True)
    out.save(f"/tmp/prev/{v}.png"); print("saved")

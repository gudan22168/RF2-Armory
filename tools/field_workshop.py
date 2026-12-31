"""Shared cuboid rig, Blockbench writer and orthographic item renderer."""
import warnings
import base64
import io
import json
import uuid
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageOps
from scipy.spatial.transform import Rotation

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "RF2_Armory/assets/rf2"
WORKSHOP = ROOT / "RF2_Workshop"
OUT = ASSETS / "geo_models/gun"

def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def write(path, obj):
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def vector(v):
    return np.round(v, 6).tolist()


def unit(v):
    return v / np.linalg.norm(v)

def font(size):
    return ImageFont.truetype("C:/Windows/Fonts/arialbd.ttf", size)

class Skin:
    def bone(self, name, parent, pivot):
        b = {"name":name, "pivot":vector(pivot)}
        if parent:
            b["parent"] = parent
        self.bones[name] = b
        return b

    def patch(self, group, label, center, basis, width, height, tile):
        # TaCZ reflects Y before applying the Bedrock cube's XYZ angles.
        with warnings.catch_warnings():
            # At 90 degrees SciPy's zero third angle is a valid representation.
            warnings.filterwarnings("ignore", message="Gimbal lock detected.*")
            angles = Rotation.from_matrix(basis).as_euler("xyz", degrees=True) * [-1,1,-1]
        org = center - np.array([width/2,height/2,0])
        cube = {"origin":vector(org),"size":vector([width,height,0]),
                "pivot":vector(center),"rotation":vector(angles)}
        self.bones[group].setdefault("cubes",[]).append(cube)
        self.faces.append((tile,cube,group,label,center,basis,width,height))

def bbmodel(skin,atlas,key="nicw",title="NICW"):
    def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,"rf2/"+key+"/"+s))
    groups={};roots=[];elements=[]
    for b in skin.bones.values():
        x,y,z=b["pivot"]; rx,ry,rz=b.get("rotation",(0,0,0));name=b["name"]
        g=dict(name=name,uuid=uid(name),origin=[-x,y,z],rotation=[-rx,-ry,rz],children=[],isOpen=False)
        groups[name]=g
        (groups[b["parent"]]["children"] if "parent" in b else roots).append(g)
    labels={id(f[1]):f[3] for f in skin.faces}
    for b in skin.bones.values():
        for i,c in enumerate(b.get("cubes",[])):
            x,y,z=c["origin"];w,h,d=c["size"];px,py,pz=c.get("pivot",c["origin"]);rx,ry,rz=c.get("rotation",(0,0,0))
            faces={}
            for side in ("north","south","east","west","up","down"):
                if side not in c["uv"]:
                    faces[side]={"uv":[0,0,0,0],"texture":None}
                    continue
                a,k=c["uv"][side]["uv"];sw,sh=c["uv"][side]["uv_size"]
                faces[side]={"uv":[a+sw,k+sh,a,k] if side in ("up","down") else [a,k,a+sw,k+sh],"texture":0}
            index=uid(b["name"]+"/"+str(i))
            elements.append(dict(name=labels.get(id(c),"Player arm"),uuid=index,type="cube",box_uv=False,
                origin=[-px,py,pz],rotation=[-rx,-ry,rz],faces=faces,**{"from":[-x-w,y,z],"to":[-x,y+h,z+d]}))
            groups[b["name"]]["children"].append(index)
    buf=io.BytesIO();atlas.save(buf,format="PNG")
    return dict(meta=dict(format_version="4.10",model_format="bedrock",box_uv=False),name=title,model_identifier="rf2."+key,
                resolution=dict(width=atlas.width,height=atlas.height),elements=elements,outliner=roots,
                textures=[dict(id="0",name=key+".png",uuid=uid("atlas"),internal=True,width=atlas.width,height=atlas.height,
                          source="data:image/png;base64,"+base64.b64encode(buf.getvalue()).decode())])


def inventory_icon(skin,key):
    # Roll the orthographic camera before rasterisation. Keep the HUD view level.
    image=preview(skin,576,576,(1,.21,-.32),slot=True)
    image.resize((128,128),Image.Resampling.LANCZOS).save(ASSETS/f'textures/gun/slot/{key}.png',optimize=True)


def preview(skin,w,h,eye,*,slot=False,fitted=False,guided=False):
    eye=unit(np.array(eye,dtype=float))
    right=unit(np.cross([0,1,0],eye));up=np.cross(eye,right)
    basis=np.array([right,up,eye])
    candidates=[]
    for tile,c,b,label,center,axes,width,height in skin.faces:
        if not fitted and b.startswith("rf2_short_timer"):continue
        if not guided and b=="rf2_guide_illuminated":continue
        if b.startswith("rf2_chamber_"):continue
        if label=="Live LED":
            # Photograph full magazines in the workbench illustration.
            name=b.removesuffix("_illuminated").removesuffix("b")
            on={"rt":"5612","ru":"0123456","gt":"012345","gu":"05623"}
            if name[-1] not in on[name[:2]]:continue
            center=center+axes[:,2]*.151
        if axes[:,2]@eye < .001:continue
        offsets=np.array([[1,1],[-1,1],[-1,-1],[1,-1]])*np.array([width,height])/2
        points=(center+offsets@axes[:,:2].T)@basis.T
        candidates.append((points,tile,axes[:,2]))
    pts=np.concatenate([p for p,_,_ in candidates])
    if slot:
        # Fit the silhouette including magazines and sights. The final mirror
        # puts the muzzle at top left for every gun, regardless of aspect ratio.
        def roll(degrees):
            c,s=np.cos(np.radians(degrees)),np.sin(np.radians(degrees))
            return np.array([[c,s,0],[-s,c,0],[0,0,1]])
        view=min(map(roll,range(39,51)),key=lambda m:np.ptp(pts@m,axis=0)[:2].max())
        pts=pts@view
        candidates=[(p@view,t,n) for p,t,n in candidates]
    lo=pts.min(0);hi=pts.max(0)
    scale=min((w-10)/(hi[0]-lo[0]),(h-10)/(hi[1]-lo[1]))*(.988 if slot else .94)
    result=np.zeros((h,w,4),np.uint8);depth=np.full((h,w),-np.inf)
    for p,tile,normal in candidates:
        xy=(p[:,:2]-(lo+hi)[:2]/2)*[scale,-scale]+[w/2,h/2]
        l,t=np.maximum(0,np.floor(xy.min(0)).astype(int));r,b=np.minimum([w,h],np.ceil(xy.max(0)).astype(int)+1)
        if r<=l or b<=t:continue
        yy,xx=np.mgrid[t:b,l:r]
        st=(np.stack([xx+.5,yy+.5],axis=-1)-xy[0])@np.linalg.inv(np.stack([xy[1]-xy[0],xy[3]-xy[0]]))
        iw,ih=tile.size
        sampled=np.asarray(tile)[np.clip((st[:,:,1]*ih).astype(int),0,ih-1),np.clip((st[:,:,0]*iw).astype(int),0,iw-1)]
        z=p[0,2]+st@np.array([p[1,2]-p[0,2],p[3,2]-p[0,2]])
        sub=depth[t:b,l:r];hit=(st.min(2)>=0)&(st.max(2)<=1)&(sampled[:,:,3]>0)&(z>sub)
        sub[hit]=z[hit];out=result[t:b,l:r];out[hit]=sampled[hit]
        light=.82+.30*max(0,normal@unit(np.array([.45,.84,-.25])))
        if slot: light*=1.17
        out[hit,:3]=np.clip(out[hit,:3]*light,0,255)
    return ImageOps.mirror(Image.fromarray(result))

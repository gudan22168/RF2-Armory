"""Offline orthographic inspection of the actual rig used by SpiderMesh.java.
Angles +XYZ as in the renderer. All views 384x304, nearest texel sampling, fixed lights.
"""
from pathlib import Path
import sys,json
import numpy as np
from PIL import Image
root=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(root/'RF2_Reticles'))
from spider_mesh import read_mesh,resting,REST,DROP
groups,pivots=read_mesh(root)
tex=np.array(Image.open(root/'RF2_Reticles/resources/assets/rf2_reticles/textures/item/spider_bomb.png'))[:,:,:3]
I=np.eye(4)
def tr(x,y,z):
 m=I.copy();m[:3,3]=x,y,z;return m
def rot(index,r):
 a=np.roll(np.eye(3),index,axis=0)
 c,s=np.cos(r),np.sin(r)
 m=I.copy();m[:3,:3]=a@np.array([[1,0,0],[0,c,-s],[0,s,c]])@a.T
 return m
def pivot(name,a,reach=1):
 p=np.array(pivots[name+'_P']);return tr(*p)@rot(2,a)@np.diag([1,reach,1,1])@tr(*(-p))
def placed(fold,rise,stride):
 yield 'HULL',I
 for i,r in enumerate(pivots['YAW']):
  phase=stride+i*2*np.pi/3
  swing=max(rise,0)*np.sin(phase)
  lift=max(rise,0)*max(0,np.cos(phase))
  tilt=-.108*rise+.17*lift
  m=rot(1,r+swing*(.22 if i==0 else -.22))@tr(2.67,0,0)@rot(2,tilt)@tr(-2.67,0,0)
  yield 'SHOULDER',m@tr(2.67,0,0)@np.diag([1-.52*fold,1,1,1])@tr(-2.67,0,0)
  angle=.51*fold+.14*lift
  m=m@tr(-2.58*fold,0,0)@pivot('BOOM',angle)
  yield 'BOOM',m
  m=m@pivot('KNEE',-angle-.65*tilt-.06*fold)
  yield 'KNEE',m
  m=m@pivot('CLAW',-.4*fold-.18*lift,1-.46*fold)
  yield 'CLAW',m
def geometry(fold=0,rise=0,stride=0,red=False):
 for name,m in placed(fold,rise,stride):
  rows=np.array(groups[name])
  normals=rows[:,:3]@np.linalg.inv(m[:3,:3])
  normals/=np.linalg.norm(normals,axis=1,keepdims=True)
  xyz=rows[:,9:].reshape(-1,4,3)@m[:3,:3].T+m[:3,3]
  uv=rows[:,3:7].copy()
  if red:uv[:,[0,2]]+=rows[:,7:8]*.5
  for box,n,rect,emit in zip(xyz,normals,uv,rows[:,8]):
   yield box,n,rect,emit
def render(yaw=0,el=0,fold=0,rise=0,stride=0,red=False):
 w,h=384,304
 cam=(rot(0,np.radians(el))@rot(1,np.radians(yaw)))[:3,:3]
 rgb=np.full((h,w,3),[36,42,51],dtype='uint8')
 depth=np.full((h,w),-200.)
 for box,n,rect,emit in geometry(fold,rise,stride,red):
  normal=cam@n
  if normal[2]<1e-7:continue
  pp=(box@cam.T)*[11.4,-11.4,11.4]+[w*.5,h*.45,0]
  uv4=rect.reshape(2,2)[[0,1,1,0]].copy()
  uv4[:,0]=rect[[0,0,2,2]]
  shade=1 if emit else .62+.34*max(0,normal@[-.48,.59,.63])+.13*max(0,normal@[.7,.32,.63])
  for ix in ([0,1,2],[2,3,0]):
   tri=pp[ix];x,y,z=tri[0]
   m=tri[1:]-tri[0]
   x0,y0=np.maximum(np.floor(tri.min(0)[:2]).astype(int),0)
   x1,y1=np.minimum(np.ceil(tri.max(0)[:2]).astype(int),[w,h])
   if x0>=x1 or y0>=y1 or abs(np.linalg.det(m[:,:2]))<1e-10:continue
   coords=np.mgrid[y0:y1,x0:x1].transpose(1,2,0)[:,:,::-1]+[.5-x,.5-y]
   uv=coords@np.linalg.inv(m[:,:2])
   valid=(uv>=-1e-7).all(axis=2)&(uv.sum(2)<=1.0000001)
   d=z+uv@m[:,2];sel=valid&(d>depth[y0:y1,x0:x1])
   if not np.any(sel):continue
   depth[y0:y1,x0:x1][sel]=d[sel]
   uvtri=uv4[ix]
   u,v=np.floor((uvtri[0]+uv[sel]@(uvtri[1:]-uvtri[0]))*64).astype('int').T
   rgb[y0:y1,x0:x1][sel]=np.clip(tex[v.clip(0,63),u.clip(0,63)]*shade,0,255)
 return Image.fromarray(rgb)
def inspect_rest():
 # Independently transform the original fully folded parts, then check that
 # the clipped mesh preserves each exposed vertex, UV, outward normal and livery.
 baked=resting(root)
 source=[]
 for name,m in placed(1.,0.,0.):
  if name!='HULL':m=tr(0,-DROP,0)@m
  for a in np.asarray(groups[name]):
   ps=a[9:].reshape(4,3)@m[:3,:3].T+m[:3,3]
   for v in ps:
    if v[1]>-REST+1.e-5:source.append(v)
 pts=[];seen=set();caps=0;paint=0
 for name,m in [('REST_HULL',I)]+[('REST_LEG',rot(1,yaw)) for yaw in pivots['YAW']]:
  for row in np.array(baked[name]):
   assert len(row)==25 and np.isfinite(row).all()
   n=m[:3,:3]@row[:3]
   verts=row[5:].reshape(4,5)
   xyz=verts[:,:3]@m[:3,:3].T
   assert xyz[:,1].min()>=-REST-1.e-6
   assert np.isclose(np.linalg.norm(n),1)
   normal=np.cross(xyz[1]-xyz[0],xyz[3]-xyz[0])
   assert np.dot(n,normal)>1.e-9 and np.allclose(n,normal/np.linalg.norm(normal),atol=2.e-4),(name,row)
   for pal in (0,.5):
    uv=verts[:,3:5]+[row[3]*pal,0]
    assert np.all((uv>=0)&(uv<=1))
   key=tuple(sorted(tuple(v) for v in xyz.round(4)))
   assert key not in seen,(name,key)
   seen.add(key)
   if row[3]>0:paint+=1
   if max(abs(xyz[:,1]+REST))<.00001:
    assert n[1]<-.999
    caps+=1
   pts.extend(xyz)
 exposed=np.array(pts)
 for v in source:assert np.min(np.linalg.norm(exposed-v,axis=1))<1.e-5,v
 assert caps>0 and paint>0
 lifted=exposed+[0,REST,0]
 height=lifted[:,1].max()*.0354
 assert 0.14<=height<.155 and len(seen)<300
 return dict(name='parked',faces=len(seen),caps=caps,livery=paint,exposedHeight=round(height,6),
             min=lifted.min(0).round(3).tolist(),max=lifted.max(0).round(3).tolist())
def inspect():
 totals=[]
 for name,fold,rise,stride in [('waiting',0,0,0),('brace',.18,-.5,0),('fold',1,0,0)]+[('run'+str(i),0,1,i*np.pi/6) for i in range(12)]+[('fold'+str(i),i/8,0,0) for i in range(1,8)]:
  g=list(geometry(fold,rise,stride))
  alternate=list(geometry(fold,rise,stride,True))
  assert 0<len(g)==len(alternate)<=420
  for (b,n,rect,emit),(b2,n2,rect2,emit2) in zip(g,alternate):
   assert np.array_equal(b,b2) and np.array_equal(n,n2) and emit==emit2
   assert np.all((rect2>=0)&(rect2<=1)) and np.all(np.isfinite(n2))
   assert np.allclose(rect2-rect,[.5,0,.5,0]) or np.array_equal(rect2,rect)
  boxes=np.array([x[0] for x in g])
  seen=set()
  for b,n,rect,emit in g:
   assert np.dot(n,np.cross(b[1]-b[0],b[3]-b[0]))>1e-7
   assert np.all((rect>=0)&(rect<=1))
   key=tuple(sorted(tuple(row) for row in np.round(b,4)))
   assert key not in seen,(name,key)
   seen.add(key)
  totals.append(dict(name=name,faces=len(seen),min=boxes.reshape(-1,3).min(0).round(3).tolist(),max=boxes.reshape(-1,3).max(0).round(3).tolist()))
 totals.append(inspect_rest())
 return totals
if __name__=="__main__":
 import argparse
 parser=argparse.ArgumentParser(description=__doc__)
 parser.add_argument("report",type=Path,nargs="?",default=Path("audit/spider.json"))
 parser.add_argument("--views",type=Path,help="Optional PNG with a dozen orthographic views")
 args=parser.parse_args()
 stats=inspect()
 args.report.parent.mkdir(exist_ok=True,parents=True)
 args.report.write_text(json.dumps(stats,indent=2),encoding="utf8")
 print(len(stats),'poses per palette,',stats[0]['faces'],'quads active,',stats[-1]['faces'],'parked. Both variants share geometry.')
 if args.views:
  out=Image.new('RGB',(384*3,304*4))
  for i,view in enumerate([(0,0),(-32,15),(90,0),(-90,0),(180,5),(0,90),(20,-90),(0,0,.18,-.5,0,True),(16,-8,1,0,0,True),(0,9,0,1,0),(0,9,0,1,2.09),(0,9,0,1,4.18)]):
   out.paste(render(*view),(384*(i%3),304*(i//3)))
  args.views.parent.mkdir(exist_ok=True,parents=True)
  out.save(args.views)

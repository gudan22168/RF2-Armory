"""Check solid contact in each claw, including its moving upper attachment.
Distances are in model pixels, before the renderer's uniform world scale.
"""
from pathlib import Path
from itertools import product
import json,sys
import numpy as np
from scipy.spatial import ConvexHull

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'RF2_Reticles'))
from spider_mesh import rotate

def solid(part):
    # Convex segments, never a single hull spanning the concave blade bend.
    if part['type']=='cube':
        corners=list(product(*zip(part['from'],part['to'])))
        points=[rotate(v,part['rotation'],part['origin']) for v in corners]
        spans=[np.array(points)]
    else:
        stride={'Sickle':6,'Flared greave':4,'Piston bolt':6,'Shoulder bolt':6}[part['name']]
        vs=[np.add(rotate(v,part['rotation']),part['origin']) for _,v in sorted(part['vertices'].items())]
        rings=np.array(vs).reshape(-1,stride,3)
        spans=[np.concatenate([a,b]) for a,b in zip(rings,rings[1:])]
    planes=[ConvexHull(s-[0.,9.75,0.]).equations for s in spans]
    def inside(p):
        return np.max([np.min(-np.asarray(p)@eq[:,:3].T-eq[:,3],axis=-1) for eq in planes],axis=0)
    return inside

def inspect():
    doc=json.loads((ROOT/'RF2_Workshop/spider_bomb.bbmodel').read_text('utf8'))
    parts={p['uuid']:p for p in doc['elements']}
    def node(parent,name):
        child,=[g for g in parent['children'] if isinstance(g,dict) and g['name']==name]
        return child
    def pieces(parent):
        return {parts[k]['name']:solid(parts[k]) for k in parent['children']
                if isinstance(k,str) and parts[k]['name'] in {'Sickle','Flared greave','Ram sleeve','Inner piston','Return clevis','Piston bolt','Shoulder bolt','Upper drive','Lower drive','Strut'}}
    # These witnesses must be strictly inside BOTH members, in the same bone.
    joins=[('Ram sleeve','Inner piston',[11.30,-3.20,0]),
           ('Inner piston','Piston bolt',[11.54,-5.39,0]),
           ('Piston bolt','Return clevis',[11.72,-5.48,0]),
           ('Return clevis','Sickle',[12.91,-5.48,0])]
    fold,lift,reach=np.array(list(product(np.linspace(0,1,17),np.linspace(0,1,9),np.linspace(0,1.2,13)))).T
    angle=-.40*fold-.18*lift+.46*reach
    scale=1-.46*fold-.12*reach
    assert scale.min()>.39
    result={}
    for side in ('R','L','B'):
        shoulder=node(dict(children=doc['outliner']),'Shoulder_'+side)
        knee=node(node(shoulder,'Boom_'+side),'Knee_'+side)
        claw=node(knee,'Claw_'+side)
        shell=pieces(knee)['Flared greave']
        members=pieces(claw)
        margins={a+' / '+b:float(min(members[a](p),members[b](p))) for a,b,p in joins}
        # Every corner of both ends must remain inside the joint, even in profile.
        bar=next(parts[k] for k in claw['children'] if isinstance(k,str) and parts[k]['name']=='Return clevis')
        corners=np.array([rotate(v,bar['rotation'],bar['origin']) for v in product(*zip(bar['from'],bar['to']))])-[0,9.75,0]
        margins['Inside head']=float(members['Piston bolt'](corners[:4]).min())
        margins['Inside blade']=float(members['Sickle'](corners[4:]).min())
        pivot=np.subtract(claw['origin'],[0,9.75,0])
        for name,point in [('Ram sleeve',[11.01,-.45,0]),('Sickle',[11.9,-.48,0])]:
            x,y,z=point-pivot
            moving=np.stack([x*np.cos(angle)-y*scale*np.sin(angle),x*np.sin(angle)+y*scale*np.cos(angle),np.full_like(angle,z)],axis=1)+pivot
            margins['Flared greave / '+name]=float(min(members[name](point),shell(moving).min()))
        if min(margins.values())<=.03:
            raise ValueError((side,margins))
        result[side]={k:round(v,5) for k,v in margins.items()}
    return dict(legs=len(result),samplesPerLeg=len(angle),minScale=round(float(scale.min()),3),contactMargins=result)

if __name__=='__main__':
    report=inspect()
    print(report)
    if len(sys.argv)>1:
        Path(sys.argv[1]).write_text(json.dumps(report,indent=2)+'\n','utf8',newline='\n')

"""Conservative solid components check on the rest pose, including rotating elements."""
import numpy as np
from build_field import MAKERS
import argparse
def inspect(i,tol=.019):
    r=MAKERS[i](True)
    r.trim()
    hidden,cubes=r.removed
    labels={id(f[1]):f[3] for f in r.faces}
    boxes=[(labels[id(cube)],bone,center,h,R) for cube,bone,center,h,R in r.solids if id(cube) in labels]
    shape=len(boxes)
    for tile,cube,bone,n,p,axes,w,h in r.faces:
        if 0 in cube['size']:boxes.append((n,bone,p,np.array((w/2,h/2,0)),axes))
    return connected(r.key,boxes,shape,hidden,cubes,tol)

def inventory(key,tol):
    from field_grenades import MODELS,WORKSHOP
    from field_rig import read
    book=read(WORKSHOP/(key+'.bbmodel')) if not key.endswith('_far') else None
    sources=[key] if key.startswith('satchel') else [key+'_body','pull_pin']
    boxes=[]
    for src in sources:
        for part in read(MODELS/(src+'.json'))['elements']:
            item=book['elements'][len(boxes)] if book else {'name':'Distance shell '+str(len(boxes)+1)}
            lo,hi=[np.asarray(part[s],dtype=float) for s in ('from','to')]
            rotation=np.eye(3)
            center=(lo+hi)/2
            if 'rotation' in part:
                r=part['rotation']
                if r.get('rescale',False):raise ValueError('rescale unsupported')
                pivot=np.array(r['origin'])
                a='xyz'.index(r['axis'])
                i,j=(a+1)%3,(a+2)%3
                angle=np.deg2rad(r['angle'])
                rotation[i,i]=rotation[j,j]=np.cos(angle)
                rotation[j,i]=np.sin(angle)
                rotation[i,j]=-np.sin(angle)
                center=rotation@(center-pivot)+pivot
            boxes.append((item['name'],src,center,(hi-lo)/2,rotation))
    return connected(key,boxes,len(boxes),0,0,tol)

def connected(key,boxes,shape,hidden,cubes,tol):
    pos,ext,rot=[np.array([b[k] for b in boxes]) for k in (2,3,4)]
    M=len(boxes)
    sep=np.full((M,M),1e3,float)
    axes=rot.swapaxes(1,2)
    half=np.einsum('kij,kj->ki',np.abs(rot),ext)
    def distance(A,B):
        # all 15 SAT axes, degenerates treated as 0
        cross=np.cross(axes[A,:,None,:],axes[B,None,:,:]).reshape(-1,9,3)
        axes15=np.concatenate((axes[A],axes[B],cross),axis=1)
        axes15/=np.maximum(1e-8,np.linalg.norm(axes15,axis=-1,keepdims=True))
        e=np.abs(np.einsum('nki,ni->nk',axes15,pos[A]-pos[B]))
        for ids in (A,B):
            e-=np.einsum('nki,ni->nk',np.abs(axes15@rot[ids]),ext[ids])
        return np.max(e,axis=1)
    A,B=np.nonzero(np.triu(np.all(np.abs(pos[:,None,:]-pos[None,:,:])<half[:,None,:]+half[None,:,:]+.8,axis=2),1))
    sep[A,B]=sep[B,A]=distance(A,B)
    parent=np.arange(M)
    def group(i):
        while i!=parent[i]:
            i=parent[i]
        return i
    for a,b in zip(*np.nonzero(sep<tol)):
        if a<b and (a<shape or b<shape):parent[group(a)]=group(b)
    components={}
    for j in range(M):
        components.setdefault(group(j),[]).append(j)
    emit=sorted(components.values(),key=len, reverse=True)
    print(f'{key} {M} parts, {shape} solids, {len(emit)} connected groups, {hidden} hidden faces and {cubes} solids removed.')
    for g in emit[1:]:
        f=sep[g,:].copy();f[:,g]=1e3
        g1,t=np.unravel_index(np.argmin(f),f.shape)
        x=g[g1]
        print(f'  {len(g):2d} {boxes[x][0]:23s} @ {np.round(pos[x],3)} nearest {boxes[t][0]} gap {sep[x,t]:.4f}')
    return len(emit)==1

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tolerance',type=float,default=.019,help='Gap in model pixels (16 per block)')
    args=parser.parse_args()
    if not 0<=args.tolerance<.8:
        parser.error('tolerance must be below the broad-phase search margin')
    results=[inspect(i,args.tolerance) for i in range(len(MAKERS))]
    results.extend(inventory(k,args.tolerance) for k in ('satchel','satchel_contact','satchel_contact_far','frag_grenade','fire_grenade','shock_grenade'))
    raise SystemExit(0 if all(results) else 1)


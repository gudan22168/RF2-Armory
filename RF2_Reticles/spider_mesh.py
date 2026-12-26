"""Compile the editable spider into one static hull and four articulated segments.
No resource loading, tessellation or reflection inside the Minecraft render loop.
"""
import json,math,base64
from pathlib import Path

# top-left, bottom-left, bottom-right, top-right in an outward facing winding
FACES={
    'south':('011 001 101 111',(0,0,1)), 'north':('110 100 000 010',(0,0,-1)),
    'east': ('111 101 100 110',(1,0,0)), 'west': ('010 000 001 011',(-1,0,0)),
    'up':   ('010 011 111 110',(0,1,0)),'down': ('001 000 100 101',(0,-1,0))}
def rotate(pos,rot,origin=(0,0,0)):
    x,y,z=[a-b for a,b in zip(pos,origin)]
    a,b,c=map(math.radians,rot)
    s=math.sin(a);d=math.cos(a)
    y,z=y*d-z*s,y*s+z*d
    s=math.sin(b);d=math.cos(b)
    x,z=x*d+z*s,-x*s+z*d
    s=math.sin(c);d=math.cos(c)
    x,y=x*d-y*s,x*s+y*d
    return [i+j for i,j in zip((x,y,z),origin)]

def mesh_rows(cube,center):
    # Mesh UV winding is resolved at build time. No new vertex format is required.
    def point(k):
        pos=rotate(cube['vertices'][k],cube['rotation'])
        return [x+y-z for x,y,z in zip(pos,cube['origin'],center)]
    for face in cube['faces'].values():
        assert face['texture']==0 and len(face['vertices'])==4
        mapping=face['uv']
        u,v=zip(*mapping.values())
        rect=[min(u),min(v),max(u),max(v)]
        assert min(u)<max(u) and min(v)<max(v) and min(rect)>=0 and max(rect)<=64
        uv0=(min(u),min(v))
        keys=list(face['vertices'])
        start=next(i for i,k in enumerate(keys) if tuple(mapping[k])==uv0)
        keys=keys[start:]+keys[:start]
        assert [tuple(mapping[k]) for k in keys]==[uv0,(min(u),max(v)),(max(u),max(v)),(max(u),min(v))]
        pts=list(map(point,keys))
        a,b,c=([x-y for x,y in zip(p,pts[0])] for p in pts[1:])
        n=[a[i-2]*c[i-1]-a[i-1]*c[i-2] for i in range(3)]
        length=math.sqrt(sum(x*x for x in n))
        assert length>1e-6
        n=[x/length for x in n]
        assert abs(sum(x*y for x,y in zip(n,b)))<.0001,(cube['name'],pts)
        tile=int(rect[0]/16)+4*int(rect[1]/16)
        yield n+[x/64 for x in rect]+[int(tile in (8,9)),int(tile==9)]+sum(pts,[])

def read_mesh(root,spans=None):
    doc=json.loads((root/'RF2_Workshop/spider_bomb.bbmodel').read_text('utf8'))
    tex=root/'RF2_Reticles/resources/assets/rf2_reticles/textures/item/spider_bomb.png'
    assert base64.b64decode(doc['textures'][0]['source'].split(',')[1])==tex.read_bytes()
    assert doc['resolution']=={'width':64,'height':64}
    groups={}
    def walk(nodes):
        for g in nodes:
            if not isinstance(g,dict):continue
            groups[g['name']]=g
            walk(g['children'])
    walk(doc['outliner'])
    center=groups['Hull']['origin']
    def relative(v):return [t-a for t,a in zip(v,center)]
    parts={c['uuid']:c for c in doc['elements']}
    def faces(name):
        result=[]
        for child in groups[name]['children']:
            if not isinstance(child,str):continue
            cube=parts[child]
            if cube.get('type')=='mesh':
                result.extend(mesh_rows(cube,center))
                if spans is not None:spans.setdefault(name,[]).append(len(result))
                continue
            for face,(pattern,normal) in FACES.items():
                meta=cube['faces'][face]
                if meta.get('texture') is None:continue
                uv=[u/64 for u in meta['uv']]
                assert all(0<=u<=1 for u in uv) and meta['texture']==0 and not meta.get('rotation')
                # Identical legs and panels read the same texels. Only these two swatches
                # are retinted. The lens is bright but casts no light on the world.
                tile=int(uv[0]*4)+4*int(uv[1]*4)
                row=rotate(normal,cube['rotation'])+uv+[int(tile in (8,9)),int(tile==9)]
                for corner in pattern.split():
                    p=[cube['to' if d=='1' else 'from'][i] for i,d in enumerate(corner)]
                    row.extend(relative(rotate(p,cube['rotation'],cube['origin'])))
                result.append(row)
            if spans is not None:spans.setdefault(name,[]).append(len(result))
        return result
    segments={'HULL':faces('Hull')}
    pivots={}
    for key in ('Shoulder','Boom','Knee','Claw'):
        sample=faces(key+'_R')
        assert sample and sample==faces(key+'_L')==faces(key+'_B')
        segments[key.upper()]=sample
        pivots[key.upper()+'_P']=relative(groups[key+'_R']['origin'])
    pivots['YAW']=[math.radians(groups['Shoulder_'+q]['rotation'][1]) for q in ('R','L','B')]
    assert sum(len(v)*(1 if k=='HULL' else 3) for k,v in segments.items())<=420
    return segments,pivots

# The renderer only submits the exposed half after all three legs have latched.
# Clip at build time, once in local space, so glass and slab edges cannot reveal
# a complete chassis below the surface. The same leg is instanced three times.
REST=.48
DROP=3.54

def resting(root):
    spans={}
    groups,pivots=read_mesh(root,spans)
    def close(name,v,vector=False):
        def hinge(key,angle,scale=1):
            nonlocal v
            p=(0,0,0) if vector else pivots[key+'_P']
            v[1]=p[1]+(v[1]-p[1])*(1/scale if vector else scale)
            v=rotate(v,(0,0,math.degrees(angle)),p)
        if name=='HULL':return v
        if name=='SHOULDER':
            v[0]=v[0]/.48 if vector else 2.67+.48*(v[0]-2.67)
        else:
            if name=='CLAW':hinge('CLAW',-.40,.54)
            if name in ('CLAW','KNEE'):hinge('KNEE',-.57)
            hinge('BOOM',.51)
            if not vector:v[0]-=2.58
        if not vector:v[1]-=DROP
        return v
    def emit(rows,normal,flags,poly):
        if len(poly)<3:return
        # Supply one independent UV pair per vertex, including each cut edge.
        data=normal+flags
        if len(poly)==4:rows.append(data+sum(poly,[]))
        else:
            for i in range(1,len(poly)-1):
                rows.append(data+sum([poly[0],poly[i],poly[i+1],poly[i+1]],[]))
    result={'REST_HULL':[],'REST_LEG':[]}
    for k,source in groups.items():
        rows=result['REST_HULL' if k=='HULL' else 'REST_LEG']
        start=0
        for end in spans['Hull' if k=='HULL' else k.title()+'_R']:
            cut=set()
            for face in source[start:end]:
                normal=close(k,face[:3],True)
                length=math.sqrt(sum(x*x for x in normal))
                normal=[x/length for x in normal]
                vertices=[close(k,face[9+i*3:12+i*3])+[face[3 if i<2 else 5],face[4 if i in (0,3) else 6]] for i in range(4)]
                poly=[]
                for a,b in zip(vertices[-1:]+vertices[:-1],vertices):
                    if (a[1]>=-REST)!=(b[1]>=-REST):
                        t=(-REST-a[1])/(b[1]-a[1])
                        v=[i+(j-i)*t for i,j in zip(a,b)]
                        v[1]=-REST
                        cut.add((round(v[0],6),round(v[2],6)))
                        poly.append(v)
                    if b[1]>=-REST:poly.append(b)
                emit(rows,normal,face[7:9],poly)
            if len(cut)>=3:
                # Dark flat underside. Same texel for touching housings.
                x=sum(v[0] for v in cut)/len(cut)
                z=sum(v[1] for v in cut)/len(cut)
                shell=sorted(cut,key=lambda v:math.atan2(v[1]-z,v[0]-x))
                emit(rows,[0,-1,0],[0,0],[[u,-REST,w,.87,.12] for u,w in shell])
            start=end
    assert all(len(row)==25 for faces in result.values() for row in faces)
    assert 0<len(result['REST_HULL'])+3*len(result['REST_LEG'])<300
    return result

def bake(root,where):
    def fmt(values):
        return ','.join(('%.6f'%v).rstrip('0').rstrip('.')+'f' for v in values)
    segments,pivots=read_mesh(root)
    lines=['package rf2.reticles;','final class SpiderMesh {']
    segments.update(resting(root))
    lines.append('    static final float REST=%.5ff, DROP=%.5ff;'%(REST,DROP))
    for k,v in pivots.items():lines.append('    static final float[] %s={%s};'%(k,fmt(v)))
    for k,rows in segments.items():
        lines.append('    static final float[] %s=make%s();'%(k,k))
        lines.append('    private static float[] make%s(){return new float[]{'%k)
        lines.extend('        '+fmt(row)+',' for row in rows)
        lines.append('    };}')
    lines.append('}')
    where.write_text('\n'.join(lines)+'\n','utf8',newline='\n')

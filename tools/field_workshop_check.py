"""Check embedded Blockbench textures, cube and mesh faces and group membership offline."""
import base64
from collections import Counter
import io
import json
import math
from pathlib import Path
import sys
from uuid import UUID
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
SOURCE=ROOT/'RF2_Workshop'

def validate(path):
    doc=json.loads(path.read_text('utf-8-sig'))
    seen=set()
    def register(node):
        ident=node['uuid']
        if str(UUID(ident))!=ident.lower() or ident in seen:
            raise ValueError(f"{path.name} duplicate or invalid UUID {ident}")
        seen.add(ident)
        return ident
    def vector(v,n=3):
        if len(v)!=n or not all(math.isfinite(t) for t in v):
            raise ValueError(f"{path.name} invalid vector")
    refs=[]
    def walk(group):
        for node in group:
            if isinstance(node,str):
                refs.append(node)
            else:
                register(node)
                for key in ('rotation','origin'):
                    if key in node:vector(node[key])
                walk(node['children'])
    walk(doc['outliner'])
    group_count=len(seen)
    textures=doc['textures']
    dims=doc['resolution']
    w,h=dims['width'],dims['height']
    if min(w,h)<=0:raise ValueError(path.name)
    pixels=faces=0
    for i,texture in enumerate(textures):
        register(texture)
        url=texture['source']
        if str(texture['id'])!=str(i) or not url.startswith('data:image/png;base64,'):
            raise ValueError(f"{path.name} invalid embedded texture {i}")
        raw=base64.b64decode(url.split(',',1)[1],validate=True)
        with Image.open(io.BytesIO(raw)) as im:
            im.load()
            if im.size!=(texture['width'],texture['height']):raise ValueError(path.name)
            pixels+=im.width*im.height
            if path.stem=='armory':
                game=ROOT/'RF2_Armory/assets/rf2/textures/shared/armory.png'
                with Image.open(game) as check:
                    if im.size!=check.size or im.convert('RGBA').tobytes()!=check.convert('RGBA').tobytes():
                        raise ValueError('Armory editor atlas differs from the game texture')
    ids=[];meshes=0
    for part in doc['elements']:
        ids.append(register(part))
        for k in ('origin','from','to','rotation'):
            if k in part:vector(part[k])
        if part['type']=='mesh':
            meshes+=1
            if path.stem!='spider_bomb':raise ValueError("Unexpected mesh")
            verts=part['vertices']
            for v in verts.values():vector(v)
            edges=Counter()
            for record in part['faces'].values():
                vs=record['vertices']
                if len(set(vs))!=4 or len(vs)!=4 or set(record['uv'])!=set(vs):raise ValueError('Malformed quad')
                if record['texture']!=0:raise ValueError('Unexpected mesh texture')
                for k,n in zip(vs,vs[1:]+vs[:1]):
                    if k not in verts:raise ValueError('Missing vertex')
                    edges[k,n]+=1
                    limits=record['uv'][k]
                    vector(limits,2)
                    if not (0<=limits[0]<=w and 0<=limits[1]<=h):raise ValueError('Mesh UV out of bounds')
                faces+=1
            if set(k for k,n in edges)!=set(verts) or any(edges[k,n]!=1 or edges[n,k]!=1 for k,n in edges):
                raise ValueError('Unsealed mesh or inconsistent winding')
            continue
        if part['type']!='cube' or any(b<a for a,b in zip(part['from'],part['to'])):
            raise ValueError(f"{path.name} invalid cube {part['name']}")
        for face,record in part['faces'].items():
            idx=record.get('texture')
            if idx is None:continue
            if face not in ('north','south','up','down','east','west') or not 0<=int(idx)<len(textures):
                raise ValueError(f"{path.name} invalid face {face}")
            uv=record['uv']
            vector(uv,4)
            if any(a<-.0001 or a>b+.0001 for a,b in zip(uv,(w,h,w,h))):
                raise ValueError(f"{path.name} invalid UV {part['name']} {uv}")
            faces+=1
    if Counter(ids)!=Counter(refs) or not ids or not faces:
        raise ValueError(f"{path.name} invalid outliner")
    return dict(cubes=len(ids)-meshes,meshes=meshes,elements=len(ids),faces=faces,groups=group_count,textures=len(textures),texels=pixels)

def main():
    stats={p.stem:validate(p) for p in sorted(SOURCE.glob('*.bbmodel'))}
    expected={p.stem for p in (ROOT/'RF2_Armory/data/rf2/recipes/gun').glob('*.json')}
    expected.update(('armory','spider_bomb','fire_grenade','shock_grenade','frag_grenade','satchel','satchel_contact'))
    if len(stats)!=21 or set(stats)!=expected:raise ValueError(sorted(set(stats)^expected))
    if len(sys.argv)>1:
        dest=Path(sys.argv[1])
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_text(json.dumps(stats,indent=2)+'\n','utf-8',newline='\n')
    print('Blockbench',len(stats),'projects,',sum(r['elements'] for r in stats.values()),'elements,',
          sum(r['faces'] for r in stats.values()),'faces checked')
if __name__=='__main__':main()

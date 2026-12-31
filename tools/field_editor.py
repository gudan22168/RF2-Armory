"""Build the self-contained author tool using the exact Forge rules and TaCZ costs."""
import json
from field_tuning import ROOT,DATA,rules,SCHEMA,read
from field_manual import assets,catalog,material
from field_combat import dialog

def build():
    schema=rules()
    assert schema==read(SCHEMA)
    version=read(assets/'gunpack_info.json')['version']
    tool=ROOT/'tools'
    items=catalog()
    profile={}
    for item in items:
        key=item['id']
        if key=='satchel_contact':
            item.update(recipe='refit/satchel_contact',parts=schema['conversion'])
            continue
        recipe=('gun/' if item['group']=='gun' else 'ammo/')+key
        cost=read(DATA/'recipes'/(recipe+'.json'))['materials']
        item['recipe']=recipe
        item['parts']={p['item']['item']:p['count'] for p in cost}
        if item['group']=='gun':
            ids=[key]+{'nicw':['nicw_gl'],'shotgun':['shotgun_fire']}.get(key,[])
            item['modes']=ids
            for id in ids:
                bullet=read(DATA/'data/guns'/(id+'.json'))['bullet']
                profile[id]=dict(pellets=bullet.get('bullet_amount',1),curve=bullet.get('extra_damage',{}).get('damage_adjust',[]))
    raw=tool.joinpath('field_manual.html').read_text('utf8')
    icon=raw[raw.index('function icon(item)'):raw.index('const rounds=new Map();')].strip()
    assert icon.endswith('}')
    page=tool.joinpath('field_editor.html').read_text('utf8')
    d=dict(schema=schema,items=items,profile=profile,materials={'minecraft:'+k:v for k,v in material.items()})
    body=json.dumps(d,ensure_ascii=False,separators=(',',':')).replace('<',r'\u003c')
    page=page.replace('%%RF2_DATA%%',body).replace('%%RF2_ICONS%%',icon).replace('%%VERSION%%',version)
    page=page.replace('%%COMBAT%%',dialog())
    assert '%%' not in page
    out=ROOT/f'RF2-Armory-{version}-整合包编辑器.html'
    out.write_text(page,'utf8',newline='\n')
    print(out.name,out.stat().st_size)
if __name__=='__main__':build()

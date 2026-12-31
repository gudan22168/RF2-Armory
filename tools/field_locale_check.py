"""Check both resource namespaces, Unicode text, formatting and short labels."""
from pathlib import Path
from collections import Counter
import json,re,sys,unicodedata
ROOT=Path(__file__).resolve().parents[1]
LANGS='zh_cn en_us zh_tw ja_jp ko_kr ru_ru de_de fr_fr es_es pt_br'.split()
BASES=[ROOT/'RF2_Armory/assets/rf2',ROOT/'RF2_Reticles/resources/assets/rf2_reticles']
def require(v,*msg):
    if not v:raise ValueError(' '.join(map(str,msg)))
def unique(pairs):
    counts=Counter(k for k,_ in pairs)
    require(not any(v>1 for v in counts.values()),'Duplicate language key',*[k for k,v in counts.items() if v>1])
    return dict(pairs)
def load(path):
    return json.loads(path.read_text('utf8'),object_pairs_hook=unique)
def args(s):
    fmt=r'%(?:([1-9][0-9]*)\$)?([s%])'
    require('%' not in re.sub(fmt,'',s),'Invalid format',s)
    ret=[];seq=1
    for position,kind in re.findall(fmt,s):
        if kind=='%':continue
        ret.append(int(position) if position else seq)
        if not position:seq+=1
    return sorted(ret)
def check():
    size={};result={}
    for base in BASES:
        lang=base/'lang'
        catalog=load(lang/'en_us.json')
        size[base.name]=len(catalog)
        require({f.stem for f in lang.glob('*.json')}>=set(LANGS),base.name,'missing locale')
        for loc in LANGS:
            data=load(lang/(loc+'.json'))
            require(data.keys()==catalog.keys(),loc,'missing/extra keys',set(data)^set(catalog))
            saved=result.setdefault(loc,{})
            for key,text in data.items():
                require(isinstance(text,str) and text.strip()==text and text and '\ufffd' not in text,loc,'empty/garbled entry',key)
                require(not any(unicodedata.category(ch) in ('Cc','Cs') for ch in text),loc,'control characters',key)
                require(args(text)==args(catalog[key]),loc,'placeholders',key)
                if key.endswith('.desc') and (key.startswith('rf2.gun.') or key.startswith('item.')):
                    # RF2 is the proper name of the only bench that accepts the core.
                    prose=text.replace('RF2','') if key=='item.rf2_reticles.refit_core.desc' else text
                    require(not any(c.isdigit() for c in prose),loc,'numeric tooltip',key)
                require(key not in saved,loc,'duplicate between namespaces',key)
                saved[key]=text
    for loc,data in result.items():
        for k,v in data.items():
            if k.startswith('mode.rf2_reticles.'):
                require('rf2.gun.'+k.split('.',2)[-1] in data,loc,'unknown gun mode',k)
        require(len(set(data['screen.rf2_reticles.'+k] for k in ('frag_grenade','fire_grenade','shock_grenade','satchel','satchel_contact','hunter','duel')))==7,loc,'ambiguous loadout')
        require(re.findall(r'[0-9]+',data['pack.rf2.desc'])==['2','14','7'],loc,'outdated pack description')
        for s in load(BASES[1]/'sounds.json').values():
            if 'subtitle' in s:require(s['subtitle'] in data,loc,'missing subtitle',s['subtitle'])
    return dict(languages=LANGS,keys=size,perLanguage=sum(size.values()),total=sum(map(len,result.values())))
if __name__=='__main__':
    report=check()
    print(report)
    if len(sys.argv)>1:Path(sys.argv[1]).write_text(json.dumps(report,indent=2)+'\n',encoding='utf8',newline='\n')

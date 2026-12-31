"""Authoring strings for the original RF2 refits. Applied last to both packs."""
from pathlib import Path
import json
ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'RF2_Armory/assets/rf2/lang'
MOD=ROOT/'RF2_Reticles/resources/assets/rf2_reticles/lang'

def build():
    rows=Path(__file__).with_name('refit.tsv').read_text(encoding='utf8').splitlines()
    locales=rows[0].split('\t')[1:]
    tables={loc:{} for loc in locales}
    for row in rows[1:]:
        key,*cols=row.split('\t')
        if len(cols)!=len(locales) or not all(cols):raise ValueError((key,len(cols)))
        for loc,text in zip(locales,cols):
            full=key if key.startswith(('pack.rf2.','rf2.','item.','itemGroup.','mode.')) else 'screen.rf2_reticles.'+key
            if full in tables[loc]:raise ValueError(key)
            tables[loc][full]=text
    for loc,add in tables.items():
        for root in [PACK,MOD]:
            dest=root/(loc+'.json')
            data=json.loads(dest.read_text(encoding='utf8'))
            if root==MOD:
                for key in ('offhand','main_slot','hotbar_slot','pack_slot'):
                    data.pop('screen.rf2_reticles.'+key,None)
            data.update({k:v for k,v in add.items() if k.startswith(('rf2.','pack.rf2.'))==(root==PACK)})
            dest.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')
if __name__=='__main__':build()
